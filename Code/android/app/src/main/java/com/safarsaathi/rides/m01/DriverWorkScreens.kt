package com.safarsaathi.rides.m01

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.InlineNotice
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.theme.Border
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.SoftTeal
import com.safarsaathi.rides.ui.theme.Teal
import java.text.DateFormat
import java.util.Date

private fun time(value: Long): String = if (value <= 0) "—" else
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(value))

@Composable
fun DriverPassScreen(state: M01UiState, model: M01ViewModel) {
    val work = state.work
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        DriverHeader(stringResource(R.string.driver_pass_row), model::back)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.driver_pass_title), color = Ink,
                style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.driver_pass_shared), color = DriverMuted,
                style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth().background(SoftTeal, RoundedCornerShape(22.dp))
                .padding(20.dp)) {
                Text(stringResource(if (work?.policyMode == "paid") R.string.paid_mode else R.string.free_mode),
                    modifier = Modifier.background(Color(0xFFBDEEDC), RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    color = Ink, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(14.dp))
                Text(stringResource(when {
                    work == null -> R.string.duty_loading
                    work.pass?.active == true -> R.string.pass_ready
                    work.policyMode == "paid" -> R.string.pass_paid_unavailable
                    else -> R.string.pass_get_free
                }), color = Ink, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(if (work?.pass?.active == true)
                    stringResource(R.string.pass_valid_until, time(work.pass.expiresAt))
                    else stringResource(R.string.duty_pass_needed), color = DriverMuted,
                    style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(18.dp))
            DriverSurface(Modifier.fillMaxWidth()) {
                Column {
                    DriverSectionTitle(stringResource(R.string.pass_how_it_works))
                    Spacer(Modifier.height(6.dp))
                    DriverInfoRow(R.drawable.ic_schedule_rounded,
                        stringResource(R.string.pass_duration_title),
                        stringResource(R.string.pass_duration_detail))
                    DriverDivider()
                    DriverInfoRow(R.drawable.ic_schedule_rounded,
                        stringResource(R.string.duty_clock_title),
                        stringResource(R.string.duty_clock_detail))
                }
            }
            if (state.error != null) {
                Spacer(Modifier.height(14.dp))
                InlineNotice(state.error, error = true)
            }
            if (work == null || state.busy) {
                Spacer(Modifier.height(14.dp))
                CircularProgressIndicator(color = Teal)
            }
            Spacer(Modifier.height(24.dp))
            PrimaryAction(stringResource(R.string.choose_vehicle_and_duty),
                enabled = !state.busy && work?.pass?.active == true,
                containerColor = Teal, onClick = model::openDriverDuty)
            if (work?.policyMode == "free" && work.pass?.active != true) {
                TextButton(onClick = model::issueFreePass,
                    enabled = !state.busy && work.personReady && work.eligibleVehicles.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.obtain_free_pass), color = Teal)
                }
            }
            TextButton(onClick = model::back, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.return_to_dashboard), color = Teal)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun DriverDutyScreen(state: M01UiState, model: M01ViewModel, activity: Activity) {
    val work = state.work
    val approved = work?.eligibleVehicles.orEmpty().filter { it.type == "eRickshaw" }
    val shift = work?.shift
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        DriverHeader(stringResource(R.string.manage_duty), model::back)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.duty_choose_vehicle), color = Ink,
                style = MaterialTheme.typography.headlineMedium)
            Text(stringResource(R.string.duty_choose_detail), color = DriverMuted,
                style = MaterialTheme.typography.bodyMedium)
            if (state.error != null) InlineNotice(state.error, error = true)
            if (work == null) InlineNotice(stringResource(R.string.duty_loading))
            else {
                DriverSurface(Modifier.fillMaxWidth()) {
                    Column {
                        DriverInfoRow(R.drawable.ic_driver_pass,
                            stringResource(R.string.driver_pass_row),
                            stringResource(if (work.pass?.active == true) R.string.duty_pass_ready
                                else R.string.duty_pass_needed))
                        if (shift != null && shift.status != "ended") {
                            DriverDivider()
                            DriverInfoRow(R.drawable.ic_schedule_rounded,
                                stringResource(if (shift.status == "onDuty") R.string.on_duty else R.string.on_break),
                                stringResource(R.string.shift_ends_at, time(shift.endsAt)))
                        }
                    }
                }
                if (shift?.status == "onDuty" && !work.newWorkAvailable)
                    InlineNotice(stringResource(R.string.duty_unavailable_detail), error = true)
                DriverSectionTitle(stringResource(R.string.approved_erickshaws))
                if (approved.isEmpty()) InlineNotice(stringResource(R.string.no_approved_erickshaw))
                approved.forEach { vehicle ->
                    val selected = state.selectedDutyVehicleId == vehicle.vehicleId
                    Row(Modifier.fillMaxWidth()
                        .border(1.dp, if (selected) Teal else Border, RoundedCornerShape(16.dp))
                        .background(if (selected) SoftTeal else Color.White, RoundedCornerShape(16.dp))
                        .clickable(enabled = shift?.status != "onDuty") { model.selectDutyVehicle(vehicle.vehicleId) }
                        .padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(vehicle.registrationNumber, color = Ink,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                        Text(if (selected) "●" else "○", color = Teal)
                    }
                }
                Text(stringResource(R.string.duty_gps_note), color = DriverMuted,
                    style = MaterialTheme.typography.bodySmall)
                if (PermissionGate.readiness(activity, PermissionPurpose.Notifications) != PermissionReadiness.Ready) {
                    InlineNotice(stringResource(R.string.m05_alert_permission_note))
                    TextButton(onClick = { model.openPermissions(activity, PermissionPurpose.Notifications) }) {
                        Text(stringResource(R.string.m05_enable_alerts), color = Teal)
                    }
                }
                when (shift?.status) {
                    "onDuty" -> PrimaryAction(stringResource(R.string.go_on_break), enabled = !state.busy,
                        containerColor = Teal) { model.takeDutyBreak() }
                    "break" -> {
                        PrimaryAction(stringResource(R.string.resume_duty),
                            enabled = !state.busy && work.pass?.active == true,
                            containerColor = Teal) { model.startDuty(activity) }
                        TextButton(onClick = model::endDutyShift, enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.end_shift), color = Teal)
                        }
                    }
                    else -> PrimaryAction(stringResource(R.string.go_on_duty),
                        enabled = !state.busy && work.pass?.active == true &&
                            state.selectedDutyVehicleId != null && work.personReady,
                        containerColor = Teal) { model.startDuty(activity) }
                }
                if (work.pass?.active != true) TextButton(onClick = model::openDriverPass,
                    modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.view_pass), color = Teal)
                }
            }
            TextButton(onClick = model::back, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.return_to_dashboard), color = Teal)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
