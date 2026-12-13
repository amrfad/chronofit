package com.singularitech.chronofit.domain.credits

import org.junit.Assert.assertEquals
import org.junit.Test

class CreditCalculatorTest {

    @Test
    fun `secondsEarned calculates accurately and guards non-positive inputs`() {
        assertEquals(600L, CreditCalculator.secondsEarned(5, 2))
        assertEquals(0L, CreditCalculator.secondsEarned(0, 2))
        assertEquals(0L, CreditCalculator.secondsEarned(-3, 2))
    }

    @Test
    fun `deductSeconds clamps at zero`() {
        assertEquals(55L, CreditCalculator.deductSeconds(60L, 5L))
        assertEquals(0L, CreditCalculator.deductSeconds(3L, 10L))
    }

    @Test
    fun `formatDuration formats hours minutes and seconds cleanly`() {
        assertEquals("0s", CreditCalculator.formatDuration(0L))
        assertEquals("45s", CreditCalculator.formatDuration(45L))
        assertEquals("2m 30s", CreditCalculator.formatDuration(150L))
        assertEquals("10m", CreditCalculator.formatDuration(600L))
        assertEquals("1h 30m", CreditCalculator.formatDuration(5400L))
    }
}
