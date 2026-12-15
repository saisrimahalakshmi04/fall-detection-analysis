package com.example.simats.data.repository

data class UserProfileData(
    val categoryText: String = "ACCOUNT PROFILE",
    val title: String = "Your profile",
    val initials: String = "U",
    val name: String = "User",
    val ageAndId: String = "Profile",
    val roleLabel: String = "Patient",
    val isCaregiver: Boolean = false,
    val patientCode: String = "",
    val statusBadge: String = "Active account",
    val editButtonText: String = "Edit Profile",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val profilePhotoUri: String? = null,
    val dateOfBirth: String = "",
    val gender: String = "",
    val bloodGroup: String = "",
    val medicalConditions: String = "",
    val allergies: String = "",
    val emergencyMedicalInfo: String = "",
    val medicalHistory: String = "",
    val medicalPrecautions: String = "",
    val emergencyMedicines: String = "",
    val medicalQrConsent: Boolean = true,
    val relationshipLabel: String = "",
    val sectionTitle: String = "Care connections & account",
    val careCircleTitle: String = "Emergency contacts",
    val careCircleSubtitle: String = "Manage SOS emergency contacts",
    val settingsTitle: String = "Settings & preferences",
    val settingsSubtitle: String = "Privacy, accessibility and account",
    val footerNote: String = "Safe Fall · Elderly Care Monitoring",
)

class UserProfileRepository(
    private val profileRepository: ProfileRepository = ProfileRepository(),
    private val sessionManager: SessionManager? = SessionManager.getInstance(),
) {
    fun getUserProfileData(): UserProfileData {
        val profile = profileRepository.getUserProfile()
        return fromUserProfile(profile)
    }

    fun fromUserProfile(profile: UserProfile): UserProfileData {
        val session = sessionManager?.getSession()
        val name = profile.fullName.ifBlank { session?.userName.orEmpty() }.ifBlank { "User" }
        val initials = calculateInitials(name)
        val roleRaw = profile.role.ifBlank { session?.role.orEmpty() }.ifBlank { "PATIENT" }
        val isCaregiver = roleRaw.equals("CAREGIVER", ignoreCase = true)
        val pCode = profile.patientCode.ifBlank { session?.patientCode.orEmpty() }
        val ageStr = if (profile.age != null && profile.age > 0) {
            "${profile.age} years"
        } else {
            calculateAgeString(profile.dateOfBirth)
        }

        val subtitleParts = buildList {
            if (isCaregiver) {
                add("Caregiver")
                if (profile.relationshipLabel.isNotBlank()) add(profile.relationshipLabel)
            } else {
                if (ageStr.isNotBlank()) add(ageStr)
                if (pCode.isNotBlank()) add("Patient ID: $pCode")
            }
        }

        val contactsCount = ContactsRepository.getCurrentContacts().size

        return UserProfileData(
            categoryText = if (isCaregiver) "CAREGIVER PROFILE" else "PATIENT PROFILE",
            initials = initials,
            name = name,
            ageAndId = subtitleParts.joinToString(" · ").ifBlank { if (isCaregiver) "Caregiver Account" else "Patient Account" },
            roleLabel = if (isCaregiver) "Caregiver" else "Patient",
            isCaregiver = isCaregiver,
            patientCode = pCode,
            statusBadge = if (profile.email.isNotBlank()) "Verified Account" else "Incomplete Profile",
            editButtonText = "Edit Profile",
            email = profile.email.ifBlank { session?.userEmail.orEmpty() },
            phone = profile.phoneNumber.ifBlank { session?.userPhone.orEmpty() }.ifBlank { "Not added" },
            address = profile.homeAddress.ifBlank { "Not added" },
            profilePhotoUri = profile.profilePhotoUri,
            dateOfBirth = profile.dateOfBirth.ifBlank { "Not specified" },
            gender = profile.gender.ifBlank { "Not specified" },
            bloodGroup = profile.bloodGroup,
            medicalConditions = profile.medicalConditions,
            allergies = profile.allergies,
            emergencyMedicalInfo = profile.emergencyMedicalInfo,
            medicalHistory = profile.medicalHistory,
            medicalPrecautions = profile.medicalPrecautions,
            emergencyMedicines = profile.emergencyMedicines,
            medicalQrConsent = profile.medicalQrConsent,
            relationshipLabel = profile.relationshipLabel.ifBlank { "Family Caregiver" },
            careCircleSubtitle = "$contactsCount SOS emergency contact${if (contactsCount == 1) "" else "s"}",
        )
    }

    private fun calculateInitials(name: String): String {
        val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "U"
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> (parts[0].take(1) + parts.last().take(1)).uppercase()
        }
    }

    private fun calculateAgeString(dob: String): String {
        val yearRegex = "\\b(19\\d{2}|20\\d{2})\\b".toRegex()
        val match = yearRegex.find(dob)
        if (match != null) {
            val birthYear = match.value.toIntOrNull()
            if (birthYear != null && birthYear in 1900..2026) {
                val age = 2026 - birthYear
                return "$age years"
            }
        }
        return ""
    }
}
