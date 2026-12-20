package de.metis.modules.action;

import de.metis.kernel.action.Action;
import de.metis.kernel.action.ActionResult;
import de.metis.kernel.action.GoalAwareAction;
import de.metis.kernel.goal.Goal;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fix ③ (2026-12-20): Generische Write-Action für AUFGABE-Goals.
 * <p>
 * Vorher hatte der Planner keine Write-Action verfügbar: {@code FileSystemAction}
 * bietet LIST/READ (der WRITE-Mode hängt nur eine fixe Discovery-Notiz an).
 * AUFGABE-Goals, die Datei-Erzeugung/-Änderung forderten, konnten daher keine
 * Artefakte produzieren — der maschinelle Vorabtest ließ sie als
 * Falsch-Positiv durch (19./20.12.2026: P80/P60).
 * <p>
 * Verhalten:
 * <ol>
 *   <li>übernimmt das aktuelle Goal (injiziert via {@link GoalAwareAction}).</li>
 *   <li>Nennt der Goal-Text einen absoluten Pfad unter einem erlaubten Root,
 *       wird dieser als Zieldatei verwendet (bestehende Datei wird vorher
 *       als {@code .bak-<millis>} gesichert). Sonst schreibt die Action nach
 *       {@code <root>/metis-artifacts/goal-<id8>-<slug>.md}.</li>
 *   <li>Inhalt wird per Ollama generiert. Schlägt das fehl, wird ein
 *       deutlich als STUB gekennzeichnetes Platzhalter-File geschrieben und
 *       die Aktion als FEHLER gemeldet — damit der Goal-Vorabtest nicht
 *       fälschlich durchläuft.</li>
 * </ol>
 * Sicherheit: Zieldateien sind strikt auf die erlaubten Roots
 * ({@code -Dmetis.fs.write.roots}, Default {@code /home/prometheus})
 * begrenzt (normalize + startsWith); max. 50.000 Bytes.
 * Approval-Level: NOTIFY (geloggt, aber automatisch ausgeführt) —
 * autonome AUFGABE-Bearbeitung ist der whole point dieser Action.
 */
public class GoalWriteAction implements Action, GoalAwareAction {
    private static final Logger LOG = Logger.getLogger(GoalWriteAction.class.getName());
    private static final int MAX_WRITE_BYTES = 50_000;
    /** Absoluter Pfad im Goal-Text (nach Leerzeichen/Quote/Klammer/=). */
    private static final Pattern ABS_PATH = Pattern.compile("(?<=[\\s\"'(=])/(?:[\\w.\\-/]+)+");

    private final String ollamaUrl;
    private final String model;
    private final String rootsSpec;
    private volatile Goal currentGoal = null;

    public GoalWriteAction(String ollamaUrl, String model, String rootsSpec) {
        this.ollamaUrl = ollamaUrl;
        this.model = model;
        this.rootsSpec = rootsSpec;
    }

    @Override public String name() { return "goal-write"; }
    @Override public String category() { return "write"; }
    @Override public Action.ApprovalLevel approvalLevel() {
        // NOTIFY: geloggt, aber automatisch ausgeführt. Writes sind strikt
        // auf die erlaubten Roots begrenzt; bestehende Dateien werden gesichert.
        return Action.ApprovalLevel.NOTIFY;
    }
    @Override public void setCurrentGoal(Goal g) { this.currentGoal = g; }

    @Override
    public ActionResult execute() {
        Instant start = Instant.now();
        try {
            String desc = currentGoal != null ? currentGoal.description() : "";
            if (desc == null || desc.isBlank()) {
                return ActionResult.fail(name(), "No goal set — goal-write needs goal context", start);
            }
            Path target = resolveTarget(desc);
            if (target == null) {
                return ActionResult.fail(name(),
                        "No allowed write root configured (-Dmetis.fs.write.roots)", start);
            }
            String content = generateContent(desc, target);
            boolean stub = content == null;
            if (stub) {
                content = stubContent(desc, target);
            }
            if (content.getBytes(StandardCharsets.UTF_8).length > MAX_WRITE_BYTES) {
                content = content.substring(0, MAX_WRITE_BYTES);
            }
            Files.createDirectories(target.getParent());
            if (Files.exists(target)) {
                // Bestehende Datei sicherheitshalber sichern (wiederherstellbar > Überschreiben)
                Path bak = Path.of(target.toString() + ".bak-" + start.toEpochMilli());
                Files.copy(target, bak);
                LOG.info("GoalWrite: backup of existing " + target + " → " + bak);
            }
            Files.writeString(target, content, StandardCharsets.UTF_8);
            long bytes = Files.size(target);
            if (stub) {
                String summary = "GoalWrite STUB: LLM-Generierung fehlgeschlagen — markierter "
                        + "Platzhalter nach " + target + " geschrieben (" + bytes
                        + " bytes). Artefakt NICHT inhaltlich geliefert.";
                LOG.warning(summary);
                return ActionResult.fail(name(), summary, start);
            }
            String summary = "GoalWrite: Artefakt geschrieben nach " + target + " ("
                    + bytes + " bytes) für Goal: " + desc;
            LOG.info(summary);
            return ActionResult.ok(name(), summary, start);
        } catch (Exception e) {
            LOG.warning("GoalWriteAction failed: " + e.getMessage());
            return ActionResult.fail(name(), "GoalWriteAction error: " + e.getMessage(), start);
        }
    }

    /** Erlaubte Roots, kommagetrennt ({@code -Dmetis.fs.write.roots}). */
    private List<Path> roots() {
        List<Path> out = new ArrayList<>();
        for (String s : rootsSpec.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(Path.of(t).toAbsolutePath().normalize());
        }
        return out;
    }

    /**
     * Zieldatei: erster absoluter Pfad aus dem Goal-Text unter einem erlaubten
     * Root; sonst {@code <root>/metis-artifacts/goal-<id8>-<slug>.md}.
     * Ein im Goal-Text genanntes VERZEICHNIS bekommt die Artefakt-Datei als
     * Unterdatei (nicht überschreiben).
     */
    private Path resolveTarget(String desc) {
        List<Path> rs = roots();
        if (rs.isEmpty()) return null;
        Matcher m = ABS_PATH.matcher(desc);
        while (m.find()) {
            Path cand;
            try {
                cand = Path.of(m.group()).toAbsolutePath().normalize();
            } catch (Exception ignore) {
                continue;
            }
            for (Path root : rs) {
                if (cand.startsWith(root)) {
                    boolean looksLikeDir = desc.contains(m.group() + "/") || Files.isDirectory(cand);
                    if (looksLikeDir) {
                        return root.resolve("metis-artifacts").resolve(artifactName(desc));
                    }
                    return cand;
                }
            }
        }
        return rs.get(0).resolve("metis-artifacts").resolve(artifactName(desc));
    }

    private String artifactName(String desc) {
        String id = "goal";
        if (currentGoal != null) {
            String s = String.valueOf(currentGoal.id());
            if (s.length() > 8) id = s.substring(0, 8);
        }
        String slug = desc.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (slug.length() > 40) slug = slug.substring(0, 40);
        return "goal-" + id + "-" + (slug.isEmpty() ? "artifact" : slug) + ".md";
    }

    /** Inhalt per Ollama generieren (gleiches Muster wie FeatureGenAction). */
    private String generateContent(String desc, Path target) {
        try {
            String prompt = """
                    You are an autonomous software agent. Create the artifact requested by this task.

                    Task: %s
                    Target file: %s

                    Rules:
                    - Output ONLY the file content itself — no markdown fences, no commentary, no preamble.
                    - If the task asks for code, output complete, working source (JDK-only dependencies).
                    - If the task asks for data/text, output exactly that data/text.
                    - If the task is unclear or too large, write a structured notes file with the current state, open questions and concrete next steps.
                    - Keep the content under %d bytes.
                    """.formatted(desc, target, MAX_WRITE_BYTES);
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var node = mapper.createObjectNode();
            node.put("model", model);
            node.put("prompt", prompt);
            node.put("stream", false);
            node.put("temperature", 0.3);
            node.put("num_predict", 4096);

            var client = de.metis.modules.util.SharedHttp.client();
            var req = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaUrl + "/api/generate"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(node)))
                    .timeout(Duration.ofSeconds(300)).build();
            var resp = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            String content = mapper.readTree(resp.body()).path("response").asText("").trim();
            // Markdown-Zäune entfernen, falls das Modell sie trotzdem gesetzt hat
            if (content.startsWith("```")) {
                int firstNl = content.indexOf('\n');
                if (firstNl > 0) content = content.substring(firstNl + 1);
                if (content.endsWith("```")) content = content.substring(0, content.length() - 3);
                content = content.trim();
            }
            return content.isBlank() ? null : content;
        } catch (Exception e) {
            LOG.warning("GoalWrite: Inhalt-Generierung fehlgeschlagen: " + e.getMessage());
            return null;
        }
    }

    /** Ehrlich gekennzeichneter Platzhalter, wenn die Generierung fehlschlägt. */
    private String stubContent(String desc, Path target) {
        return """
                # STUB — GoalWrite-Inhalt-Generierung fehlgeschlagen

                Diese Datei ist ein markierter Platzhalter (STUB) und KEIN erfüllt.es Artefakt.
                Goal: %s
                Target: %s
                Created: %s
                Reason: Ollama-Inhalt-Generierung fehlgeschlagen oder leer.

                Offene Punkte:
                - Artefakt-Inhalt muss nachproduziert werden (Retry oder manuell).
                """.formatted(desc, target, Instant.now());
    }
}
