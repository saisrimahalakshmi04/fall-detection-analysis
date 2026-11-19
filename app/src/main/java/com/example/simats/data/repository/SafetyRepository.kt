package com.example.simats.data.repository

data class HabitItem(
    val id: String,
    val title: String,
    val description: String,
)

data class SafetyGuideData(
    val categoryText: String = "YOUR EVERYDAY SAFETY GUIDE",
    val title: String = "Steadier, every day",
    val heroCategoryTag: String = "SAFER AT HOME · 4 MIN READ",
    val heroTitle: String = "Make room for\nconfident movement.",
    val habitsSectionTitle: String = "Good habits, every day",
    val habitsList: List<HabitItem> = listOf(
        HabitItem("1", "Light the way", "Keep hallways and nighttime paths well lit."),
        HabitItem("2", "Choose steady footwear", "Wear well-fitting shoes with a secure grip."),
        HabitItem("3", "Rise slowly, take your time", "Pause before standing or changing direction."),
    ),
    val checklistTitle: String = "Your home safety checklist",
    val checklistProgressText: String = "3 of 5",
    val checklistProgressFraction: Float = 0.6f,
    val checklistSubtitle: String = "Two small checks left for a safer space.",
    val checklistButtonText: String = "Continue my safety checklist",
)

class SafetyRepository {
    fun getSafetyGuideData(): SafetyGuideData {
        return SafetyGuideData()
    }
}
