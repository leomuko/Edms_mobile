package com.edmsplus.mobile.core.navigation

import kotlinx.serialization.Serializable

/**
 * feature:workflows. The workflow list is the Workflows pane of [WorkRoot]. Approve, reject, send back and
 * delegate are sheets of [WorkflowDetail].
 */
@Serializable
data class WorkflowDetail(val workflowId: String) : EdmsKey

/** Signing flow for all documents of the workflow that need a signature ("Document 1 of 2"). */
@Serializable
data class SignDocument(val workflowId: String) : EdmsKey

/** Draw or upload a signature. Also reached from feature:settings. [returnToSigning] is true inside the signing flow. */
@Serializable
data class CreateSignature(val returnToSigning: Boolean = false) : EdmsKey
