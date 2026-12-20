package de.metis.kernel.epistemic;

import de.metis.kernel.memory.Experience;
import de.metis.kernel.memory.MemoryConsolidator;
import de.metis.kernel.optimize.DataFlywheelService;
import de.metis.kernel.world.Provenance;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

/**
 * Phase 12e Baustein 3 — Kausale Verallgemeinerung (Brücke Korrektur → CausalDreamer).
 *
 * <p>Schließt den epistemischen Regelkreis: Wenn eine Aussage korrigiert wird,
 * wird das hier doppelt festgehalten:
 * <ol>
 *   <li>Im {@link DataFlywheelService} als {@code LabeledExample} (Few-Shot / Eval-Pfad)</li>
 *   <li>Als {@link Experience} im STM mit hoher Salience und {@code actionName =
 *       "correction:..."} — von dort fischt der {@code CausalDreamer} die Korrektur
 *       als Futter für {@code HypothesisGenerator.propose()} und formt so die
 *       Whittaker-Regel <i>"IF unbelegte Behauptung THEN Korrektur"</i>
 *       selbst als kausale Hypothese.</li>
 * </ol>
 *
 * <p>Der Bridge-String {@code correction:} ist der Marker, den der CausalDreamer
 * (und künftige Learned-Mappings) erkennen: {@code actionName} beginnt mit
 * {@code correction:} ⇒ Korrektur-Erlebnis ⇒ Ursache ist die korrigierte
 * (unbelegte) Aussage, Wirkung ist die Korrektur.
 *
 * <p>Salience: bewusst hoch (0.95). Korrekturen sind das wertvollste
 * Futter für epistemisches Lernen — sie markieren den Unterschied zwischen
 * "was ich behauptet habe" und "was stimmt" (Whittaker: Marketing ≠ Realität).
 *
 * <p>Thread-safe: Zähler atomar, Memory-Zugriffe über STM-Synchronisation.
 */
public final class CorrectionExperienceBridge {

    private static final Logger LOG = Logger.getLogger(CorrectionExperienceBridge.class.getName());

    /** Marker-Präfix für Korrektur-Experiences (CausalDreamer-Futter). */
    public static final String CORRECTION_MARKER = "correction:";

    /** Salience für Korrektur-Erlebnisse: bewusst hoch. */
    private static final double CORRECTION_SALIENCE = 0.95;

    private final MemoryConsolidator memory;
    private final DataFlywheelService flywheel;

    private final AtomicLong correctionsRecorded = new AtomicLong();

    public CorrectionExperienceBridge(MemoryConsolidator memory, DataFlywheelService flywheel) {
        this.memory = memory;
        this.flywheel = flywheel;
    }

    /**
     * Eine Korrektur festhalten — Georg (oder ein Judge/Verifier) hat eine
     * Aussage von Metis zurückgewiesen.
     *
     * @param claim          die falsche/unbelegte Aussage (was Metis behauptet hatte)
     * @param correction     die Korrektur (was stimmt)
     * @param provenance     Provenienz der falschen Aussage ({@link Provenance}) —
     *                       typischerweise INFERRED oder QUOTED; OBSERVED-Korrekturen
     *                       sind seltener (Messfehler) und werden trotzdem geloggt
     * @param source         freier Quell-String (z.B. "user-correction", "judge-low-score")
     * @param metadata       optionaler Zusatzkontext (darf null sein)
     */
    public void onCorrection(String claim, String correction,
                              Provenance provenance, String source,
                              Map<String, String> metadata) {
        if (claim == null || claim.isBlank()) {
            return; // nichts zu korrigieren
        }
        correctionsRecorded.incrementAndGet();

        // 1) Data-Flywheel: labeled example (Few-Shot/Eval-Pfad)
        if (flywheel != null) {
            try {
                flywheel.recordCorrection(
                        claim, correction, correction,
                        DataFlywheelService.Category.CONVERSATION,
                        metadata != null ? metadata : Map.of("provenance",
                                provenance != null ? provenance.name() : "UNKNOWN",
                                "source", source != null ? source : "unknown"));
            } catch (Exception e) {
                LOG.warning("Flywheel recordCorrection failed: " + e.getMessage());
            }
        }

        // 2) STM-Experience: CausalDreamer-Futter.
        //    actionName = "correction:<claim-truncated>" → Dreamer-Formung der Regel.
        //    predictionError hoch (1.0): maximale Überraschung = maximale Learned-Salience.
        String actionName = CORRECTION_MARKER + truncate(claim, 120);
        Experience exp = new Experience(
                "epistemic-correction", // goalDescription: Kategorie-Marker
                actionName,
                false,                    // success=false: es war ein Fehler
                correction != null ? correction : "",
                1.0,                      // predictionError: Behauptung war falsch
                new double[]{CORRECTION_SALIENCE});
        memory.stm().add(exp);

        LOG.info("EpistemicBridge: correction recorded (" + correctionsRecorded.get()
                + ") provenance=" + (provenance != null ? provenance.name() : "?")
                + " claim=" + truncate(claim, 60));
    }

    /** Anzahl festgehaltener Korrekturen (für Status/Health). */
    public long correctionsRecorded() {
        return correctionsRecorded.get();
    }

    /**
     * Helper: ist eine Experience eine Korrektur? (Marker-Erkennung für
     * Dreamer/Planner-Learned-Mappings.)
     */
    public static boolean isCorrection(Experience exp) {
        return exp != null && exp.actionName() != null
                && exp.actionName().startsWith(CORRECTION_MARKER);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String oneLine = s.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= max ? oneLine : oneLine.substring(0, max - 1) + "…";
    }
}
