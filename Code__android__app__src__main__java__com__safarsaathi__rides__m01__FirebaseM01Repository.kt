package com.safarsaathi.rides.m01

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.safarsaathi.rides.BuildConfig
import com.safarsaathi.rides.R
import java.util.concurrent.TimeUnit
import java.io.ByteArrayOutputStream

data class M01Account(
    val displayName: String?,
    val driverStatus: String?,
    val accessStatus: String,
    val preferredLanguage: String,
)

data class DriverApplication(val status: String?, val revision: Int?)

data class DriverAccess(
    val destination: String,
    val status: String,
    val applicationStatus: String?,
    val applicationRevision: Int?,
    val personStatus: String?,
    val vehicleStatus: String?,
    val vehicleType: String?,
    val registrationNumber: String?,
)

data class M02Draft(
    val status: String?,
    val personStatus: String?,
    val vehicleStatus: String?,
    val submittedAt: String?,
    val revision: Int?,
    val licenceExpiry: String?,
    val proposedLicenceExpiry: String?,
    val rejectionReason: String?,
    val reopenEvidenceReady: Boolean,
    val vehicleType: String?,
    val vehicleBrand: String?,
    val registrationNumber: String?,
    val ownerName: String?,
    val rcExpiry: String?,
    val vehicleDraftId: String?,
    val vehicleDraftStatus: String?,
    val vehicles: List<M02Vehicle>,
    val evidence: List<M02Evidence>,
    val evidenceKinds: Set<String>,
)

data class M02Vehicle(val vehicleId: String, val registrationNumber: String?, val type: String?,
    val status: String, val rcExpiry: String?, val reason: String?)
data class M02Evidence(val kind: String, val subjectId: String, val reviewStatus: String, val reason: String?)

class FirebaseM01Repository(context: Context) {
    private val app = if (BuildConfig.USE_FIREBASE_EMULATORS) {
        FirebaseApp.getApps(context).firstOrNull { it.name == "m01-demo" }
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:123:android:demo")
                    .setApiKey("AIzaSyEmulatorOnly000000000000000000000")
                    .setProjectId("demo-safarsaathi")
                    .build(),
                "m01-demo",
            )
    } else FirebaseApp.getInstance()
    private val auth = FirebaseAuth.getInstance(app)
    private val functions = FirebaseFunctions.getInstance(app, "asia-south1")
    val rides = M05Repository(functions)
    val fares = M06Repository(functions)
    val bookings = M07Repository(functions)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    init {
        if (BuildConfig.USE_FIREBASE_EMULATORS) {
            auth.useEmulator(BuildConfig.FIREBASE_EMULATOR_HOST, 9099)
            functions.useEmulator(BuildConfig.FIREBASE_EMULATOR_HOST, 5001)
        }
    }

    val isSignedIn: Boolean get() = auth.currentUser != null
    val currentUid: String? get() = auth.currentUser?.uid

    fun registerDriverPushToken(token: String, androidEmulator: Boolean, done: (Result<Unit>) -> Unit) {
        val data = if (androidEmulator) mapOf("token" to token, "androidEmulator" to true)
            else mapOf("token" to token)
        functions.getHttpsCallable("registerDriverPushToken").call(data)
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun unregisterDriverPushToken(token: String, done: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable("unregisterDriverPushToken").call(mapOf("token" to token))
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun registerCallPushToken(token: String, androidEmulator: Boolean, done: (Result<Unit>) -> Unit) {
        val data = if (androidEmulator) mapOf("token" to token, "androidEmulator" to true)
            else mapOf("token" to token)
        functions.getHttpsCallable("registerCallPushToken").call(data)
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun unregisterCallPushToken(token: String, done: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable("unregisterCallPushToken").call(mapOf("token" to token))
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun load(language: String, done: (Result<M01Account>) -> Unit) {
        if (!isSignedIn) {
            done(Result.failure(IllegalStateException("Sign in to continue.")))
            return
        }
        functions.getHttpsCallable("getM01State")
            .call(mapOf("deviceLanguage" to language))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val status = data?.get("accessStatus") as? String
                val preferredLanguage = data?.get("preferredLanguage") as? String
                if (status !in setOf("active", "restricted") ||
                    preferredLanguage !in LanguageStore.supported) {
                    done(Result.failure(IllegalStateException("Invalid account state.")))
                } else {
                    done(Result.success(M01Account(
                        displayName = data?.get("displayName") as? String,
                        driverStatus = data?.get("driverStatus") as? String,
                        accessStatus = status!!,
                        preferredLanguage = preferredLanguage!!,
                    )))
                }
            }
            .addOnFailureListener {
                Log.e("M01AccountLoad", "Account load failed", it)
                done(Result.failure(it))
            }
    }

    fun requestCode(
        activity: Activity,
        phone: String,
        resend: Boolean,
        onCodeSent: () -> Unit,
        onVerified: () -> Unit,
        onError: (Exception) -> Unit,
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                signIn(credential, onVerified, onError)
            }

            override fun onVerificationFailed(error: com.google.firebase.FirebaseException) {
                onError(error)
            }

            override fun onCodeSent(
                id: String,
                token: PhoneAuthProvider.ForceResendingToken,
            ) {
                verificationId = id
                resendToken = token
                onCodeSent()
            }
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resend) resendToken?.let(options::setForceResendingToken)
        PhoneAuthProvider.verifyPhoneNumber(options.build())
    }

    fun verifyCode(code: String, onVerified: () -> Unit, onError: (Exception) -> Unit) {
        val id = verificationId
        if (id == null) {
            onError(IllegalStateException("Request a new code."))
            return
        }
        signIn(PhoneAuthProvider.getCredential(id, code), onVerified, onError)
    }

    private fun signIn(
        credential: PhoneAuthCredential,
        onVerified: () -> Unit,
        onError: (Exception) -> Unit,
    ) {
        auth.signInWithCredential(credential)
            .addOnSuccessListener { onVerified() }
            .addOnFailureListener { onError(it) }
    }

    fun saveName(name: String, actionId: String, done: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable("savePassengerName")
            .call(mapOf("actionId" to actionId, "name" to name))
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun saveLanguage(language: String, actionId: String, done: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable("saveLanguage")
            .call(mapOf("actionId" to actionId, "language" to language))
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun getDriverApplication(done: (Result<DriverApplication>) -> Unit) {
        functions.getHttpsCallable("getDriverApplication").call()
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                done(Result.success(DriverApplication(
                    status = data?.get("status") as? String,
                    revision = (data?.get("revision") as? Number)?.toInt(),
                )))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun getDriverAccess(done: (Result<DriverAccess>) -> Unit) {
        functions.getHttpsCallable("getDriverAccess").call()
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val destination = data?.get("destination") as? String
                val status = data?.get("status") as? String
                if (destination !in setOf("apply", "status", "dashboard") || status.isNullOrBlank()) {
                    done(Result.failure(IllegalStateException("Invalid driver access state.")))
                } else {
                    done(Result.success(DriverAccess(
                        destination = destination!!,
                        status = status,
                        applicationStatus = data?.get("applicationStatus") as? String,
                        applicationRevision = (data?.get("applicationRevision") as? Number)?.toInt(),
                        personStatus = data?.get("personStatus") as? String,
                        vehicleStatus = data?.get("vehicleStatus") as? String,
                        vehicleType = data?.get("vehicleType") as? String,
                        registrationNumber = data?.get("registrationNumber") as? String,
                    )))
                }
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun getDriverWorkState(done: (Result<DriverWorkState>) -> Unit) {
        functions.getHttpsCallable("getDriverWorkState").call()
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val pass = data?.get("pass") as? Map<*, *>
                val shift = data?.get("shift") as? Map<*, *>
                val vehicles = data?.get("eligibleVehicles") as? List<*>
                if (data?.get("policyMode") !in setOf("free", "paid")) {
                    done(Result.failure(IllegalStateException("Invalid work state.")))
                } else done(Result.success(DriverWorkState(
                    policyMode = data?.get("policyMode") as String,
                    personReady = data?.get("personReady") as? Boolean ?: false,
                    eligibleVehicles = vehicles.orEmpty().mapNotNull { item ->
                        val row = item as? Map<*, *> ?: return@mapNotNull null
                        WorkVehicle(row["vehicleId"] as? String ?: return@mapNotNull null,
                            row["registrationNumber"] as? String ?: "", row["type"] as? String ?: "")
                    },
                    pass = pass?.let { WorkPass(it["passId"] as? String ?: "",
                        it["issueMode"] as? String ?: "", (it["issuedAt"] as? Number)?.toLong() ?: 0,
                        (it["expiresAt"] as? Number)?.toLong() ?: 0, it["active"] as? Boolean ?: false) },
                    shift = shift?.let { WorkShift(it["shiftId"] as? String ?: "",
                        it["vehicleId"] as? String ?: "", it["status"] as? String ?: "ended",
                        (it["startedAt"] as? Number)?.toLong() ?: 0,
                        (it["endsAt"] as? Number)?.toLong() ?: 0,
                        it["activeRequestId"] as? String,
                        it["activeBookingId"] as? String) },
                    canStartDuty = data?.get("canStartDuty") as? Boolean ?: false,
                    newWorkAvailable = data?.get("newWorkAvailable") as? Boolean ?: false,
                )))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun issueFreePass(actionId: String, done: (Result<Unit>) -> Unit) =
        workAction("issueFreePass", mapOf("actionId" to actionId), done)

    fun startDutyShift(actionId: String, vehicleId: String, lat: Double, lng: Double,
                       done: (Result<Unit>) -> Unit) = workAction("startDutyShift",
        mapOf("actionId" to actionId, "vehicleId" to vehicleId, "lat" to lat, "lng" to lng), done)

    fun takeDutyBreak(actionId: String, done: (Result<Unit>) -> Unit) =
        workAction("takeDutyBreak", mapOf("actionId" to actionId), done)

    fun endDutyShift(actionId: String, done: (Result<Unit>) -> Unit) =
        workAction("endDutyShift", mapOf("actionId" to actionId), done)

    fun heartbeatDuty(lat: Double, lng: Double, done: (Result<Unit>) -> Unit) =
        workAction("heartbeatDuty", mapOf("lat" to lat, "lng" to lng), done)

    private fun workAction(name: String, data: Map<String, Any>, done: (Result<Unit>) -> Unit) {
        functions.getHttpsCallable(name).call(data)
            .addOnSuccessListener { done(Result.success(Unit)) }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun startDriverApplication(actionId: String, done: (Result<DriverApplication>) -> Unit) {
        functions.getHttpsCallable("startDriverApplication")
            .call(mapOf("actionId" to actionId))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                done(Result.success(DriverApplication(
                    status = data?.get("status") as? String,
                    revision = (data?.get("revision") as? Number)?.toInt(),
                )))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun getM02Draft(done: (Result<M02Draft>) -> Unit) {
        functions.getHttpsCallable("getM02Draft").call()
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val vehicle = data?.get("vehicleDraft") as? Map<*, *>
                val evidence = data?.get("evidence") as? List<*>
                val vehicles = data?.get("vehicles") as? List<*>
                done(Result.success(M02Draft(
                    status = data?.get("status") as? String,
                    personStatus = data?.get("personStatus") as? String,
                    vehicleStatus = data?.get("vehicleStatus") as? String,
                    submittedAt = data?.get("submittedAt") as? String,
                    revision = (data?.get("revision") as? Number)?.toInt(),
                    licenceExpiry = data?.get("licenceExpiry") as? String,
                    proposedLicenceExpiry = data?.get("proposedLicenceExpiry") as? String,
                    rejectionReason = data?.get("rejectionReason") as? String,
                    reopenEvidenceReady = data?.get("reopenEvidenceReady") as? Boolean ?: false,
                    vehicleType = vehicle?.get("type") as? String,
                    vehicleBrand = vehicle?.get("brand") as? String,
                    registrationNumber = vehicle?.get("registrationNumber") as? String,
                    ownerName = vehicle?.get("ownerName") as? String,
                    rcExpiry = vehicle?.get("rcExpiry") as? String,
                    vehicleDraftId = data?.get("vehicleDraftId") as? String,
                    vehicleDraftStatus = data?.get("vehicleDraftStatus") as? String,
                    vehicles = vehicles.orEmpty().mapNotNull { item ->
                        val row = item as? Map<*, *> ?: return@mapNotNull null
                        M02Vehicle(row["vehicleId"] as? String ?: return@mapNotNull null,
                            row["registrationNumber"] as? String, row["type"] as? String,
                            row["status"] as? String ?: "pending", row["rcExpiry"] as? String,
                            row["reason"] as? String)
                    },
                    evidence = evidence.orEmpty().mapNotNull { item ->
                        val row = item as? Map<*, *> ?: return@mapNotNull null
                        M02Evidence(row["kind"] as? String ?: return@mapNotNull null,
                            row["subjectId"] as? String ?: return@mapNotNull null,
                            row["reviewStatus"] as? String ?: "pending", row["reviewerReason"] as? String)
                    },
                    evidenceKinds = evidence.orEmpty().mapNotNull {
                        (it as? Map<*, *>)?.get("kind") as? String
                    }.toSet(),
                )))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun uploadEvidence(context: Context, kind: String, uri: Uri, uploadId: String, vehicleId: String?,
                       done: (Result<Unit>) -> Unit) {
        val mime = when (context.contentResolver.getType(uri)) {
            "image/jpg" -> "image/jpeg"
            else -> context.contentResolver.getType(uri)
        }
        if (mime !in setOf("image/jpeg", "image/png", "application/pdf") ||
            (kind == "profilePhoto" && mime == "application/pdf")) {
            done(Result.failure(IllegalArgumentException("Unsupported document type.")))
            return
        }
        Thread {
            try {
                val stream = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Document is unavailable.")
                val bytes = stream.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (output.size() + count > 4_000_000) {
                            throw IllegalArgumentException("Document is too large.")
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                }
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                functions.getHttpsCallable("uploadDriverEvidence")
                    .call(mapOf("actionId" to uploadId, "kind" to kind,
                        "contentType" to mime!!, "base64" to encoded) +
                        (vehicleId?.let { mapOf("vehicleId" to it) } ?: emptyMap()))
                    .addOnSuccessListener { done(Result.success(Unit)) }
                    .addOnFailureListener { done(Result.failure(it)) }
            } catch (error: Exception) {
                mainHandler.post { done(Result.failure(error)) }
            }
        }.start()
    }

    fun saveDriverIdentity(expiry: String, expectedRevision: Int, actionId: String,
                           done: (Result<Int>) -> Unit) {
        functions.getHttpsCallable("saveDriverIdentity")
            .call(mapOf("actionId" to actionId, "expectedRevision" to expectedRevision,
                "licenceExpiry" to expiry))
            .addOnSuccessListener { result ->
                val revision = (result.data as? Map<*, *>)?.get("revision") as? Number
                if (revision == null) done(Result.failure(IllegalStateException("Invalid revision.")))
                else done(Result.success(revision.toInt()))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun saveVehicleDraft(type: String, brand: String, registration: String, owner: String, rcExpiry: String, expectedRevision: Int,
                         actionId: String, done: (Result<Int>) -> Unit) {
        functions.getHttpsCallable("saveVehicleDraft")
            .call(mapOf("actionId" to actionId, "expectedRevision" to expectedRevision,
                "type" to type, "brand" to brand, "registrationNumber" to registration, "ownerName" to owner,
                "rcExpiry" to rcExpiry))
            .addOnSuccessListener { result ->
                val revision = (result.data as? Map<*, *>)?.get("revision") as? Number
                if (revision == null) done(Result.failure(IllegalStateException("Invalid revision.")))
                else done(Result.success(revision.toInt()))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    fun submitDriverApplication(expectedRevision: Int, actionId: String,
                                done: (Result<Int>) -> Unit) {
        functions.getHttpsCallable("submitDriverApplication")
            .call(mapOf("actionId" to actionId, "expectedRevision" to expectedRevision))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                val revision = data?.get("revision") as? Number
                if (data?.get("status") != "pending" || revision == null) {
                    done(Result.failure(IllegalStateException("Invalid submission state.")))
                } else done(Result.success(revision.toInt()))
            }
            .addOnFailureListener { done(Result.failure(it)) }
    }

    private fun revisionCall(name: String, values: Map<String, Any>, done: (Result<Int>) -> Unit) {
        functions.getHttpsCallable(name).call(values)
            .addOnSuccessListener { result ->
                val value = (result.data as? Map<*, *>)?.get("revision") as? Number
                if (value == null) done(Result.failure(IllegalStateException("Invalid revision.")))
                else done(Result.success(value.toInt()))
            }.addOnFailureListener { done(Result.failure(it)) }
    }

    fun beginAdditionalVehicle(revision: Int, id: String, done: (Result<Int>) -> Unit) =
        revisionCall("beginAdditionalVehicle", mapOf("expectedRevision" to revision, "actionId" to id), done)

    fun submitAdditionalVehicle(revision: Int, id: String, done: (Result<Int>) -> Unit) =
        revisionCall("submitAdditionalVehicle", mapOf("expectedRevision" to revision, "actionId" to id), done)

    fun saveVehicleRenewalExpiry(vehicleId: String, expiry: String, revision: Int, id: String,
                                 done: (Result<Int>) -> Unit) = revisionCall("saveVehicleRenewalExpiry",
        mapOf("vehicleId" to vehicleId, "rcExpiry" to expiry,
            "expectedRevision" to revision, "actionId" to id), done)

    fun signOut() = auth.signOut()

    companion object {
        fun message(context: Context, error: Throwable): String {
            val localized = LanguageStore.wrap(context)
            val id = when (error) {
            is FirebaseTooManyRequestsException -> R.string.rate_limit_error
            is FirebaseNetworkException -> R.string.network_error
            is FirebaseAuthInvalidCredentialsException -> R.string.invalid_credential_error
            is FirebaseAuthException -> R.string.sign_in_error
            is FirebaseFunctionsException -> when (error.code) {
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> R.string.account_access_error
                FirebaseFunctionsException.Code.UNAVAILABLE -> R.string.service_unavailable_error
                else -> R.string.account_save_error
            }
            else -> R.string.generic_action_error
            }
            return localized.getString(id)
        }
    }
}
