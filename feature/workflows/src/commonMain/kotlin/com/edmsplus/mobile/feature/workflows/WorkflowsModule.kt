package com.edmsplus.mobile.feature.workflows

import com.edmsplus.mobile.core.domain.WorkflowId
import com.edmsplus.mobile.core.domain.session.SessionBound
import com.edmsplus.mobile.core.navigation.WorkFilter
import com.edmsplus.mobile.feature.workflows.detail.WorkflowDetailViewModel
import com.edmsplus.mobile.feature.workflows.list.WorkflowListViewModel
import com.edmsplus.mobile.feature.workflows.sign.SignViewModel
import com.edmsplus.mobile.feature.workflows.signature.CreateSignatureViewModel
import com.edmsplus.mobile.feature.workflows.signature.OneTimeSignatureHolder
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** Koin bindings for feature:workflows. Ids and the starting filter come in through `parametersOf`. */
val workflowsModule = module {
    single { OneTimeSignatureHolder() } bind SessionBound::class
    viewModel { params -> WorkflowListViewModel(workflows = get(), initialFilter = params.get<WorkFilter>()) }
    viewModel { params ->
        WorkflowDetailViewModel(
            workflowId = params.get<WorkflowId>(),
            workflows = get(),
            directory = get(),
            session = get(),
        )
    }
    viewModel { params ->
        SignViewModel(
            workflowId = params.get<WorkflowId>(),
            workflows = get(),
            signatures = get(),
            documents = get(),
            pdfRenderer = get(),
            biometrics = get(),
            oneTime = get(),
            session = get(),
        )
    }
    viewModel { CreateSignatureViewModel(signatures = get(), results = get(), oneTime = get()) }
}
