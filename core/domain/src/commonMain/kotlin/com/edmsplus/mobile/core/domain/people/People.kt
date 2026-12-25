package com.edmsplus.mobile.core.domain.people

import com.edmsplus.mobile.core.common.DataResult
import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.UserNo
import kotlinx.coroutines.flow.Flow

data class Person(
    val userNo: UserNo,
    val name: String,
    val email: String,
    val jobTitle: String,
    val department: String,
    val departmentId: DepartmentId,
    /** Picks the avatar colour so the same person always looks the same. */
    val avatarSeed: Int,
) {
    val firstName: String get() = name.substringBefore(' ')
    val initials: String
        get() = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
}

data class Department(val id: DepartmentId, val name: String, val memberCount: Int)

/** A workflow or delegation role, for example "Head of Finance". */
data class Role(val roleNo: RoleNo, val name: String)

interface DirectoryRepository {
    /** People of the active workspace, sorted by name. [query] matches name, e-mail and job title. */
    fun people(query: String = "", departmentId: DepartmentId? = null): Flow<LoadState<List<Person>>>

    fun departments(): Flow<LoadState<List<Department>>>

    fun roles(): Flow<LoadState<List<Role>>>

    suspend fun person(userNo: UserNo): DataResult<Person>
}
