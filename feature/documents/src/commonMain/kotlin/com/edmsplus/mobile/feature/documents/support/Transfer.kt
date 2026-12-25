package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.DocumentsRepository
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.navigation.FolderPickerPurpose
import kotlinx.coroutines.flow.first

sealed interface TransferOutcome {
    /** The destination does not take these items (same folder, inside itself, no permission). */
    data class Refused(val reason: DestinationCheck) : TransferOutcome

    /** A move cannot merge: these names already exist in the destination. */
    data class Blocked(val names: List<String>, val destinationName: String) : TransferOutcome

    data class Failed(val error: DataError) : TransferOutcome

    data class Done(val destinationName: String) : TransferOutcome
}

/**
 * Moves or copies [items] (named [names], in the same order) into [destination], checking the folder
 * picker's answer again first: the picker only knew about one of the items.
 */
suspend fun transferItems(
    repository: DocumentsRepository,
    items: List<ItemRef>,
    names: List<String>,
    purpose: FolderPickerPurpose,
    destination: FolderId,
): TransferOutcome {
    val check = repository.checkDestination(items, destination)
    if (check != DestinationCheck.Allowed) return TransferOutcome.Refused(check)
    val target = when (val loaded = repository.folder(destination).first { it !is LoadState.Loading }) {
        is LoadState.Content -> loaded.value
        is LoadState.Failed -> return TransferOutcome.Failed(loaded.error)
        LoadState.Loading -> return TransferOutcome.Failed(DataError.Unknown())
    }
    if (purpose == FolderPickerPurpose.Move) {
        val clashes = MoveRules.conflicts(names, target)
        if (clashes.isNotEmpty()) return TransferOutcome.Blocked(clashes, target.folder.name)
    }
    val result = if (purpose == FolderPickerPurpose.Move) repository.move(items, destination) else repository.copy(items, destination)
    return when (result) {
        is DataResult.Success -> TransferOutcome.Done(target.folder.name)
        is DataResult.Failure -> TransferOutcome.Failed(result.error)
    }
}
