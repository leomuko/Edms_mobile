package com.edmsplus.mobile.feature.tasks

import com.edmsplus.mobile.core.common.LoadState
import com.edmsplus.mobile.core.domain.Comment
import com.edmsplus.mobile.core.domain.CommentId
import com.edmsplus.mobile.core.domain.DepartmentId
import com.edmsplus.mobile.core.domain.TaskId
import com.edmsplus.mobile.core.domain.UserNo
import com.edmsplus.mobile.core.domain.people.Person
import com.edmsplus.mobile.core.domain.tasks.Task
import com.edmsplus.mobile.core.domain.tasks.TaskList
import com.edmsplus.mobile.core.domain.tasks.TaskPriority
import com.edmsplus.mobile.core.domain.tasks.TaskStatus
import com.edmsplus.mobile.core.domain.tasks.TaskSummary
import com.edmsplus.mobile.feature.tasks.edit.TaskEditUiState
import com.edmsplus.mobile.feature.tasks.edit.TaskForm
import com.edmsplus.mobile.feature.tasks.list.TasksUiState
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

private val previewDue = Instant.parse("2026-12-14T14:00:00Z")

internal val previewPerson = Person(
    UserNo(1), "Amara Okello", "amara.okello@example.com", "Operations Manager", "Operations", DepartmentId(1), 1,
)

internal val previewTask = Task(
    id = TaskId("preview"),
    title = "Reconcile the Northwind Holdings supplier accounts",
    description = "Check the open balances before the year-end close.",
    startAt = null,
    dueAt = previewDue,
    allDay = false,
    priority = TaskPriority.P2,
    status = TaskStatus.TODO,
    assignees = listOf(previewPerson),
    creator = previewPerson,
    createdAt = Instant.parse("2026-12-10T08:00:00Z"),
    completedAt = null,
    linkedItem = null,
    comments = listOf(Comment(CommentId("c1"), previewPerson, "Statements are in the shared folder.", previewDue)),
)

internal val previewTasksState = TasksUiState(
    tasks = LoadState.Content(TaskList(listOf(previewTask), TaskSummary(dueToday = 1, overdue = 0))),
    me = previewPerson.userNo,
    today = LocalDate(2026, 12, 14),
    monthYear = 2026,
    monthNumber = 12,
)

internal val previewTaskEditState = TaskEditUiState(
    load = LoadState.Content(Unit),
    form = TaskForm(title = previewTask.title, assignees = listOf(previewPerson.userNo), dueAt = previewDue),
    people = LoadState.Content(listOf(previewPerson)),
)
