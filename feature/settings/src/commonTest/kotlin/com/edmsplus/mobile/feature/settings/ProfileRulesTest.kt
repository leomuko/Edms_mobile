package com.edmsplus.mobile.feature.settings

import com.edmsplus.mobile.feature.settings.profile.NameError
import com.edmsplus.mobile.feature.settings.profile.PhoneError
import com.edmsplus.mobile.feature.settings.profile.ProfileForm
import com.edmsplus.mobile.feature.settings.profile.ProfileRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileRulesTest {
    private val valid = ProfileForm.of(profile())

    @Test
    fun aValidProfilePasses() {
        assertFalse(ProfileRules.validate(valid).any)
    }

    @Test
    fun nameIsRequired() {
        assertEquals(NameError.Required, ProfileRules.validate(valid.copy(name = "   ")).name)
    }

    @Test
    fun phoneIsOptional() {
        assertNull(ProfileRules.validate(valid.copy(phone = "")).phone)
    }

    @Test
    fun phoneMustLookLikeANumber() {
        listOf("abc", "123", "0700-12x-456", "070+0111222", "1".repeat(16)).forEach {
            assertEquals(PhoneError.Invalid, ProfileRules.validate(valid.copy(phone = it)).phone, it)
        }
        listOf("+254 700 111 222", "0700 111 222", "(020) 555-0100").forEach {
            assertNull(ProfileRules.validate(valid.copy(phone = it)).phone, it)
        }
    }

    @Test
    fun blankOptionalFieldsAreSentAsNull() {
        val edit = valid.copy(otherName = "  ", phone = "").toEdit()
        assertNull(edit.otherName)
        assertNull(edit.phone)
        assertEquals("Amara Okello", edit.name)
    }

    @Test
    fun photoMustBeASmallImage() {
        assertTrue(ProfileRules.isPhotoAcceptable("image/jpeg", 1_000_000))
        assertTrue(ProfileRules.isPhotoAcceptable("image/png", null))
        assertFalse(ProfileRules.isPhotoAcceptable("application/pdf", 1_000))
        assertFalse(ProfileRules.isPhotoAcceptable("image/jpeg", ProfileRules.MAX_PHOTO_BYTES + 1))
    }

    @Test
    fun pickerListsKeepAnUncommonCurrentValue() {
        assertTrue(ProfileRules.timeZoneOptions("Pacific/Fiji").contains("Pacific/Fiji"))
        assertEquals(ProfileRules.TimeZones, ProfileRules.timeZoneOptions("UTC"))
        assertTrue(ProfileRules.languageOptions("de").any { it.first == "de" })
    }
}
