package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ResetSnapshotBackupEntity
import com.example.data.model.OperationResult
import com.example.data.repository.TestingDataResetCoordinator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Admin-Only Settings Card + 4-Step Verification Dialog for RESET TESTING DATA.
 */
@Composable
fun AdminTestingDataResetCard(
    resetBackups: List<ResetSnapshotBackupEntity>,
    onVerifyAdminPin: suspend (String) -> OperationResult,
    onExecuteReset: (
        adminPin: String,
        typedConfirmation: String,
        finalConfirmed: Boolean,
        onComplete: (OperationResult) -> Unit
    ) -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.3.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_reset_testing_data_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = "Reset Testing Data",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "RESET TESTING DATA (Admin Only)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "Clears all Manual & QR test stock transactions, openings, purchases, trips, pending queues, closings and test QR scan logs while preserving Product Master, Accounts/PINs, Operating Mode and QR Serial sequence.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (resetBackups.isNotEmpty()) {
                val latest = resetBackups.first()
                val fmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Last Snapshot: ${latest.snapshotKey} (${latest.status}) • ${fmt.format(Date(latest.createdAtMs))} by ${latest.createdByAdminName}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = { showResetDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_reset_testing_data_btn")
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("RESET TESTING DATA", fontWeight = FontWeight.ExtraBold)
            }
        }
    }

    if (showResetDialog) {
        AdminTestingResetDialog(
            onDismiss = { showResetDialog = false },
            onVerifyAdminPin = onVerifyAdminPin,
            onExecuteReset = onExecuteReset
        )
    }
}

@Composable
fun AdminTestingResetDialog(
    onDismiss: () -> Unit,
    onVerifyAdminPin: suspend (String) -> OperationResult,
    onExecuteReset: (
        adminPin: String,
        typedConfirmation: String,
        finalConfirmed: Boolean,
        onComplete: (OperationResult) -> Unit
    ) -> Unit
) {
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(1) } // 1=Warning, 2=PIN, 3=Type RESET, 4=Final Confirm, 5=Result
    var pinInput by remember { mutableStateOf("") }
    var typedPhrase by remember { mutableStateOf("") }
    var acknowledgedCheck by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .testTag("admin_testing_reset_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (step == 5) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = "Reset Verification Step $step",
                        tint = if (step == 5) Color(0xFF16A34A) else MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = when (step) {
                            1 -> "Step 1 of 4: Testing Reset Warning"
                            2 -> "Step 2 of 4: Verify Admin PIN"
                            3 -> "Step 3 of 4: Type RESET to Confirm"
                            4 -> "Step 4 of 4: Final Authorization"
                            else -> "Reset Complete"
                        },
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (step) {
                    1 -> {
                        Text(
                            text = "This one-time reset clears ALL operational test data from BOTH Manual Mode and QR Mode after creating an automatic backup snapshot.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "WILL CLEAR: Store & Vehicle Stock Ledgers, Openings, Manual & QR Purchases, Trips, Collections, Returns, Pending & FIFO Logs, Transfers, Exchanges, Complaints/Quarantine, Night Closings, QR Cylinder Registry & Test Scan Logs.",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFDCFCE7)
                        ) {
                            Text(
                                text = "WILL PRESERVE: Product Master & Categories, All User Accounts & PINs, Vehicles, Operating Mode Setting, Firebase Config, QR Scanner & Monotonic QR Serial Counter.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF14532D),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    2 -> {
                        Text(
                            text = "Enter your 4-digit Admin PIN to authorize Testing Data Reset:",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = {
                                if (it.length <= 8) {
                                    pinInput = it
                                    errorMsg = null
                                }
                            },
                            label = { Text("Admin PIN") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            isError = errorMsg != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_admin_pin_input")
                        )
                    }

                    3 -> {
                        Text(
                            text = "Confirm that a pre-reset snapshot should be archived and type RESET (all caps) below:",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = acknowledgedCheck,
                                onCheckedChange = {
                                    acknowledgedCheck = it
                                    errorMsg = null
                                },
                                modifier = Modifier.testTag("reset_acknowledge_checkbox")
                            )
                            Text(
                                text = "I understand all test stock & transactions in Manual & QR ledgers will be reset.",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        OutlinedTextField(
                            value = typedPhrase,
                            onValueChange = {
                                typedPhrase = it.uppercase(Locale.US)
                                errorMsg = null
                            },
                            label = { Text("Type RESET") },
                            placeholder = { Text("RESET") },
                            singleLine = true,
                            isError = errorMsg != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_phrase_input")
                        )
                    }

                    4 -> {
                        Text(
                            text = "Ready to create pre-reset snapshot backup, verify Product Master + Admin integrity, and atomically reset testing data.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Press CONFIRM RESET below to begin production operations.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    5 -> {
                        Text(
                            text = successMsg ?: TestingDataResetCoordinator.SUCCESS_MESSAGE,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D),
                            modifier = Modifier.testTag("reset_success_message")
                        )
                    }
                }

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("reset_error_message")
                    )
                }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step in 1..4 && !busy) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp).testTag("reset_cancel_btn")
                        ) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                    }
                    when (step) {
                        1 -> Button(
                            onClick = { step = 2 },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp).testTag("reset_step1_next_btn")
                        ) { Text("Continue", fontWeight = FontWeight.Bold) }

                        2 -> Button(
                            enabled = !busy && pinInput.isNotBlank(),
                            onClick = {
                                busy = true
                                errorMsg = null
                                scope.launch {
                                    val res = onVerifyAdminPin(pinInput)
                                    busy = false
                                    if (res is OperationResult.Success) {
                                        step = 3
                                    } else {
                                        errorMsg = when (res) {
                                            is OperationResult.ValidationError -> res.message
                                            is OperationResult.InsufficientStock -> res.message
                                            else -> "Invalid Admin PIN."
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.height(48.dp).testTag("reset_step2_verify_pin_btn")
                        ) { Text(if (busy) "Verifying..." else "Verify PIN", fontWeight = FontWeight.Bold) }

                        3 -> Button(
                            enabled = acknowledgedCheck && typedPhrase.trim() == TestingDataResetCoordinator.REQUIRED_RESET_PHRASE,
                            onClick = {
                                errorMsg = null
                                step = 4
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp).testTag("reset_step3_next_btn")
                        ) { Text("Proceed to Final Confirm", fontWeight = FontWeight.Bold) }

                        4 -> Button(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                errorMsg = null
                                onExecuteReset(pinInput, typedPhrase, true) { res ->
                                    busy = false
                                    if (res is OperationResult.Success) {
                                        successMsg = res.message
                                        step = 5
                                    } else {
                                        errorMsg = when (res) {
                                            is OperationResult.ValidationError -> res.message
                                            is OperationResult.InsufficientStock -> res.message
                                            else -> "Testing reset failed safely."
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.height(48.dp).testTag("reset_step4_confirm_btn")
                        ) { Text(if (busy) "Resetting..." else "CONFIRM RESET", fontWeight = FontWeight.ExtraBold) }

                        else -> Button(
                            onClick = onDismiss,
                            modifier = Modifier.height(48.dp).testTag("reset_done_btn")
                        ) { Text("Done", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
