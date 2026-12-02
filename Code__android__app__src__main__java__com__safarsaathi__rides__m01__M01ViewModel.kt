package com.safarsaathi.rides.m01

import android.app.Activity
import android.app.Application
import android.location.Location
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.functions.FirebaseFunctionsException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import com.safarsaathi.rides.R
import java.util.UUID

enum class M01Screen { Launch, Phone, Name, PassengerBoundary, PassengerComingSoon, PassengerPickup, PassengerDestination,
    PassengerDrivers, PassengerReview, PassengerRequest, PassengerFare, DriverFare, RideCall,
    PassengerAssigned, DriverAssigned, PassengerCancel, DriverPin, DriverFinish, RideIssue,
    Role, DriverApply, DriverIdentity,
    VehicleDraft, DriverStatus, Documents, DriverHome, DriverPass, DriverDuty, DriverIncoming,
    Settings, PrivacyPolicy, Recovery, Permissions }
enum class CodeIssue { Required, Invalid, Expired, RateLimited, Offline, Other }

data class M01UiState(
    val screen: M01Screen = M01Screen.Launch,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val phone: String = "",
    val code: String = "",
    val codeSent: Boolean = false,
    val codeIssue: CodeIssue? = null,
    val name: String = "",
    val language: String = "en",
    val showPreAuthLanguage: Boolean = false,
    val selectedLanguage: String = "en",
    val account: M01Account? = null,
    val driverApplication: DriverApplication? = null,
    val driverAccess: DriverAccess? = null,
    val m02Draft: M02Draft? = null,
    val work: DriverWorkState? = null,
    val ride: M05UiState = M05UiState(),
    val fare: M06UiState = M06UiState(),
    val booking: M07UiState = M07UiState(),
    val selectedDutyVehicleId: String? = null,
    val licenceExpiry: String = "",
    val vehicleType: String = "eRickshaw",
    val vehicleBrand: String = "",
    val registrationNumber: String = "",
    val ownerName: String = "",
    val rcExpiry: String = "",
    val selectedVehicleId: String? = null,
    val vehicleRenewal: Boolean = false,
    val documentsOrigin: M01Screen = M01Screen.DriverStatus,
    val uploadingKind: String? = null,
    val vehicleSaved: Boolean = false,
    val settingsOrigin: M01Screen = M01Screen.PassengerBoundary,
    val policyOrigin: M01Screen = M01Screen.Launch,
    val permissionOrigin: M01Screen = M01Screen.PassengerBoundary,
    val permissionPurpose: PermissionPurpose = PermissionPurpose.PassengerLocation,
    val permissionReadiness: PermissionReadiness = PermissionReadiness.NotAsked,
)

class M01ViewModel(application: Application, private val savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val repository = FirebaseM01Repository(application)
    private val callController = M06CallController(application)
    private var fareFetchInFlight = false
    private var callTokenExpiresAt = 0L
    private var currentCallSessionId: String? = null
    private val callHandler = Handler(Looper.getMainLooper())
    private val callHeartbeat = object : Runnable {
        override fun run() {
            if (state.fare.callPhase != "connected" || currentCallSessionId == null) return
            heartbeatPrivateCall()
            callHandler.postDelayed(this, 15_000)
        }
    }
    private fun clearM06Pending() {
        savedState.remove<String>("m06FareActionId")
        savedState.remove<Int>("m06FareAmount")
        savedState.remove<Int>("m06FareVersion")
        savedState.remove<String>("m06AcceptActionId")
        savedState.remove<Int>("m06AcceptVersion")
        savedState.remove<String>("m06CancelActionId")
        savedState.remove<String>("m06CancelReason")
        savedState.remove<String>("m06PendingRequestId")
        savedState.remove<String>("m06PendingUid")
    }

    private fun scopeM06Pending(requestId: String, uid: String) {
        if (savedState.get<String>("m06PendingRequestId") != requestId ||
            savedState.get<String>("m06PendingUid") != uid) clearM06Pending()
        savedState["m06PendingRequestId"] = requestId
        savedState["m06PendingUid"] = uid
    }
    private var nameActionId: String? = null
    private var languageActionId: String? = null
    private var driverActionId: String? = null
    private var identityActionId: String? = null
    private var vehicleActionId: String? = null
    private var submitActionId: String? = null
    private var additionalActionId: String? = null
    private var renewalActionId: String? = null
    private var passActionId: String? = null
    private var dutyActionId: String? = null
    private var breakActionId: String? = null
    private var endShiftActionId: String? = null
    private var restoreEpoch = 0
    private val pendingLink: String? get() = savedState["pendingProtectedLink"]
        ?: RecoveryStore.pendingLink(getApplication())

    private fun clearPendingLink() {
        savedState.remove<String>("pendingProtectedLink")
        RecoveryStore.clearPendingLink(getApplication())
    }
    var state by mutableStateOf(M01UiState(
        language = LanguageStore.current(application),
        showPreAuthLanguage = !repository.isSignedIn,
    ))
        private set

    /** M06 uses this only after a fresh participant-scoped getRideRequest read. */
    fun acceptedRideHandoff(): AcceptedRideHandoff? {
        val uid = repository.currentUid ?: return null
        val request = when (state.screen) {
            M01Screen.DriverIncoming, M01Screen.DriverHome -> state.ride.incomingSelected
            else -> state.ride.request
        }
        return request?.acceptedHandoffFor(uid)
    }

    fun openFareAgreement() {
        val uid = repository.currentUid ?: return
        val current = listOfNotNull(state.ride.incomingSelected, state.ride.request)
            .firstOrNull { it.status == "accepted" && (it.passengerId == uid || it.driverId == uid) }
            ?: return
        scopeM06Pending(current.requestId, uid)
        val epoch = restoreEpoch
        state = state.copy(busy = true, error = null,
            fare = if (state.fare.agreement?.requestId != current.requestId) M06UiState()
                else state.fare)
        repository.rides.get(current.requestId) { result ->
            if (epoch != restoreEpoch || repository.currentUid != uid) return@get
            result.onSuccess { request ->
                if (request.acceptedHandoffFor(uid) == null) {
                    state = state.copy(busy = false, error = text(R.string.m06_request_changed))
                    return@onSuccess
                }
                state = state.copy(busy = false, ride = if (uid == request.driverId)
                    state.ride.copy(incomingSelected = request) else state.ride.copy(request = request))
                CallPushTokens.sync(getApplication())
                loadFare(request.requestId, uid == request.driverId, navigate = true)
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    private fun loadFare(requestId: String, driver: Boolean, navigate: Boolean) {
        if (fareFetchInFlight) return
        fareFetchInFlight = true
        val epoch = restoreEpoch
        val uid = repository.currentUid
        if (navigate) state = state.copy(fare = state.fare.copy(loading = true), error = null)
        repository.fares.get(requestId) { result ->
            fareFetchInFlight = false
            if (epoch != restoreEpoch || uid != repository.currentUid ||
                state.fare.agreement?.requestId?.let { it != requestId } == true) return@get
            result.onSuccess { agreement ->
                val previous = state.fare.agreement
                val fareInput = if (driver && (previous == null || previous.offerVersion != agreement.offerVersion))
                    agreement.offerAmountMinor?.let { (it / 100).toString() } ?: state.fare.fareInput
                else state.fare.fareInput
                state = state.copy(screen = when {
                    agreement.status == "booked" && state.screen == M01Screen.RideCall -> M01Screen.RideCall
                    agreement.status == "booked" -> if (driver) M01Screen.DriverAssigned
                        else M01Screen.PassengerAssigned
                    navigate -> if (driver) M01Screen.DriverFare else M01Screen.PassengerFare
                    else -> state.screen
                }, error = if (navigate || agreement.status == "booked") null else state.error,
                    fare = state.fare.copy(agreement = agreement, isDriver = driver,
                        loading = false, fareInput = fareInput,
                        fareActionPending = savedState.get<String>("m06FareActionId") != null &&
                            agreement.offerVersion <= (savedState.get<Int>("m06FareVersion") ?: agreement.offerVersion),
                        acceptancePending = if (agreement.status == "booked") false
                            else savedState.get<String>("m06AcceptActionId") != null))
                if (agreement.status == "booked") {
                    agreement.bookingId?.let { loadRideBooking(it) }
                    savedState.remove<String>("m06AcceptActionId")
                    savedState.remove<Int>("m06AcceptVersion")
                    if (driver && previous?.status != "booked") refreshWorkState()
                }
                if (agreement.offerVersion > (previous?.offerVersion ?: 0)) {
                    savedState.remove<String>("m06FareActionId")
                    savedState.remove<Int>("m06FareAmount")
                    savedState.remove<Int>("m06FareVersion")
                }
                if (agreement.status in setOf("booked", "expired", "cancelled")) clearM06Pending()
            }.onFailure { error -> state = state.copy(fare = state.fare.copy(loading = false),
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshFareAgreement() {
        val current = state.fare.agreement ?: return
        loadFare(current.requestId, repository.currentUid == current.driverId, navigate = false)
    }

    fun openAssignedRide() {
        val driver = state.screen in setOf(M01Screen.DriverHome, M01Screen.DriverAssigned)
        val current = state.fare.agreement
        if (current?.status == "booked" && current.bookingId != null) {
            state = state.copy(screen = if (driver) M01Screen.DriverAssigned
                else M01Screen.PassengerAssigned)
            loadRideBooking(current.bookingId)
            return
        }
        val epoch = restoreEpoch
        repository.fares.mineBooking(driver) { result ->
            if (epoch != restoreEpoch) return@mineBooking
            result.onSuccess { agreement ->
                if (agreement?.status == "booked" && agreement.bookingId != null) {
                    state = state.copy(screen = if (driver) M01Screen.DriverAssigned
                        else M01Screen.PassengerAssigned,
                        fare = state.fare.copy(agreement = agreement, isDriver = driver))
                    loadRideBooking(agreement.bookingId)
                }
            }.onFailure { error -> state = state.copy(
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    private var bookingFetchInFlight = false
    private var queuedRideRetryInFlight = false

    fun loadRideBooking(bookingId: String) {
        if (bookingFetchInFlight) return
        bookingFetchInFlight = true
        val epoch = restoreEpoch
        val uid = repository.currentUid
        state = state.copy(booking = state.booking.copy(loading = state.booking.booking == null))
        repository.bookings.get(bookingId) { result ->
            bookingFetchInFlight = false
            if (epoch != restoreEpoch || uid != repository.currentUid) return@get
            result.onSuccess { booking ->
                val driver = uid == booking.driverId
                val sameBooking = state.booking.booking?.bookingId == bookingId
                state = state.copy(
                    screen = when {
                        booking.status == "underway" && driver && state.screen == M01Screen.DriverPin -> M01Screen.DriverFinish
                        booking.status in setOf("cancelled", "noShow") -> if (driver) M01Screen.DriverHome else M01Screen.PassengerBoundary
                        booking.status == "completed" && driver -> M01Screen.DriverFinish
                        booking.status == "completed" -> M01Screen.PassengerAssigned
                        else -> state.screen
                    },
                    booking = (if (sameBooking) state.booking
                        else M07UiState()).copy(booking = booking, loading = false,
                        pickupPin = if (sameBooking && booking.active && !driver) state.booking.pickupPin else null,
                        actionPending = uid != null && M07PendingStore.all(getApplication(), uid)
                            .any { it.bookingId == bookingId }),
                    error = null,
                )
                if (!driver && booking.active && state.booking.pickupPin == null) loadRidePin(bookingId)
                if (booking.status in setOf("cancelled", "noShow")) {
                    state = state.copy(notice = text(R.string.m07_ride_closed))
                    if (driver) refreshWorkState() else refreshPassengerRide()
                }
            }.onFailure { error -> state = state.copy(booking = state.booking.copy(loading = false),
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshRideBooking() {
        retryQueuedRideActions()
        state.booking.booking?.bookingId?.let(::loadRideBooking)
    }

    fun retryQueuedRideActions() {
        if (queuedRideRetryInFlight) return
        val uid = repository.currentUid ?: return
        val pending = M07PendingStore.all(getApplication(), uid).firstOrNull() ?: return
        if (state.booking.booking?.bookingId == pending.bookingId && state.booking.syncConflict != null) return
        queuedRideRetryInFlight = true
        repository.bookings.act(pending.bookingId, pending.actionId, pending.operation,
            null, null, pending.paymentMethod, pending.takeBreak) { result ->
            queuedRideRetryInFlight = false
            result.onSuccess {
                M07PendingStore.remove(getApplication(), pending)
                if (state.booking.booking?.bookingId == pending.bookingId)
                    state = state.copy(booking = state.booking.copy(syncConflict = null, actionPending = false))
                if (state.booking.booking?.bookingId == pending.bookingId) loadRideBooking(pending.bookingId)
                refreshWorkState()
                retryQueuedRideActions()
            }.onFailure { error ->
                if (error is FirebaseFunctionsException && error.code in setOf(
                        FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                        FirebaseFunctionsException.Code.NOT_FOUND,
                        FirebaseFunctionsException.Code.PERMISSION_DENIED)) {
                    state = state.copy(booking = state.booking.copy(syncConflict =
                        FirebaseM01Repository.message(getApplication(), error)))
                }
            }
        }
    }

    private fun loadRidePin(bookingId: String) {
        val epoch = restoreEpoch
        repository.bookings.pin(bookingId) { result ->
            if (epoch != restoreEpoch || state.booking.booking?.bookingId != bookingId) return@pin
            result.onSuccess { pin -> state = state.copy(booking = state.booking.copy(pickupPin = pin)) }
                .onFailure { error -> state = state.copy(error =
                    FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun openPassengerCancel() {
        if (state.booking.booking?.cancellable == true) state = state.copy(screen = M01Screen.PassengerCancel)
    }
    fun openDriverPin() {
        if (state.booking.booking?.cancellable == true) state = state.copy(screen = M01Screen.DriverPin)
    }
    fun openDriverFinish() {
        if (state.booking.booking?.status in setOf("underway", "completed"))
            state = state.copy(screen = M01Screen.DriverFinish)
    }
    fun openOutstandingRideReceipt() {
        if (state.booking.booking?.status == "completed" &&
            state.booking.booking?.receiptStatus == "outstanding") {
            state = state.copy(screen = M01Screen.DriverFinish)
            refreshRideBooking()
        }
    }
    fun changePickupPin(value: String) {
        if (value.length <= 4 && value.all(Char::isDigit))
            state = state.copy(booking = state.booking.copy(pinInput = value), error = null)
    }

    private var issueOrigin = M01Screen.PassengerAssigned
    fun openRideIssue() {
        val booking = state.booking.booking ?: return
        issueOrigin = state.screen
        state = state.copy(screen = M01Screen.RideIssue, error = null,
            booking = state.booking.copy(issueLoading = true))
        repository.bookings.issue(booking.bookingId) { result ->
            if (state.booking.booking?.bookingId != booking.bookingId) return@issue
            result.onSuccess { issue ->
                state = state.copy(booking = state.booking.copy(issueCategory = issue?.first,
                    issueStatus = issue?.second, issueResolutionNote = issue?.third,
                    issueLoading = false))
            }.onFailure { error -> state = state.copy(error =
                FirebaseM01Repository.message(getApplication(), error),
                booking = state.booking.copy(issueLoading = false)) }
        }
    }
    fun changeIssueCategory(value: String) {
        if (savedState.get<String>("m07IssueActionId") != null) return
        if (value in setOf("payment", "noShow", "conduct", "pickupRoute", "other"))
            state = state.copy(booking = state.booking.copy(issueCategory = value), error = null)
    }
    fun changeIssueNote(value: String) {
        if (savedState.get<String>("m07IssueActionId") != null) return
        if (value.length <= 500) state = state.copy(booking = state.booking.copy(issueNote = value), error = null)
    }
    fun submitRideIssue() {
        val booking = state.booking.booking ?: return
        val category = state.booking.issueCategory ?: return
        val note = state.booking.issueNote.trim()
        if (state.busy) return
        val actionId = savedState.get<String>("m07IssueActionId")
            ?: UUID.randomUUID().toString().also { savedState["m07IssueActionId"] = it }
        state = state.copy(busy = true, error = null)
        repository.bookings.createIssue(booking.bookingId, actionId, category, note) { result ->
            result.onSuccess {
                savedState.remove<String>("m07IssueActionId")
                state = state.copy(busy = false, booking = state.booking.copy(issueStatus = "open"))
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun actOnBooking(operation: String, reason: String? = null, paymentMethod: String? = null,
                     takeBreak: Boolean? = null) {
        val booking = state.booking.booking ?: return
        if (state.busy) return
        val uid = repository.currentUid ?: return
        if (uid != booking.passengerId && uid != booking.driverId) return
        val pin = if (operation == "verifyPin") state.booking.pinInput else null
        val scope = "${booking.bookingId}:$operation:${reason.orEmpty()}:${paymentMethod.orEmpty()}:${takeBreak ?: false}:$pin"
        if (savedState.get<String>("m07PendingScope") != scope) {
            savedState.remove<String>("m07ActionId")
            savedState["m07PendingScope"] = scope
        }
        val actionId = savedState.get<String>("m07ActionId")
            ?: UUID.randomUUID().toString().also { savedState["m07ActionId"] = it }
        val queued = if (operation in setOf("complete", "receivePayment"))
            M07PendingAction(uid, booking.bookingId, actionId, operation, paymentMethod, takeBreak)
        else null
        queued?.let { M07PendingStore.save(getApplication(), it) }
        state = state.copy(busy = true, error = null,
            booking = state.booking.copy(actionPending = true))
        val epoch = restoreEpoch
        repository.bookings.act(booking.bookingId, actionId, operation, reason, pin,
            paymentMethod, takeBreak) { result ->
            if (epoch != restoreEpoch || state.booking.booking?.bookingId != booking.bookingId) return@act
            result.onSuccess {
                queued?.let { M07PendingStore.remove(getApplication(), it) }
                savedState.remove<String>("m07ActionId")
                savedState.remove<String>("m07PendingScope")
                state = state.copy(busy = false, booking = state.booking.copy(actionPending = false,
                    pinInput = if (operation == "verifyPin") "" else state.booking.pinInput))
                if (operation == "cancel" || operation == "noShow") {
                    state = state.copy(screen = if (uid == booking.driverId) M01Screen.DriverHome
                        else M01Screen.PassengerBoundary, notice = text(R.string.m07_ride_closed))
                    if (uid == booking.driverId) refreshWorkState() else refreshPassengerRide()
                } else loadRideBooking(booking.bookingId)
            }.onFailure { error ->
                val definite = error is FirebaseFunctionsException && error.code in setOf(
                    FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT,
                    FirebaseFunctionsException.Code.PERMISSION_DENIED,
                    FirebaseFunctionsException.Code.NOT_FOUND)
                if (definite) {
                    queued?.let { M07PendingStore.remove(getApplication(), it) }
                    savedState.remove<String>("m07ActionId")
                    savedState.remove<String>("m07PendingScope")
                }
                state = state.copy(busy = false, booking = state.booking.copy(actionPending = !definite),
                    error = FirebaseM01Repository.message(getApplication(), error))
                if (definite) loadRideBooking(booking.bookingId)
            }
        }
    }

    fun changeFareInput(value: String) {
        if (state.fare.fareActionPending) return
        if (value.length <= 7 && value.all(Char::isDigit)) state = state.copy(
            fare = state.fare.copy(fareInput = value), error = null)
    }

    fun submitFare() {
        val agreement = state.fare.agreement ?: return
        val epoch = restoreEpoch
        if (state.busy || agreement.status != "accepted" ||
            repository.currentUid !in setOf(agreement.driverId, agreement.passengerId) ||
            repository.currentUid == agreement.passengerId && agreement.offerVersion == 0) return
        val amount = savedState.get<Int>("m06FareAmount") ?: state.fare.fareInput.toIntOrNull()
            ?.takeIf { it > 0 }?.times(100) ?: run {
                state = state.copy(error = text(R.string.m06_invalid_fare)); return
            }
        val version = savedState.get<Int>("m06FareVersion") ?: agreement.offerVersion
        val actionId = savedState.get<String>("m06FareActionId")
            ?: UUID.randomUUID().toString().also { savedState["m06FareActionId"] = it }
        savedState["m06FareAmount"] = amount
        savedState["m06FareVersion"] = version
        state = state.copy(busy = true, error = null, fare = state.fare.copy(fareActionPending = true))
        repository.fares.submit(actionId, agreement.requestId, amount, version) { result ->
            if (epoch != restoreEpoch || state.fare.agreement?.requestId != agreement.requestId) return@submit
            result.onSuccess {
                savedState.remove<String>("m06FareActionId")
                savedState.remove<Int>("m06FareAmount")
                savedState.remove<Int>("m06FareVersion")
                state = state.copy(busy = false, error = null,
                    fare = state.fare.copy(fareActionPending = false))
                refreshFareAgreement()
            }.onFailure { error ->
                if (error is FirebaseFunctionsException && error.code in setOf(
                        FirebaseFunctionsException.Code.ABORTED,
                        FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                        FirebaseFunctionsException.Code.INVALID_ARGUMENT)) {
                    savedState.remove<String>("m06FareActionId")
                    savedState.remove<Int>("m06FareAmount")
                    savedState.remove<Int>("m06FareVersion")
                    state = state.copy(fare = state.fare.copy(fareActionPending = false))
                }
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
                refreshFareAgreement()
            }
        }
    }

    fun acceptCurrentFare(requestId: String, visibleVersion: Int) {
        val agreement = state.fare.agreement ?: return
        val epoch = restoreEpoch
        if (state.busy || agreement.status != "accepted" ||
            repository.currentUid !in setOf(agreement.driverId, agreement.passengerId) ||
            repository.currentUid == agreement.offerProposerId ||
            agreement.requestId != requestId || visibleVersion < 1) return
        val version = savedState.get<Int>("m06AcceptVersion") ?: visibleVersion
        val actionId = savedState.get<String>("m06AcceptActionId")
            ?: UUID.randomUUID().toString().also { savedState["m06AcceptActionId"] = it }
        savedState["m06AcceptVersion"] = version
        state = state.copy(busy = true, error = null, fare = state.fare.copy(acceptancePending = true))
        repository.fares.accept(actionId, requestId, version) { result ->
            if (epoch != restoreEpoch || state.fare.agreement?.requestId != requestId) return@accept
            result.onSuccess {
                savedState.remove<String>("m06AcceptActionId")
                savedState.remove<Int>("m06AcceptVersion")
                state = state.copy(busy = false, error = null,
                    fare = state.fare.copy(acceptancePending = false))
                refreshFareAgreement()
            }.onFailure { error ->
                if (error is FirebaseFunctionsException && error.code in setOf(
                        FirebaseFunctionsException.Code.ABORTED,
                        FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                        FirebaseFunctionsException.Code.INVALID_ARGUMENT)) {
                    savedState.remove<String>("m06AcceptActionId")
                    savedState.remove<Int>("m06AcceptVersion")
                    state = state.copy(fare = state.fare.copy(acceptancePending = false))
                }
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
                refreshFareAgreement()
            }
        }
    }

    fun startPrivateCall() {
        val agreement = state.fare.agreement ?: return
        val epoch = restoreEpoch
        if (state.busy || state.fare.callPhase in setOf("ringing", "connected")) return
        if (!callController.prepare()) {
            state = state.copy(error = text(R.string.m06_call_failed),
                fare = state.fare.copy(callPhase = "failed"))
            return
        }
        state = state.copy(busy = true, error = null, fare = state.fare.copy(callPhase = "connecting"))
        repository.fares.token(agreement.requestId) { result ->
            if (epoch != restoreEpoch || state.fare.agreement?.requestId != agreement.requestId) {
                callController.leave()
                return@token
            }
            result.onSuccess { credentials ->
                callTokenExpiresAt = credentials.expiresAt
                currentCallSessionId = credentials.sessionId
                state = state.copy(busy = false, screen = M01Screen.RideCall)
                callController.join(credentials) { phase ->
                    if (epoch != restoreEpoch || currentCallSessionId != credentials.sessionId) return@join
                    state = state.copy(fare = state.fare.copy(callPhase = phase))
                    if (phase == "failed") {
                        state = state.copy(error = text(R.string.m06_call_failed))
                        callController.leave()
                        repository.fares.close(agreement.requestId, credentials.sessionId)
                        currentCallSessionId = null
                        callTokenExpiresAt = 0
                    }
                    callHandler.removeCallbacks(callHeartbeat)
                    if (phase == "connected") {
                        heartbeatPrivateCall()
                        callHandler.postDelayed(callHeartbeat, 15_000)
                    }
                }
            }.onFailure { error -> state = state.copy(busy = false,
                fare = state.fare.copy(callPhase = "failed"),
                error = if (error is FirebaseFunctionsException &&
                    error.code == FirebaseFunctionsException.Code.UNAVAILABLE)
                    text(R.string.m06_call_unavailable)
                else FirebaseM01Repository.message(getApplication(), error)).also {
                callController.leave()
            } }
        }
    }

    fun heartbeatPrivateCall() {
        val agreement = state.fare.agreement ?: return
        val sessionId = currentCallSessionId ?: return
        val epoch = restoreEpoch
        if (state.fare.callPhase != "connected") return
        repository.fares.heartbeat(agreement.requestId, sessionId) { result ->
            if (epoch != restoreEpoch || currentCallSessionId != sessionId) return@heartbeat
            result.onFailure { state = state.copy(error = text(R.string.m06_call_reconnecting)) }
        }
        if (callTokenExpiresAt - System.currentTimeMillis() < 60_000) {
            repository.fares.token(agreement.requestId) { result ->
                if (epoch != restoreEpoch || currentCallSessionId != sessionId) return@token
                result.onSuccess { credentials ->
                    if (credentials.sessionId != currentCallSessionId) return@onSuccess
                    callController.renew(credentials.token)
                    callTokenExpiresAt = credentials.expiresAt
                }
            }
        }
    }

    fun toggleCallMute() {
        val muted = !state.fare.muted
        callController.mute(muted)
        state = state.copy(fare = state.fare.copy(muted = muted))
    }

    fun endPrivateCall() {
        val agreement = state.fare.agreement
        callHandler.removeCallbacks(callHeartbeat)
        callController.leave()
        val sessionId = currentCallSessionId
        if (agreement != null && sessionId != null) repository.fares.close(agreement.requestId,
            sessionId) { result -> result.onFailure { error ->
            state = state.copy(error = FirebaseM01Repository.message(getApplication(), error))
        } }
        currentCallSessionId = null
        callTokenExpiresAt = 0
        state = state.copy(screen = when {
            agreement?.status == "booked" && state.fare.isDriver -> M01Screen.DriverAssigned
            agreement?.status == "booked" -> M01Screen.PassengerAssigned
            state.fare.isDriver -> M01Screen.DriverFare
            else -> M01Screen.PassengerFare
        },
            fare = state.fare.copy(callPhase = "ended", muted = false))
        refreshFareAgreement()
    }

    fun showCurrentCall() {
        if (state.fare.callPhase in setOf("ringing", "connected")) {
            state = state.copy(screen = M01Screen.RideCall)
        }
    }

    fun showFareDuringCall() {
        if (state.fare.callPhase in setOf("ringing", "connected")) {
            state = state.copy(screen = if (state.fare.isDriver) M01Screen.DriverFare
                else M01Screen.PassengerFare)
        }
    }

    fun declineIncomingCall() {
        val agreement = state.fare.agreement ?: return
        val sessionId = agreement.callSessionId ?: return
        repository.fares.close(agreement.requestId, sessionId, "declined") { result ->
            result.onSuccess { refreshFareAgreement() }
                .onFailure { error -> state = state.copy(
                    error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun cancelFare(reason: String) {
        val agreement = state.fare.agreement ?: return
        val epoch = restoreEpoch
        if (state.busy || agreement.status != "accepted") return
        val uid = repository.currentUid ?: return
        if (uid != agreement.passengerId && uid != agreement.driverId) return
        val savedReason = savedState.get<String>("m06CancelReason") ?: reason
        val actionId = savedState.get<String>("m06CancelActionId")
            ?: UUID.randomUUID().toString().also { savedState["m06CancelActionId"] = it }
        savedState["m06CancelReason"] = savedReason
        state = state.copy(busy = true, error = null)
        repository.rides.cancel(actionId, agreement.requestId, savedReason) { result ->
            if (epoch != restoreEpoch || state.fare.agreement?.requestId != agreement.requestId) return@cancel
            result.onSuccess {
                val callSessionId = currentCallSessionId
                if (callSessionId != null) {
                    callController.leave()
                    repository.fares.close(agreement.requestId, callSessionId)
                    currentCallSessionId = null
                }
                clearM06Pending()
                val driver = uid == agreement.driverId
                state = state.copy(busy = false, screen = if (driver) M01Screen.DriverHome
                    else M01Screen.PassengerBoundary, fare = M06UiState(),
                    ride = if (driver) state.ride.copy(incomingSelected = null)
                        else state.ride.copy(request = null))
                if (driver) refreshWorkState() else refreshPassengerRide()
            }.onFailure { error ->
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
                refreshFareAgreement()
            }
        }
    }

    fun exitExpiredFare() {
        if (state.fare.agreement?.status !in setOf("expired", "cancelled")) return
        state = state.copy(screen = if (state.fare.isDriver) M01Screen.DriverHome
            else M01Screen.PassengerBoundary, error = null)
        if (state.fare.isDriver) refreshWorkState() else refreshPassengerRide()
    }

    private fun text(id: Int) = LanguageStore.wrap(getApplication()).getString(id)

    private fun m02Error(error: Throwable, invalidInputMessage: Int): String {
        if (error is IllegalArgumentException) return text(invalidInputMessage)
        if (error is FirebaseFunctionsException) {
            return when (error.code) {
                FirebaseFunctionsException.Code.FAILED_PRECONDITION -> text(R.string.driver_draft_changed)
                FirebaseFunctionsException.Code.ABORTED -> text(R.string.driver_draft_changed)
                FirebaseFunctionsException.Code.INVALID_ARGUMENT -> text(invalidInputMessage)
                else -> FirebaseM01Repository.message(getApplication(), error)
            }
        }
        return FirebaseM01Repository.message(getApplication(), error)
    }

    private fun submissionError(error: Throwable): String {
        if (error is FirebaseFunctionsException) {
            val reason = (error.details as? Map<*, *>)?.get("reason") as? String
            val message = when (reason) {
                "registration_protection_unconfigured" -> R.string.vehicle_submission_config_error
                "draft_unavailable" -> R.string.driver_draft_changed
                "licence_expired" -> R.string.driver_expiry_format_error
                "vehicle_incomplete" -> R.string.vehicle_input_error
                "evidence_missing" -> R.string.submit_requirements_error
                "registration_review" -> R.string.vehicle_registration_review_error
                "relation_exists" -> R.string.vehicle_relation_exists_error
                else -> null
            }
            if (message != null) return text(message)
            if (error.message?.contains("Vehicle registration protection is not configured.") == true) {
                return text(R.string.vehicle_submission_config_error)
            }
            if (error.code == FirebaseFunctionsException.Code.FAILED_PRECONDITION) {
                return text(R.string.submit_failed_error)
            }
        }
        return m02Error(error, R.string.submit_requirements_error)
    }

    private fun dutyError(error: Throwable): String {
        if (error is FirebaseFunctionsException && error.code == FirebaseFunctionsException.Code.FAILED_PRECONDITION) {
            val message = error.message.orEmpty()
            return text(when {
                message.contains("outside enabled") -> R.string.duty_outside_area
                message.contains("in use by another") -> R.string.duty_vehicle_in_use
                message.contains("pass") -> R.string.duty_pass_needed
                else -> R.string.duty_eligibility_changed
            })
        }
        return FirebaseM01Repository.message(getApplication(), error)
    }

    init {
        if (repository.isSignedIn || pendingLink != null) restore()
    }

    fun acceptProtectedLink(raw: String) {
        val bounded = raw.take(512)
        savedState["pendingProtectedLink"] = bounded
        RecoveryStore.savePendingLink(getApplication(), bounded)
        restore()
    }

    fun restore(preferredScreen: M01Screen? = null) {
        val epoch = ++restoreEpoch
        if (!repository.isSignedIn) {
            state = state.copy(screen = if (pendingLink == null) M01Screen.Launch else M01Screen.Phone,
                busy = false, error = null, notice = null, account = null,
                driverAccess = null, m02Draft = null, work = null, showPreAuthLanguage = pendingLink == null)
            return
        }
        state = state.copy(screen = M01Screen.Recovery, busy = true, error = null, notice = null,
            account = null, driverAccess = null, m02Draft = null, work = null, showPreAuthLanguage = false)
        repository.load(state.language) { result ->
            if (epoch != restoreEpoch) return@load
            result.onSuccess { account ->
                LanguageStore.save(getApplication(), account.preferredLanguage)
                state = state.copy(
                    account = account,
                    name = account.displayName.orEmpty(),
                    selectedLanguage = account.preferredLanguage,
                    language = account.preferredLanguage,
                )
                if (account.displayName.isNullOrBlank()) {
                    state = state.copy(screen = M01Screen.Name, busy = false)
                } else {
                    if (account.accessStatus == "active") CallPushTokens.sync(getApplication())
                    resolveCurrentDestination(epoch, preferredScreen)
                }
            }.onFailure { error ->
                if (error is FirebaseFunctionsException &&
                    error.code == FirebaseFunctionsException.Code.UNAUTHENTICATED) {
                    repository.signOut()
                    state = state.copy(screen = if (pendingLink == null) M01Screen.Launch else M01Screen.Phone,
                        busy = false, account = null, error = text(R.string.sign_in_error))
                } else {
                    state = state.copy(screen = M01Screen.Recovery, busy = false,
                        error = FirebaseM01Repository.message(getApplication(), error))
                }
            }
        }
    }

    private fun resolveCurrentDestination(epoch: Int, preferredScreen: M01Screen?) {
        val target = pendingLink?.let(::parseProtectedTarget)
        if (target == ProtectedTarget.Unsupported) {
            clearPendingLink()
            state = state.copy(screen = M01Screen.PassengerBoundary, busy = false,
                notice = text(R.string.link_unavailable))
            return
        }
        if (target is ProtectedTarget.DriverApplication && target.ownerUid != repository.currentUid) {
            clearPendingLink()
            state = state.copy(screen = M01Screen.PassengerBoundary, busy = false,
                notice = text(R.string.link_not_yours))
            return
        }
        if (target is ProtectedTarget.RideRequest) {
            repository.rides.get(target.requestId) { result ->
                if (epoch != restoreEpoch) return@get
                clearPendingLink()
                result.onSuccess { rideRequest ->
                    when (repository.currentUid) {
                        rideRequest.passengerId -> {
                            state = state.copy(screen = M01Screen.PassengerRequest, busy = false,
                                ride = state.ride.copy(request = rideRequest))
                            refreshRideTowns()
                            if (rideRequest.status == "accepted") openFareAgreement()
                        }
                        rideRequest.driverId -> repository.getDriverAccess { accessResult ->
                            if (epoch != restoreEpoch) return@getDriverAccess
                            accessResult.onSuccess { access ->
                                applyDriverAccess(access)
                                state = if (access.destination == "dashboard") state.copy(
                                    screen = M01Screen.DriverIncoming, busy = false,
                                    ride = state.ride.copy(incomingSelected = rideRequest))
                                else state.copy(screen = M01Screen.PassengerBoundary, busy = false,
                                    notice = text(R.string.link_unavailable))
                                if (access.destination == "dashboard" && rideRequest.status == "accepted") {
                                    openFareAgreement()
                                }
                            }.onFailure { error -> state = state.copy(screen = M01Screen.Recovery,
                                busy = false, error = FirebaseM01Repository.message(getApplication(), error)) }
                        }
                        else -> state = state.copy(screen = M01Screen.PassengerBoundary,
                            busy = false, notice = text(R.string.link_not_yours))
                    }
                }.onFailure { state = state.copy(screen = M01Screen.PassengerBoundary,
                    busy = false, notice = text(R.string.link_unavailable)) }
            }
            return
        }
        val wantsDriver = target != null || RecoveryStore.driverMode(getApplication(), repository.currentUid) ||
            preferredScreen in driverScreens
        if (!wantsDriver) {
            state = state.copy(screen = if (preferredScreen == M01Screen.PassengerPickup)
                M01Screen.PassengerPickup else M01Screen.PassengerBoundary, busy = false)
            refreshPassengerRide()
            refreshRideTowns()
            return
        }
        repository.getDriverAccess { result ->
            if (epoch != restoreEpoch) return@getDriverAccess
            result.onSuccess { access ->
                applyDriverAccess(access)
                if (target is ProtectedTarget.DriverApplication) {
                    clearPendingLink()
                    when (applicationLinkResult(target.ownerUid, repository.currentUid,
                        access.applicationStatus)) {
                        ApplicationLinkResult.Apply -> {
                            RecoveryStore.saveMode(getApplication(), repository.currentUid, true)
                            state = state.copy(screen = M01Screen.DriverApply)
                        }
                        ApplicationLinkResult.Status -> {
                            RecoveryStore.saveMode(getApplication(), repository.currentUid, true)
                            openDriverStatus()
                        }
                        ApplicationLinkResult.Missing -> state = state.copy(
                            screen = M01Screen.PassengerBoundary, notice = text(R.string.link_unavailable))
                        ApplicationLinkResult.WrongAccount -> state = state.copy(
                            screen = M01Screen.PassengerBoundary, notice = text(R.string.link_not_yours))
                    }
                    return@onSuccess
                }
                val next = driverScreenForCurrentAccess(access.destination,
                    access.applicationStatus, preferredScreen)
                state = state.copy(screen = if (preferredScreen == M01Screen.Role) M01Screen.Role else next)
                if (next in setOf(M01Screen.DriverIdentity, M01Screen.VehicleDraft,
                        M01Screen.DriverStatus, M01Screen.DriverHome) && state.screen != M01Screen.Role) refreshM02Draft()
                if (next == M01Screen.DriverHome && state.screen != M01Screen.Role) refreshWorkState()
                if (next == M01Screen.DriverHome && state.screen != M01Screen.Role) refreshIncomingRides()
            }.onFailure { error ->
                state = state.copy(screen = M01Screen.Recovery, busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    private val driverScreens = setOf(M01Screen.Role, M01Screen.DriverApply,
        M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus,
        M01Screen.Documents, M01Screen.DriverHome, M01Screen.DriverPass, M01Screen.DriverDuty,
        M01Screen.DriverIncoming)

    fun retryRecovery() = restore()

    fun continueFromLaunch() {
        state = state.copy(screen = M01Screen.Phone, error = null)
    }

    fun setPhone(value: String) {
        val nationalNumber = if (value.startsWith("+91")) value.removePrefix("+91") else value
        state = state.copy(phone = nationalNumber.filter { it in '0'..'9' }.take(10), error = null)
    }
    fun setCode(value: String) {
        state = state.copy(code = value.filter { it in '0'..'9' }.take(6), error = null, codeIssue = null)
    }
    fun setName(value: String) {
        nameActionId = null
        state = state.copy(
            name = value,
            error = if (value.isBlank() && state.name.isNotBlank()) text(R.string.name_required_error) else null,
        )
    }

    fun choosePreAuthLanguage(activity: Activity, language: String) {
        if (language !in LanguageStore.supported) return
        LanguageStore.save(getApplication(), language)
        state = state.copy(language = language, error = null)
        activity.recreate()
    }

    fun requestCode(activity: Activity, resend: Boolean = false) {
        val nationalNumber = state.phone
        if (nationalNumber.length != 10) {
            state = state.copy(error = text(R.string.phone_format_error))
            return
        }
        val phone = "+91$nationalNumber"
        state = state.copy(busy = true, error = null, codeIssue = null)
        repository.requestCode(
            activity = activity,
            phone = phone,
            resend = resend,
            onCodeSent = { state = state.copy(busy = false, codeSent = true, code = "", codeIssue = null) },
            onVerified = { restore() },
            onError = {
                state = state.copy(
                    busy = false,
                    error = FirebaseM01Repository.message(getApplication(), it),
                    codeIssue = when (it) {
                        is FirebaseTooManyRequestsException -> CodeIssue.RateLimited
                        is FirebaseNetworkException -> CodeIssue.Offline
                        else -> CodeIssue.Other
                    },
                )
            },
        )
    }

    fun verifyCode() {
        if (state.code.isBlank()) {
            state = state.copy(error = text(R.string.code_required_error), codeIssue = CodeIssue.Required)
            return
        }
        state = state.copy(busy = true, error = null, codeIssue = null)
        repository.verifyCode(
            state.code.trim(),
            onVerified = { restore() },
            onError = {
                state = state.copy(
                    busy = false,
                    error = FirebaseM01Repository.message(getApplication(), it),
                    codeIssue = when (it) {
                        is FirebaseTooManyRequestsException -> CodeIssue.RateLimited
                        is FirebaseNetworkException -> CodeIssue.Offline
                        is FirebaseAuthInvalidCredentialsException ->
                            if (it.errorCode == "ERROR_SESSION_EXPIRED") CodeIssue.Expired else CodeIssue.Invalid
                        else -> CodeIssue.Other
                    },
                )
            },
        )
    }

    fun saveName() {
        val name = state.name.trim()
        if (name.isEmpty()) {
            state = state.copy(error = text(R.string.name_required_error))
            return
        }
        state = state.copy(busy = true, error = null)
        val actionId = nameActionId ?: UUID.randomUUID().toString().also { nameActionId = it }
        val epoch = restoreEpoch
        repository.saveName(name, actionId) { result ->
            if (epoch != restoreEpoch) return@saveName
            result.onSuccess {
                nameActionId = null
                restore()
            }.onFailure { error ->
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    fun openRole() {
        state = state.copy(screen = M01Screen.Role, busy = true, error = null)
        val epoch = restoreEpoch
        repository.getDriverAccess { result ->
            if (epoch != restoreEpoch) return@getDriverAccess
            result.onSuccess { access ->
                applyDriverAccess(access)
            }.onFailure { error ->
                state = state.copy(busy = false, error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    private fun applyDriverAccess(access: DriverAccess) {
        state = state.copy(busy = false, driverAccess = access,
            account = state.account?.copy(driverStatus = access.status),
            driverApplication = DriverApplication(access.applicationStatus, access.applicationRevision))
        if (access.destination == "dashboard" && state.account?.accessStatus == "active") {
            DriverPushTokens.sync(getApplication())
        }
    }

    fun openDriverDestination() {
        state = state.copy(busy = true, error = null)
        val epoch = restoreEpoch
        repository.getDriverAccess { result ->
            if (epoch != restoreEpoch) return@getDriverAccess
            result.onSuccess { access ->
                applyDriverAccess(access)
                RecoveryStore.saveMode(getApplication(), repository.currentUid, true)
                when (access.destination) {
                    "dashboard" -> {
                        state = state.copy(screen = M01Screen.DriverHome)
                        refreshM02Draft()
                        refreshWorkState()
                    }
                    "apply" -> openDriverApply()
                    else -> openDriverStatus()
                }
            }.onFailure { error ->
                state = state.copy(busy = false, error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    fun openDriverApply() {
        state = state.copy(screen = M01Screen.DriverApply, error = null)
    }

    fun openDriverIdentity() {
        state = state.copy(screen = M01Screen.DriverIdentity, busy = true, error = null)
        refreshM02Draft()
    }

    fun openDriverStatus() {
        state = state.copy(screen = M01Screen.DriverStatus, busy = true, error = null)
        refreshM02Draft()
    }

    fun openDocuments() {
        state = state.copy(screen = M01Screen.Documents, busy = true, error = null,
            documentsOrigin = if (state.screen == M01Screen.Documents || state.screen == M01Screen.VehicleDraft ||
                state.screen == M01Screen.DriverIdentity) state.documentsOrigin else state.screen,
            vehicleRenewal = false)
        refreshM02Draft()
    }

    fun openVehicleRenewal(vehicleId: String) {
        val vehicle = state.m02Draft?.vehicles?.find { it.vehicleId == vehicleId } ?: return
        state = state.copy(screen = M01Screen.VehicleDraft, selectedVehicleId = vehicleId,
            vehicleRenewal = true, rcExpiry = vehicle.rcExpiry.orEmpty(), error = null)
    }

    fun beginAdditionalVehicle() {
        val revision = state.m02Draft?.revision ?: return
        if (state.busy) return
        state = state.copy(busy = true, error = null)
        val id = additionalActionId ?: UUID.randomUUID().toString().also { additionalActionId = it }
        val epoch = restoreEpoch
        repository.beginAdditionalVehicle(revision, id) { result ->
            if (epoch != restoreEpoch) return@beginAdditionalVehicle
            result.onSuccess {
                additionalActionId = null
                state = state.copy(screen = M01Screen.VehicleDraft, vehicleRenewal = false,
                    selectedVehicleId = null, vehicleType = "eRickshaw", vehicleBrand = "", registrationNumber = "",
                    ownerName = "", rcExpiry = "", vehicleSaved = false)
                refreshM02Draft(preserveForm = true)
            }.onFailure { error ->
                state = state.copy(busy = false, error = m02Error(error, R.string.vehicle_input_error))
            }
        }
    }

    private fun refreshM02Draft(preserveForm: Boolean = false) {
        val epoch = restoreEpoch
        repository.getM02Draft { result ->
            if (epoch != restoreEpoch || !repository.isSignedIn) return@getM02Draft
            result.onSuccess { draft ->
                state = state.copy(
                    busy = false, m02Draft = draft,
                    licenceExpiry = if (preserveForm) state.licenceExpiry else draft.licenceExpiry.orEmpty(),
                    vehicleType = if (preserveForm) state.vehicleType else draft.vehicleType ?: "eRickshaw",
                    vehicleBrand = if (preserveForm) state.vehicleBrand else draft.vehicleBrand.orEmpty(),
                    registrationNumber = if (preserveForm) state.registrationNumber else draft.registrationNumber.orEmpty(),
                    ownerName = if (preserveForm) state.ownerName else draft.ownerName.orEmpty(),
                    rcExpiry = if (preserveForm) state.rcExpiry else draft.rcExpiry.orEmpty(),
                    vehicleSaved = if (preserveForm) state.vehicleSaved else
                        draft.vehicleType != null && draft.registrationNumber != null && draft.ownerName != null,
                    error = null,
                )
            }.onFailure { error ->
                state = state.copy(screen = if (state.m02Draft == null) M01Screen.Recovery else state.screen,
                    busy = false, error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    fun setLicenceExpiry(value: String) {
        identityActionId = null
        state = state.copy(licenceExpiry = value.take(10), error = null)
    }

    fun setVehicleType(value: String) {
        if (value in setOf("bike", "car", "eRickshaw")) {
            vehicleActionId = null
            state = state.copy(vehicleType = value, vehicleSaved = false, error = null)
        }
    }
    fun setRegistrationNumber(value: String) {
        vehicleActionId = null
        state = state.copy(registrationNumber = value.uppercase().take(16), vehicleSaved = false, error = null)
    }
    fun setVehicleBrand(value: String) {
        vehicleActionId = null
        state = state.copy(vehicleBrand = value.take(40), vehicleSaved = false, error = null)
    }
    fun setOwnerName(value: String) {
        vehicleActionId = null
        state = state.copy(ownerName = value.take(80), vehicleSaved = false, error = null)
    }
    fun setRcExpiry(value: String) {
        vehicleActionId = null
        renewalActionId = null
        state = state.copy(rcExpiry = value.take(10), vehicleSaved = false, error = null)
    }

    fun uploadEvidence(kind: String, uri: Uri) {
        if (state.busy) return
        state = state.copy(busy = true, uploadingKind = kind, error = null)
        val epoch = restoreEpoch
        val vehicleScope = if (kind in setOf("rc", "ownerAuthorization")) {
            if (state.vehicleRenewal) state.selectedVehicleId else state.m02Draft?.vehicleDraftId
        } else null
        repository.uploadEvidence(getApplication(), kind, uri, UUID.randomUUID().toString(), vehicleScope) { result ->
            if (epoch != restoreEpoch) return@uploadEvidence
            result.onSuccess {
                state = state.copy(uploadingKind = null)
                refreshM02Draft(preserveForm = true)
            }.onFailure { error ->
                state = state.copy(busy = false, uploadingKind = null,
                    error = m02Error(error, R.string.document_format_or_size_error))
            }
        }
    }

    fun saveIdentityAndContinue() {
        val revision = state.m02Draft?.revision ?: return
        val expiry = state.licenceExpiry
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(expiry)) {
            state = state.copy(error = text(R.string.driver_expiry_format_error))
            return
        }
        state = state.copy(busy = true, error = null)
        val actionId = identityActionId ?: UUID.randomUUID().toString().also { identityActionId = it }
        val epoch = restoreEpoch
        repository.saveDriverIdentity(expiry, revision, actionId) { result ->
            if (epoch != restoreEpoch) return@saveDriverIdentity
            result.onSuccess { updated ->
                identityActionId = null
                state = state.copy(busy = false,
                    screen = when (state.m02Draft?.status) {
                        "approved" -> M01Screen.Documents
                        "needsCorrection" -> M01Screen.DriverStatus
                        else -> M01Screen.VehicleDraft
                    },
                    m02Draft = state.m02Draft?.copy(revision = updated, licenceExpiry = expiry))
            }.onFailure { error ->
                state = state.copy(busy = false, error = m02Error(error, R.string.driver_expiry_format_error))
            }
        }
    }

    fun openVehicleDraft() {
        state = state.copy(screen = M01Screen.VehicleDraft, error = null)
    }

    fun saveVehicleDraft() {
        val revision = state.m02Draft?.revision ?: return
        state = state.copy(busy = true, error = null, vehicleSaved = false)
        val actionId = vehicleActionId ?: UUID.randomUUID().toString().also { vehicleActionId = it }
        val epoch = restoreEpoch
        repository.saveVehicleDraft(state.vehicleType, state.vehicleBrand, state.registrationNumber, state.ownerName, state.rcExpiry,
            revision, actionId) { result ->
            if (epoch != restoreEpoch) return@saveVehicleDraft
            result.onSuccess { updated ->
                vehicleActionId = null
                state = state.copy(busy = false, vehicleSaved = true,
                    m02Draft = state.m02Draft?.copy(revision = updated,
                        vehicleType = state.vehicleType,
                        vehicleBrand = state.vehicleBrand,
                        registrationNumber = state.registrationNumber,
                        ownerName = state.ownerName, rcExpiry = state.rcExpiry))
            }.onFailure { error ->
                state = state.copy(busy = false, error = m02Error(error, R.string.vehicle_input_error))
            }
        }
    }

    fun submitDriverApplication() {
        val revision = state.m02Draft?.revision ?: return
        state = state.copy(busy = true, error = null)
        val actionId = submitActionId ?: UUID.randomUUID().toString().also { submitActionId = it }
        val epoch = restoreEpoch
        val submit = if (state.m02Draft?.status == "approved") repository::submitAdditionalVehicle
            else repository::submitDriverApplication
        submit(revision, actionId) callback@{ result ->
            if (epoch != restoreEpoch) return@callback
            result.onSuccess { updated ->
                submitActionId = null
                state = state.copy(
                    busy = false,
                    driverApplication = DriverApplication(if (state.m02Draft?.status == "approved") "approved" else "pending", updated),
                    account = state.account?.copy(driverStatus = if (state.m02Draft?.status == "approved") "approved" else "pending"),
                )
                openDriverStatus()
            }.onFailure { error ->
                state = state.copy(busy = false, error = submissionError(error))
            }
        }
    }

    fun saveVehicleRenewal() {
        val vehicleId = state.selectedVehicleId ?: return
        val revision = state.m02Draft?.revision ?: return
        if (state.rcExpiry.isBlank()) {
            state = state.copy(error = text(R.string.rc_expiry_required))
            return
        }
        state = state.copy(busy = true, error = null)
        val id = renewalActionId ?: UUID.randomUUID().toString().also { renewalActionId = it }
        val epoch = restoreEpoch
        repository.saveVehicleRenewalExpiry(vehicleId, state.rcExpiry, revision, id) { result ->
            if (epoch != restoreEpoch) return@saveVehicleRenewalExpiry
            result.onSuccess {
                renewalActionId = null
                openDocuments()
            }.onFailure { error -> state = state.copy(busy = false,
                error = m02Error(error, R.string.rc_expiry_required)) }
        }
    }

    fun returnPassenger() {
        takeDutyBreak { finishReturnPassenger() }
    }

    private fun finishReturnPassenger() {
        RecoveryStore.saveMode(getApplication(), repository.currentUid, false)
        restore(M01Screen.PassengerBoundary)
    }

    fun refreshWorkState() {
        retryQueuedRideActions()
        val epoch = restoreEpoch
        repository.getDriverWorkState { result ->
            if (epoch != restoreEpoch) return@getDriverWorkState
            result.onSuccess { work ->
                state = state.copy(work = work,
                    selectedDutyVehicleId = state.selectedDutyVehicleId?.takeIf { selected ->
                        work.eligibleVehicles.any { it.vehicleId == selected }
                    } ?: work.eligibleVehicles.firstOrNull { it.type == "eRickshaw" }?.vehicleId)
                work.shift?.activeRequestId?.let { requestId ->
                    repository.rides.get(requestId) { current ->
                        current.onSuccess { ride -> state = state.copy(ride = state.ride.copy(incomingSelected = ride)) }
                    }
                }
                if (work.shift?.activeBookingId != null && state.screen == M01Screen.DriverHome) {
                    openAssignedRide()
                } else if (work.shift?.activeBookingId == null && state.screen == M01Screen.DriverHome) {
                    repository.bookings.mine(true) { pending ->
                        if (epoch != restoreEpoch) return@mine
                        pending.onSuccess { booking ->
                            if (booking?.status == "completed" && booking.receiptStatus == "outstanding")
                                state = state.copy(booking = state.booking.copy(booking = booking))
                        }
                    }
                }
            }.onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshRideTowns() {
        val epoch = restoreEpoch
        repository.rides.towns { result ->
            if (epoch != restoreEpoch) return@towns
            result.onSuccess { towns ->
                val selected = state.ride.selectedTownId?.takeIf { id -> towns.any { it.townId == id } }
                    ?: towns.firstOrNull()?.townId
                state = state.copy(ride = state.ride.copy(towns = towns, selectedTownId = selected))
            }.onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshPassengerRide() {
        val epoch = restoreEpoch
        repository.rides.mine { result ->
            if (epoch != restoreEpoch) return@mine
            result.onSuccess { request ->
                state = state.copy(ride = state.ride.copy(request = request),
                    screen = if (request?.status in setOf("pending", "accepted"))
                        M01Screen.PassengerRequest else state.screen)
                if (request?.status == "accepted") openFareAgreement()
                if (request == null && state.screen == M01Screen.PassengerBoundary) openAssignedRide()
            }.onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun selectRideTown(townId: String) {
        val town = state.ride.towns.firstOrNull { it.townId == townId } ?: return
        savedState.remove<String>("rideRequestActionId")
        state = state.copy(ride = state.ride.copy(selectedTownId = townId,
            pickup = town.center, pickupLabel = town.name, pickupUsesCurrentLocation = false,
            destination = null,
            destinationLabel = null, drivers = emptyList(), selectedDriver = null,
            radiusKm = 3, homeSearched = false), error = null)
        refreshHomeDrivers()
    }

    fun selectSearchedCity(city: SelectedCity) {
        if (state.ride.request?.status in setOf("pending", "accepted")) return
        val epoch = restoreEpoch
        state = state.copy(busy = true, error = null)
        repository.rides.towns { result ->
            if (epoch != restoreEpoch) return@towns
            result.onSuccess { towns ->
                val town = serviceTownForCity(towns, city.point)
                if (town == null) {
                    state = state.copy(screen = M01Screen.PassengerComingSoon, busy = false,
                        ride = state.ride.copy(towns = towns, unavailableCity = city.name))
                } else {
                    savedState.remove<String>("rideRequestActionId")
                    state = state.copy(screen = M01Screen.PassengerBoundary, busy = false,
                        ride = state.ride.copy(towns = towns, selectedTownId = town.townId,
                            unavailableCity = null, pickup = city.point, pickupLabel = city.name,
                            pickupUsesCurrentLocation = false,
                            destination = null, destinationLabel = null,
                            drivers = emptyList(), selectedDriver = null, radiusKm = 3,
                            homeSearched = false))
                    refreshHomeDrivers()
                }
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshHomeAvailability(activity: Activity) {
        if (PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) != PermissionReadiness.Ready) return
        M05Location.current(activity) { result ->
            result.onSuccess { point ->
                val previous = state.ride
                val fallback = text(R.string.m05_current_location)
                val nearbyAddress = previous.currentLocation?.let { old ->
                    val distance = FloatArray(1)
                    Location.distanceBetween(old.lat, old.lng, point.lat, point.lng, distance)
                    previous.pickupLabel?.takeIf {
                        previous.pickupUsesCurrentLocation && it != fallback && distance[0] < 50f
                    }
                }
                val ride = previous.withCurrentLocation(point, nearbyAddress ?: fallback)
                state = state.copy(ride = ride)
                if (ride.pickupUsesCurrentLocation && nearbyAddress == null)
                    lookupPickupAddress(point)
                if (state.screen == M01Screen.PassengerBoundary && ride.pickup != null && !ride.homeSearched)
                    refreshHomeDrivers()
            }.onFailure { error ->
                if (state.ride.pickup == null)
                    state = state.copy(error = error.message ?: text(R.string.generic_action_error))
            }
        }
    }

    fun refreshHomeDrivers(radiusKm: Int = 3, background: Boolean = false) {
        val pickup = state.ride.pickup ?: return
        if (state.busy) return
        val epoch = restoreEpoch
        if (!background) state = state.copy(busy = true, error = null, ride = state.ride.copy(
            radiusKm = radiusKm, drivers = emptyList(), homeSearched = false))
        repository.rides.nearby(pickup, radiusKm) { result ->
            if (epoch != restoreEpoch) return@nearby
            if (state.ride.pickup != pickup) {
                if (!background && state.screen == M01Screen.PassengerBoundary) {
                    state = state.copy(busy = false)
                    if (state.ride.pickup != null && !state.ride.homeSearched)
                        refreshHomeDrivers(radiusKm)
                }
                return@nearby
            }
            if (background && (state.screen != M01Screen.PassengerBoundary || state.busy)) return@nearby
            result.onSuccess { drivers -> state = state.copy(busy = false, error = null,
                ride = state.ride.copy(drivers = drivers, homeSearched = true)) }
                .onFailure { error -> state = state.copy(busy = false,
                    ride = state.ride.copy(drivers = emptyList(), homeSearched = true),
                    error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun openRidePickup() {
        if (state.ride.towns.isEmpty()) {
            refreshRideTowns()
            state = state.copy(error = text(R.string.m05_no_towns))
            return
        }
        val town = state.ride.towns.firstOrNull { it.townId == state.ride.selectedTownId }
            ?: state.ride.towns.first()
        state = state.copy(screen = M01Screen.PassengerPickup, error = null,
            ride = state.ride.copy(selectedTownId = town.townId,
                pickup = state.ride.pickup ?: state.ride.currentLocation,
                pickupLabel = state.ride.pickupLabel ?: state.ride.currentLocation?.let {
                    text(R.string.m05_current_location)
                }))
    }

    fun setRidePickup(point: RidePoint) {
        savedState.remove<String>("rideRequestActionId")
        state = state.copy(ride = state.ride.copy(pickup = point, pickupLabel = null,
            pickupUsesCurrentLocation = false,
            drivers = emptyList(),
            selectedDriver = null, homeSearched = false), error = null)
    }

    fun selectRidePickupPlace(place: SelectedCity) {
        setRidePickup(place.point)
        state = state.copy(ride = state.ride.copy(pickupLabel = place.name))
    }

    fun usePassengerLocation(activity: Activity) {
        if (PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) != PermissionReadiness.Ready) {
            openPermissions(activity, PermissionPurpose.PassengerLocation)
            return
        }
        state = state.copy(busy = true, error = null)
        M05Location.current(activity) { result ->
            result.onSuccess { point ->
                setRidePickup(point)
                state = state.copy(ride = state.ride.copy(currentLocation = point,
                    pickupLabel = text(R.string.m05_current_location),
                    pickupUsesCurrentLocation = true))
                lookupPickupAddress(point)
            }
                .onFailure { error -> state = state.copy(error = error.message ?: text(R.string.generic_action_error)) }
            state = state.copy(busy = false)
        }
    }

    fun setRideDestination(point: RidePoint) {
        savedState.remove<String>("rideRequestActionId")
        state = state.copy(ride = state.ride.copy(destination = point,
            destinationLabel = null, drivers = emptyList(), selectedDriver = null), error = null)
    }

    private fun lookupPickupAddress(point: RidePoint) {
        val epoch = restoreEpoch
        repository.rides.shortAddress(point, state.language) { address ->
            if (epoch != restoreEpoch || address == null || state.ride.pickup != point) return@shortAddress
            val label = state.ride.pickupLabel
            if (label == null || label == text(R.string.m05_current_location))
                state = state.copy(ride = state.ride.copy(pickupLabel = address))
        }
    }

    private fun lookupDestinationAddress(point: RidePoint) {
        val epoch = restoreEpoch
        repository.rides.shortAddress(point, state.language) { address ->
            if (epoch != restoreEpoch || address == null || state.ride.destination != point ||
                state.ride.destinationLabel != null) return@shortAddress
            state = state.copy(ride = state.ride.copy(destinationLabel = address))
        }
    }

    fun selectRideDestinationPlace(place: SelectedCity) {
        setRideDestination(place.point)
        state = state.copy(ride = state.ride.copy(destinationLabel = place.name))
    }

    fun confirmRidePickup() {
        val pickup = state.ride.pickup ?: return
        if (state.busy) return
        if (state.ride.pickupLabel == null) lookupPickupAddress(pickup)
        state = state.copy(busy = true, error = null)
        repository.rides.serviceArea(pickup) { result ->
            result.onSuccess { eligible -> state = if (eligible) state.copy(busy = false,
                screen = M01Screen.PassengerDestination) else state.copy(busy = false,
                error = text(R.string.m05_outside_area)) }
                .onFailure { error -> state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun confirmRideDestination() {
        if (state.ride.destination == null || state.ride.destination == state.ride.pickup) {
            state = state.copy(error = text(R.string.m05_distinct_destination))
            return
        }
        val destination = state.ride.destination ?: return
        if (state.busy) return
        if (state.ride.destinationLabel == null) lookupDestinationAddress(destination)
        state = state.copy(busy = true, error = null)
        repository.rides.serviceArea(destination) { result ->
            result.onSuccess { eligible ->
                if (eligible) searchRideDrivers(3)
                else state = state.copy(busy = false, error = text(R.string.m05_outside_area))
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun searchRideDrivers(radiusKm: Int = state.ride.radiusKm) {
        val pickup = state.ride.pickup ?: return
        state = state.copy(screen = M01Screen.PassengerDrivers, busy = true, error = null,
            ride = state.ride.copy(radiusKm = radiusKm, drivers = emptyList(), selectedDriver = null))
        repository.rides.nearby(pickup, radiusKm) { result ->
            result.onSuccess { drivers -> state = state.copy(busy = false,
                ride = state.ride.copy(drivers = drivers)) }
                .onFailure { error -> state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun selectRideDriver(driverId: String) {
        val selected = state.ride.drivers.firstOrNull { it.driverId == driverId } ?: return
        savedState.remove<String>("rideRequestActionId")
        state = state.copy(screen = M01Screen.PassengerReview, error = null,
            ride = state.ride.copy(selectedDriver = selected))
    }

    fun sendRideRequest() {
        val ride = state.ride
        val driver = ride.selectedDriver ?: return
        val pickup = ride.pickup ?: return
        val destination = ride.destination ?: return
        if (state.busy) return
        val actionId = savedState.get<String>("rideRequestActionId")
            ?: UUID.randomUUID().toString().also { savedState["rideRequestActionId"] = it }
        state = state.copy(busy = true, error = null)
        repository.rides.create(actionId, driver.driverId, pickup, destination,
            "", ride.radiusKm) { result ->
            result.onSuccess { requestId ->
                savedState.remove<String>("rideRequestActionId")
                savedState.remove<String>("rideCancelActionId")
                repository.rides.get(requestId) { current ->
                    current.onSuccess { request -> state = state.copy(busy = false,
                        screen = M01Screen.PassengerRequest, ride = state.ride.copy(request = request)) }
                        .onFailure { error -> state = state.copy(busy = false,
                            error = FirebaseM01Repository.message(getApplication(), error)) }
                }
            }.onFailure { error ->
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
                refreshPassengerRide()
            }
        }
    }

    fun refreshRideRequest() {
        val requestId = state.ride.request?.requestId ?: return
        repository.rides.get(requestId) { result ->
            result.onSuccess { request ->
                state = state.copy(ride = state.ride.copy(request = request), error = null)
                if (request.status == "accepted") openFareAgreement()
            }
                .onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun resumeRideRequest() {
        if (state.ride.request?.status == "accepted") openFareAgreement()
        else if (state.ride.request != null) state = state.copy(screen = M01Screen.PassengerRequest, error = null)
        else refreshPassengerRide()
    }

    fun openPassengerHome() {
        state = state.copy(screen = M01Screen.PassengerBoundary, error = null,
            ride = state.ride.copy(unavailableCity = null))
    }

    fun cancelRideRequest() {
        val requestId = state.ride.request?.requestId ?: return
        if (state.busy) return
        val actionId = savedState.get<String>("rideCancelActionId")
            ?: UUID.randomUUID().toString().also { savedState["rideCancelActionId"] = it }
        state = state.copy(busy = true, error = null)
        repository.rides.cancel(actionId, requestId) { result ->
            result.onSuccess {
                savedState.remove<String>("rideCancelActionId")
                state = state.copy(busy = false, screen = M01Screen.PassengerBoundary,
                    ride = state.ride.copy(request = null, selectedDriver = null))
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun refreshIncomingRides() {
        if (state.work?.shift?.status != "onDuty") {
            if (state.ride.incoming.isNotEmpty()) state = state.copy(ride = state.ride.copy(incoming = emptyList()))
            return
        }
        repository.rides.incoming { result ->
            result.onSuccess { requests -> state = state.copy(ride = state.ride.copy(incoming = requests)) }
                .onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun openIncomingRide(requestId: String) {
        val request = state.ride.incoming.firstOrNull { it.requestId == requestId } ?: return
        if (state.ride.incomingSelected?.requestId != requestId) savedState.remove<String>("rideRespondActionId")
        state = state.copy(screen = M01Screen.DriverIncoming, error = null,
            ride = state.ride.copy(incomingSelected = request))
    }

    fun refreshIncomingSelected() {
        val requestId = state.ride.incomingSelected?.requestId ?: return
        repository.rides.get(requestId) { result ->
            result.onSuccess { request -> state = state.copy(ride = state.ride.copy(incomingSelected = request), error = null) }
                .onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun respondIncomingRide(accept: Boolean) {
        val requestId = state.ride.incomingSelected?.requestId ?: return
        if (state.busy) return
        val actionId = savedState.get<String>("rideRespondActionId")
            ?: UUID.randomUUID().toString().also { savedState["rideRespondActionId"] = it }
        state = state.copy(busy = true, error = null)
        repository.rides.respond(actionId, requestId, accept) { result ->
            result.onSuccess { status ->
                savedState.remove<String>("rideRespondActionId")
                state = state.copy(busy = false,
                    screen = if (status == "accepted") M01Screen.DriverIncoming else M01Screen.DriverHome,
                    notice = if (status == "accepted") text(R.string.m05_accepted_next) else null,
                    work = if (status == "accepted") state.work?.copy(
                        shift = state.work?.shift?.copy(status = "busy", activeRequestId = requestId)) else state.work,
                    ride = state.ride.copy(incoming = if (status == "accepted") emptyList() else state.ride.incoming,
                        incomingSelected = state.ride.incomingSelected?.copy(status = status)))
                refreshWorkState()
                refreshIncomingRides()
                if (status == "accepted") openFareAgreement()
            }.onFailure { error ->
                state = state.copy(busy = false,
                    error = FirebaseM01Repository.message(getApplication(), error))
                refreshIncomingSelected()
            }
        }
    }

    fun openActiveRideRequest() {
        val requestId = state.work?.shift?.activeRequestId ?: return
        state = state.copy(screen = M01Screen.DriverIncoming, error = null)
        repository.rides.get(requestId) { result ->
            result.onSuccess { request ->
                state = state.copy(ride = state.ride.copy(incomingSelected = request))
                if (request.status == "accepted") openFareAgreement()
            }
                .onFailure { error -> state = state.copy(error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun cancelIncomingRideRequest() {
        val requestId = state.ride.incomingSelected?.takeIf { it.status == "accepted" }?.requestId ?: return
        if (state.busy) return
        val actionId = savedState.get<String>("rideDriverCancelActionId")
            ?: UUID.randomUUID().toString().also { savedState["rideDriverCancelActionId"] = it }
        state = state.copy(busy = true, error = null)
        repository.rides.cancel(actionId, requestId) { result ->
            result.onSuccess {
                savedState.remove<String>("rideDriverCancelActionId")
                state = state.copy(busy = false, screen = M01Screen.DriverHome,
                    ride = state.ride.copy(incomingSelected = null))
                refreshWorkState()
            }.onFailure { error ->
                state = state.copy(busy = false, error = FirebaseM01Repository.message(getApplication(), error))
                refreshIncomingSelected()
            }
        }
    }

    fun openDriverPass() {
        state = state.copy(screen = M01Screen.DriverPass, error = null)
        refreshWorkState()
    }

    fun openDriverDuty() {
        state = state.copy(screen = M01Screen.DriverDuty, error = null)
        refreshWorkState()
    }

    fun selectDutyVehicle(vehicleId: String) {
        if (state.work?.eligibleVehicles?.any { it.vehicleId == vehicleId && it.type == "eRickshaw" } == true)
            state = state.copy(selectedDutyVehicleId = vehicleId)
    }

    fun issueFreePass() {
        if (state.work?.policyMode != "free" || state.busy) return
        val id = passActionId ?: UUID.randomUUID().toString().also { passActionId = it }
        state = state.copy(busy = true, error = null)
        repository.issueFreePass(id) { result ->
            result.onSuccess {
                passActionId = null
                state = state.copy(busy = false)
                refreshWorkState()
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun startDuty(activity: Activity) {
        val vehicleId = state.selectedDutyVehicleId ?: return
        if (state.busy) return
        if (PermissionGate.readiness(activity, PermissionPurpose.DriverGps) != PermissionReadiness.Ready) {
            openPermissions(activity, PermissionPurpose.DriverGps)
            return
        }
        state = state.copy(busy = true, error = null)
        DutyLocation.current(activity) { locationResult ->
            locationResult.onSuccess { location ->
                val id = dutyActionId ?: UUID.randomUUID().toString().also { dutyActionId = it }
                repository.startDutyShift(id, vehicleId, location.latitude, location.longitude) { result ->
                    result.onSuccess {
                        dutyActionId = null
                        repository.heartbeatDuty(location.latitude, location.longitude) { heartbeat ->
                            heartbeat.onSuccess {
                                runCatching { DutyLocation.start(activity) }.onFailure { error ->
                                    state = state.copy(error = error.message ?: text(R.string.generic_action_error))
                                }
                            }
                            heartbeat.onFailure { error -> state = state.copy(error =
                                dutyError(error)) }
                            state = state.copy(busy = false, screen = M01Screen.DriverHome)
                            refreshWorkState()
                        }
                    }.onFailure { error -> state = state.copy(busy = false,
                        error = dutyError(error)) }
                }
            }.onFailure { error -> state = state.copy(busy = false,
                error = error.message ?: text(R.string.generic_action_error)) }
        }
    }

    fun takeDutyBreak(after: (() -> Unit)? = null) {
        if (state.busy) return
        val id = breakActionId ?: UUID.randomUUID().toString().also { breakActionId = it }
        state = state.copy(busy = true, error = null)
        repository.takeDutyBreak(id) { result ->
            result.onSuccess {
                breakActionId = null
                DutyLocation.stop(getApplication())
                state = state.copy(busy = false, work = state.work?.copy(
                    shift = state.work?.shift?.copy(status = "break")))
                refreshWorkState()
                after?.invoke()
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun endDutyShift() {
        if (state.busy) return
        val id = endShiftActionId ?: UUID.randomUUID().toString().also { endShiftActionId = it }
        state = state.copy(busy = true, error = null)
        repository.endDutyShift(id) { result ->
            result.onSuccess {
                endShiftActionId = null
                DutyLocation.stop(getApplication())
                state = state.copy(busy = false, screen = M01Screen.DriverHome)
                refreshWorkState()
            }.onFailure { error -> state = state.copy(busy = false,
                error = FirebaseM01Repository.message(getApplication(), error)) }
        }
    }

    fun ensurePresenceService(activity: Activity) {
        if (state.work?.shift?.status == "onDuty" &&
            PermissionGate.readiness(activity, PermissionPurpose.DriverGps) == PermissionReadiness.Ready) {
            runCatching { DutyLocation.start(activity) }.onFailure { error ->
                state = state.copy(error = error.message ?: text(R.string.generic_action_error))
            }
        }
    }

    fun openPermissions(activity: Activity, purpose: PermissionPurpose) {
        val origin = state.screen
        if (origin !in setOf(M01Screen.PassengerBoundary, M01Screen.PassengerPickup,
                M01Screen.DriverHome, M01Screen.DriverDuty)) return
        state = state.copy(screen = M01Screen.Permissions, permissionOrigin = origin,
            permissionPurpose = purpose, permissionReadiness = PermissionGate.readiness(activity, purpose),
            error = null)
    }

    fun markPermissionRequested(activity: Activity) {
        RecoveryStore.markPermissionAsked(activity, state.permissionPurpose)
    }

    fun refreshPermission(activity: Activity) {
        if (state.screen == M01Screen.Permissions) {
            state = state.copy(permissionReadiness =
                PermissionGate.readiness(activity, state.permissionPurpose))
        }
    }

    fun leavePermissions() = restore(state.permissionOrigin)

    fun startDriverApplication() {
        if (state.account?.accessStatus != "active") {
            state = state.copy(error = text(R.string.new_work_unavailable))
            return
        }
        state = state.copy(busy = true, error = null)
        val actionId = driverActionId ?: UUID.randomUUID().toString().also { driverActionId = it }
        val epoch = restoreEpoch
        repository.startDriverApplication(actionId) { result ->
            if (epoch != restoreEpoch) return@startDriverApplication
            result.onSuccess { application ->
                driverActionId = null
                state = state.copy(
                    busy = false,
                    driverApplication = application,
                    account = state.account?.copy(driverStatus = "applicant"),
                )
                openDriverIdentity()
            }.onFailure { error ->
                state = state.copy(busy = false, error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    fun openSettings() {
        val origin = if (state.screen in setOf(M01Screen.Role, M01Screen.DriverApply,
                M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus,
                M01Screen.Documents, M01Screen.DriverHome, M01Screen.DriverPass, M01Screen.DriverDuty))
            state.screen else M01Screen.PassengerBoundary
        state = state.copy(
            screen = M01Screen.Settings,
            settingsOrigin = origin,
            selectedLanguage = state.account?.preferredLanguage ?: state.language,
            error = null,
            busy = origin == M01Screen.PassengerBoundary,
        )
        if (origin == M01Screen.PassengerBoundary) {
            val epoch = restoreEpoch
            repository.getDriverAccess { result ->
                if (epoch != restoreEpoch) return@getDriverAccess
                result.onSuccess(::applyDriverAccess)
                    .onFailure { error ->
                        state = state.copy(busy = false,
                            error = FirebaseM01Repository.message(getApplication(), error))
                    }
            }
        }
    }

    fun openPrivacyPolicy() {
        if (state.screen !in setOf(M01Screen.Launch, M01Screen.Phone, M01Screen.Settings)) return
        state = state.copy(screen = M01Screen.PrivacyPolicy, policyOrigin = state.screen, error = null)
    }

    fun selectSettingsLanguage(language: String) {
        if (language in LanguageStore.supported) {
            languageActionId = null
            state = state.copy(selectedLanguage = language)
        }
    }

    fun saveSettings(activity: Activity) {
        val language = state.selectedLanguage
        state = state.copy(busy = true, error = null)
        val actionId = languageActionId ?: UUID.randomUUID().toString().also { languageActionId = it }
        val epoch = restoreEpoch
        repository.saveLanguage(language, actionId) { result ->
            if (epoch != restoreEpoch) return@saveLanguage
            result.onSuccess {
                languageActionId = null
                LanguageStore.save(getApplication(), language)
                val origin = state.settingsOrigin
                state = state.copy(language = language,
                    account = state.account?.copy(preferredLanguage = language))
                restore(origin)
                activity.recreate()
            }.onFailure { error ->
                state = state.copy(busy = false, error = FirebaseM01Repository.message(getApplication(), error))
            }
        }
    }

    fun back() {
        if (state.screen in setOf(M01Screen.DriverApply, M01Screen.DriverStatus, M01Screen.DriverHome)) {
            openRole()
            return
        }
        state = when (state.screen) {
            M01Screen.Phone -> if (state.codeSent) state.copy(
                code = "", codeSent = false, busy = false, error = null, codeIssue = null,
            ) else {
                clearPendingLink()
                state.copy(screen = M01Screen.Launch, error = null)
            }
            M01Screen.Name -> {
                clearPendingLink()
                state.copy(screen = M01Screen.Launch, error = null)
            }
            M01Screen.Role -> {
                RecoveryStore.saveMode(getApplication(), repository.currentUid, false)
                state.copy(screen = M01Screen.PassengerBoundary, error = null)
            }
            M01Screen.PassengerComingSoon -> state.copy(screen = M01Screen.PassengerBoundary,
                ride = state.ride.copy(unavailableCity = null), error = null)
            M01Screen.PassengerPickup -> state.copy(screen = M01Screen.PassengerBoundary, error = null)
            M01Screen.PassengerDestination -> state.copy(screen = M01Screen.PassengerPickup, error = null)
            M01Screen.PassengerDrivers -> state.copy(screen = M01Screen.PassengerDestination, error = null)
            M01Screen.PassengerReview -> state.copy(screen = M01Screen.PassengerDrivers, error = null)
            M01Screen.PassengerRequest -> if (state.ride.request?.status in setOf("pending", "accepted")) state
                else state.copy(screen = M01Screen.PassengerBoundary, error = null)
            M01Screen.PassengerFare, M01Screen.DriverFare -> state
            M01Screen.PassengerAssigned -> state.copy(screen = M01Screen.PassengerBoundary)
            M01Screen.DriverAssigned -> state.copy(screen = M01Screen.DriverHome)
            M01Screen.PassengerCancel -> state.copy(screen = if (state.booking.booking?.driverId == repository.currentUid)
                M01Screen.DriverAssigned else M01Screen.PassengerAssigned, error = null)
            M01Screen.DriverPin -> state.copy(screen = M01Screen.DriverAssigned, error = null)
            M01Screen.DriverFinish -> state.copy(screen = if (state.booking.booking?.status == "completed")
                M01Screen.DriverHome else M01Screen.DriverAssigned, error = null)
            M01Screen.RideIssue -> state.copy(screen = issueOrigin, error = null)
            M01Screen.RideCall -> {
                endPrivateCall()
                state
            }
            M01Screen.DriverIncoming -> if (state.ride.incomingSelected?.status == "pending") state
                else state.copy(screen = M01Screen.DriverHome, error = null)
            M01Screen.DriverIdentity -> state.copy(screen = M01Screen.DriverApply, error = null)
            M01Screen.VehicleDraft -> state.copy(screen = if (state.vehicleRenewal || state.m02Draft?.status == "approved")
                M01Screen.Documents else M01Screen.DriverIdentity, error = null)
            M01Screen.Documents -> state.copy(screen = state.documentsOrigin, error = null)
            M01Screen.DriverPass, M01Screen.DriverDuty -> state.copy(screen = M01Screen.DriverHome, error = null)
            M01Screen.Settings -> state.copy(screen = state.settingsOrigin, error = null)
            M01Screen.PrivacyPolicy -> state.copy(screen = state.policyOrigin, error = null)
            M01Screen.Permissions -> {
                leavePermissions()
                state
            }
            else -> state
        }
    }

    fun signOut() {
        if (repository.isSignedIn) takeDutyBreak { completeSignOut() }
        else completeSignOut()
    }

    private fun completeSignOut() {
        CallPushTokens.unregisterThen(getApplication()) {
            DriverPushTokens.unregisterThen(getApplication()) { finishSignOut() }
        }
    }

    private fun finishSignOut() {
        restoreEpoch++
        if (state.fare.callPhase in setOf("ringing", "connected", "connecting")) endPrivateCall()
        clearM06Pending()
        DutyLocation.stop(getApplication())
        clearPendingLink()
        RecoveryStore.saveMode(getApplication(), repository.currentUid, false)
        repository.signOut()
        state = M01UiState(language = LanguageStore.current(getApplication()), showPreAuthLanguage = true)
    }

    override fun onCleared() {
        callHandler.removeCallbacks(callHeartbeat)
        if (state.fare.callPhase in setOf("ringing", "connected", "connecting")) {
            val requestId = state.fare.agreement?.requestId
            val sessionId = currentCallSessionId
            if (requestId != null && sessionId != null) repository.fares.close(requestId, sessionId)
        }
        callController.leave()
        super.onCleared()
    }
}
