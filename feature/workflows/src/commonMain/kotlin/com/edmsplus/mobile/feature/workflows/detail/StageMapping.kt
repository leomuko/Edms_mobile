package com.edmsplus.mobile.feature.workflows.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.edmsplus.mobile.core.common.RelativeDateFormatter
import com.edmsplus.mobile.core.designsystem.components.StageActorUi
import com.edmsplus.mobile.core.designsystem.components.StageState as UiStageState
import com.edmsplus.mobile.core.designsystem.components.StageUi
import com.edmsplus.mobile.core.domain.workflows.ActorDecision
import com.edmsplus.mobile.core.domain.workflows.CompletionRule
import com.edmsplus.mobile.core.domain.workflows.StageState
import com.edmsplus.mobile.core.domain.workflows.Workflow
import com.edmsplus.mobile.core.domain.workflows.WorkflowStage
import com.edmsplus.mobile.core.ui.toUi
import com.edmsplus.mobile.feature.workflows.label
import com.edmsplus.mobile.feature.workflows.resources.Res
import com.edmsplus.mobile.feature.workflows.resources.wf_rule_all
import com.edmsplus.mobile.feature.workflows.resources.wf_rule_any
import com.edmsplus.mobile.feature.workflows.resources.wf_rule_sla
import com.edmsplus.mobile.feature.workflows.resources.wf_sla_hours
import com.edmsplus.mobile.feature.workflows.tone
import org.jetbrains.compose.resources.stringResource

/** The progress section: one entry per stage, with its rule, SLA and each actor's decision. */
@Composable
fun Workflow.toStageUi(formatter: RelativeDateFormatter): List<StageUi> {
    val anyRule = stringResource(Res.string.wf_rule_any)
    val allRule = stringResource(Res.string.wf_rule_all)
    return stages.map { stage ->
        val rule = if (stage.completionRule == CompletionRule.ANY) anyRule else allRule
        val sla = stringResource(Res.string.wf_sla_hours, stage.slaHours)
        StageUi(
            title = stage.name,
            state = stage.uiState(),
            subtitle = stringResource(Res.string.wf_rule_sla, rule, sla),
            actors = stage.actors.map { actor ->
                StageActorUi(
                    person = actor.person.toUi(),
                    decision = actor.decision.label(),
                    decisionTone = actor.decision.tone(),
                    time = actor.decidedAt?.let(formatter::format),
                    comment = actor.comment,
                )
            },
        )
    }
}

internal fun WorkflowStage.uiState(): UiStageState = when {
    state == StageState.ACTIVE -> UiStageState.Current
    state == StageState.REJECTED -> UiStageState.Rejected
    state == StageState.UPCOMING -> UiStageState.Upcoming
    actors.any { it.decision == ActorDecision.SENT_BACK } -> UiStageState.SentBack
    else -> UiStageState.Done
}

@Composable
internal fun rememberFormatter(): RelativeDateFormatter = remember { RelativeDateFormatter() }
