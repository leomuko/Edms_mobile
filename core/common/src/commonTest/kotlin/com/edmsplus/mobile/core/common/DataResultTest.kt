package com.edmsplus.mobile.core.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DataResultTest {
    private val success: DataResult<Int> = DataResult.Success(2)
    private val failure: DataResult<Int> = DataResult.Failure(DataError.Offline)

    @Test
    fun mapTransformsSuccess() {
        assertEquals(DataResult.Success(4), success.map { it * 2 })
    }

    @Test
    fun mapKeepsFailure() {
        assertEquals(DataResult.Failure(DataError.Offline), failure.map { it * 2 })
    }

    @Test
    fun onSuccessRunsOnlyForSuccess() {
        var seen: Int? = null
        success.onSuccess { seen = it }
        failure.onSuccess { seen = -1 }
        assertEquals(2, seen)
    }

    @Test
    fun onFailureRunsOnlyForFailure() {
        var seen: DataError? = null
        failure.onFailure { seen = it }
        success.onFailure { seen = DataError.Forbidden }
        assertEquals(DataError.Offline, seen)
    }

    @Test
    fun getOrNullReturnsValueOrNull() {
        assertEquals(2, success.getOrNull())
        assertNull(failure.getOrNull())
    }

    @Test
    fun toLoadStateMapsBothCases() {
        assertEquals(LoadState.Content(2), success.toLoadState())
        assertEquals(LoadState.Failed(DataError.Offline), failure.toLoadState())
    }
}
