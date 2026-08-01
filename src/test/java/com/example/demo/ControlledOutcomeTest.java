package com.example.demo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The one test this whole repository exists to control. Its outcome is selected explicitly by the
 * {@code axiom.demo.outcome} system property (itself set by {@code ci.yml} from the
 * {@code workflow_dispatch} {@code outcome} input) -- never by chance, so triggering six runs with
 * {@code pass, fail, pass, fail, pass, fail} produces exactly that history, every time, on demand.
 * <p>
 * {@code className}/{@code testName} (this class's fully qualified name and this method's name)
 * must stay identical across every run -- that pair is exactly {@code TestIdentity}, the key
 * Axiom's historical execution matching is keyed on. Renaming this class or method breaks history
 * continuity for anything already recorded.
 */
class ControlledOutcomeTest {

    @Test
    void controlledOutcome() {
        String outcome = System.getProperty("axiom.demo.outcome", "pass");
        switch (outcome.toLowerCase()) {
            case "fail" -> fail("Intentionally failing because outcome=fail was requested for this run");
            // Not wired up in ci.yml yet (Axiom's HistoricalOutcome has no SKIPPED value today) --
            // left here so exercising Axiom's warning behavior for skipped history later is a
            // one-line addition to ci.yml's own `options`, not a code change.
            case "skip" -> assumeTrue(false, "Intentionally skipped because outcome=skip was requested for this run");
            case "pass" -> assertTrue(true, "outcome=pass (the default) keeps this test green");
            default -> throw new IllegalStateException("Unknown outcome: " + outcome);
        }
    }
}
