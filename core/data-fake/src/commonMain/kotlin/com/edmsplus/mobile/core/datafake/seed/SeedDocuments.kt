package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.FileId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.VersionId
import com.edmsplus.mobile.core.domain.documents.ActivityKind
import com.edmsplus.mobile.core.domain.documents.FileActivity
import com.edmsplus.mobile.core.domain.documents.FileItem
import com.edmsplus.mobile.core.domain.documents.FileKind
import com.edmsplus.mobile.core.domain.documents.FileVersion
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.people.Person
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Collects folders and files while the seed tree is described. Files also get versions and activity. */
internal class FsBuilder(private val now: Instant, private val roster: Roster) {
    val folders = mutableListOf<Folder>()
    val files = mutableListOf<FileItem>()
    val versions = mutableMapOf<FileId, List<FileVersion>>()
    val activity = mutableMapOf<FileId, List<FileActivity>>()
    private var counter = 0

    init {
        folders += Folder(FolderId.Root, "Documents", null, now - 1.days, roster.me, 0, ItemPermissions.Owner)
    }

    inner class Scope(private val id: FolderId, private val perms: ItemPermissions, private val owner: Person) {
        fun folder(
            slug: String,
            name: String,
            by: String? = null,
            ageDays: Int = 20,
            permissions: ItemPermissions = perms,
            body: Scope.() -> Unit = {},
        ) {
            val person = by?.let { roster[it] } ?: owner
            val folderId = FolderId("fld-$slug")
            folders += Folder(folderId, name, id, now - ageDays.days, person, 0, permissions)
            Scope(folderId, permissions, person).body()
        }

        /** [bytes] is only the size shown; the content comes from the sample files by kind. */
        fun file(
            name: String,
            bytes: Long,
            ageDays: Int,
            by: String? = null,
            version: Int = 1,
            fileId: String? = null,
        ) {
            val person = by?.let { roster[it] } ?: owner
            val fid = FileId(fileId ?: "fil-${(++counter).toString().padStart(3, '0')}")
            val modified = now - ageDays.days - (counter % 5).hours
            val filePerms = if (person.userNo == UserNo(Seed.ME)) ItemPermissions.Owner else perms
            val item = FileItem(fid, name, FileKind.fromFileName(name), bytes, id, modified - (version * 6L).days, modified, person, person, version, filePerms)
            files += item
            versions[fid] = (version downTo 1).map { n ->
                FileVersion(
                    id = VersionId("${fid.value}-v$n"),
                    number = n,
                    createdAt = modified - ((version - n) * 6L).days,
                    createdBy = if (n == version) person else roster.people[(counter + n) % roster.people.size],
                    note = when {
                        n == 1 -> "First upload"
                        n == version -> "Latest edits"
                        else -> null
                    },
                    sizeBytes = bytes - (version - n) * 2_048L,
                    isCurrent = n == version,
                )
            }
            activity[fid] = buildList {
                add(FileActivity("${fid.value}-a3", modified, person, if (version > 1) ActivityKind.VERSION_ADDED else ActivityKind.UPLOADED, if (version > 1) "added version $version" else "uploaded this file"))
                add(FileActivity("${fid.value}-a2", modified + 3.hours, roster.people[(counter + 2) % roster.people.size], ActivityKind.VIEWED, "viewed this file"))
                if (version > 1) add(FileActivity("${fid.value}-a1", modified - 6.days, person, ActivityKind.UPLOADED, "uploaded this file"))
            }
        }
    }

    fun root(permissions: ItemPermissions = ItemPermissions.Owner, body: Scope.() -> Unit) =
        Scope(FolderId.Root, permissions, roster.me).body()
}

internal object SeedDocuments {
    const val POLICY_FILE = "file-travel-policy"
    const val LETTER_FILE = "file-renewal-letter"
    const val SITE_IMAGE = "file-warehouse-photo"
    const val CHART_IMAGE = "file-ticket-chart"
    const val NOTES_FILE = "file-walkround-notes"
    const val SUPPLIER_CODE_FILE = "file-supplier-code"
    const val LONG_NAME_FILE = "file-long-name"

    private const val LONG_NAME =
        "Consolidated Group Operational Review and Service Level Performance Analysis for the Twelve Months Ended 30 November 2026 (Final Reviewed Version with Management Comments).pdf"

    fun northwind(now: Instant, roster: Roster): FsBuilder = FsBuilder(now, roster).apply {
        val editor = ItemPermissions.Editor
        root {
            folder("finance", "Finance", by = "Daniel", ageDays = 2, permissions = editor) {
                folder("finance-budgets", "Budgets", ageDays = 4) {
                    folder("finance-fy2026", "FY2026", by = "Grace", ageDays = 9) {
                        file("FY2026 Operating Budget.xlsx", 482_300, 9, "Grace", version = 4)
                        file("FY2026 Budget Assumptions.docx", 96_400, 30, "Daniel")
                        file("FY2026 Variance Report Q3.pdf", 1_240_000, 14, "Lena")
                    }
                    folder("finance-fy2027", "FY2027 Planning", by = "Hassan", ageDays = 4) {
                        file("FY2027 Budget Template.xlsx", 210_800, 5, "Hassan", version = 2)
                        file("FY2027 Planning Kickoff.pptx", 3_480_000, 6, "Daniel")
                    }
                    file("Budget Approval Matrix.pdf", 188_000, 40, "Daniel")
                }
                folder("finance-reports", "Reports", ageDays = 3) {
                    file("Monthly Management Accounts - November.pdf", 2_310_000, 3, "Lena")
                    file("Cash Flow Forecast.xlsx", 355_100, 2, "Grace", version = 6)
                    file("Board Finance Pack.pptx", 5_920_000, 11, "Daniel")
                }
                folder("finance-tax", "Tax", ageDays = 33) {
                    file("VAT Return Q3.pdf", 402_000, 52, "Lena")
                    file("Corporate Tax Computation.xlsx", 288_900, 60, "Hassan", version = 2)
                }
                file("Travel and Expense Policy.pdf", 11_283, 21, "Hassan", version = 3, fileId = POLICY_FILE)
                file("Finance Calendar 2027.xlsx", 64_200, 1, "Grace")
            }
            folder("legal", "Legal", by = "Aisha", ageDays = 6, permissions = ItemPermissions.Viewer) {
                folder("legal-contracts", "Contracts", ageDays = 6) {
                    folder("legal-suppliers", "Suppliers", ageDays = 6) {
                        file("Bluewater Facilities Agreement.pdf", 1_870_000, 400, "Priya")
                        file("Bluewater Renewal Letter.pdf", 2_407, 5, "Amara", fileId = LETTER_FILE)
                        file("Standard NDA Template.docx", 58_300, 80, "Priya", version = 3)
                        file("Courier Services Agreement.docx", 112_000, 120, "Priya")
                    }
                    folder("legal-employment", "Employment", ageDays = 70) {
                        file("Employment Contract Template.docx", 74_900, 70, "Aisha", version = 2)
                    }
                }
                folder("legal-compliance", "Compliance", ageDays = 12) {
                    file("Data Protection Impact Assessment.pdf", 940_000, 12, "Priya")
                    file("Compliance Calendar 2027.xlsx", 77_000, 18, "Aisha")
                    file("Anti-Bribery Policy.pdf", 11_283, 95, "Aisha", version = 2)
                }
                folder("legal-hold", "Litigation Hold", ageDays = 45) {
                    file("Hold Notice - Project Falcon.pdf", 220_000, 45, "Aisha")
                }
            }
            folder("hr", "Human Resources", by = "Mariam", ageDays = 8, permissions = editor) {
                folder("hr-policies", "Policies", ageDays = 8) {
                    file("Employee Handbook.pdf", 11_283, 100, "Mariam", version = 5)
                    file("Annual Leave Policy.docx", 69_800, 8, "Samuel", version = 3)
                    file("Remote Work Guidelines.pdf", 410_000, 64, "Mariam")
                }
                folder("hr-recruitment", "Recruitment", ageDays = 15) {
                    file("Job Description - Procurement Officer.docx", 41_500, 15, "Samuel")
                    file("Interview Scorecard.xlsx", 33_900, 22, "Samuel")
                }
                folder("hr-records", "Employee Records", ageDays = 30, permissions = ItemPermissions.Viewer) {
                    file("Salary Bands 2026.xlsx", 52_300, 30, "Mariam", version = 2)
                }
                folder("hr-onboarding", "Onboarding", ageDays = 50) {
                    file("Welcome Pack.pdf", 1_560_000, 50, "Samuel")
                }
            }
            folder("it", "IT", by = "Joseph", ageDays = 1, permissions = editor) {
                folder("it-infra", "Infrastructure", ageDays = 1) {
                    file("Server Inventory.xlsx", 188_000, 1, "Kofi", version = 8)
                    file("Backup and Recovery Plan.pdf", 760_000, 90, "Joseph", version = 2)
                    file("Ticket Volume Chart.png", 2_865, 10, "Kofi", fileId = CHART_IMAGE)
                }
                folder("it-support", "Support", ageDays = 7) {
                    file("Helpdesk Runbook.docx", 132_000, 7, "Joseph", version = 3)
                    file("Laptop Refresh Schedule.xlsx", 91_000, 16, "Kofi")
                }
                folder("it-security", "Security", ageDays = 11) {
                    file("Security Incident Log.xlsx", 145_600, 11, "Joseph", version = 12)
                    file("Phishing Awareness Training.pptx", 4_100_000, 40, "Kofi")
                }
            }
            folder("operations", "Operations", by = "Amara", ageDays = 1) {
                folder("ops-facilities", "Facilities", ageDays = 1) {
                    file("Facilities Walk-round Notes.txt", 780, 7, "Elena", fileId = NOTES_FILE)
                    file("Fire Safety Certificate.pdf", 310_000, 120, "Elena")
                    file("Office Move Checklist.docx", 47_000, 25, "Elena")
                    file("Riverton Office Floor Plan.png", 4_979, 33, "Elena")
                }
                folder("ops-fleet", "Fleet", ageDays = 18) {
                    file("Vehicle Logbook.xlsx", 99_000, 18, "Elena", version = 9)
                    file("Fleet Insurance Schedule.pdf", 520_000, 75, "Amara")
                }
                folder("ops-projects", "Projects", ageDays = 2) {
                    folder("ops-warehouse", "Warehouse Expansion", ageDays = 2) {
                        file("Warehouse Expansion Business Case.docx", 238_000, 2, "Amara", version = 7)
                        file("Warehouse Site Photo.png", 4_979, 4, "Amara", fileId = SITE_IMAGE)
                        file("Contractor Shortlist.xlsx", 62_000, 9, "Zainab")
                    }
                }
                file(LONG_NAME, 3_870_000, 12, "Amara", fileId = LONG_NAME_FILE)
                file("Operations Dashboard.xlsx", 301_000, 0, "Amara", version = 14)
            }
            folder("procurement", "Procurement", by = "Zainab", ageDays = 3, permissions = editor) {
                folder("proc-tenders", "Tenders", ageDays = 3) {
                    file("Tender - Office Cleaning Services.pdf", 1_030_000, 3, "Zainab")
                    file("Tender Evaluation Matrix.xlsx", 85_400, 4, "Peter", version = 3)
                }
                folder("proc-vendors", "Vendors", ageDays = 14) {
                    file("Approved Vendor List.xlsx", 131_000, 14, "Peter", version = 5)
                    file("Vendor Onboarding Pack.pdf", 2_240_000, 20, "Zainab")
                    file("Supplier Code of Conduct.pdf", 11_283, 110, "Zainab", version = 2, fileId = SUPPLIER_CODE_FILE)
                }
                folder("proc-po", "Purchase Orders", ageDays = 3) {
                    file("PO-2217 Equipment.pdf", 244_000, 3, "Peter")
                }
                file("Archive 2024.zip", 18_400_000, 300, "Peter")
            }
        }
    }

    fun lakeside(now: Instant, roster: Roster): FsBuilder = FsBuilder(now, roster).apply {
        root {
            folder("lk-programmes", "Programmes", ageDays = 5) {
                file("Community Water Project Proposal.docx", 143_000, 20, "Ian")
                file("Grant Report 2026.pdf", 2_407, 5, "Naledi")
                file("Project Site Photo.png", 4_979, 9, "Ian")
            }
            folder("lk-board", "Board Papers", by = "Rosa", ageDays = 40)
        }
    }

    fun emptyRoot(now: Instant, roster: Roster): FsBuilder = FsBuilder(now, roster)
}
