package com.edmsplus.mobile.feature.workflows.signature

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.designsystem.components.SignaturePoint
import com.edmsplus.mobile.core.designsystem.components.SignatureStroke
import com.edmsplus.mobile.core.domain.FileContent
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.SignatureReady
import com.edmsplus.mobile.feature.workflows.FakeSignatures
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private val INK = listOf(SignatureStroke(listOf(SignaturePoint(0.1f, 0.2f), SignaturePoint(0.8f, 0.6f))))
private val PNG = FileContent.Bytes(byteArrayOf(1, 2, 3), "image/png")

@OptIn(ExperimentalCoroutinesApi::class)
class CreateSignatureViewModelTest {
    private val results = NavResults()
    private val oneTime = OneTimeSignatureHolder()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(signatures: FakeSignatures) = CreateSignatureViewModel(signatures, results, oneTime)

    @Test
    fun `a first signature needs no code and is announced to whoever opened the screen`() = runTest {
        val signatures = FakeSignatures(saved = null)
        val vm = viewModel(signatures)
        assertFalse(vm.state.value.needsCode)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        assertTrue(vm.state.value.canSave)

        results.of<SignatureReady>().test {
            vm.effects.test {
                vm.onAction(CreateSignatureAction.Save)
                assertEquals(CreateSignatureEffect.Finished, awaitItem())
            }
            assertIs<SignatureReady>(awaitItem())
        }
        val (artwork, code) = signatures.saveCalls.single()
        assertNull(code)
        assertIs<SignatureArtwork.Drawn>(artwork)
        assertEquals(2, artwork.strokes.single().size)
    }

    @Test
    fun `replacing a saved signature needs the six digit code first`() = runTest {
        val signatures = FakeSignatures()
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        assertTrue(vm.state.value.needsCode)
        assertFalse(vm.state.value.canSave)

        vm.onAction(CreateSignatureAction.CodeChanged("12ab34"))
        assertEquals("1234", vm.state.value.code)
        vm.onAction(CreateSignatureAction.Save)
        assertTrue(signatures.saveCalls.isEmpty())
        assertTrue(vm.state.value.codeError)

        vm.onAction(CreateSignatureAction.CodeChanged("123456789"))
        assertEquals("123456", vm.state.value.code)
        assertFalse(vm.state.value.codeError)
        assertTrue(vm.state.value.canSave)
    }

    @Test
    fun `a wrong code keeps the drawing and the code for another go`() = runTest {
        val signatures = FakeSignatures()
        signatures.saveResult = DataResult.Failure(DataError.Validation(mapOf("code" to "wrong")))
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        vm.onAction(CreateSignatureAction.CodeChanged("000000"))
        vm.onAction(CreateSignatureAction.Save)

        val state = vm.state.value
        assertTrue(state.codeError)
        assertFalse(state.saving)
        assertEquals(INK, state.strokes)
        assertEquals("000000", state.code)
        assertEquals("000000", signatures.saveCalls.single().second)
    }

    @Test
    fun `the emailed code can be requested and sent again`() = runTest {
        val signatures = FakeSignatures()
        val vm = viewModel(signatures)
        vm.effects.test {
            vm.onAction(CreateSignatureAction.RequestCode)
            assertEquals(CreateSignatureEffect.CodeSent, awaitItem())
            vm.onAction(CreateSignatureAction.RequestCode)
            assertEquals(CreateSignatureEffect.CodeSent, awaitItem())
        }
        assertTrue(vm.state.value.codeSent)
        assertEquals(2, signatures.codeRequests)
    }

    @Test
    fun `saving with nothing drawn asks for a signature`() = runTest {
        val vm = viewModel(FakeSignatures(saved = null))
        vm.onAction(CreateSignatureAction.Save)
        assertTrue(vm.state.value.signatureEmpty)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        assertFalse(vm.state.value.signatureEmpty)
    }

    @Test
    fun `an uploaded image is saved as the artwork`() = runTest {
        val signatures = FakeSignatures(saved = null)
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.ModeChanged(SignatureMode.Upload))
        assertFalse(vm.state.value.canSave)
        vm.onAction(CreateSignatureAction.ImagePicked(PNG))
        assertTrue(vm.state.value.canSave)
        vm.onAction(CreateSignatureAction.Save)
        assertEquals(SignatureArtwork.Image(PNG), signatures.saveCalls.single().first)
    }

    @Test
    fun `the drawing and the image are kept when switching tabs`() = runTest {
        val vm = viewModel(FakeSignatures(saved = null))
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        vm.onAction(CreateSignatureAction.ModeChanged(SignatureMode.Upload))
        vm.onAction(CreateSignatureAction.ImagePicked(PNG))
        vm.onAction(CreateSignatureAction.ModeChanged(SignatureMode.Draw))
        assertEquals(INK, vm.state.value.strokes)
        assertEquals(PNG, vm.state.value.image)
    }

    @Test
    fun `an offline save keeps everything and says so`() = runTest {
        val signatures = FakeSignatures(saved = null)
        signatures.saveResult = DataResult.Failure(DataError.Offline)
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        vm.onAction(CreateSignatureAction.Save)
        assertEquals(SaveFailure.Offline, vm.state.value.failure)
        assertEquals(INK, vm.state.value.strokes)
        assertFalse(vm.state.value.saving)
    }

    @Test
    fun `saving twice quickly saves once`() = runTest {
        val signatures = FakeSignatures(saved = null)
        signatures.saveGate = CompletableDeferred()
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        vm.onAction(CreateSignatureAction.Save)
        vm.onAction(CreateSignatureAction.Save)
        assertEquals(1, signatures.saveCalls.size)
        assertTrue(vm.state.value.saving)
        signatures.saveGate?.complete(Unit)
    }

    @Test
    fun `a failed load of the saved signature can be retried`() = runTest {
        val signatures = FakeSignatures()
        signatures.savedFlow.value = LoadState.Failed(DataError.Offline)
        val vm = viewModel(signatures)
        assertEquals(LoadState.Failed(DataError.Offline), vm.state.value.saved)
        signatures.savedFlow.value = LoadState.Content(null)
        vm.onAction(CreateSignatureAction.Retry)
        assertEquals(LoadState.Content(null), vm.state.value.saved)
    }

    @Test
    fun `image checks reject other files and big ones`() {
        assertNull(checkSignatureImage("image/png", 1_000))
        assertNull(checkSignatureImage("image/jpeg", null))
        assertEquals(ImageProblem.NotAnImage, checkSignatureImage("application/pdf", 1_000))
        assertEquals(ImageProblem.NotAnImage, checkSignatureImage(null, 1_000))
        assertEquals(ImageProblem.TooLarge, checkSignatureImage("image/png", MAX_IMAGE_BYTES + 1))
        assertNull(checkSignatureImage("image/png", MAX_IMAGE_BYTES))
    }

    @Test
    fun `use once hands the artwork over in memory and saves nothing, even with a signature saved`() = runTest {
        val signatures = FakeSignatures()
        val vm = viewModel(signatures)
        vm.onAction(CreateSignatureAction.StrokesChanged(INK))
        assertFalse(vm.state.value.canSave)
        assertTrue(vm.state.value.canUseOnce)

        vm.effects.test {
            vm.onAction(CreateSignatureAction.UseOnce)
            assertEquals(CreateSignatureEffect.Finished, awaitItem())
        }
        assertIs<SignatureArtwork.Drawn>(oneTime.artwork.value)
        assertTrue(signatures.saveCalls.isEmpty())
    }

    @Test
    fun `use once with nothing drawn asks for a signature`() = runTest {
        val vm = viewModel(FakeSignatures())
        vm.onAction(CreateSignatureAction.UseOnce)
        assertTrue(vm.state.value.signatureEmpty)
        assertNull(oneTime.artwork.value)
    }
}
