package com.edmsplus.mobile.feature.workflows

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.edmsplus.mobile.core.navigation.AppNavigator
import com.edmsplus.mobile.core.navigation.CreateSignature
import com.edmsplus.mobile.core.navigation.SignDocument
import com.edmsplus.mobile.core.navigation.WorkflowDetail
import com.edmsplus.mobile.feature.workflows.detail.WorkflowDetailRoute
import com.edmsplus.mobile.feature.workflows.sign.SignRoute
import com.edmsplus.mobile.feature.workflows.signature.CreateSignatureRoute

/**
 * Navigation entries owned by feature:workflows. The list is the Workflows pane of the Work tab
 * ([WorkflowsPane]); approve, reject, send back and delegate are sheets of the detail.
 */
fun EntryProviderScope<NavKey>.workflowsEntries(navigator: AppNavigator) {
    entry<WorkflowDetail> { key -> WorkflowDetailRoute(key.workflowId, navigator) }
    entry<SignDocument> { key -> SignRoute(key.workflowId, navigator) }
    entry<CreateSignature> { key -> CreateSignatureRoute(key.returnToSigning, navigator) }
}
