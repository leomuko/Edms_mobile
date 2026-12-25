package com.edmsplus.mobile.feature.workspacetools

import com.edmsplus.mobile.core.common.DataError
import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.AssistantMessageId
import com.edmsplus.mobile.core.domain.DelegationId
import com.edmsplus.mobile.core.domain.DeletedItemId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.TeamId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.WorkspaceId
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.DirectoryRepository
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role
import com.edmsplus.mobile.core.domain.session.Session
import com.edmsplus.mobile.core.domain.session.SessionRepository
import com.edmsplus.mobile.core.domain.session.Workspace
import com.edmsplus.mobile.core.domain.session.WorkspaceRole
import com.edmsplus.mobile.core.domain.tools.AssistantMessage
import com.edmsplus.mobile.core.domain.tools.AssistantRepository
import com.edmsplus.mobile.core.domain.tools.AssistantRole
import com.edmsplus.mobile.core.domain.tools.Delegate
import com.edmsplus.mobile.core.domain.tools.Delegation
import com.edmsplus.mobile.core.domain.tools.DelegationDraft
import com.edmsplus.mobile.core.domain.tools.DelegationRepository
import com.edmsplus.mobile.core.domain.tools.DelegationStatus
import com.edmsplus.mobile.core.domain.tools.Delegations
import com.edmsplus.mobile.core.domain.tools.DeletedItem
import com.edmsplus.mobile.core.domain.tools.Protection
import com.edmsplus.mobile.core.domain.tools.RecycleBinRepository
import com.edmsplus.mobile.core.domain.tools.Team
import com.edmsplus.mobile.core.domain.tools.TeamRepository
import com.edmsplus.mobile.core.domain.tools.WorkType
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

fun person(no: Long, name: String = "Person $no") = Person(
    UserNo(no), name, "user$no@example.com", "Analyst", "Operations", DepartmentId(1), no.toInt(),
)

val Me = person(1, "Amara Okello")
val Colleague = person(2, "Daniel Mwangi")

fun instant(text: String): Instant = Instant.parse(text)

fun delegation(id: String = "d") = Delegation(
    DelegationId(id), Me, Delegate.User(Colleague), WorkType.entries.toSet(),
    instant("2026-06-01T08:00:00Z"), instant("2026-06-20T17:00:00Z"), null, DelegationStatus.ACTIVE,
)

fun deletedItem(id: String, protection: Protection? = null) = DeletedItem(
    DeletedItemId(id), "Item $id", false, null, 100, null, "Finance", Me,
    instant("2026-06-01T00:00:00Z"), instant("2026-07-01T00:00:00Z"), protection,
)

/** The next action fails with [failNext], once. */
open class Failing {
    var failNext: DataError? = null
    var loadError: DataError? = null
    /** When set, actions wait for it, to try a second tap while the first is running. */
    var gate: CompletableDeferred<Unit>? = null

    protected fun <T> loaded(value: T): LoadState<T> =
        loadError?.let { LoadState.Failed(it) } ?: LoadState.Content(value)

    protected fun <T> result(value: () -> T): DataResult<T> =
        failNext?.let { failNext = null; DataResult.Failure(it) } ?: DataResult.Success(value())
}

class FakeTeams : Failing(), TeamRepository {
    val created = mutableListOf<Triple<String, String, List<UserNo>>>()
    override fun teams(): Flow<LoadState<List<Team>>> = flow { emit(loaded(emptyList())) }
    override fun team(id: TeamId): Flow<LoadState<Team>> =
        flow { emit(loaded(Team(id, "Close", "", emptyList(), emptyList(), null))) }
    override suspend fun create(name: String, description: String, members: List<UserNo>): DataResult<Team> {
        gate?.await()
        return result {
            created += Triple(name, description, members)
            Team(TeamId("new"), name, description, emptyList(), emptyList(), null)
        }
    }
}

class FakeDelegations : Failing(), DelegationRepository {
    val created = mutableListOf<DelegationDraft>()
    val ended = mutableListOf<DelegationId>()
    override fun delegations(): Flow<LoadState<Delegations>> =
        flow { emit(loaded(Delegations(listOf(delegation()), emptyList(), emptyList()))) }
    override suspend fun create(draft: DelegationDraft): DataResult<Delegation> {
        gate?.await()
        return result {
            created += draft
            delegation("new")
        }
    }
    override suspend fun endNow(id: DelegationId): DataResult<Unit> {
        gate?.await()
        return result { ended += id }
    }
}

class FakeBin(initial: List<DeletedItem>) : Failing(), RecycleBinRepository {
    val all = MutableStateFlow(initial)
    val deleted = mutableListOf<DeletedItemId>()
    val restored = mutableListOf<DeletedItemId>()
    override fun items(query: String): Flow<LoadState<List<DeletedItem>>> =
        all.map { list -> loaded(list.filter { it.name.contains(query, ignoreCase = true) }) }
    override suspend fun restore(id: DeletedItemId): DataResult<Unit> {
        gate?.await()
        return result {
            restored += id
            all.value = all.value.filterNot { it.id == id }
        }
    }
    override suspend fun deletePermanently(id: DeletedItemId): DataResult<Unit> = result {
        deleted += id
        all.value = all.value.filterNot { it.id == id }
    }
}

/** Answers in two halves: the second arrives when [finish] is completed. */
class FakeAssistant : Failing(), AssistantRepository {
    override val suggestions = listOf("What is due today?")
    val conversation = MutableStateFlow(emptyList<AssistantMessage>())
    var finish = CompletableDeferred<Unit>()

    /** Holds a question back before it shows in the conversation, like a slow connection. */
    var arrives = CompletableDeferred(Unit)
    val asked = mutableListOf<String>()

    private fun message(text: String, streaming: Boolean) = AssistantMessage(
        AssistantMessageId("a${asked.size}"), AssistantRole.ASSISTANT, text, emptyList(), streaming,
        instant("2026-06-01T00:00:00Z"),
    )

    override fun messages(): Flow<List<AssistantMessage>> = conversation

    override suspend fun ask(question: String): DataResult<Unit> {
        val outcome = result { asked += question }
        if (outcome is DataResult.Failure) return outcome
        arrives.await()
        conversation.value = listOf(message("Half", streaming = true))
        try {
            finish.await()
            conversation.value = listOf(message("Half and whole", streaming = false))
        } finally {
            conversation.value = conversation.value.map { it.copy(streaming = false) }
        }
        return outcome
    }

    override suspend fun clear() {
        conversation.value = emptyList()
    }
}

class FakeDirectory(var failure: DataError? = null) : DirectoryRepository {
    private fun <T> load(value: T): Flow<LoadState<T>> = flowOf(failure?.let { LoadState.Failed(it) } ?: LoadState.Content(value))

    override fun people(query: String, departmentId: DepartmentId?) = load(listOf(Me, Colleague))
    override fun departments(): Flow<LoadState<List<Department>>> = flowOf(LoadState.Content(emptyList()))
    override fun roles() = load(emptyList<Role>())
    override suspend fun person(userNo: UserNo): DataResult<Person> = DataResult.Success(Me)
}

class FakeSession(user: Person = Me) : SessionRepository {
    override val session: StateFlow<Session> =
        MutableStateFlow(Session.Active(user, Workspace(WorkspaceId(1), "Northwind", WorkspaceRole.NORMAL, 10)))
    override suspend fun signIn(email: String, password: String, keepSignedIn: Boolean) = unused()
    override suspend fun signInWithGoogle(keepSignedIn: Boolean) = unused()
    override suspend fun signInWithMicrosoft(keepSignedIn: Boolean) = unused()
    override suspend fun register(fullName: String, email: String, password: String) = unused()
    override suspend fun resendVerification(email: String) = unused()
    override suspend fun requestPasswordReset(email: String) = unused()
    override suspend fun selectWorkspace(id: WorkspaceId) = unused()
    override suspend fun switchWorkspace(id: WorkspaceId) = unused()
    override suspend fun signOut() = Unit
    private fun unused(): DataResult<Unit> = error("not used by these tests")
}
