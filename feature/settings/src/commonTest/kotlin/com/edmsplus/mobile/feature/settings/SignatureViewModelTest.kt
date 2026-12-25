package com.edmsplus.mobile.feature.settings

import app.cash.turbine.test
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.SignatureRepository
import com.edmsplus.mobile.core.navigation.CreateSignature
import com.edmsplus.mobile.core.navigation.NavResults
import com.edmsplus.mobile.core.navigation.SignatureReady
import com.edmsplus.mobile.feature.settings.signature.SignatureAction
import com.edmsplus.mobile.feature.settings.signature.SignatureEffect
import com.edmsplus.mobile.feature.settings.signature.SignatureViewModel
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private class FakeSignatures(initial: SavedSignature?) : SignatureRepository {
    val saved = MutableStateFlow(initial)
    override fun saved(): Flow<LoadState<SavedSignature?>> = saved.map { LoadState.Content(it) }
    override suspend fun requestChangeCode(): DataResult<Unit> = error("not used")
    override suspend fun save(artwork: SignatureArtwork, code: String?): DataResult<SavedSignature> = error("not used")
}

@OptIn(ExperimentalCoroutinesApi::class)
class SignatureViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val signature = SavedSignature(SignatureArtwork.Drawn(emptyList()), Instant.parse("2026-05-01T00:00:00Z"))

    @Test
    fun showsTheSavedSignatureOrNone() {
        assertEquals(LoadState.Content(signature), SignatureViewModel(FakeSignatures(signature), NavResults()).state.value.saved)
        assertEquals(LoadState.Content(null), SignatureViewModel(FakeSignatures(null), NavResults()).state.value.saved)
    }

    @Test
    fun replacingOpensTheSignatureFlow() = runTest {
        val vm = SignatureViewModel(FakeSignatures(signature), NavResults())
        vm.effects.test {
            vm.onAction(SignatureAction.OpenEditor)
            assertEquals(SignatureEffect.Navigate(CreateSignature()), awaitItem())
        }
    }

    @Test
    fun aSignatureReturnedFromTheFlowIsConfirmed() = runTest {
        val results = NavResults()
        val vm = SignatureViewModel(FakeSignatures(signature), results)
        vm.effects.test {
            results.send(SignatureReady("img-1"))
            assertEquals(SignatureEffect.Updated, awaitItem())
        }
    }
}
