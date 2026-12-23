# Architecture

## Modules

    androidApp                 Android entry point (Application, MainActivity, manifest, icon, splash). Flavor `demo` only for now.
    shared                     App shell: App(), root navigation, bottom bar, Koin start, iOS MainViewController + framework
    core:common                DataResult, DataError, LoadState, dispatchers, date formatting
    core:domain                Models and repository interfaces for every feature. Pure Kotlin.
    core:data-fake             Dummy implementation of every repository, seed content, DemoController
    core:designsystem          Theme, tokens, fonts, icons, components
    core:ui                    Domain to component mapping shared by features: people, files, errors, dates, effects
    core:navigation            NavKeys, AppNavigator
    core:platform              Interfaces + actuals: biometrics, file picker, document scanner, QR scanner, PDF renderer, share, clipboard
    feature:auth               Sign-in, register, forgot password, workspace selection
    feature:home               Home / action inbox, notifications
    feature:documents          Folders, file detail, preview, upload, scan, search
    feature:workflows          List, run detail, decisions, signing
    feature:inbox              Memos, letters, circulars
    feature:tasks              Tasks list, detail, edit, month view
    feature:settings           More hub, profile, signature, preferences, security
    feature:websignin          Web sign-in approvals and offline codes
    feature:messages           Conversations, chat, new message/group            (wave 2)
    feature:planner            Calendar, events, meetings                        (wave 2)
    feature:workspace-tools    Teams, out of office, recycle bin, AI assistant    (wave 2)
    feature:demo               Demo controls screen. Only androidApp's demo flavor depends on it.
    build-logic                Convention plugins: edms.kmp.library, edms.kmp.compose, edms.kmp.feature

`feature:*` → `core:common, domain, designsystem, navigation, platform, ui`. `shared` → all features. Only `androidApp` (demo flavor) → `core:data-fake`, `feature:demo`. In Phase 2 a `core:data` module implements the same interfaces with the API and a `prod` flavor uses it, so dummy data can't reach a store build.

## Stack

Kotlin 2.5.x, Compose Multiplatform 1.13.x, AGP 9.5.x with `com.android.kotlin.multiplatform.library`, Navigation 3 (JetBrains `navigation3-ui`), Lifecycle ViewModel (JetBrains), Koin 4.2.x, kotlinx coroutines / serialization / datetime, Turbine. minSdk 26, compileSdk and targetSdk 37. Targets: Android, iosArm64, iosSimulatorArm64. Base package `com.edmsplus.mobile`, application id `com.edmsplus.mobile` (placeholder) with suffix `.demo`.

## Navigation

Five tabs, each with its own back stack kept when switching: **Home, Documents, Inbox, Work, More**. Signed-out flow (auth) and signed-in flow (tabs) are separate, chosen from `SessionRepository.session`. The bottom bar shows only on tab roots. Tapping the current tab pops to its root. Back from another tab's root goes to Home, then exits.

All keys live in `core:navigation` as `@Serializable` types implementing `NavKey`. Arguments are ids only. `AppNavigator`: `navigate(key)`, `back()`, `switchTab(tab)`, `openInTab(tab, key)`.

## Results and errors

    sealed interface DataResult<out T> { data class Success<T>(val value: T); data class Failure(val error: DataError) }
    sealed interface DataError { Offline; Unauthorized; Forbidden; NotFound; Conflict; data class Validation(val fields: Map<String,String>); data class Unknown(val message: String?) }
    sealed interface LoadState<out T> { Loading; data class Content<T>(val value: T); data class Failed(val error: DataError) }

Mapping to the API later: 401 Unauthorized, 403 Forbidden, 404 NotFound, 409 Conflict.

## Dummy data

`core:data-fake` holds state in memory (`MutableStateFlow`), resets on restart, delays 300-700 ms, and never touches the network. `DemoController` has a global scenario applied by every read: `Normal, Slow, Empty, Error, NoPermission`, plus "simulate incoming web sign-in" and "simulate notification". Actions fail once when scenario is `Error`, so retry paths can be tried.

Seed world (all invented): workspace **Northwind Holdings** (org 104) and second workspace **Lakeside Foundation** (org 212). Signed-in user **Amara Okello**, Operations Manager, `amara.okello@example.com`. Around 14 colleagues across Finance, Legal, Human Resources, IT, Operations, Procurement. Times are relative to now, so there's always something due today, overdue and upcoming. Volumes: 6 root folders, 3 levels deep, about 60 files of mixed types, 14 workflows across all statuses, 16 memos, 9 letters, 7 circulars, 18 tasks, 25 notifications, 8 conversations, 6 meetings, 12 events, 4 teams, 9 deleted items. Include very long names, a 0-attachment and a 6-attachment item, and one item each at the edges (due in 5 minutes, 3 weeks overdue). Counts shown anywhere must be computed from the data, never typed in.

## Domain contract (`core:domain`)

Names and allowed values follow the Postman collection where it documents them. Ids are value classes over String (UUIDs) or Long (tenant and user numbers).

- **session**: `Session.SignedOut | NeedsWorkspace(user) | Active(user, workspace)`. `SessionRepository`: session, signIn(email, password, keepSignedIn), signInWithGoogle/Microsoft, register, requestPasswordReset, selectWorkspace, switchWorkspace, signOut.
- **workspace**: Workspace(id, name, role ADMIN|NORMAL, memberCount), Invitation, JoinRequest(status). `WorkspaceRepository`: workspaces, invitations, joinRequests, accept/decline, requestToJoin(id, message), cancelRequest, createOrganization(name).
- **people**: Person(userNo, name, jobTitle, department, email, avatarColorSeed). `DirectoryRepository`: search(query), person(id).
- **documents**: Folder, FileItem(id, name, extension, sizeBytes, modifiedAt, modifiedBy, version, permissions), FileKind, FolderContent(folder, breadcrumbs, folders, files), FileVersion, FileActivity, SortBy, SortDirection, ItemFilter. `DocumentsRepository`: root, folder(id), recentFiles, file(id), versions, createFolder, upload(sources, folderId): Flow<UploadProgress>, rename, move, copy, delete, previewOf(file). `SearchRepository`: search(query, scope ALL|FILES|FOLDERS|TEXT, kind), recentSearches, clearRecent.
- **workflows**: Workflow(id, title, type APPROVAL|ESIGN, status DRAFT|PENDING|IN_PROGRESS|SENT_BACK|OVERDUE|COMPLETED|REJECTED|CANCELLED, priority LOW|MEDIUM|HIGH, department, owner, createdAt, dueAt, description, stages, attachments, events), WorkflowStage(no, name, slaHours, completionRule ANY|ALL, actors with decision and time), WorkflowScope(MY_ACTION, PASSED_THROUGH_ME, SENT_BACK, COMPLETED, CREATED_BY_ME, ALL_INVOLVED). `WorkflowRepository`: workflows(scope, query), workflow(id), act(id, stageNo, StageDecision), signDocument(id, fileId, SignaturePlacement). StageDecision = Approve(comment) | Reject(comment) | SendBack(toStage, comment) | Delegate(to, comment).
- **communications**: Memo(…, priority LOW|NORMAL|HIGH|URGENT, requiredResponse READ|ACKNOWLEDGE|FEEDBACK, responseDueAt, readAt, acknowledgedAt, response, attachments, comments), Letter, Circular. `MemoRepository`: inbox, sent, memo(id), markRead, acknowledge, respond(text), comment(text), send(MemoDraft). `LetterRepository`, `CircularRepository`: list, detail, markRead, acknowledge. Draft autosave for memos.
- **tasks**: Task(id, title, description, startAt, dueAt, allDay, priority P1..P4, status, assignees, creator, comments). `TaskRepository`: tasks, task(id), create, update, complete, reopen, delete, comment.
- **notifications**: Notification(id, kind, title, body, at, read, target). `NotificationRepository`: notifications, unreadCount, markRead, markAllRead.
- **profile**: Profile, SavedSignature, NotificationPreferences, AppPreferences(theme SYSTEM|LIGHT|DARK, biometricLock). `ProfileRepository`, `SignatureRepository`, `PreferencesRepository`.
- **websignin**: WebSignInDevice, WebSignInRequest(id, browser, os, location, ip, requestedAt, expiresAt, number choices not included), OfflineCode(code, validUntil). `WebSignInRepository`: devices, enrol(setupCode), pendingRequest, approve(id, number), deny(id), reportNotMe(id), offlineCode: Flow, backupCodes, removeDevice, history.
- **messages**: Conversation, Message(status SENDING|SENT|READ|FAILED), Reaction. **planner**: CalendarEntry (Event|TaskDue|Meeting), Meeting(agenda, participants, chair, secretary, minutes status, actions). **tools**: Team, Delegation(from, to, delegate, coverage), DeletedItem(retention, legalHold), AssistantMessage. Repositories for each.
