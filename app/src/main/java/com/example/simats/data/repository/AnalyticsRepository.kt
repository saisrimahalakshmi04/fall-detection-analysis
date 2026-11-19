package com.example.simats.data.repository

enum class AnalyticsTimeframe {
    WEEK,
    MONTH,
    YEAR,
}

data class DailyBarData(
    val dayLabel: String,
    val count: Int,
    val isCurrent: Boolean = false,
)

data class LocationBreakdown(
    val locationName: String,
    val eventCountText: String,
    val percentage: Float,
)

data class DetectionAnalyticsData(
    val categoryText: String = "DETECTION ANALYTICS · DEMO",
    val title: String = "Patterns, made clear",
    val possibleFallsCount: String = "2",
    val dateRangeText: String = "15–21 October 2026",
    val monitoringValue: String = "98",
    val monitoringUnit: String = "%",
    val monitoringSubtitle: String = "Of scheduled time",
    val chartTitle: String = "Possible falls by day",
    val chartDateRange: String = "15–21 Oct",
    val dailyBars: List<DailyBarData> = listOf(
        DailyBarData("Thu", 0),
        DailyBarData("Fri", 0),
        DailyBarData("Sat", 1),
        DailyBarData("Sun", 0),
        DailyBarData("Mon", 0),
        DailyBarData("Tue", 0),
        DailyBarData("Wed", 1, isCurrent = true),
    ),
    val chartFooter: String = "2 detected events · Review each event for context.",
    val breakdownTitle: String = "Where events happened",
    val locationBreakdowns: List<LocationBreakdown> = listOf(
        LocationBreakdown("Living room", "1 event · 50%", 0.5f),
        LocationBreakdown("Hallway", "1 event · 50%", 0.5f),
    ),
    val disclaimerText: String = "Detection counts are not confirmed falls or a measure of clinical risk.",
)

class AnalyticsRepository {
    fun getAnalyticsData(): DetectionAnalyticsData {
        return DetectionAnalyticsData()
    }
}
