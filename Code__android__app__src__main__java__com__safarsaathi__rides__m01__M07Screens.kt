package com.safarsaathi.rides.m01

import android.Manifest
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.Teal
import java.util.Date
import kotlinx.coroutines.delay

private val cancellationReasons = listOf(
    "changeOfPlans" to R.string.m06_reason_change,
    "cannotReach" to R.string.m06_reason_reach,
    "safetyConcern" to R.string.m06_reason_safety,
    "other" to R.string.m06_reason_other,
)

@Composable
private fun BookingSummary(booking: M07Booking) {
    M06Card {
        Text(stringResource(R.string.m07_booking_reference, booking.bookingId),
            color = Teal, style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.m07_route, booking.pickup.label(), booking.destination.label()),
            color = Ink, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
        booking.landmark?.takeIf { it.isNotBlank() }?.let {
            Text(stringResource(R.string.m07_landmark, it), color = Ink,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.m07_fare, booking.agreedFareMinor / 100),
            color = Ink, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ColumnScope.M07RideScreen(state: M01UiState, model: M01ViewModel, driver: Boolean) {
    val booking = state.booking.booking
    val context = LocalContext.current
    var mapsUnavailable by remember { mutableStateOf(false) }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) model.startPrivateCall()
    }
    LaunchedEffect(booking?.bookingId) {
        while (booking != null && model.state.booking.booking?.bookingId == booking.bookingId &&
            model.state.booking.booking?.active == true) {
            delay(5_000)
            model.refreshRideBooking()
        }
    }
    M06Hero(stringResource(R.string.m07_ride_label),
        stringResource(if (driver) R.string.m07_driver_title else R.string.m07_passenger_title),
        stringResource(R.string.m07_ride_subtitle))
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (mapsUnavailable) M06Notice(stringResource(R.string.m07_maps_unavailable))
        if (booking == null) {
            if (state.booking.loading) CircularProgressIndicator()
            else PrimaryAction(stringResource(R.string.m07_retry), onClick = model::openAssignedRide)
            return@Column
        }
        BookingSummary(booking)
        val statusText = when (booking.status) {
            "assigned" -> stringResource(R.string.m07_status_assigned)
            "arrived" -> stringResource(R.string.m07_status_arrived)
            "underway" -> stringResource(R.string.m07_status_underway)
            "completed" -> stringResource(R.string.m07_status_completed)
            else -> stringResource(R.string.m07_ride_closed)
        }
        M06Notice(statusText)
        if (booking.active) {
            Box(Modifier.fillMaxWidth().height(245.dp)) {
                val driverLocation = booking.driverLocation
                RideMap(center = driverLocation ?: booking.pickup,
                    route = booking.pickup to booking.destination,
                    drivers = if (driverLocation == null) emptyList() else listOf(NearbyDriver(
                        booking.driverId, booking.vehicleRegistration.orEmpty(),
                        booking.vehicleRegistration.orEmpty(), driverLocation, 0.0)),
                    fitRouteOnLoad = driverLocation == null)
            }
            if (!driver) {
                M06Notice(if (booking.trackingFresh) stringResource(R.string.m07_tracking_live)
                    else if (booking.driverLocationAt != null) stringResource(R.string.m07_tracking_paused)
                    else stringResource(R.string.m07_tracking_waiting))
                booking.driverLocationAt?.let { updated ->
                    Text(stringResource(R.string.m07_last_update,
                        android.text.format.DateFormat.getTimeFormat(context).format(Date(updated))),
                        color = Ink, style = MaterialTheme.typography.bodySmall)
                }
                if (booking.status == "arrived")
                    M06Notice(stringResource(R.string.m07_passenger_wait))
                if (booking.status != "underway") {
                    M06Card {
                        Text(stringResource(R.string.m07_pickup_pin), color = Ink,
                            style = MaterialTheme.typography.labelMedium)
                        Text(state.booking.pickupPin ?: stringResource(R.string.m07_pin_loading),
                            color = Teal, style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.m07_show_pin), color = Ink,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (driver && !booking.trackingFresh)
                M06Notice(stringResource(R.string.m07_driver_gps_paused))
        }
        if (driver && booking.status == "assigned") {
            PrimaryAction(stringResource(R.string.m07_open_maps_pickup), containerColor = Teal) {
                mapsUnavailable = !openMaps(context, booking.pickup)
            }
            PrimaryAction(stringResource(R.string.m07_mark_arrived), enabled = !state.busy,
                onClick = { model.actOnBooking("arrive") })
        }
        if (driver && booking.status == "arrived") {
            val waitOver = booking.arrivedAt?.let { booking.serverTime >= it + 5 * 60_000 } ?: false
            M06Notice(stringResource(if (waitOver) R.string.m07_no_show_ready else R.string.m07_wait_five))
            PrimaryAction(stringResource(R.string.m07_verify_pin), enabled = !state.busy,
                onClick = model::openDriverPin)
            TextButton(onClick = { model.actOnBooking("noShow") }, enabled = waitOver && !state.busy) {
                Text(stringResource(R.string.m07_no_show), color = Teal)
            }
        }
        if (driver && booking.status == "underway") {
            PrimaryAction(stringResource(R.string.m07_open_maps_dropoff), containerColor = Teal) {
                mapsUnavailable = !openMaps(context, booking.destination)
            }
            PrimaryAction(stringResource(R.string.m07_finish_ride), onClick = model::openDriverFinish)
        }
        if (booking.active && state.fare.agreement != null) {
            TextButton(onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED) model.startPrivateCall()
                else microphone.launch(Manifest.permission.RECORD_AUDIO)
            }, enabled = !state.busy) {
                Text(stringResource(R.string.m06_call_privately), color = Teal)
            }
        }
        if (booking.cancellable) TextButton(onClick = model::openPassengerCancel, enabled = !state.busy) {
            Text(stringResource(R.string.m07_cancel_ride), color = Teal)
        }
        if (booking.status in setOf("underway", "completed")) TextButton(onClick = model::openRideIssue) {
            Text(stringResource(R.string.m07_report_issue), color = Teal)
        }
        if (!booking.active) {
            if (booking.status == "completed") M06Notice(stringResource(if (booking.receiptStatus == "received")
                R.string.m07_payment_received else R.string.m07_payment_outstanding))
            TextButton(onClick = model::back) { Text(stringResource(R.string.m06_return_home), color = Teal) }
        }
    }
}

private fun openMaps(context: android.content.Context, point: RidePoint): Boolean {
    val uri = Uri.parse("geo:${point.lat},${point.lng}?q=${point.lat},${point.lng}")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) { false }
}

@Composable
fun ColumnScope.M07CancelScreen(state: M01UiState, model: M01ViewModel) {
    val booking = state.booking.booking
    var selected by remember(booking?.bookingId) { mutableStateOf<String?>(null) }
    M06Hero(stringResource(R.string.m07_ride_label), stringResource(R.string.m07_cancel_title),
        stringResource(R.string.m07_cancel_no_fee))
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (booking == null || !booking.cancellable) {
            M06Notice(stringResource(R.string.m07_cancel_unavailable))
            TextButton(onClick = model::back) { Text(stringResource(R.string.back)) }
            return@Column
        }
        BookingSummary(booking)
        M06Card {
            cancellationReasons.forEach { (code, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected = selected == code, onClick = { selected = code })
                    TextButton(onClick = { selected = code }) { Text(stringResource(label), color = Ink) }
                }
            }
        }
        M06Notice(stringResource(R.string.m07_cancel_no_fee))
        PrimaryAction(stringResource(R.string.m07_confirm_cancel), enabled = selected != null && !state.busy,
            onClick = { selected?.let { model.actOnBooking("cancel", reason = it) } })
        TextButton(onClick = model::back) { Text(stringResource(R.string.m07_keep_ride), color = Teal) }
    }
}

@Composable
fun ColumnScope.M07PinScreen(state: M01UiState, model: M01ViewModel) {
    val booking = state.booking.booking
    M06Hero(stringResource(R.string.m07_ride_label), stringResource(R.string.m07_pin_title),
        stringResource(R.string.m07_pin_subtitle))
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (booking != null) BookingSummary(booking)
        M06Notice(stringResource(R.string.m07_pin_online))
        OutlinedTextField(value = state.booking.pinInput, onValueChange = model::changePickupPin,
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.m07_pickup_pin)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
        PrimaryAction(stringResource(R.string.m07_verify_pin),
            enabled = booking?.cancellable == true && state.booking.pinInput.length == 4 && !state.busy,
            onClick = { model.actOnBooking("verifyPin") })
        TextButton(onClick = model::back) { Text(stringResource(R.string.m07_back_assignment), color = Teal) }
    }
}

@Composable
fun ColumnScope.M07FinishScreen(state: M01UiState, model: M01ViewModel) {
    val booking = state.booking.booking
    LaunchedEffect(booking?.bookingId) {
        while (booking != null) {
            delay(5_000)
            model.refreshRideBooking()
        }
    }
    M06Hero(stringResource(R.string.m07_ride_label), stringResource(R.string.m07_finish_title),
        stringResource(R.string.m07_fare_due))
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (state.booking.actionPending) M06Notice(stringResource(R.string.m07_pending_sync))
        state.booking.syncConflict?.let { M06Notice(it) }
        if (booking == null) { CircularProgressIndicator(); return@Column }
        BookingSummary(booking)
        if (booking.status == "underway") {
            M06Notice(stringResource(R.string.m07_fare_due))
            PrimaryAction(stringResource(R.string.m07_complete), enabled = !state.busy,
                onClick = { model.actOnBooking("complete") })
            TextButton(onClick = { model.actOnBooking("complete", takeBreak = true) },
                enabled = !state.busy) { Text(stringResource(R.string.m07_complete_break), color = Teal) }
        } else if (booking.status == "completed") {
            M06Notice(stringResource(if (booking.receiptStatus == "received")
                R.string.m07_payment_received else R.string.m07_payment_outstanding))
            if (booking.receiptStatus == "outstanding") {
                PrimaryAction(stringResource(R.string.m07_received_cash), enabled = !state.busy,
                    onClick = { model.actOnBooking("receivePayment", paymentMethod = "cash") })
                PrimaryAction(stringResource(R.string.m07_received_upi), enabled = !state.busy,
                    onClick = { model.actOnBooking("receivePayment", paymentMethod = "upi") })
            }
            TextButton(onClick = model::openRideIssue) {
                Text(stringResource(R.string.m07_report_issue), color = Teal)
            }
            TextButton(onClick = model::back) { Text(stringResource(R.string.m06_return_home), color = Teal) }
        }
    }
}

@Composable
fun ColumnScope.M07IssueScreen(state: M01UiState, model: M01ViewModel) {
    val booking = state.booking.booking
    val choices = listOf("payment" to R.string.m07_issue_payment,
        "noShow" to R.string.m07_issue_no_show,
        "conduct" to R.string.m07_issue_conduct,
        "pickupRoute" to R.string.m07_issue_route,
        "other" to R.string.m07_issue_other)
    M06Hero(stringResource(R.string.m07_ride_label), stringResource(R.string.m07_report_issue),
        stringResource(R.string.m07_issue_subtitle))
    Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        state.error?.let { M06Notice(it) }
        if (booking != null) BookingSummary(booking)
        if (state.booking.issueLoading) CircularProgressIndicator()
        else if (state.booking.issueStatus != null) {
            val status = when (state.booking.issueStatus) {
                "open" -> stringResource(R.string.m07_issue_open)
                "inReview" -> stringResource(R.string.m07_issue_review)
                else -> stringResource(R.string.m07_issue_resolved)
            }
            M06Notice(status)
            state.booking.issueResolutionNote?.let { M06Notice(it) }
        } else {
            M06Card {
                choices.forEach { (code, label) ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        RadioButton(selected = state.booking.issueCategory == code,
                            onClick = { model.changeIssueCategory(code) })
                        TextButton(onClick = { model.changeIssueCategory(code) }) {
                            Text(stringResource(label), color = Ink)
                        }
                    }
                }
            }
            OutlinedTextField(value = state.booking.issueNote, onValueChange = model::changeIssueNote,
                modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.m07_issue_note)) },
                minLines = 3, maxLines = 5)
            PrimaryAction(stringResource(R.string.m07_issue_submit),
                enabled = booking != null && state.booking.issueCategory != null && !state.busy,
                onClick = model::submitRideIssue)
        }
        TextButton(onClick = model::back) { Text(stringResource(R.string.back), color = Teal) }
    }
}
