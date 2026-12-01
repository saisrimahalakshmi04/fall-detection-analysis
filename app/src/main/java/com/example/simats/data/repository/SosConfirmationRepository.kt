package com.example.simats.data.repository

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ContactDeliveryState {
    DELIVERED,
    SENDING,
    PENDING,
    FAILED,
}

data class CaregiverNotification(
    val id: String,
    val name: String,
    val role: String,
    val phoneNumber: String,
    val statusText: String,
    val deliveryState: ContactDeliveryState,
    val statusDetail: String = "",
)

data class SosConfirmationData(
    val categoryText: String = "SOS CONFIRMATION",
    val title: String = "Emergency SOS status",
    val emergencyTagText: String = "Emergency",
    val headline: String = "Emergency alert status",
    val description: String = "",
    val caregivers: List<CaregiverNotification> = emptyList(),
    val eventIdText: String = "",
    val safetyAdviceText: String = "If you may be injured, stay still if it is safe. For immediate danger, use your phone to call local emergency services.",
    val footerNoticeText: String = "",
    val hasConfirmedDelivery: Boolean = false,
)

class SosConfirmationRepository {
    fun buildConfirmationData(
        contacts: List<CareContact>,
        latestDispatch: SosDispatchResult?,
        isSending: Boolean = false,
    ): SosConfirmationData {
        val deliveryById = latestDispatch?.deliveries?.associateBy { it.contactId }.orEmpty()
        val deliveryByPhone = latestDispatch?.deliveries?.associateBy {
            it.contactPhone.replace(Regex("\\s+"), "")
        }.orEmpty()

        val caregiverRows = contacts.map { contact ->
            val normalizedPhone = "${contact.countryCode}${contact.phoneNumber}".replace(Regex("\\s+"), "")
            val match = deliveryById[contact.id] ?: deliveryByPhone[normalizedPhone]

            val (statusText, state, detail) = when {
                isSending -> Triple("Sending...", ContactDeliveryState.SENDING, "Contacting notification service...")
                match != null -> when (match.status.uppercase(Locale.US)) {
                    "DELIVERED" -> Triple(
                        "Delivered",
                        ContactDeliveryState.DELIVERED,
                        if (match.channel.isNotBlank() && match.channel != "NONE") "Confirmed via ${match.channel}" else "",
                    )
                    "NOT_CONFIGURED" -> Triple(
                        "Not Sent",
                        ContactDeliveryState.FAILED,
                        "Notification gateway not configured",
                    )
                    else -> Triple(
                        "Failed",
                        ContactDeliveryState.FAILED,
                        match.providerResponse.ifBlank { "Delivery failed" },
                    )
                }
                latestDispatch?.deliveryStatus == "NETWORK_ERROR" -> Triple(
                    "Failed",
                    ContactDeliveryState.FAILED,
                    "Server unreachable",
                )
                latestDispatch?.deliveryStatus == "NOT_CONFIGURED" -> Triple(
                    "Not Sent",
                    ContactDeliveryState.FAILED,
                    "Notification gateway not configured",
                )
                else -> Triple("Pending", ContactDeliveryState.PENDING, "Ready for SOS alerts")
            }

            val roleText = buildString {
                append(if (contact.isPrimary) "Primary" else "Emergency contact")
                if (contact.relation.isNotBlank()) {
                    append(" · ")
                    append(contact.relation)
                }
            }

            CaregiverNotification(
                id = contact.id,
                name = contact.name,
                role = roleText,
                phoneNumber = contact.fullPhone.ifBlank { "${contact.countryCode} ${contact.phoneNumber}".trim() },
                statusText = statusText,
                deliveryState = state,
                statusDetail = detail,
            )
        }

        val deliveredCount = caregiverRows.count { it.deliveryState == ContactDeliveryState.DELIVERED }
        val totalContacts = caregiverRows.size
        val timeDisplay = latestDispatch?.timestamp?.ifBlank { null }
            ?: try {
                val pattern = "dd MMM yyyy, h:mm a".replace("j", "h").replace("J", "H")
                SimpleDateFormat(pattern, Locale.ENGLISH).format(Date())
            } catch (_: Exception) {
                "Just now"
            }
        val alertRef = if (!latestDispatch?.sosAlertId.isNullOrBlank()) {
            "SOS #${latestDispatch?.sosAlertId} · $timeDisplay"
        } else {
            "Updated · $timeDisplay"
        }

        val (title, headline, description, tagText, notice) = when {
            isSending -> Quintuple(
                "Sending SOS alert...",
                "Contacting your emergency contacts",
                "Dispatching emergency notification to $totalContacts saved contact(s)...",
                "Sending",
                "Waiting for confirmation from the notification provider.",
            )
            totalContacts == 0 -> Quintuple(
                "No contacts saved",
                "Emergency contacts required",
                "No emergency contacts added. Please add emergency contacts in your profile.",
                "Action Required",
                "Add at least one emergency contact so SOS alerts can reach your family or caregivers.",
            )
            deliveredCount == totalContacts && deliveredCount > 0 -> Quintuple(
                "Your circle is alerted",
                "Emergency alert delivered.",
                "SOS notification confirmed delivered to all $deliveredCount saved emergency contact(s).",
                "Delivered",
                latestDispatch?.locationText?.ifBlank { "Delivery confirmed by configured notification service." }
                    ?: "Delivery confirmed by configured notification service.",
            )
            deliveredCount > 0 -> Quintuple(
                "Partially alerted",
                "Delivered to $deliveredCount of $totalContacts contacts.",
                latestDispatch?.message ?: "Some contacts could not be reached. Please verify below.",
                "Partial Delivery",
                "Use the phone or contacts screen to reach any contact whose alert failed.",
            )
            latestDispatch != null && latestDispatch.sosAlertId.isNotBlank() && latestDispatch.deliveryStatus == "NOT_CONFIGURED" -> Quintuple(
                "SOS Request Saved",
                "Emergency alert recorded",
                "SOS alert #${latestDispatch.sosAlertId} is saved to your account history. External SMS/push notification dispatch is not configured in this phase. In an emergency, always call local emergency services directly.",
                "Saved",
                "Saved to database at ${latestDispatch.locationText.ifBlank { "current location" }}. Automatic SMS/push delivery is scheduled for Phase 3/4.",
            )
            latestDispatch != null -> Quintuple(
                "Alert could not be sent",
                "Delivery was not confirmed.",
                latestDispatch.message,
                "Not Delivered",
                "SOS event was saved in history, but external delivery was not confirmed. Call your emergency contacts directly if urgent.",
            )
            else -> Quintuple(
                "Emergency contacts ready",
                "Your saved SOS circle",
                "$totalContacts saved emergency contact(s) linked to your account.",
                "Ready",
                "Press Send SOS to alert all saved contacts with your location and timestamp.",
            )
        }

        return SosConfirmationData(
            categoryText = "SOS CONFIRMATION",
            title = title,
            emergencyTagText = tagText,
            headline = headline,
            description = description,
            caregivers = caregiverRows,
            eventIdText = alertRef,
            footerNoticeText = notice,
            hasConfirmedDelivery = deliveredCount > 0,
        )
    }

    private data class Quintuple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
    )
}
