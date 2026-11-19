package com.example.simats.data.repository

data class RiskPredictionData(
    val categoryText: String = "AI RISK PREDICTION · DEMO",
    val title: String = "Looking a little ahead",
    val trendTitle: String = "Movement risk trend",
    val warningBadge: String = "Warning",
    val scoreValue: String = "42",
    val scoreMax: String = "/100",
    val scoreLabel: String = "Moderate · Illustrative score",
    val trendNote: String = "A reason to review your routine, not a prediction that a fall will happen.",
    val sectionTitle: String = "What shapes this insight",
    val factor1Title: String = "Less movement this week",
    val factor1Subtitle: String = "Daily steps below your recent baseline",
    val factor2Title: String = "Recent detection events",
    val factor2Subtitle: String = "2 possible falls in the past 7 days",
    val factor3Title: String = "Consistent monitoring",
    val factor3Subtitle: String = "98% coverage of scheduled time",
    val actionButtonText: String = "Explore ways to stay steady",
    val disclaimerText: String = "Experimental demo insight. Not clinically validated; discuss concerns with your care team.",
)

class RiskPredictionRepository {
    fun getRiskPredictionData(): RiskPredictionData {
        return RiskPredictionData()
    }
}
