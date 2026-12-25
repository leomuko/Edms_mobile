package com.edmsplus.mobile.feature.tasks

import com.edmsplus.mobile.feature.tasks.detail.TaskDetailViewModel
import com.edmsplus.mobile.feature.tasks.edit.TaskEditViewModel
import com.edmsplus.mobile.feature.tasks.list.TasksViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Koin bindings for feature:tasks. */
val tasksModule = module {
    viewModel { TasksViewModel(tasks = get(), session = get()) }
    viewModel { params -> TaskDetailViewModel(taskId = params.get(), tasks = get(), session = get()) }
    viewModel { params ->
        TaskEditViewModel(args = params.get(), tasks = get(), memos = get(), directory = get(), session = get())
    }
}
