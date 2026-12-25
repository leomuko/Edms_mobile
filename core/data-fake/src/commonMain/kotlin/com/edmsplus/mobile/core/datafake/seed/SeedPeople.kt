package com.edmsplus.mobile.core.datafake.seed

import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.RoleNo
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Department
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.people.Role

/** Invented colleagues. [me] is the signed-in user in every workspace. */
internal class Roster(val people: List<Person>) {
    val me: Person get() = people.first { it.userNo == UserNo(Seed.ME) }

    /** The person whose name starts with [first], for example `r["Daniel"]`. */
    operator fun get(first: String): Person = people.first { it.name.startsWith(first) }

    fun inDepartment(name: String) = people.filter { it.department == name }
}

internal object SeedPeople {
    private data class Row(val no: Long, val name: String, val title: String, val dept: String)

    private val departments = listOf(
        DepartmentId(1) to "Finance",
        DepartmentId(2) to "Legal",
        DepartmentId(3) to "Human Resources",
        DepartmentId(4) to "IT",
        DepartmentId(5) to "Operations",
        DepartmentId(6) to "Procurement",
    )

    private val northwind = listOf(
        Row(1, "Amara Okello", "Operations Manager", "Operations"),
        Row(2, "Daniel Mwangi", "Finance Director", "Finance"),
        Row(3, "Zainab Kimani", "Procurement Lead", "Procurement"),
        Row(4, "Joseph Bett", "IT Support Lead", "IT"),
        Row(5, "Priya Nair", "Legal Counsel", "Legal"),
        Row(6, "Samuel Ochieng", "HR Business Partner", "Human Resources"),
        Row(7, "Grace Wanjiru", "Financial Analyst", "Finance"),
        Row(8, "Tomas Brandt", "Chief Operating Officer", "Operations"),
        Row(9, "Lena Fischer", "Senior Accountant", "Finance"),
        Row(10, "Kofi Mensah", "Systems Administrator", "IT"),
        Row(11, "Aisha Rahman", "Head of Legal", "Legal"),
        Row(12, "Peter Njoroge", "Procurement Officer", "Procurement"),
        Row(13, "Mariam Said", "HR Manager", "Human Resources"),
        Row(14, "Elena Rossi", "Facilities Coordinator", "Operations"),
        Row(15, "Hassan Dube", "Head of Finance", "Finance"),
    )

    private val lakeside = listOf(
        Row(1, "Amara Okello", "Programme Adviser", "Programmes"),
        Row(21, "Rosa Delgado", "Executive Director", "Administration"),
        Row(22, "Ian Pryce", "Programme Officer", "Programmes"),
        Row(23, "Naledi Khumalo", "Grants Coordinator", "Programmes"),
        Row(24, "Owen Baptiste", "Office Manager", "Administration"),
    )

    private fun build(rows: List<Row>, deptIds: Map<String, DepartmentId>): Roster = Roster(
        rows.map {
            Person(
                userNo = UserNo(it.no),
                name = it.name,
                email = it.name.lowercase().replace(' ', '.') + "@example.com",
                jobTitle = it.title,
                department = it.dept,
                departmentId = deptIds.getValue(it.dept),
                avatarSeed = it.name.hashCode() and 0x7fffffff,
            )
        },
    )

    fun northwindRoster() = build(northwind, departments.associate { it.second to it.first })

    fun lakesideRoster() = build(lakeside, mapOf("Programmes" to DepartmentId(21), "Administration" to DepartmentId(22)))

    fun northwindDepartments(roster: Roster) = departments.map { (id, name) -> Department(id, name, roster.people.count { it.departmentId == id }) }

    fun lakesideDepartments(roster: Roster) = listOf(DepartmentId(21) to "Programmes", DepartmentId(22) to "Administration")
        .map { (id, name) -> Department(id, name, roster.people.count { it.departmentId == id }) }

    val northwindRoles = listOf(
        Role(RoleNo(1), "Head of Finance"),
        Role(RoleNo(2), "Head of Legal"),
        Role(RoleNo(3), "Department Head"),
        Role(RoleNo(4), "Line Manager"),
    )
    val lakesideRoles = listOf(Role(RoleNo(31), "Executive Director"), Role(RoleNo(32), "Programme Lead"))
}
