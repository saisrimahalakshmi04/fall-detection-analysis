package com.example.simats.data.repository

data class UserProfileData(
    val categoryText: String = "PERSONAL CARE SPACE",
    val title: String = "Your profile",
    val initials: String = "EW",
    val name: String = "Eleanor Williams",
    val ageAndId: String = "72 years · Patient ID EW-2048",
    val statusBadge: String = "Profile complete",
    val editButtonText: String = "Edit Profile",
    val email: String = "eleanor.williams@email.com",
    val phone: String = "+1 (415) 555-0124",
    val address: String = "24 Maple Avenue, San Francisco",
    val profilePhotoUri: String? = null,
    val dateOfBirth: String = "14 Aug 1954",
    val gender: String = "Woman",
    val sectionTitle: String = "My care connections",
    val careCircleTitle: String = "Care circle",
    val careCircleSubtitle: String = "Sarah & James · 2 trusted contacts",
    val settingsTitle: String = "Settings & preferences",
    val settingsSubtitle: String = "Privacy, accessibility and account",
    val footerNote: String = "Member since September 2026 - Demo profile",
)

class UserProfileRepository(
    private val profileRepository: ProfileRepository = ProfileRepository(),
) {
    fun getUserProfileData(): UserProfileData {
        val profile = profileRepository.getUserProfile()
        return fromUserProfile(profile)
    }

    fun fromUserProfile(profile: UserProfile): UserProfileData {
        val initials = calculateInitials(profile.fullName)
        val ageString = calculateAgeString(profile.dateOfBirth)
        return UserProfileData(
            initials = initials,
            name = profile.fullName,
            ageAndId = "$ageString · Patient ID $initials-2048",
            phone = profile.phoneNumber,
            address = profile.homeAddress,
            profilePhotoUri = profile.profilePhotoUri,
            email = profile.email,
            dateOfBirth = profile.dateOfBirth,
            gender = profile.gender,
            editButtonText = "Edit Profile",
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
        return "72 years"
    }
}
