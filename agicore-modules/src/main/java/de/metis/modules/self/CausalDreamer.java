package de.metis.modules.self;

import de.metis.kernel.goal.KanbanBoard;
import de.metis.kernel.memory.Experience;
import de.metis.kernel.memory.MemoryConsolidator;
import de.metis.kernel.self.SelfNarrative;
import de.metis.kernel.world.CausalHypothesis;
import de.metis.kernel.world.CausalModel;
import de.metis.kernel.world.HypothesisGenerator;
import de.metis.kernel.world.HypothesisStore;
import de.metis.kernel.world.InterventionRunner;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Phase 10 — CausalDreamer im Leerlauf mit echtem Intervention→Observe→Update-Loop.
 *
 * <p>Wenn Metis wenig zu tun hat (Kanban-WIP &lt; 3), erledigt der Dreamer drei Aufgaben:
 * <ol>
 *   <li>Reife PROPOSED-Hypothesen in TESTING versetzen</li>
 *   <li>Testing-Hypothesen nach {@link #TEST_OBSERVATION_TICKS} Ticks via CausalModel-Daten abschließen</li>
 *   <li>Neue Hypothesen aus aktuellen Experiences generieren</li>
 * </ol>
 * Das schließt den Interventions→Observe→Update-Regelkreis.
 */
public final class CausalDreamer {

    private static final Logger LOG = Logger.getLogger(CausalDreamer.class.getName());

    /** Wartezeit in Dreamer-Aufrufen zwischen TESTING und CONCLUDE. */
    private static final long TEST_OBSERVATION_TICKS = 10;

    private final MemoryConsolidator memory;
    private final KanbanBoard kanbanBoard;
    private final HypothesisGenerator hypothesisGenerator;
    private final HypothesisStore hypothesisStore;
    private final CausalModel causalModel;
    private final SelfNarrative narrative;
    private final InterventionRunner interventionRunner;

    /** UUID → vergangene Ticks seit Testing-Start. */
    private final Map<UUID, Long> testingSince = new ConcurrentHashMap<>();
    /** UUID → pre-measurement (live-metrics average) captured at test start. */
    private final Map<UUID, Double> preScores = new ConcurrentHashMap<>();

    /** Optionale Live-Metriken (beliefCount, successRate etc.) für echte Messwerte.
     *  Wenn null → Fallback auf CausalModel-Predictions (Standard). */
    private final Supplier<Map<String, Double>> metricsSupplier;

    private final int lookback;
    private final int maxOpenHypotheses;

    private long dreamsRun = 0;
    private long hypothesesCreated = 0;
    private long interventionsRun = 0;
    private long hypothesesCompleted = 0;
    private boolean startupResetDone = false;

    public CausalDreamer(MemoryConsolidator memory, KanbanBoard kanbanBoard,
                         HypothesisGenerator hypothesisGenerator,
                         HypothesisStore hypothesisStore,
                         CausalModel causalModel,
                         SelfNarrative narrative,
                         InterventionRunner interventionRunner) {
        this(memory, kanbanBoard, hypothesisGenerator, hypothesisStore,
                causalModel, narrative, interventionRunner, null, 30, 50);
    }

    public CausalDreamer(MemoryConsolidator memory, KanbanBoard kanbanBoard,
                         HypothesisGenerator hypothesisGenerator,
                         HypothesisStore hypothesisStore,
                         CausalModel causalModel,
                         SelfNarrative narrative,
                         InterventionRunner interventionRunner,
                         Supplier<Map<String, Double>> metricsSupplier) {
        this(memory, kanbanBoard, hypothesisGenerator, hypothesisStore,
                causalModel, narrative, interventionRunner, metricsSupplier, 30, 50);
    }

    public CausalDreamer(MemoryConsolidator memory, KanbanBoard kanbanBoard,
                         HypothesisGenerator hypothesisGenerator,
                         HypothesisStore hypothesisStore,
                         CausalModel causalModel,
                         SelfNarrative narrative,
                         InterventionRunner interventionRunner,
                         int lookback, int maxOpenHypotheses) {
        this(memory, kanbanBoard, hypothesisGenerator, hypothesisStore,
                causalModel, narrative, interventionRunner, null, lookback, maxOpenHypotheses);
    }

    public CausalDreamer(MemoryConsolidator memory, KanbanBoard kanbanBoard,
                         HypothesisGenerator hypothesisGenerator,
                         HypothesisStore hypothesisStore,
                         CausalModel causalModel,
                         SelfNarrative narrative,
                         InterventionRunner interventionRunner,
                         Supplier<Map<String, Double>> metricsSupplier,
                         int lookback, int maxOpenHypotheses) {
        this.memory = memory;
        this.kanbanBoard = kanbanBoard;
        this.hypothesisGenerator = hypothesisGenerator;
        this.hypothesisStore = hypothesisStore;
        this.causalModel = causalModel;
        this.narrative = narrative;
        this.interventionRunner = interventionRunner;
        this.metricsSupplier = metricsSupplier;
        this.lookback = Math.max(5, lookback);
        this.maxOpenHypotheses = Math.max(1, maxOpenHypotheses);
        // Restore counters from persisted store so restart doesn't lose history
        this.hypothesesCompleted = hypothesisStore.all().stream()
                .filter(h -> h.status() == CausalHypothesis.Status.CONFIRMED
                        || h.status() == CausalHypothesis.Status.REFUTED).count();
        this.dreamsRun = hypothesisStore.size(); // approximate: each hypothesis = one dream
        this.hypothesesCreated = hypothesisStore.size();
        LOG.info("CausalDreamer: restored counters — created=" + hypothesesCreated
                + " completed=" + hypothesesCompleted);
    }

    /**
     * Ein Dream-Zyklus mit echtem Intervention→Observe→Update.
     * Best-effort, wirft nie.
     */
    public boolean dreamOnce() {
        try {
            var snapshot = kanbanBoard != null ? kanbanBoard.snapshot() : null;
            int wip = snapshot != null ? snapshot.inProgress().size() : -1;
            int openSize = hypothesisStore.open().size();

            // Schreibe Status als Datei für externe Debug-Inspektion
            try {
                String status = String.format(java.util.Locale.ROOT,
                        "dreamsRun=%d hypothesesCreated=%d hypothesesCompleted=%d testing=%d open=%d wip=%d\n",
                        dreamsRun, hypothesesCreated, hypothesesCompleted, testingSince.size(), openSize, wip);
                java.nio.file.Files.writeString(java.nio.file.Path.of("/tmp/causal-dreamer.status"), status);
            } catch (Exception ignored) {}

            // ── WIP-Gate: nur träumen wenn Metis nicht überlastet ist ──
            if (kanbanBoard != null) {
                if (wip >= 6) {
                    return false;
                }
            }

            // ── Startup-Reset: Alte TESTING-Hypothesen → PROPOSED (Messwerte verloren) ──
            if (!startupResetDone) {
                int resetCount = 0;
                for (CausalHypothesis h : hypothesisStore.open()) {
                    if (h.status() == CausalHypothesis.Status.TESTING) {
                        hypothesisStore.upsert(h.withStatus(CausalHypothesis.Status.PROPOSED));
                        resetCount++;
                    }
                }
                startupResetDone = true;
                if (resetCount > 0) {
                    System.err.println("CausalDreamer: startup reset " + resetCount + " TESTING → PROPOSED");
                }
            }

            boolean didWork = false;

            // ── Schritt 1: Reife PROPOSED-Hypothesen in TESTING versetzen ──
            for (CausalHypothesis h : hypothesisStore.open()) {
                if (h.status() == CausalHypothesis.Status.PROPOSED) {
                    if (testingSince.containsKey(h.id())) continue; // bereits in Warteschleife
                    CausalHypothesis tested = interventionRunner.startTesting(h);
                    if (tested != null) {
                        testingSince.put(h.id(), 0L);
                        // Capture real pre-measurement from live metrics (not hardcoded 0.5)
                        if (metricsSupplier != null) {
                            var live = metricsSupplier.get();
                            if (live != null && !live.isEmpty()) {
                                double avg = live.values().stream()
                                        .mapToDouble(Double::doubleValue).average().orElse(0.5);
                                preScores.put(h.id(), avg);
                            } else {
                                preScores.put(h.id(), 0.5);
                            }
                        } else {
                            preScores.put(h.id(), 0.5);
                        }
                        didWork = true;
                        LOG.info("CausalDreamer: started testing " + h.id().toString().substring(0, 8)
                                + " — " + h.cause() + " -> " + h.effect()
                                + " pre=" + String.format(java.util.Locale.ROOT, "%.3f", preScores.get(h.id())));
                    }
                }
            }

            // ── Schritt 2: Testing-Hypothesen nach Beobachtungszeit abschließen ──
            List<UUID> toRemove = new java.util.ArrayList<>();
            for (var entry : testingSince.entrySet()) {
                long ticks = entry.getValue() + 1;
                testingSince.put(entry.getKey(), ticks);
                if (ticks >= TEST_OBSERVATION_TICKS) {
                    var opt = hypothesisStore.get(entry.getKey());
                    if (opt.isPresent() && opt.get().status() == CausalHypothesis.Status.TESTING) {
                        // Echte pre/post Messung: pre bei Teststart erfasst, post jetzt live
                        double pre = preScores.getOrDefault(entry.getKey(), 0.5);
                        double post = pre; // default: no change
                        if (metricsSupplier != null) {
                            var live = metricsSupplier.get();
                            if (live != null && !live.isEmpty()) {
                                post = live.values().stream()
                                        .mapToDouble(Double::doubleValue).average().orElse(pre);
                            }
                        }
                        CausalHypothesis concluded = interventionRunner.conclude(opt.get(), pre, post);
                        if (concluded != null) {
                            hypothesesCompleted++;
                            LOG.info("CausalDreamer: completed " + concluded.id().toString().substring(0, 8)
                                    + " -> " + concluded.status()
                                    + " (pre=" + String.format(java.util.Locale.ROOT, "%.2f", pre)
                                    + " post=" + String.format(java.util.Locale.ROOT, "%.2f", post) + ")");
                            narrative.append("causal",
                                    concluded.status() + ": " + concluded.cause()
                                    + " -> " + concluded.effect()
                                    + " (conf=" + String.format(java.util.Locale.ROOT, "%.2f", post) + ")");
                        }
                    }
                    toRemove.add(entry.getKey());
                }
            }
            toRemove.forEach(id -> { testingSince.remove(id); preScores.remove(id); });
            if (!toRemove.isEmpty()) didWork = true;

            // ── Schritt 3: Neue Hypothesen aus Experiences (nur wenn Platz) ──
            // Phase 12e Baustein 3: Korrektur-Experiences werden bevorzugt
            // gefüttert (Whittaker-Regel: "IF unbelegte Behauptung THEN
            // Korrektur" soll Metis selbst als Hypothese formen).
            int openCount = hypothesisStore.open().size();
            if (openCount < Math.max(maxOpenHypotheses, 200)) {
                List<Experience> recent = memory.stm().recent(lookback);
                if (recent != null && !recent.isEmpty()) {
                    dreamsRun++;
                    Experience ex = pickFodder(recent);
                    String cause;
                    String condition;
                    String effect;
                    String rationale;
                    if (isCorrectionExp(ex)) {
                        // Korrektur-Erlebnis: causa ist die korrigierte (unbelegte)
                        // Aussage, effect ist die Korrektur.
                        cause = correctionCause(ex);
                        condition = "provenance-mismatch (claim unbelegt, Korrektur lag vor)";
                        effect = "Korrektur: " + truncate(ex.body(), 120);
                        rationale = "Epistemic-Correction #" + dreamsRun
                                + " (Whittaker: unbelegte Behauptung -> Korrektur)";
                    } else {
                        cause = ex.actionName();
                        condition = ex.goalDescription();
                        effect = ex.success() ? "success" : "failure";
                        rationale = "Experience #" + dreamsRun + ": " + cause;
                    }
                    CausalHypothesis h = hypothesisGenerator.propose(cause, condition, effect, rationale);
                    if (h != null) {
                        hypothesesCreated++;
                        narrative.append("CausalDream", "Hypothesis: " + cause + " -> " + effect);
                        didWork = true;
                        LOG.fine("CausalDreamer: new hypothesis #" + dreamsRun
                                + " — " + cause + " -> " + effect);
                    }
                }
            }

            if (didWork) {
                LOG.info("CausalDreamer: open=" + hypothesisStore.open().size()
                        + " testing=" + testingSince.size()
                        + " completed=" + hypothesesCompleted);
            }
            return didWork;
        } catch (Exception e) {
            LOG.warning("CausalDreamer failed (non-fatal): " + e.getMessage());
            return false;
        }
    }

    public long dreamsRun() { return dreamsRun; }
    public long hypothesesCreated() { return hypothesesCreated; }
    public long interventionsRun() { return interventionsRun; }
    public long hypothesesCompleted() { return hypothesesCompleted; }
    public int testingCount() { return testingSince.size(); }

    // ── Phase 12e Baustein 3: Korrektur-Fütterung ─────────────────────

    /** Marker-Präfix für Korrektur-Experiences (sync mit CorrectionExperienceBridge). */
    private static final String CORRECTION_MARKER = "correction:";

    /**
     * Futter-Auswahl: Korrektur-Experiences haben Vorrang (75% Wahrscheinlichkeit
     * wenn vorhanden), sonst Zufall. Korrekturen sind das wertvollste Futter für
     * epistemisches Lernen.
     */
    private Experience pickFodder(List<Experience> recent) {
        List<Experience> corrections = new java.util.ArrayList<>();
        for (Experience e : recent) {
            if (e.actionName() != null && e.actionName().startsWith(CORRECTION_MARKER)) {
                corrections.add(e);
            }
        }
        if (!corrections.isEmpty() && ThreadLocalRandom.current().nextDouble() < 0.75) {
            return corrections.get(ThreadLocalRandom.current().nextInt(corrections.size()));
        }
        return recent.get(ThreadLocalRandom.current().nextInt(recent.size()));
    }

    private static boolean isCorrectionExp(Experience ex) {
        return ex.actionName() != null && ex.actionName().startsWith(CORRECTION_MARKER);
    }

    /** causa-String aus correction:actionName extrahieren (Marker +truncate(120)). */
    private static String correctionCause(Experience ex) {
        String a = ex.actionName();
        return a.substring(CORRECTION_MARKER.length());
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String oneLine = s.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max - 1) + "…";
    }
}

