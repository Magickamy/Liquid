package com.magickamy.liquid.data

import com.magickamy.liquid.data.repository.FuzzySearch
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzySearchTest {
    @Test fun typosStillMatch() {
        assertTrue(FuzzySearch.score("intersteller", "Interstellar") >= 0.6)
        assertTrue(FuzzySearch.score("braking bad", "Breaking Bad") >= 0.6)
        assertTrue(FuzzySearch.score("intersteller", "Inside Out") < 0.6)
    }

    @Test fun looserQueriesAreTried() {
        assertTrue("inte" in FuzzySearch.variants("intersteller"))
    }
}
