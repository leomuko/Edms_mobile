package com.edmsplus.mobile.feature.settings

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.navigation.MySignature
import com.edmsplus.mobile.feature.settings.profile.NameError
import com.edmsplus.mobile.feature.settings.profile.PhoneError
import com.edmsplus.mobile.feature.settings.profile.ProfileAction
import com.edmsplus.mobile.feature.settings.profile.ProfileEffect
import com.edmsplus.mobile.feature.settings.profile.ProfileViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val profiles = FakeProfiles()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ProfileViewModel(profiles)

    @Test
    fun goingOfflineWhileEditingKeepsTheForm() {
        val vm = viewModel()
        vm.onAction(ProfileAction.StartEdit)
        val shown = vm.state.value.profile
        profiles.loadFailure.value = DataError.Offline
        assertEquals(shown, vm.state.value.profile)
        assertTrue(vm.state.value.editing)
    }

    @Test
    fun editStartsFromTheSavedProfileWithoutChanges() {
        val vm = viewModel()
        vm.onAction(ProfileAction.StartEdit)
        assertTrue(vm.state.value.editing)
        assertFalse(vm.state.value.hasChanges)
    }

    @Test
    fun savingABlankNameShowsTheErrorAndSavesNothing() {
        val vm = viewModel()
        vm.onAction(ProfileAction.StartEdit)
        vm.onAction(ProfileAction.NameChanged(" "))
        vm.onAction(ProfileAction.Save)
        assertEquals(NameError.Required, vm.state.value.errors.name)
        assertTrue(profiles.edits.isEmpty())
    }

    @Test
    fun anInvalidPhoneIsRejectedAndClearsLiveWhenFixed() {
        val vm = viewModel()
        vm.onAction(ProfileAction.StartEdit)
        vm.onAction(ProfileAction.PhoneChanged("12"))
        vm.onAction(ProfileAction.Save)
        assertEquals(PhoneError.Invalid, vm.state.value.errors.phone)
        vm.onAction(ProfileAction.PhoneChanged("+254 700 000 000"))
        assertNull(vm.state.value.errors.phone)
    }

    @Test
    fun savingStoresTheEditAndLeavesEditMode() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProfileAction.StartEdit)
            vm.onAction(ProfileAction.NameChanged("Amara O. Okello"))
            vm.onAction(ProfileAction.OtherNameChanged("Amy"))
            vm.onAction(ProfileAction.Save)
            assertEquals(ProfileEffect.Saved, awaitItem())
        }
        assertEquals("Amara O. Okello", profiles.edits.single().name)
        assertEquals("Amy", profiles.edits.single().otherName)
        assertFalse(vm.state.value.editing)
    }

    @Test
    fun aFailedSaveKeepsTheFormOpen() = runTest {
        profiles.failNext = DataError.Offline
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProfileAction.StartEdit)
            vm.onAction(ProfileAction.NameChanged("New name"))
            vm.onAction(ProfileAction.Save)
            assertEquals(ProfileEffect.Failed(DataError.Offline), awaitItem())
        }
        assertTrue(vm.state.value.editing)
        assertEquals("New name", vm.state.value.form?.name)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun backWithChangesAsksBeforeLeavingEditMode() {
        val vm = viewModel()
        vm.onAction(ProfileAction.StartEdit)
        vm.onAction(ProfileAction.NameChanged("Someone else"))
        vm.onAction(ProfileAction.Back)
        assertTrue(vm.state.value.confirmingDiscard)
        vm.onAction(ProfileAction.KeepEditing)
        assertTrue(vm.state.value.editing)
        vm.onAction(ProfileAction.Back)
        vm.onAction(ProfileAction.ConfirmDiscard)
        assertFalse(vm.state.value.editing)
        assertEquals("Amara Okello", (vm.state.value.profile as com.edmsplus.mobile.core.common.LoadState.Content).value.name)
    }

    @Test
    fun backWithoutChangesLeavesEditModeThenTheScreen() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProfileAction.StartEdit)
            vm.onAction(ProfileAction.Back)
            assertFalse(vm.state.value.editing)
            vm.onAction(ProfileAction.Back)
            assertEquals(ProfileEffect.Close, awaitItem())
        }
    }

    @Test
    fun changingThePhotoSendsItToTheRepository() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProfileAction.PhotoPicked(FileContent.Bytes(byteArrayOf(1, 2), "image/png")))
            assertEquals(ProfileEffect.PhotoUpdated, awaitItem())
        }
        assertEquals(1, profiles.photos.size)
    }

    @Test
    fun signatureLinkOpensTheSignatureScreen() = runTest {
        val vm = viewModel()
        vm.effects.test {
            vm.onAction(ProfileAction.OpenSignature)
            assertEquals(ProfileEffect.Navigate(MySignature), awaitItem())
        }
    }
}
