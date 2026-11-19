package com.example.simats.data.repository

data class FaqItem(
    val id: String,
    val questionTitle: String,
    val questionSubtitle: String,
)

data class HelpSupportData(
    val categoryText: String = "HELP & SUPPORT",
    val title: String = "We’re here to help",
    val searchPlaceholder: String = "Search questions or topics",
    val supportHeader: String = "A real person, ready to help",
    val supportHours: String = "Support team · 8 AM–8 PM PT daily",
    val messageButtonText: String = "Message support",
    val faqSectionTitle: String = "Frequently asked questions",
    val faqList: List<FaqItem> = listOf(
        FaqItem("1", "How does fall detection work?", "Learn about AI and alert verification"),
        FaqItem("2", "How do I connect my watch?", "Pair devices and check permissions"),
        FaqItem("3", "Who receives my alerts?", "Manage your trusted care circle"),
        FaqItem("4", "Is my camera feed private?", "Understand access and data controls"),
    ),
    val emergencyDisclaimer: String = "Support is not an emergency service. If you’re in immediate danger, call your local emergency number.",
    val supportEmailAndReplyTime: String = "support@falldetection.example · Reply within 2 hours",
)

class HelpSupportRepository {
    fun getHelpSupportData(): HelpSupportData {
        return HelpSupportData()
    }
}
