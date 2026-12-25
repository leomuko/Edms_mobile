package com.edmsplus.mobile.feature.documents.support

import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.DestinationCheck
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.FolderContent
import com.edmsplus.mobile.core.domain.documents.ItemNames
import com.edmsplus.mobile.core.domain.documents.ItemRef
import com.edmsplus.mobile.core.domain.documents.NameError

fun Folder.ref(): ItemRef = ItemRef.Folder(id)

fun FileItem.ref(): ItemRef = ItemRef.File(id)

/** Navigation keys carry ids as strings; the top level is [FolderId.Root], handed over as null by the picker. */
fun String?.toFolderId(): FolderId = this?.let(::FolderId) ?: FolderId.Root

fun String.toFileId(): FileId = FileId(this)

/** Names of everything in this folder, for duplicate checks. [except] is the item being renamed. */
fun FolderContent.siblingNames(except: ItemRef? = null): List<String> =
    folders.filter { it.ref() != except }.map { it.name } + files.filter { it.ref() != except }.map { it.name }

fun FolderContent.nameOf(ref: ItemRef): String? = when (ref) {
    is ItemRef.Folder -> folders.firstOrNull { it.id == ref.id }?.name
    is ItemRef.File -> files.firstOrNull { it.id == ref.id }?.name
}

/** What the user may do with a set of items. An action is offered only when every item allows it. */
data class ItemRights(val canEdit: Boolean, val canDelete: Boolean) {
    companion object {
        fun of(content: FolderContent, items: Collection<ItemRef>): ItemRights {
            val perms = items.mapNotNull { ref ->
                when (ref) {
                    is ItemRef.Folder -> content.folders.firstOrNull { it.id == ref.id }?.permissions
                    is ItemRef.File -> content.files.firstOrNull { it.id == ref.id }?.permissions
                }
            }
            return ItemRights(
                canEdit = perms.isNotEmpty() && perms.all { it.canEdit },
                canDelete = perms.isNotEmpty() && perms.all { it.canDelete },
            )
        }
    }
}

/** Rules for moving items into a folder, checked before asking the repository. */
object MoveRules {
    /** Names among [moving] that already exist in [destination]. A move cannot merge, so these block it. */
    fun conflicts(moving: Collection<String>, destination: FolderContent): List<String> {
        val taken = destination.siblingNames().map { it.trim().lowercase() }.toSet()
        return moving.filter { it.trim().lowercase() in taken }
    }
}

/** Live validation of a folder or file name, same rules as the repositories. */
fun validateName(text: String, siblings: Collection<String>): NameError? = ItemNames.validate(text, siblings)

val DestinationCheck.isAllowed: Boolean get() = this == DestinationCheck.Allowed

/** Navigation keys treat a missing destination as the top level. */
fun FolderId.toKeyArg(): String? = value.takeUnless { this == FolderId.Root }
