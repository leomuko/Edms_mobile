package com.edmsplus.mobile.feature.settings.profile

import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.ProfileEdit

/** The editable part of the profile as typed. */
data class ProfileForm(
    val name: String,
    val otherName: String,
    val phone: String,
    val language: String,
    val timeZone: String,
) {
    fun toEdit() = ProfileEdit(
        name = name.trim(),
        otherName = otherName.trim().ifEmpty { null },
        phone = phone.trim().ifEmpty { null },
        language = language,
        timeZone = timeZone,
    )

    companion object {
        fun of(profile: Profile) = ProfileForm(
            name = profile.name,
            otherName = profile.otherName.orEmpty(),
            phone = profile.phone.orEmpty(),
            language = profile.language,
            timeZone = profile.timeZone,
        )
    }
}

enum class NameError { Required }

enum class PhoneError { Invalid }

data class ProfileErrors(val name: NameError? = null, val phone: PhoneError? = null) {
    val any: Boolean get() = name != null || phone != null
}

object ProfileRules {
    const val MAX_PHOTO_BYTES = 5L * 1024 * 1024
    private const val MIN_PHONE_DIGITS = 7
    private const val MAX_PHONE_DIGITS = 15
    private val PhoneSymbols = setOf('+', ' ', '-', '(', ')')

    /** A name is required; a phone number is optional but, when given, must look like one. */
    fun validate(form: ProfileForm): ProfileErrors = ProfileErrors(
        name = if (form.name.isBlank()) NameError.Required else null,
        phone = if (form.phone.isNotBlank() && !isPhone(form.phone.trim())) PhoneError.Invalid else null,
    )

    private fun isPhone(text: String): Boolean {
        if (text.any { !it.isDigit() && it !in PhoneSymbols }) return false
        if ('+' in text && !text.startsWith('+')) return false
        return text.count { it.isDigit() } in MIN_PHONE_DIGITS..MAX_PHONE_DIGITS
    }

    /** Photos must be images of at most [MAX_PHOTO_BYTES]. */
    fun isPhotoAcceptable(mimeType: String, sizeBytes: Long?): Boolean =
        mimeType.startsWith("image/") && (sizeBytes == null || sizeBytes <= MAX_PHOTO_BYTES)

    val Languages = listOf("en" to "English", "fr" to "Fran\u00e7ais", "sw" to "Kiswahili", "pt" to "Portugu\u00eas")

    val TimeZones = listOf(
        "UTC", "Africa/Nairobi", "Africa/Lagos", "Africa/Johannesburg", "Africa/Cairo",
        "Europe/London", "Europe/Paris", "Asia/Dubai", "Asia/Kolkata", "America/New_York",
    )

    /** The picker lists, with the current value added when it is not one of the common ones. */
    fun languageOptions(current: String): List<Pair<String, String>> =
        if (Languages.any { it.first == current }) Languages else Languages + (current to current)

    fun timeZoneOptions(current: String): List<String> = if (current in TimeZones) TimeZones else TimeZones + current
}
