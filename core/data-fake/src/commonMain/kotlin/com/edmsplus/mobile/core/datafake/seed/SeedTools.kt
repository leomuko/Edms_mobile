package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.datafake.store.DeletedEntry
import com.edmsplus.mobile.core.domain.DelegationId
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tools.Delegate
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationStatus
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.Protection
import com.edmsplus.mobile.core.domain.tools.WorkType
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

internal object SeedTools {
    fun delegations(now: Instant, r: Roster, roles: List<com.edmsplus.mobile.core.domain.people.Role>): List<Delegation> = listOf(
        Delegation(
            DelegationId("dlg-upcoming"), r.me, Delegate.User(r["Tomas"]), WorkType.entries.toSet(), now + 20.days, now + 30.days, "Annual leave. Tomas covers everything while I am away.", DelegationStatus.UPCOMING,
        ),
        Delegation(
            DelegationId("dlg-past-1"), r.me, Delegate.User(r["Elena"]), setOf(WorkType.TASK, WorkType.MEMO), now - 90.days, now - 85.days, "Training course.", DelegationStatus.PAST,
        ),
        Delegation(
            DelegationId("dlg-past-2"), r.me, Delegate.ByRole(roles.first { it.name == "Department Head" }), setOf(WorkType.WORKFLOW), now - 40.days, now - 33.days, null, DelegationStatus.PAST,
        ),
    )

    fun deleted(now: Instant, r: Roster): List<DeletedEntry> {
        fun file(id: String, name: String, bytes: Long, parent: String, path: String, by: Person, ago: Duration, protection: Protection? = null, purgeIn: Duration = 30.days - ago): DeletedEntry {
            val kind = FileKind.fromFileName(name)
            val item = FileItem(FileId(id), name, kind, bytes, FolderId(parent), now - ago - 20.days, now - ago - 1.days, by, by, 1, ItemPermissions.Owner)
            return DeletedEntry(
                DeletedItem(DeletedItemId(id), name, false, kind, bytes, null, path, by, now - ago, now + purgeIn, protection),
                emptyList(), listOf(item), FolderId(parent),
            )
        }
        val oldTemplates = Folder(FolderId("fld-old-templates"), "Old Templates", FolderId("fld-hr"), now - 21.days, r["Mariam"], 0, ItemPermissions.Owner)
        val templateFiles = (1..5).map { n ->
            FileItem(FileId("del-tpl-$n"), "Template $n.docx", FileKind.WORD, 30_000L + n * 1_000, oldTemplates.id, now - 90.days, now - 60.days, r["Mariam"], r["Mariam"], 1, ItemPermissions.Owner)
        }
        return listOf(
            file("del-vendor-list", "Old Vendor List.xlsx", 118_000, "fld-proc-vendors", "Procurement / Vendors", r.me, 2.days),
            file("del-falcon-draft", "Draft Contract - Falcon.docx", 84_000, "fld-legal-hold", "Legal / Litigation Hold", r["Priya"], 10.days, Protection.LegalHold("LH-2026-004")),
            file("del-falcon-notice", "Hold Notice - Project Falcon (old).pdf", 190_000, "fld-legal-hold", "Legal / Litigation Hold", r["Aisha"], 10.days, Protection.LegalHold("LH-2026-004")),
            file("del-board-pack", "Q2 Board Pack.pptx", 5_100_000, "fld-finance-reports", "Finance / Reports", r["Daniel"], 6.days, Protection.Retention(now + 60.days), purgeIn = 24.days),
            file("del-screenshot", "Screenshot 2026-11-30.png", 640_000, "fld-it-support", "IT / Support", r["Kofi"], 14.days),
            DeletedEntry(
                DeletedItem(DeletedItemId(oldTemplates.id.value), oldTemplates.name, true, null, null, templateFiles.size, "Human Resources", r["Mariam"], now - 20.days, now + 10.days, null),
                listOf(oldTemplates), templateFiles, FolderId("fld-hr"),
            ),
            file("del-notes", "Meeting Notes - Archive.txt", 2_100, "fld-ops-facilities", "Operations / Facilities", r["Elena"], 3.days),
            file("del-budget-copy", "Budget Copy (1).xlsx", 470_000, "fld-finance-fy2026", "Finance / Budgets / FY2026", r["Grace"], 4.days),
            file("del-supplier-photos", "Supplier Photos.zip", 22_000_000, "fld-procurement", "Procurement", r["Peter"], 25.days),
        )
    }
}
