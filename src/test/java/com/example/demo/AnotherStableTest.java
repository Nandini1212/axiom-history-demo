package com.example.demo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A second always-passing class, in addition to {@link StableTest} -- most real test suites span
 * multiple classes, and {@code HistoricalJUnitXmlParser} walks every {@code testsuite} in a report,
 * not just the first. Exercises that against a real, multi-class report rather than only the
 * synthetic fixtures {@code HistoricalJUnitXmlParserTest} already covers.
 */
class AnotherStableTest {

    @Test
    void alsoAlwaysPasses() {
        assertTrue("axiom".startsWith("axi"));
    }
}
