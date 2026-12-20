package de.metis.kernel.world;

import java.util.logging.Logger;

/**
 * Phase 10.3 — Auto-Hypothesis aus Surprise-Signalen.
 *
 * <p>Wird im AgentCoreLoop-Hot-Path aufgerufen, wenn predictionError
 * einen Schwellenwert überschreitet. Erzeugt deterministisch eine
 * CausalHypothesis aus dem Surprise-Pattern — kein LLM-Call.
 */
public class SurpriseToHypothesis {

    private static final Logger LOG = Logger.getLogger(SurpriseToHypothesis.class.getName());

    private final HypothesisGenerator generator;
    private final double threshold;

    public SurpriseToHypothesis(HypothesisGenerator generator, double threshold) {
        this.generator = generator;
        this.threshold = threshold;
    }

    /**
     * Called from AgentCoreLoop when predictionError &gt; threshold.
     *
     * @param cause          what was expected (action/goal description)
     * @param condition      context (goal state, etc.)
     * @param effect         what actually happened
     * @param predictionError how wrong we were (0.0–1.0)
     */
    public void onSurprise(String cause, String condition, String effect, double predictionError) {
        if (predictionError < threshold) return;

        String rationale = "Surprise: predictionError=" + String.format("%.2f", predictionError)
                + " (threshold=" + threshold + ")";

        var h = generator.propose(cause, condition, effect, rationale);
        if (h != null) {
            LOG.info("SurpriseToHypothesis: auto-proposed '" + h.cause() + " -> " + h.effect()
                    + "' (error=" + predictionError + ")");
        }
    }
}
