package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.ActionOutcomeStatus
import com.example.core.ProposedAction
import com.example.core.RiskClass
import com.example.core.ToolRegistry
import com.example.data.local.ActionReceiptEntity
import com.example.data.repository.formatShortTime
import com.example.ui.CommandStage
import kotlin.math.roundToInt

@Composable
internal fun StructuredCommandStagePanel(
    stage: CommandStage,
    partialVoiceText: String,
    onCancelListening: () -> Unit,
    onStopClick: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleProposal: (String) -> Unit,
    onEditProposalTitle: (String, String) -> Unit,
    onEditProposalAmount: (String, String) -> Unit,
    onShiftProposalReminderMinutes: (String, Int) -> Unit,
    onConfirmBatch: () -> Unit,
    onResetStage: () -> Unit,
    onUndoOperation: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenManualTasks: () -> Unit
) {
    when (stage) {
        CommandStage.Idle -> Unit
        CommandStage.Listening -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("voice_command_listening_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Listening for multi-intent voice command...", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = partialVoiceText.ifBlank { "Speak naturally — e.g. \"Add task finish report and remind me in 20 minutes\"" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onCancelListening) { Text("Cancel") }
                }
            }
        }
        is CommandStage.Processing -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Interpreting command...", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "\"${stage.utterance}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(onClick = onStopClick) { Text("Stop") }
                }
            }
        }
        is CommandStage.NeedsClarification -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Clarification", style = MaterialTheme.typography.labelLarge)
                    Text(stage.question, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onResetStage) { Text("Dismiss") }
                }
            }
        }
        is CommandStage.Preview -> {
            PreviewBatchCard(
                stage = stage,
                onToggleProposal = onToggleProposal,
                onEditProposalTitle = onEditProposalTitle,
                onEditProposalAmount = onEditProposalAmount,
                onShiftProposalReminderMinutes = onShiftProposalReminderMinutes,
                onConfirmBatch = onConfirmBatch,
                onCancel = onResetStage
            )
        }
        is CommandStage.Executing -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 3.dp)
                    Text(stage.summary, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        is CommandStage.Result -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stage.batch.headline, style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(onClick = onResetStage) { Text("Done") }
                    }
                    stage.batch.outcomes.forEach { outcome ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when (outcome.status) {
                                    ActionOutcomeStatus.SUCCEEDED -> Icons.Rounded.Check
                                    ActionOutcomeStatus.FAILED -> Icons.Rounded.ErrorOutline
                                    ActionOutcomeStatus.SKIPPED -> Icons.Rounded.Close
                                },
                                contentDescription = outcome.status.name,
                                tint = when (outcome.status) {
                                    ActionOutcomeStatus.SUCCEEDED -> MaterialTheme.colorScheme.primary
                                    ActionOutcomeStatus.FAILED -> MaterialTheme.colorScheme.error
                                    ActionOutcomeStatus.SKIPPED -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(outcome.summary, style = MaterialTheme.typography.bodyMedium)
                                outcome.errorDetail?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                            if (outcome.reversible && outcome.operationId != null) {
                                TextButton(onClick = { onUndoOperation(outcome.operationId) }) {
                                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }
            }
        }
        is CommandStage.Error -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Could not complete (${stage.error.code})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = stage.error.userMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!stage.lastUtterance.isNullOrBlank()) {
                            Button(onClick = { onSubmitCommand(stage.lastUtterance) }) { Text("Retry") }
                        }
                        OutlinedButton(onClick = onOpenManualTasks) { Text("Add Manually") }
                        if (stage.error.code == "MAX-E-POLICY-002") {
                            TextButton(onClick = onOpenSettings) { Text("Privacy Settings") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewBatchCard(
    stage: CommandStage.Preview,
    onToggleProposal: (String) -> Unit,
    onEditProposalTitle: (String, String) -> Unit,
    onEditProposalAmount: (String, String) -> Unit,
    onShiftProposalReminderMinutes: (String, Int) -> Unit,
    onConfirmBatch: () -> Unit,
    onCancel: () -> Unit
) {
    val selectedCount = stage.proposals.count { it.selected }
    val hasBlockingErrors = stage.proposals.any { it.selected && it.validationError != null }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Review & Confirm", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text("${stage.proposals.size} proposed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(stage.assistantReply, style = MaterialTheme.typography.bodyMedium)
            stage.proposals.forEach { proposal ->
                ProposalEditableCard(
                    proposal = proposal,
                    onToggle = { onToggleProposal(proposal.proposalId) },
                    onEditTitle = { onEditProposalTitle(proposal.proposalId, it) },
                    onEditAmount = { onEditProposalAmount(proposal.proposalId, it) },
                    onShiftMinutes = { onShiftProposalReminderMinutes(proposal.proposalId, it) }
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("preview_cancel_button")
                ) { Text("Cancel") }
                Button(
                    onClick = onConfirmBatch,
                    enabled = selectedCount > 0 && !hasBlockingErrors,
                    modifier = Modifier.weight(1.4f).height(48.dp).testTag("preview_confirm_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply ($selectedCount)")
                }
            }
        }
    }
}

@Composable
private fun ProposalEditableCard(
    proposal: ProposedAction,
    onToggle: () -> Unit,
    onEditTitle: (String) -> Unit,
    onEditAmount: (String) -> Unit,
    onShiftMinutes: (Int) -> Unit
) {
    val spec = ToolRegistry.specs[proposal.toolName]
    val confidencePct = (proposal.confidence * 100.0).roundToInt()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (proposal.validationError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = proposal.selected, onCheckedChange = { onToggle() })
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec?.displayTitle ?: proposal.toolName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text("${spec?.riskClass?.label ?: "Action"} • $confidencePct% confidence", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (spec?.riskClass == RiskClass.SENSITIVE_DEVICE_ACTION) {
                    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp)) {
                        Text("Confirm", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            if (proposal.toolName != ToolRegistry.UNDO_OPERATION && proposal.toolName != ToolRegistry.DAILY_OVERVIEW) {
                OutlinedTextField(
                    value = proposal.title,
                    onValueChange = onEditTitle,
                    label = { Text("Title / Target") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (proposal.toolName == ToolRegistry.RECORD_EXPENSE || proposal.toolName == ToolRegistry.UPDATE_EXPENSE) {
                OutlinedTextField(
                    value = proposal.amountInr?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "",
                    onValueChange = onEditAmount,
                    label = { Text("Amount (INR ₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (proposal.toolName == ToolRegistry.CAPTURE_REMINDER || proposal.toolName == ToolRegistry.UPDATE_REMINDER) {
                val timeDisplay = proposal.triggerAtUtc?.let { formatShortTime(it) } ?: proposal.triggerHumanLabel.ifBlank { "In 1 hour" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("When: $timeDisplay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onShiftMinutes(15) }) { Text("+15m") }
                        TextButton(onClick = { onShiftMinutes(60) }) { Text("+1h") }
                    }
                }
            }
            if (proposal.validationError != null) {
                Text(proposal.validationError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ActionReceiptRow(
    receipt: ActionReceiptEntity,
    onUndo: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = receipt.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (receipt.status == "UNDONE") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${receipt.targetEntityType} • ${receipt.status} • ${formatShortTime(receipt.createdAtUtc)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (receipt.reversible && receipt.status == "SUCCEEDED") {
                TextButton(
                    onClick = onUndo,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("receipt_undo_${receipt.operationId}")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo action", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Undo")
                }
            }
        }
    }
}
