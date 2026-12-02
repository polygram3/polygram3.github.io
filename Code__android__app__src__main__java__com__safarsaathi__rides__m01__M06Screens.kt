package com.safarsaathi.rides.m01

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.theme.Border
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.SoftTeal
import com.safarsaathi.rides.ui.theme.Teal
import kotlinx.coroutines.delay

@Composable
internal fun M06Hero(label: String, title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().background(Teal).padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = SoftTeal, style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
        Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text(subtitle, color = SoftTeal, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun M06Card(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp))
        .padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun M06Notice(text: String) {
    Text(text, color = Ink, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth().background(SoftTeal, RoundedCornerShape(12.dp))
            .padding(16.dp))
}

@Composable
fun ColumnScope.M06FareScreen(state: M01UiState, model: M01ViewModel, driver: Boolean) {
    val fare = state.fare
    val agreement = fare.agreement
    val context = LocalContext.current
    var showCancel by remember { mutableStateOf(false) }
    var showCounterOffer by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf<String?>(null) }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) model.startPrivateCall()
    }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(agreement?.requestId) {
        while (agreement != null) {
            delay(3_000)
            model.refreshFareAgreement()
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(agreement?.deadline) {
        while (agreement?.deadline != null) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }
    M06Hero(
        label = stringResource(if (driver) R.string.m06_driver_label else R.string.m06_passenger_label),
        title = stringResource(if (driver) R.string.m06_driver_title else R.string.m06_passenger_title),
        subtitle = stringResource(if (driver) R.string.m06_driver_subtitle else R.string.m06_passenger_subtitle),
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (fare.loading && agreement == null) CircularProgressIndicator()
        state.error?.let { M06Notice(it) }
        agreement?.let { current ->
            val active = current.status == "accepted"
            val remaining = current.deadline?.let { maxOf(0, (it - now + 999) / 1_000) }
            val canAct = active && (current.deadline == null || current.deadline > now)
            if (active && remaining != null) {
                Text(stringResource(R.string.m06_time_badge, remaining / 60, remaining % 60),
                    color = Teal, fontWeight = FontWeight.Bold,
                    modifier = Modifier.background(SoftTeal, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp))
            }
            val statusText = when {
                current.status == "booked" -> stringResource(R.string.m06_booked)
                current.status == "expired" -> stringResource(R.string.m06_expired)
                current.status == "cancelled" -> stringResource(R.string.m06_cancelled)
                current.callStatus == "missed" -> stringResource(R.string.m06_missed_call)
                current.callStatus == "declined" -> stringResource(R.string.m06_declined_call)
                current.callStatus == "active" -> stringResource(R.string.m06_call_extends)
                current.callStatus == "ringing" -> stringResource(R.string.m06_phase_ringing)
                else -> null
            }
            statusText?.let { M06Notice(it) }
            M06Card {
                Text(if (driver) current.passengerName ?: stringResource(R.string.m06_passenger)
                    else current.vehicleRegistration ?: stringResource(R.string.m06_driver),
                    style = MaterialTheme.typography.titleMedium, color = Ink,
                    fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.m06_private_ride),
                    color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodyMedium)
            }
            if (driver && active) {
                Text(stringResource(R.string.m06_fare_input),
                    color = Ink, style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(value = fare.fareInput, onValueChange = model::changeFareInput,
                    enabled = canAct && !state.busy && !fare.fareActionPending,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ink, unfocusedTextColor = Ink,
                        focusedBorderColor = Teal, unfocusedBorderColor = Border,
                        cursorColor = Teal),
                    prefix = { Text("₹") })
            }
            if (current.offerVersion > 0 && current.offerAmountMinor != null) {
                M06Card {
                    Text(stringResource(if (current.offerProposerId == current.passengerId)
                        R.string.m06_counter_revision else R.string.m06_current_revision,
                        current.offerVersion), color = Teal, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium)
                    Text("₹${current.offerAmountMinor / 100}", color = Ink,
                        style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(if (!driver && current.offerProposerId == current.passengerId)
                        R.string.m06_waiting_counter else R.string.m06_latest_only),
                        color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            } else if (active) M06Notice(stringResource(R.string.m06_waiting_first_offer))
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                TextButton(onClick = { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text(stringResource(R.string.m06_enable_call_alerts), color = Teal)
                }
            }
            if (active || current.status == "booked") {
                TextButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED) model.startPrivateCall()
                    else microphone.launch(Manifest.permission.RECORD_AUDIO)
                }, enabled = !state.busy && fare.callPhase !in setOf("ringing", "connected")) {
                    Text(stringResource(if (current.callStatus == "ringing" &&
                        current.initiatedBy != (if (driver) current.driverId else current.passengerId))
                        R.string.m06_answer_call else R.string.m06_call_privately), color = Teal)
                }
            }
            if (fare.callPhase in setOf("ringing", "connected")) {
                TextButton(onClick = model::showCurrentCall) {
                    Text(stringResource(R.string.m06_return_to_call), color = Teal)
                }
            }
            if (!driver && canAct && current.offerVersion > 0) {
                TextButton(onClick = { showCounterOffer = true }, enabled = !state.busy) {
                    Text(stringResource(R.string.m06_suggest_fare), color = Teal)
                }
            }
            val canAccept = canAct && current.offerVersion > 0 &&
                current.offerAmountMinor != null && current.offerProposerId ==
                (if (driver) current.passengerId else current.driverId)
            if (canAccept) {
                PrimaryAction(
                    text = if (fare.acceptancePending) stringResource(R.string.m06_check_original_action)
                        else stringResource(R.string.m06_accept_current,
                            current.offerAmountMinor!! / 100, current.offerVersion),
                    enabled = !state.busy,
                    containerColor = Teal,
                    onClick = { model.acceptCurrentFare(current.requestId, current.offerVersion) })
            }
            if (driver && canAct) {
                val actionText = stringResource(if (fare.fareActionPending) R.string.m06_retry_original_offer
                    else if (current.offerVersion > 0) R.string.m06_revise_fare else R.string.m06_send_fare)
                if (canAccept) {
                    TextButton(onClick = model::submitFare,
                        enabled = !state.busy && fare.fareInput.isNotEmpty()) {
                        Text(actionText, color = Teal)
                    }
                } else {
                    PrimaryAction(actionText, enabled = !state.busy && fare.fareInput.isNotEmpty(),
                        containerColor = Teal,
                        onClick = model::submitFare)
                }
            }
            if (current.callStatus == "ringing" && current.callSessionId != null &&
                current.initiatedBy != (if (driver) current.driverId else current.passengerId)) {
                TextButton(onClick = model::declineIncomingCall) {
                    Text(stringResource(R.string.m06_decline_call), color = Teal)
                }
            }
            if (active) {
                TextButton(onClick = { showCancel = true }, enabled = !state.busy &&
                    !fare.acceptancePending && !fare.fareActionPending) {
                    Text(stringResource(R.string.m05_cancel_request),
                        color = Ink)
                }
            }
            if (current.status in setOf("expired", "cancelled")) {
                TextButton(onClick = model::exitExpiredFare) {
                    Text(stringResource(R.string.m06_return_home), color = Teal)
                }
            }
        }
    }
    if (showCounterOffer) {
        AlertDialog(onDismissRequest = { showCounterOffer = false },
            title = { Text(stringResource(R.string.m06_counter_title)) },
            text = { OutlinedTextField(value = fare.fareInput, onValueChange = model::changeFareInput,
                label = { Text(stringResource(R.string.m06_fare_input)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, prefix = { Text("₹") }) },
            confirmButton = { TextButton(onClick = {
                model.submitFare()
                showCounterOffer = false
            }, enabled = fare.fareInput.isNotEmpty() && !state.busy) {
                Text(stringResource(R.string.m06_send_counter))
            } },
            dismissButton = { TextButton(onClick = { showCounterOffer = false }) {
                Text(stringResource(R.string.back))
            } })
    }
    if (showCancel) {
        val reasons = listOf(
            "changeOfPlans" to R.string.m06_reason_change,
            "cannotReach" to R.string.m06_reason_reach,
            "safetyConcern" to R.string.m06_reason_safety,
            "other" to R.string.m06_reason_other,
        )
        AlertDialog(onDismissRequest = { showCancel = false },
            title = { Text(stringResource(R.string.m06_cancel_title)) },
            text = {
                Column {
                    reasons.forEach { (code, label) ->
                        Row(Modifier.fillMaxWidth().clickable { cancelReason = code },
                            horizontalArrangement = Arrangement.Start) {
                            RadioButton(selected = cancelReason == code,
                                onClick = { cancelReason = code })
                            Text(stringResource(label), modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                cancelReason?.let(model::cancelFare)
                showCancel = false
            }, enabled = cancelReason != null) { Text(stringResource(R.string.m06_confirm_cancel)) } },
            dismissButton = { TextButton(onClick = { showCancel = false }) {
                Text(stringResource(R.string.back))
            } })
    }
}

@Composable
fun ColumnScope.M06CallScreen(state: M01UiState, model: M01ViewModel) {
    val fare = state.fare
    val agreement = fare.agreement
    LaunchedEffect(agreement?.requestId) {
        while (agreement != null) {
            delay(3_000)
            model.refreshFareAgreement()
        }
    }
    M06Hero(stringResource(R.string.m06_call_label),
        if (fare.isDriver) agreement?.passengerName ?: stringResource(R.string.m06_passenger)
        else agreement?.vehicleRegistration ?: stringResource(R.string.m06_driver),
        stringResource(R.string.m06_call_privacy))
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        val phase = stringResource(when (fare.callPhase) {
            "connecting" -> R.string.m06_phase_connecting
            "ringing" -> R.string.m06_phase_ringing
            "connected" -> R.string.m06_phase_connected
            "disconnected" -> R.string.m06_phase_disconnected
            "failed" -> R.string.m06_phase_failed
            else -> R.string.m06_phase_ended
        })
        M06Notice(stringResource(R.string.m06_call_status, phase))
        state.error?.let { M06Notice(it) }
        agreement?.let { current ->
            M06Card {
                Text(stringResource(R.string.m06_private_ride), color = Ink,
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.m06_audio_continues),
                    color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
            }
            if (current.offerAmountMinor != null) M06Card {
                Text(stringResource(if (current.offerProposerId == current.passengerId)
                    R.string.m06_counter_revision else R.string.m06_current_revision,
                    current.offerVersion), color = Teal, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelMedium)
                Text("₹${current.offerAmountMinor / 100}", color = Ink,
                    style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            }
        }
        if (agreement?.status == "booked") M06Notice(stringResource(R.string.m06_booked_audio))
        if (agreement?.status == "accepted" && agreement.offerVersion > 0 &&
            agreement.offerAmountMinor != null &&
            agreement.offerProposerId == (if (fare.isDriver) agreement.passengerId else agreement.driverId)) {
            PrimaryAction(if (fare.acceptancePending) stringResource(R.string.m06_check_original_action)
                else stringResource(R.string.m06_accept_current, agreement.offerAmountMinor / 100,
                    agreement.offerVersion), enabled = !state.busy, containerColor = Teal,
                onClick = { model.acceptCurrentFare(agreement.requestId, agreement.offerVersion) })
        }
        if (agreement?.status == "accepted") {
            TextButton(onClick = model::showFareDuringCall) {
                Text(stringResource(if (fare.isDriver) R.string.m06_revise_during_call
                    else R.string.m06_suggest_fare), color = Teal)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = model::toggleCallMute) {
                Text(stringResource(if (fare.muted) R.string.m06_unmute else R.string.m06_mute),
                    color = Teal)
            }
            TextButton(onClick = model::endPrivateCall) {
                Text(stringResource(R.string.m06_end_call), color = Ink)
            }
        }
    }
}

@Composable
fun ColumnScope.M06AssignedScreen(state: M01UiState, model: M01ViewModel, driver: Boolean) {
    val agreement = state.fare.agreement
    val context = LocalContext.current
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) model.startPrivateCall()
    }
    M06Hero(stringResource(R.string.m06_private_ride),
        stringResource(if (driver) R.string.m06_driver_assigned else R.string.m06_passenger_assigned),
        stringResource(R.string.m06_booked))
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (agreement == null) {
            CircularProgressIndicator()
            return@Column
        }
        M06Card {
            Text(if (driver) agreement.passengerName ?: stringResource(R.string.m06_passenger)
                else agreement.vehicleRegistration ?: stringResource(R.string.m06_driver),
                color = Ink, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.m06_current_revision, agreement.offerVersion),
                color = Teal, style = MaterialTheme.typography.labelMedium)
            agreement.offerAmountMinor?.let { Text("₹${it / 100}", color = Ink,
                style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold) }
            Text(stringResource(R.string.m06_booking_reference, agreement.bookingId.orEmpty()),
                style = MaterialTheme.typography.bodySmall)
        }
        if (state.fare.callPhase in setOf("ringing", "connected")) {
            PrimaryAction(stringResource(R.string.m06_return_to_call), containerColor = Teal,
                onClick = model::showCurrentCall)
        } else {
            TextButton(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED) model.startPrivateCall()
                else microphone.launch(Manifest.permission.RECORD_AUDIO)
            }) { Text(stringResource(R.string.m06_call_privately), color = Teal) }
        }
        TextButton(onClick = model::back) {
            Text(stringResource(R.string.m06_return_home), color = Teal)
        }
    }
}
