package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.datafake.store.WebSignInData
import com.edmsplus.mobile.core.datafake.store.WorkspaceData
import com.edmsplus.mobile.core.datafake.store.World
import com.edmsplus.mobile.core.domain.DeviceId
import com.edmsplus.mobile.core.domain.FolderId
import com.edmsplus.mobile.core.domain.InvitationId
import com.edmsplus.mobile.core.domain.JoinRequestId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.documents.Folder
import com.edmsplus.mobile.core.domain.documents.ItemPermissions
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.profile.AppPreferences
import com.edmsplus.mobile.core.domain.profile.NotificationCategory
import com.edmsplus.mobile.core.domain.profile.NotificationPreferences
import com.edmsplus.mobile.core.domain.profile.Profile
import com.edmsplus.mobile.core.domain.profile.QuietHours
import com.edmsplus.mobile.core.domain.profile.SavedSignature
import com.edmsplus.mobile.core.domain.profile.SignatureArtwork
import com.edmsplus.mobile.core.domain.profile.StrokePoint
import com.edmsplus.mobile.core.domain.session.Invitation
import com.edmsplus.mobile.core.domain.session.JoinRequest
import com.edmsplus.mobile.core.domain.session.JoinRequestStatus
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.websignin.BackupCode
import com.edmsplus.mobile.core.domain.websignin.SignInHistoryEntry
import com.edmsplus.mobile.core.domain.websignin.SignInOutcome
import com.edmsplus.mobile.core.domain.websignin.WebSignInDevice
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

/** Builds the seeded world. Everything is invented and dated relative to `now`. */
internal object Seed {
    /** The signed-in user's number in every workspace. */
    const val ME = 1L
    val NORTHWIND = WorkspaceId(104)
    val LAKESIDE = WorkspaceId(212)

    /** Organizations the user can ask to join (ids for the Join tab). */
    val KNOWN_ORGANIZATIONS = mapOf(
        WorkspaceId(507) to "Greenfield Cooperative",
        WorkspaceId(611) to "Summit Partners",
        WorkspaceId(700) to "Oakridge Trading",
        WorkspaceId(330) to "Harbor Logistics",
        WorkspaceId(418) to "Pinewood Clinic",
    )

    fun me(world: World, id: WorkspaceId): Person =
        world.data[id]?.people?.firstOrNull { it.userNo == UserNo(ME) } ?: world.data.getValue(NORTHWIND).people.first { it.userNo == UserNo(ME) }

    /** A workspace with only the user in it, for organizations just joined or created. */
    fun emptyWorkspace(now: Instant, me: Person): WorkspaceData = WorkspaceData(
        people = listOf(me),
        departments = emptyList(),
        folders = listOf(Folder(FolderId.Root, "Documents", null, now, me, 0, ItemPermissions.Owner)),
    )

    fun world(now: Instant, zone: TimeZone): World {
        val northwind = northwindData(now, zone)
        val lakeside = lakesideData(now, zone)
        val me = northwind.people.first { it.userNo == UserNo(ME) }
        val workspaces = listOf(
            Workspace(NORTHWIND, "Northwind Holdings", WorkspaceRole.NORMAL, northwind.people.size),
            Workspace(LAKESIDE, "Lakeside Foundation", WorkspaceRole.ADMIN, lakeside.people.size),
        )
        return World(
            session = Session.SignedOut,
            workspaces = workspaces,
            invitations = listOf(
                Invitation(InvitationId("inv-harbor"), WorkspaceId(330), "Harbor Logistics", "Dennis Oyelaran", WorkspaceRole.NORMAL, now - 2.days),
                Invitation(InvitationId("inv-pinewood"), WorkspaceId(418), "Pinewood Clinic", "Sofia Marin", WorkspaceRole.ADMIN, now - 6.days),
            ),
            joinRequests = listOf(
                JoinRequest(JoinRequestId("jr-greenfield"), WorkspaceId(507), "Greenfield Cooperative", "I work with your finance team on the audit.", JoinRequestStatus.PENDING, now - 1.days),
                JoinRequest(JoinRequestId("jr-summit"), WorkspaceId(611), "Summit Partners", "", JoinRequestStatus.REJECTED, now - 20.days),
                JoinRequest(JoinRequestId("jr-oakridge"), WorkspaceId(700), "Oakridge Trading", "Please add me to the logistics group.", JoinRequestStatus.CANCELLED, now - 33.days),
            ),
            knownOrganizations = KNOWN_ORGANIZATIONS,
            data = mapOf(NORTHWIND to northwind, LAKESIDE to lakeside),
            profile = Profile(
                me.userNo, me.name, "Amara", me.email, "+254 700 000 101", me.department, me.jobTitle, "en", "Africa/Nairobi", me.avatarSeed, null,
            ),
            signature = SavedSignature(
                SignatureArtwork.Drawn(
                    listOf(
                        listOf(StrokePoint(0.08f, 0.6f), StrokePoint(0.2f, 0.25f), StrokePoint(0.3f, 0.7f), StrokePoint(0.42f, 0.3f), StrokePoint(0.55f, 0.65f), StrokePoint(0.7f, 0.4f), StrokePoint(0.92f, 0.55f)),
                        listOf(StrokePoint(0.1f, 0.8f), StrokePoint(0.5f, 0.78f), StrokePoint(0.9f, 0.82f)),
                    ),
                ),
                now - 120.days,
            ),
            appPreferences = AppPreferences(),
            notificationPreferences = NotificationPreferences(
                pushEnabled = true,
                categories = NotificationCategory.entries.associateWith { true },
                quietHours = QuietHours(false, LocalTime(22, 0), LocalTime(7, 0)),
            ),
            webSignIn = WebSignInData(
                enabled = true,
                enrolledAt = now - 30.days,
                devices = listOf(
                    WebSignInDevice(DeviceId("dev-phone"), "This phone", "Android 16", now - 1.hours, true),
                    WebSignInDevice(DeviceId("dev-tablet"), "Amara's tablet", "iPadOS 19", now - 5.days, false),
                ),
                requests = emptyList(),
                numbers = emptyMap(),
                history = listOf(
                    history("h1", SignInOutcome.APPROVED, "Chrome", "Windows 11", "Riverton, Kenya", now - 1.days),
                    history("h2", SignInOutcome.APPROVED, "Edge", "Windows 11", "Riverton, Kenya", now - 3.days),
                    history("h3", SignInOutcome.DENIED, "Firefox", "Linux", "Frankfurt, Germany", now - 6.days),
                    history("h4", SignInOutcome.EXPIRED, "Safari", "macOS", "Riverton, Kenya", now - 9.days),
                    history("h5", SignInOutcome.REPORTED, "Chrome", "Android", "Lagos, Nigeria", now - 12.days),
                    history("h6", SignInOutcome.APPROVED, "Chrome", "Windows 11", "Riverton, Kenya", now - 14.days),
                ),
                backupCodes = listOf("K7QD-4M2X", "V9RT-2LPA", "H3WN-8ZCE", "B6YF-5JTD", "M2XS-9QKR", "P8AC-3VNH", "T4ZG-7BWU", "D5LE-6RYM").mapIndexed { i, c -> BackupCode(c, i < 2) },
            ),
        )
    }

    private fun history(id: String, outcome: SignInOutcome, browser: String, os: String, place: String, at: Instant) =
        SignInHistoryEntry(id, outcome, browser, os, place, at)

    private fun northwindData(now: Instant, zone: TimeZone): WorkspaceData {
        val roster = SeedPeople.northwindRoster()
        val fs = SeedDocuments.northwind(now, roster)
        val pool = AttachmentPool(now, roster)
        val workflows = SeedWorkflows.northwind(now, roster, pool)
        val memos = SeedMemos.northwind(now, roster, pool)
        val letters = SeedLetters.northwind(now, roster, pool)
        val circulars = SeedLetters.circulars(now, roster, pool)
        val chats = SeedCollab.chats(now, roster)
        return WorkspaceData(
            people = roster.people,
            departments = SeedPeople.northwindDepartments(roster),
            roles = SeedPeople.northwindRoles,
            folders = fs.folders,
            files = fs.files + pool.files,
            versions = fs.versions,
            activity = fs.activity,
            recentSearches = listOf("budget", "bluewater", "policy"),
            workflows = workflows.workflows,
            pendingConflicts = workflows.conflicts,
            memos = memos.memos,
            drafts = memos.drafts,
            letters = letters,
            circulars = circulars,
            tasks = SeedTasks.northwind(now, zone, roster),
            notifications = SeedTasks.notifications(now, roster),
            conversations = chats.conversations,
            messages = chats.messages,
            events = SeedCollab.events(now, zone, roster),
            meetings = SeedCollab.meetings(now, zone, roster),
            teams = SeedCollab.teams(now, roster, fs.files),
            delegations = SeedTools.delegations(now, roster, SeedPeople.northwindRoles),
            deleted = SeedTools.deleted(now, roster),
        )
    }

    /** Small and mostly empty: no letters, meetings, teams or deleted items. Good for empty states. */
    private fun lakesideData(now: Instant, zone: TimeZone): WorkspaceData {
        val roster = SeedPeople.lakesideRoster()
        val fs = SeedDocuments.lakeside(now, roster)
        val pool = AttachmentPool(now, roster)
        val workflows = SeedWorkflows.lakeside(now, roster, pool)
        val memos = SeedMemos.lakeside(now, roster, pool)
        return WorkspaceData(
            people = roster.people,
            departments = SeedPeople.lakesideDepartments(roster),
            roles = SeedPeople.lakesideRoles,
            folders = fs.folders,
            files = fs.files + pool.files,
            versions = fs.versions,
            activity = fs.activity,
            workflows = workflows.workflows,
            memos = memos.memos,
            circulars = SeedLetters.lakeside(now, roster),
            tasks = SeedTasks.lakeside(now, zone, roster),
            notifications = SeedTasks.lakesideNotifications(now),
        )
    }
}
