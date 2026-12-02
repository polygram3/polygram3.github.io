package com.safarsaathi.rides.m01

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.components.InlineNotice
import com.safarsaathi.rides.ui.theme.Border
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.SoftTeal
import com.safarsaathi.rides.ui.theme.Teal
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun PassengerDemoHome(state: M01UiState, model: M01ViewModel) {
    val activity = LocalActivity.current ?: return
    val driverDescription = stringResource(when (driverEntryAction(state.driverAccess?.status ?: state.account?.driverStatus)) {
        DriverEntryAction.Switch -> R.string.switch_driver
        DriverEntryAction.Apply -> R.string.apply_to_drive
        DriverEntryAction.Continue -> R.string.continue_application
        DriverEntryAction.Status -> R.string.view_application_status
    })
    Column(Modifier.fillMaxWidth().background(Color(0xFFE9F0EB))) {
        Column(Modifier.fillMaxWidth().height(145.dp).background(Teal)
            .padding(start = 24.dp, end = 24.dp, top = 38.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("SafarSaathi", color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                TextButton(onClick = model::openSettings) {
                    Text(stringResource(R.string.settings), color = Color.White.copy(alpha = 0.82f))
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.nearby_erickshaws), color = Color.White,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(365.dp).background(Color(0xFFE9F0EB))) {
            val width = maxWidth
            // A quiet map illustration preserves the P01 layout without implying live drivers.
            Box(Modifier.offset(x = width * 0.25f).width(14.dp).height(365.dp).background(Color.White))
            Box(Modifier.offset(x = width * 0.58f).width(12.dp).height(365.dp).background(Color.White))
            Box(Modifier.offset(y = 120.dp).fillMaxWidth().height(14.dp).background(Color.White))
            Box(Modifier.offset(y = 235.dp).fillMaxWidth().height(12.dp).background(Color.White))
            Box(Modifier.offset(x = width * 0.7f, y = 145.dp).width(width * 0.24f).height(68.dp)
                .background(Color(0xFFDCE8DF), RoundedCornerShape(18.dp)))
            Text(stringResource(R.string.demo_map_label), modifier = Modifier.align(Alignment.Center)
                .background(Color.White.copy(alpha = 0.88f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp), color = Teal,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp)) {
                Text(stringResource(R.string.pickup_not_selected),
                    modifier = Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 15.dp), color = Ink,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeChip(stringResource(R.string.carpool_coming), Modifier.weight(1f))
                    HomeChip(stringResource(R.string.my_rides_coming), Modifier.weight(1f))
                    TextButton(onClick = model::openRole,
                        modifier = Modifier.weight(1f).background(Color.White, RoundedCornerShape(18.dp))
                            .semantics { contentDescription = driverDescription }) {
                        Text(stringResource(R.string.driver_short), color = Teal,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .padding(horizontal = 24.dp, vertical = 22.dp)) {
            if (state.notice != null) {
                Text(state.notice, color = Teal, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
            }
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp)
                .background(Border, RoundedCornerShape(2.dp)))
            Spacer(Modifier.height(15.dp))
            Text(stringResource(R.string.passenger_demo_label), color = Teal,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.passenger_demo_title), color = Ink,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.passenger_demo_detail), color = Color(0xFF607773),
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(stringResource(R.string.pickup_label), color = Color(0xFF607773),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(stringResource(R.string.pickup_not_selected), color = Ink,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.destination_label), color = Color(0xFF607773),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(stringResource(R.string.destination_not_selected), color = Ink,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            PrimaryAction(stringResource(R.string.choose_pickup), enabled = false, containerColor = Teal) {}
            TextButton(onClick = { model.openPermissions(activity, PermissionPurpose.PassengerLocation) }) {
                Text(stringResource(R.string.check_location_access), color = Teal)
            }
            if (state.account?.accessStatus != "active") {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.new_work_unavailable), color = Color(0xFFAD6500))
            }
        }
    }
}

@Composable
private fun HomeChip(label: String, modifier: Modifier = Modifier) {
    Box(modifier.background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
        .height(48.dp).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Color(0xFF607773), fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun DriverDemoHome(state: M01UiState, model: M01ViewModel) {
    val activity = LocalActivity.current ?: return
    val work = state.work
    val shift = work?.shift
    val onDuty = shift?.status == "onDuty"
    val eligible = if (onDuty) work.newWorkAvailable else work?.canStartDuty == true
    val selectedVehicle = work?.eligibleVehicles?.firstOrNull {
        it.vehicleId == (shift?.vehicleId ?: state.selectedDutyVehicleId)
    }
    LaunchedEffect(shift?.shiftId, shift?.status) {
        if (onDuty) {
            model.ensurePresenceService(activity)
            while (true) {
                delay(15_000)
                model.refreshWorkState()
            }
        }
    }
    LaunchedEffect(shift?.shiftId, shift?.status) {
        while (onDuty) {
            model.refreshIncomingRides()
            delay(5_000)
        }
    }
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        DriverHeader(stringResource(R.string.driver_dashboard), model::back)
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            if (state.notice != null) {
                InlineNotice(state.notice)
                Spacer(Modifier.height(12.dp))
            }
            if (state.error != null) {
                InlineNotice(state.error, error = true)
                Spacer(Modifier.height(12.dp))
            }
            Box(Modifier.fillMaxWidth().height(172.dp)
                .background(SoftTeal, RoundedCornerShape(22.dp))) {
                Image(painterResource(R.drawable.choose_driver_auto), contentDescription = null,
                    modifier = Modifier.align(Alignment.BottomEnd).size(142.dp))
                Column(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.65f)
                    .padding(start = 18.dp)) {
                    Text(stringResource(when {
                        onDuty -> R.string.on_duty
                        shift?.status == "break" -> R.string.on_break
                        else -> R.string.off_duty
                    }), color = Teal,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(when {
                        work == null -> R.string.duty_loading
                        onDuty && eligible -> R.string.duty_eligible_title
                        onDuty -> R.string.duty_unavailable_title
                        shift?.status == "break" -> R.string.duty_break_title
                        eligible -> R.string.duty_eligible_title
                        else -> R.string.pass_needed
                    }), color = Ink, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(if (onDuty) {
                        if (eligible) R.string.duty_live_detail else R.string.duty_unavailable_detail
                    } else if (work == null) R.string.driver_work_checking
                    else if (shift?.status == "break") R.string.duty_break_detail
                    else if (eligible) R.string.duty_ready_detail
                    else R.string.duty_pass_needed), color = DriverMuted,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryAction(stringResource(R.string.manage_duty), enabled = work != null && !state.busy,
                containerColor = Teal, onClick = model::openDriverDuty)
            Spacer(Modifier.height(22.dp))
            DriverSectionTitle(stringResource(R.string.driver_status_heading))
            Spacer(Modifier.height(10.dp))
            DriverSurface(Modifier.fillMaxWidth()) {
                Column {
                    DriverStatusLine(R.drawable.ic_driver_person,
                        stringResource(R.string.driver_approval),
                        stringResource(if (work == null) R.string.duty_loading
                            else if (work.personReady) R.string.approved_badge
                            else R.string.review_badge))
                    DriverDivider()
                    DriverStatusLine(R.drawable.ic_driver_vehicle,
                        stringResource(R.string.vehicle_label),
                        selectedVehicle?.registrationNumber
                            ?: state.driverAccess?.registrationNumber
                            ?: stringResource(R.string.no_vehicle_selected))
                    DriverDivider()
                    DriverStatusLine(R.drawable.ic_driver_pass,
                        stringResource(R.string.driver_pass_row),
                        stringResource(if (work == null) R.string.duty_loading
                            else if (work.pass?.active == true) R.string.pass_active
                            else R.string.pass_needed), model::openDriverPass)
                }
            }
            if (work?.shift?.activeRequestId != null || work?.shift?.activeBookingId != null ||
                state.ride.incoming.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                DriverSurface(Modifier.fillMaxWidth()) {
                    Column {
                        if (work?.shift?.activeRequestId != null) {
                            Text(stringResource(R.string.m05_request_accepted), color = Ink,
                                style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = model::openActiveRideRequest) {
                                Text(stringResource(R.string.m05_view_request), color = Teal)
                            }
                        }
                        if (work?.shift?.activeBookingId != null) {
                            Text(stringResource(R.string.m06_booked), color = Ink,
                                style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = model::openAssignedRide) {
                                Text(stringResource(R.string.m06_resume_booking), color = Teal)
                            }
                        }
                        if (state.booking.booking?.status == "completed" &&
                            state.booking.booking?.receiptStatus == "outstanding") {
                            Text(stringResource(R.string.m07_payment_outstanding), color = Ink,
                                style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = model::openOutstandingRideReceipt) {
                                Text(stringResource(R.string.m07_open_receipt), color = Teal)
                            }
                        }
                        if (state.ride.incoming.isNotEmpty()) {
                            Text(stringResource(R.string.m05_incoming_count, state.ride.incoming.size),
                                color = Ink, style = MaterialTheme.typography.titleMedium)
                        }
                        state.ride.incoming.forEachIndexed { index, request ->
                            TextButton(onClick = { model.openIncomingRide(request.requestId) }) {
                                Text("${stringResource(R.string.m05_view_request)} ${index + 1}", color = Teal)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            DriverSectionTitle(stringResource(R.string.quick_actions))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DriverQuickAction(R.drawable.ic_document_description,
                    stringResource(R.string.driver_documents_title), Modifier.weight(1f), model::openDocuments)
                DriverQuickAction(R.drawable.ic_location_permission,
                    stringResource(R.string.check_gps_readiness), Modifier.weight(1f)) {
                    model.openPermissions(activity, PermissionPurpose.DriverGps)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DriverQuickAction(R.drawable.ic_driver_settings,
                    stringResource(R.string.settings), Modifier.weight(1f), model::openSettings)
                DriverQuickAction(R.drawable.ic_driver_exit,
                    stringResource(R.string.return_passenger), Modifier.weight(1f), model::returnPassenger)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
