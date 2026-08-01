package com.example.demo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Always passes, on every run, regardless of the {@code outcome} input. Exists so each historical
 * run's JUnit XML report contains more than one testcase -- a single-test report is a degenerate
 * case Axiom should handle, but it's not representative of a real project's report shape.
 */
class StableTest {

    @Test
    void alwaysPasses() {
        assertEquals(4, 2 + 2);
    }
}
