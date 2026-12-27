package com.example.riskchecker

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreCalculatorTest {

    private fun finding(severity: String) = Finding("ID", severity, "title", "details")

    @Test
    fun noFindings_scoreIs100() {
        assertEquals(100, ScoreCalculator.calculate(emptyList()))
    }

    @Test
    fun eachSeverity_subtractsItsOwnAmount() {
        assertEquals(70, ScoreCalculator.calculate(listOf(finding(Severity.HIGH))))
        assertEquals(85, ScoreCalculator.calculate(listOf(finding(Severity.MEDIUM))))
        assertEquals(95, ScoreCalculator.calculate(listOf(finding(Severity.LOW))))
    }

    @Test
    fun exampleFromTheTask_threeMediums_is55() {
        val findings = List(3) { finding(Severity.MEDIUM) }
        assertEquals(55, ScoreCalculator.calculate(findings))
    }

    @Test
    fun score_neverGoesBelowZero() {
        val findings = List(10) { finding(Severity.HIGH) }
        assertEquals(0, ScoreCalculator.calculate(findings))
    }
}
