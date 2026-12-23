package com.edmsplus.mobile.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.edmsplus.mobile.core.designsystem.EdmsTheme
import com.edmsplus.mobile.core.designsystem.Tone
import com.edmsplus.mobile.core.designsystem.icons.EdmsIcons
import com.edmsplus.mobile.core.designsystem.resources.Res
import com.edmsplus.mobile.core.designsystem.resources.ds_stage_current
import com.edmsplus.mobile.core.designsystem.resources.ds_stage_done
import com.edmsplus.mobile.core.designsystem.resources.ds_stage_rejected
import com.edmsplus.mobile.core.designsystem.resources.ds_stage_sent_back
import com.edmsplus.mobile.core.designsystem.resources.ds_stage_upcoming
import org.jetbrains.compose.resources.stringResource

enum class StageState { Done, Current, Upcoming, Rejected, SentBack }

/** One person's decision on a stage. [decision] is display text such as "Approved"; [time] is already formatted. */
@Immutable
data class StageActorUi(
    val person: PersonUi,
    val decision: String? = null,
    val decisionTone: Tone = Tone.Neutral,
    val time: String? = null,
    val comment: String? = null,
)

/** A workflow stage. [subtitle] carries the rule and SLA, for example "Everyone must approve · 48 h". */
@Immutable
data class StageUi(
    val title: String,
    val state: StageState,
    val subtitle: String? = null,
    val actors: List<StageActorUi> = emptyList(),
)

/** Vertical stage list with a rail: ticks for done, ring for current, hollow for upcoming. */
@Composable
fun StageTimeline(stages: List<StageUi>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        stages.forEachIndexed { index, stage ->
            StageItem(stage, isLast = index == stages.lastIndex)
        }
    }
}

@Composable
private fun StageItem(stage: StageUi, isLast: Boolean) {
    val colors = EdmsTheme.colors
    val stateLabel = stringResource(
        when (stage.state) {
            StageState.Done -> Res.string.ds_stage_done
            StageState.Current -> Res.string.ds_stage_current
            StageState.Upcoming -> Res.string.ds_stage_upcoming
            StageState.Rejected -> Res.string.ds_stage_rejected
            StageState.SentBack -> Res.string.ds_stage_sent_back
        },
    )
    val stateTone = when (stage.state) {
        StageState.Done -> Tone.Success
        StageState.Current -> Tone.Info
        StageState.Upcoming -> Tone.Neutral
        StageState.Rejected -> Tone.Danger
        StageState.SentBack -> Tone.Warning
    }
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            Marker(stage.state)
            if (!isLast) {
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .width(2.dp)
                        .weight(1f)
                        .background(if (stage.state == StageState.Done) colors.success.content else colors.border),
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(bottom = if (isLast) 0.dp else 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stage.title, style = EdmsTheme.typography.bodyStrong, color = colors.text, modifier = Modifier.weight(1f))
                StatusPill(stateLabel, tone = stateTone)
            }
            if (stage.subtitle != null) Text(stage.subtitle, style = EdmsTheme.typography.bodySmall, color = colors.textMuted)
            stage.actors.forEach { ActorRow(it) }
        }
    }
}

@Composable
private fun Marker(state: StageState) {
    val colors = EdmsTheme.colors
    val base = Modifier.size(24.dp).clip(CircleShape)
    when (state) {
        StageState.Done -> Box(base.background(colors.success.content), Alignment.Center) {
            Icon(EdmsIcons.Check, null, tint = colors.success.container, modifier = Modifier.size(14.dp))
        }
        StageState.Current -> Box(base.border(2.dp, colors.primary, CircleShape), Alignment.Center) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(colors.primary))
        }
        StageState.Upcoming -> Box(base.border(2.dp, colors.textMuted, CircleShape))
        StageState.Rejected -> Box(base.background(colors.dangerSolid), Alignment.Center) {
            Icon(EdmsIcons.X, null, tint = colors.onDangerSolid, modifier = Modifier.size(14.dp))
        }
        StageState.SentBack -> Box(base.background(colors.warning.content), Alignment.Center) {
            Icon(EdmsIcons.Undo2, null, tint = colors.warning.container, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun ActorRow(actor: StageActorUi) {
    val colors = EdmsTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Avatar(actor.person, size = 28.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(actor.person.name, style = EdmsTheme.typography.bodySmall, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (actor.decision != null || actor.time != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (actor.decision != null) StatusPill(actor.decision, tone = actor.decisionTone)
                    if (actor.time != null) Text(actor.time, style = EdmsTheme.typography.label, color = colors.textMuted)
                }
            }
            if (actor.comment != null) {
                Text(
                    actor.comment,
                    style = EdmsTheme.typography.bodySmall,
                    color = colors.textMuted,
                    modifier = Modifier.fillMaxWidth().clip(EdmsTheme.shapes.small).background(colors.raised).padding(8.dp),
                )
            }
        }
    }
}
