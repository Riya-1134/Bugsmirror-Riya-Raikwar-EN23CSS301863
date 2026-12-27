package com.example.riskchecker

/**
 * Score = 100, minus 30 for each HIGH, minus 15 for each MEDIUM, minus 5 for each LOW.
 * Never below 0.
 */
internal object ScoreCalculator {

    fun calculate(findings: List<Finding>): Int {
        var score = 100
        for (finding in findings) {
            score -= when (finding.severity) {
                Severity.HIGH -> 30
                Severity.MEDIUM -> 15
                Severity.LOW -> 5
                else -> 0
            }
        }
        return score.coerceAtLeast(0)
    }
}
