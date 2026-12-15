package com.example.simats.data.repository

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
    val categoryText: String = "DETECTION ANALYTICS",
    val title: String = "Detection patterns",
    val possibleFallsCount: String = "0",
    val dateRangeText: String = "Last 7 days",
    val monitoringValue: String = "0",
    val monitoringUnit: String = "%",
    val monitoringSubtitle: String = "Active monitoring",
    val chartTitle: String = "Detected events by day",
    val chartDateRange: String = "Last 7 days",
    val dailyBars: List<DailyBarData> = emptyList(),
    val chartFooter: String = "No detected events recorded in this timeframe.",
    val breakdownTitle: String = "Where events happened",
    val locationBreakdowns: List<LocationBreakdown> = emptyList(),
    val disclaimerText: String = "Analytics summarize recorded detection events from the backend database.",
)

class AnalyticsRepository {
    fun getAnalyticsData(
        events: List<TimelineEvent> = HistoryRepository.eventsFlow.value,
        timeframe: AnalyticsTimeframe = AnalyticsTimeframe.WEEK,
    ): DetectionAnalyticsData {
        val summary = DashboardRepository.getCurrentSummary()
        val cal = Calendar.getInstance()
        val sdfLabel = SimpleDateFormat("EEE", Locale.ENGLISH)
        val sdfDay = SimpleDateFormat("dd MMM", Locale.ENGLISH)
        val sdfIso = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)

        val bars = ArrayList<DailyBarData>()
        for (offset in 6 downTo 0) {
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val dayHuman = sdfDay.format(dayCal.time)
            val dayIso = sdfIso.format(dayCal.time)
            val label = sdfLabel.format(dayCal.time)
            val count = events.count {
                it.dateString.contains(dayHuman, ignoreCase = true) ||
                    it.dateString.contains(dayIso, ignoreCase = true)
            }
            bars.add(DailyBarData(dayLabel = label, count = count, isCurrent = offset == 0))
        }

        val totalEvents = events.size
        val locationGroups = events
            .map { it.roomName.ifBlank { "Home / General" } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { (loc, cnt) ->
                val pct = if (totalEvents > 0) cnt.toFloat() / totalEvents.toFloat() else 0f
                val pctInt = (pct * 100).toInt()
                LocationBreakdown(
                    locationName = loc,
                    eventCountText = "$cnt event${if (cnt == 1) "" else "s"} · $pctInt%",
                    percentage = pct,
                )
            }

        val rangeLabel = when (timeframe) {
            AnalyticsTimeframe.WEEK -> "Last 7 days"
            AnalyticsTimeframe.MONTH -> "Last 30 days"
            AnalyticsTimeframe.YEAR -> "Last 12 months"
        }

        val monitoringPct = if (summary.isMonitoringActive) "100" else "0"

        return DetectionAnalyticsData(
            possibleFallsCount = totalEvents.toString(),
            dateRangeText = rangeLabel,
            monitoringValue = monitoringPct,
            monitoringSubtitle = if (summary.isMonitoringActive) "Monitoring enabled" else "Monitoring paused",
            chartDateRange = rangeLabel,
            dailyBars = bars,
            chartFooter = if (totalEvents == 0) {
                "No fall events recorded."
            } else {
                "$totalEvents recorded event${if (totalEvents == 1) "" else "s"}."
            },
            locationBreakdowns = locationGroups,
        )
    }
}
