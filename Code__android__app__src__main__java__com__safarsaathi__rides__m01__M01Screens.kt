package com.safarsaathi.rides.m01

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DatePickerDialog
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.InlineNotice
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.theme.Teal
import com.safarsaathi.rides.ui.theme.Canvas
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.SoftTeal
import com.safarsaathi.rides.ui.theme.Border
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale

private val LaunchFont = FontFamily(
    Font(R.font.inter_regular, weight = FontWeight.Normal),
    Font(R.font.inter_semibold, weight = FontWeight.SemiBold),
)

@Composable
fun M01App(model: M01ViewModel) {
    val state = model.state
    val activity = LocalActivity.current ?: return
    val darkTheme = isSystemInDarkTheme()
    LaunchedEffect(state.language) {
        if (activity.resources.configuration.locales[0].language != state.language) activity.recreate()
    }
    SideEffect {
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        val brandedScreen = state.screen !in setOf(M01Screen.Settings, M01Screen.PrivacyPolicy,
            M01Screen.Permissions)
        val mapScreen = state.screen in setOf(M01Screen.PassengerBoundary, M01Screen.PassengerComingSoon,
            M01Screen.PassengerPickup,
            M01Screen.PassengerDestination, M01Screen.PassengerDrivers, M01Screen.PassengerReview,
            M01Screen.PassengerRequest, M01Screen.DriverIncoming)
        val lightDriverScreen = state.screen in setOf(M01Screen.Role, M01Screen.DriverApply,
            M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus,
            M01Screen.Documents, M01Screen.DriverHome, M01Screen.DriverPass,
            M01Screen.DriverDuty, M01Screen.PassengerFare, M01Screen.DriverFare,
            M01Screen.RideCall, M01Screen.PassengerAssigned, M01Screen.DriverAssigned,
            M01Screen.PassengerCancel, M01Screen.DriverPin, M01Screen.DriverFinish, M01Screen.RideIssue)
        controller.isAppearanceLightStatusBars = mapScreen || lightDriverScreen || (!brandedScreen && !darkTheme)
        controller.isAppearanceLightNavigationBars = brandedScreen || !darkTheme
    }
    BackHandler(state.screen != M01Screen.Launch && !state.busy) { model.back() }
    if (state.screen == M01Screen.Launch) {
        LaunchScreen(state, model, activity)
    } else if (state.screen == M01Screen.Phone) {
        PhoneScreen(state, model, activity)
    } else if (state.screen == M01Screen.Recovery) {
        RecoveryScreen(state, model)
    } else {
        val mapScreen = state.screen in setOf(M01Screen.PassengerBoundary, M01Screen.PassengerComingSoon,
            M01Screen.PassengerPickup,
            M01Screen.PassengerDestination, M01Screen.PassengerDrivers, M01Screen.PassengerReview,
            M01Screen.PassengerRequest, M01Screen.DriverIncoming)
        val driverScreen = state.screen in setOf(M01Screen.Role, M01Screen.DriverApply,
            M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus,
            M01Screen.Documents, M01Screen.DriverHome, M01Screen.DriverPass,
            M01Screen.DriverDuty, M01Screen.PassengerFare, M01Screen.DriverFare,
            M01Screen.RideCall, M01Screen.PassengerAssigned, M01Screen.DriverAssigned,
            M01Screen.PassengerCancel, M01Screen.DriverPin, M01Screen.DriverFinish, M01Screen.RideIssue) ||
            (state.screen == M01Screen.Permissions &&
            state.permissionPurpose != PermissionPurpose.PassengerLocation)
        val contentModifier = Modifier.fillMaxSize().background(Canvas)
            .then(if (driverScreen) Modifier.statusBarsPadding() else Modifier)
            .then(if (driverScreen) Modifier.navigationBarsPadding() else Modifier)
        Column(modifier = if (mapScreen) contentModifier
            else contentModifier.verticalScroll(rememberScrollState())) {
            when (state.screen) {
                M01Screen.Name -> NameScreen(state, model)
                M01Screen.PassengerBoundary -> PassengerM05Home(state, model)
                M01Screen.PassengerComingSoon -> PassengerM05ComingSoon(state, model)
                M01Screen.PassengerPickup -> PassengerM05Pin(state, model, true)
                M01Screen.PassengerDestination -> PassengerM05Pin(state, model, false)
                M01Screen.PassengerDrivers -> PassengerM05Drivers(state, model)
                M01Screen.PassengerReview -> PassengerM05Review(state, model)
                M01Screen.PassengerRequest -> PassengerM05Status(state, model)
                M01Screen.PassengerFare -> M06FareScreen(state, model, false)
                M01Screen.DriverFare -> M06FareScreen(state, model, true)
                M01Screen.RideCall -> M06CallScreen(state, model)
                M01Screen.PassengerAssigned -> M07RideScreen(state, model, false)
                M01Screen.DriverAssigned -> M07RideScreen(state, model, true)
                M01Screen.PassengerCancel -> M07CancelScreen(state, model)
                M01Screen.DriverPin -> M07PinScreen(state, model)
                M01Screen.DriverFinish -> M07FinishScreen(state, model)
                M01Screen.RideIssue -> M07IssueScreen(state, model)
                M01Screen.Role -> RoleScreen(state, model)
                M01Screen.DriverApply -> DriverApplyScreen(state, model)
                M01Screen.DriverIdentity -> DriverIdentityScreen(state, model)
                M01Screen.VehicleDraft -> VehicleDraftScreen(state, model)
                M01Screen.DriverStatus -> DriverStatusScreen(state, model)
                M01Screen.Documents -> DriverDocumentsScreen(state, model)
                M01Screen.DriverHome -> DriverDemoHome(state, model)
                M01Screen.DriverPass -> DriverPassScreen(state, model)
                M01Screen.DriverDuty -> DriverDutyScreen(state, model, activity)
                M01Screen.DriverIncoming -> DriverM05Incoming(state, model)
                M01Screen.Settings -> SettingsScreen(state, model, activity)
                M01Screen.PrivacyPolicy -> PrivacyPolicyScreen(model::back)
                M01Screen.Permissions -> PermissionScreen(state, model, activity)
                M01Screen.Launch, M01Screen.Phone, M01Screen.Recovery -> Unit
            }
        }
    }
}

@Composable
private fun RecoveryScreen(state: M01UiState, model: M01ViewModel) {
    Column(Modifier.fillMaxSize().background(Canvas).verticalScroll(rememberScrollState())) {
        Column(
            Modifier.fillMaxWidth().background(Teal,
                RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .padding(start = 24.dp, end = 24.dp, top = 64.dp, bottom = 36.dp),
        ) {
            Image(painterResource(R.drawable.brand_full_logo), contentDescription = null,
                modifier = Modifier.align(Alignment.CenterHorizontally).size(136.dp)
                    .clip(CircleShape).background(Color.White), contentScale = ContentScale.Crop)
            Spacer(Modifier.height(52.dp))
            Text(stringResource(R.string.recovery_title), color = Color.White,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 27.sp, lineHeight = 33.sp, fontFamily = LaunchFont))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.recovery_detail), color = Color(0xFFC8E0D9),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp, lineHeight = 20.sp, fontFamily = LaunchFont))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(32.dp))
            if (state.busy) {
                Row(Modifier.fillMaxWidth()
                    .border(1.dp, Border, RoundedCornerShape(16.dp))
                    .background(Color.White, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Teal,
                        strokeWidth = 3.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.checking_account), color = Ink,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold, fontFamily = LaunchFont))
                }
            } else {
                state.error?.let {
                    InlineNotice(it, error = true)
                    Spacer(Modifier.height(20.dp))
                }
                PrimaryAction(stringResource(R.string.try_again),
                    containerColor = Teal, minHeight = 56.dp, cornerRadius = 16.dp,
                    labelStyle = MaterialTheme.typography.labelLarge.copy(fontFamily = LaunchFont),
                    onClick = model::retryRecovery)
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = model::signOut, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.sign_out), color = Teal,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = LaunchFont))
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PermissionScreen(state: M01UiState, model: M01ViewModel, activity: Activity) {
    val purpose = state.permissionPurpose
    val readiness = state.permissionReadiness
    val singlePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.refreshPermission(activity)
    }
    val multiplePermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        model.refreshPermission(activity)
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.refreshPermission(activity)
    }
    val title = when (purpose) {
        PermissionPurpose.PassengerLocation -> R.string.passenger_location_title
        PermissionPurpose.DriverGps -> R.string.driver_gps_title
        PermissionPurpose.Notifications -> R.string.notification_permission_title
    }
    val detail = when (purpose) {
        PermissionPurpose.PassengerLocation -> R.string.passenger_location_detail
        PermissionPurpose.DriverGps -> R.string.driver_gps_detail
        PermissionPurpose.Notifications -> R.string.notification_permission_detail
    }
    val status = when (readiness) {
        PermissionReadiness.NotAsked -> R.string.permission_not_asked
        PermissionReadiness.Denied -> R.string.permission_denied
        PermissionReadiness.Blocked -> R.string.permission_blocked
        PermissionReadiness.GpsOff -> R.string.gps_off
        PermissionReadiness.ServiceUnavailable -> R.string.location_service_unavailable
        PermissionReadiness.Ready -> R.string.permission_ready
    }
    if (purpose != PermissionPurpose.PassengerLocation) {
        val openSettings = readiness == PermissionReadiness.Blocked ||
            readiness == PermissionReadiness.GpsOff ||
            readiness == PermissionReadiness.ServiceUnavailable
        Column(Modifier.fillMaxWidth().background(Color.White)) {
            DriverHeader(stringResource(title), model::leavePermissions)
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Spacer(Modifier.height(14.dp))
                Text(stringResource(detail), color = DriverMuted,
                    style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(20.dp))
                DriverSurface(Modifier.fillMaxWidth()) {
                    DriverInfoRow(R.drawable.ic_location_permission,
                        stringResource(title), stringResource(status))
                }
                Spacer(Modifier.height(24.dp))
                if (readiness != PermissionReadiness.Ready) {
                    PrimaryAction(stringResource(if (openSettings) R.string.open_device_settings
                        else R.string.allow_permission), containerColor = Teal) {
                        if (openSettings) settings.launch(PermissionGate.settingsIntent(activity, readiness))
                        else {
                            val required = PermissionGate.requiredPermissions(purpose)
                            model.markPermissionRequested(activity)
                            when (required.size) {
                                0 -> model.refreshPermission(activity)
                                1 -> singlePermission.launch(required[0])
                                else -> multiplePermissions.launch(required)
                            }
                        }
                    }
                }
                TextButton(onClick = model::leavePermissions, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.return_to_dashboard), color = Teal)
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp)) {
        TextButton(onClick = model::leavePermissions) { Text(stringResource(R.string.back)) }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, color = Ink)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = Ink)
        Spacer(Modifier.height(20.dp))
        InlineNotice(stringResource(status))
        Spacer(Modifier.height(24.dp))
        if (readiness != PermissionReadiness.Ready) {
            val openSettings = readiness == PermissionReadiness.Blocked ||
                readiness == PermissionReadiness.GpsOff ||
                readiness == PermissionReadiness.ServiceUnavailable
            PrimaryAction(stringResource(if (openSettings) R.string.open_device_settings
                else R.string.allow_permission)) {
                if (openSettings) {
                    settings.launch(PermissionGate.settingsIntent(activity, readiness))
                } else {
                    val required = PermissionGate.requiredPermissions(purpose)
                    model.markPermissionRequested(activity)
                    when (required.size) {
                        0 -> model.refreshPermission(activity)
                        1 -> singlePermission.launch(required[0])
                        else -> multiplePermissions.launch(required)
                    }
                }
            }
        }
        if (purpose != PermissionPurpose.PassengerLocation) {
            TextButton(onClick = model::leavePermissions) {
                Text(stringResource(R.string.return_to_dashboard))
            }
        }
    }
}

@Composable
private fun LanguagePicker(
    selected: String,
    launchStyle: Boolean = false,
    launchScale: Float = 1f,
    labelGap: androidx.compose.ui.unit.Dp = 17.dp,
    showLabel: Boolean = true,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(if (launchStyle) labelGap * launchScale else 18.dp)) {
        if (showLabel) Text(
            stringResource(R.string.choose_language),
            style = if (launchStyle) MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp * launchScale,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 17.sp * launchScale,
                fontFamily = LaunchFont,
            )
                else MaterialTheme.typography.titleMedium,
            color = if (launchStyle) Ink else MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp * launchScale),
        ) {
            // S01 shows two options; the product language contract also requires Assamese.
            listOf(
                "en" to stringResource(R.string.english),
                "hi" to stringResource(R.string.hindi),
                "as" to stringResource(R.string.assamese),
            ).forEach { (code, label) ->
                val active = code == selected
                val shape = RoundedCornerShape(if (launchStyle) 16.dp * launchScale else 12.dp)
                val background = if (launchStyle) {
                    if (active) Color.White else SoftTeal
                } else if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                Box(
                    modifier = Modifier.weight(1f).heightIn(
                        min = if (launchStyle) 48.dp * launchScale else 48.dp,
                    )
                        .clip(shape)
                        .background(background)
                        .then(
                            if (launchStyle && !active) Modifier
                            else Modifier.border(
                                if (launchStyle) 1.dp * launchScale else 1.dp,
                                if (launchStyle) Color(0xFF2D776F) else MaterialTheme.colorScheme.outline,
                                shape,
                            )
                        )
                        .selectable(selected = active, role = Role.RadioButton) { onSelect(code) }
                        .padding(
                            horizontal = if (launchStyle) 4.dp * launchScale else 4.dp,
                            vertical = if (launchStyle) 10.dp * launchScale else 10.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (launchStyle) Teal else if (active) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = if (launchStyle) 14.sp * launchScale else 14.sp,
                            lineHeight = if (launchStyle) 17.sp * launchScale else 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = if (launchStyle) LaunchFont else null,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}


@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
private fun LaunchScreen(state: M01UiState, model: M01ViewModel, activity: Activity) {
    val policyAvailable = stringResource(R.string.privacy_policy_content).isNotBlank()
    BoxWithConstraints(Modifier.fillMaxSize().background(Canvas)) {
        val launchScale = (maxWidth.value / 360f).coerceIn(1f, 1.3f)
        val extraHeight = (maxHeight - 800.dp * launchScale).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                modifier = Modifier.fillMaxWidth().heightIn(min = 430.dp * launchScale)
                    .background(
                        Teal,
                        RoundedCornerShape(
                            bottomStart = 28.dp * launchScale,
                            bottomEnd = 28.dp * launchScale,
                        ),
                    ),
            ) {
                Image(
                    painter = painterResource(R.drawable.brand_full_logo),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 62.dp * launchScale)
                        .size(176.dp * launchScale).clip(CircleShape).background(Color.White),
                    contentScale = ContentScale.Crop,
                )
                Column(
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(
                            start = 24.dp * launchScale,
                            end = 24.dp * launchScale,
                            top = 276.dp * launchScale,
                        ),
                ) {
                    Text(
                        stringResource(R.string.welcome),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 27.sp * launchScale,
                            lineHeight = 32.sp * launchScale,
                            fontFamily = LaunchFont,
                        ),
                    )
                    Spacer(Modifier.height(18.dp * launchScale))
                    Text(
                        stringResource(R.string.launch_explanation),
                        color = Color(0xFFC8E0D9),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp * launchScale,
                            lineHeight = 17.sp * launchScale,
                            fontFamily = LaunchFont,
                        ),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp * launchScale)) {
                if (state.showPreAuthLanguage) {
                    Spacer(Modifier.height(32.dp * launchScale))
                    LanguagePicker(state.language, launchStyle = true, launchScale = launchScale) {
                        model.choosePreAuthLanguage(activity, it)
                    }
                }
                Spacer(Modifier.height(64.dp * launchScale + extraHeight))
                if (state.busy) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error?.let {
                    InlineNotice(it, error = true)
                    Spacer(Modifier.height(12.dp * launchScale))
                }
                if (state.showPreAuthLanguage || state.error != null) {
                    PrimaryAction(
                        text = stringResource(if (state.error != null) R.string.try_again else R.string.continue_label),
                        enabled = !state.busy,
                        containerColor = Teal,
                        minHeight = 56.dp * launchScale,
                        cornerRadius = 16.dp * launchScale,
                        labelStyle = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp * launchScale,
                            lineHeight = 17.sp * launchScale,
                            fontFamily = LaunchFont,
                        ),
                    ) { if (state.error != null) model.restore() else model.continueFromLaunch() }
                }
                if (state.showPreAuthLanguage && policyAvailable) {
                    Spacer(Modifier.height(27.dp * launchScale))
                    Text(
                        stringResource(R.string.privacy),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp * launchScale,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 17.sp * launchScale,
                            fontFamily = LaunchFont,
                        ),
                        color = Ink,
                    )
                    Spacer(Modifier.height(8.dp * launchScale))
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp * launchScale)
                            .background(SoftTeal, RoundedCornerShape(14.dp * launchScale))
                            .clickable(role = Role.Button, onClick = model::openPrivacyPolicy)
                            .padding(
                                horizontal = 16.dp * launchScale,
                                vertical = 14.dp * launchScale,
                            ),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.view_policy),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp * launchScale,
                                    lineHeight = 18.sp * launchScale,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = LaunchFont,
                                ),
                                color = Teal,
                            )
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null,
                                tint = Teal, modifier = Modifier.size(20.dp * launchScale))
                        }
                    }
                    Spacer(Modifier.height(36.dp * launchScale))
                }
            }
        }
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    accessibilityLabel: String,
    icon: Int,
    keyboardType: KeyboardType,
    scale: Float,
    fixedPrefix: String? = null,
    placeholderColor: Color = Color(0xFF586C68),
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                placeholder,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp * scale,
                    lineHeight = 18.sp * scale,
                    fontFamily = LaunchFont,
                ),
                color = placeholderColor,
            )
        },
        leadingIcon = {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(20.dp * scale),
            )
        },
        prefix = fixedPrefix?.let { prefix ->
            {
                Text(
                    prefix,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp * scale,
                        lineHeight = 18.sp * scale,
                        fontFamily = LaunchFont,
                        color = Ink,
                    ),
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.sp * scale,
            lineHeight = 18.sp * scale,
            fontFamily = LaunchFont,
            color = Ink,
        ),
        singleLine = true,
        shape = RoundedCornerShape(16.dp * scale),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF2D776F),
            unfocusedBorderColor = Border,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            cursorColor = Teal,
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp * scale)
            .semantics { contentDescription = accessibilityLabel },
    )
}

@Composable
private fun PhoneScreen(state: M01UiState, model: M01ViewModel, activity: Activity) {
    val policyAvailable = stringResource(R.string.privacy_policy_content).isNotBlank()
    BoxWithConstraints(Modifier.fillMaxSize().background(Canvas)) {
        val scale = (maxWidth.value / 360f).coerceIn(1f, 1.3f)
        val extraHeight = (maxHeight - 800.dp * scale).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().heightIn(min = 286.dp * scale)
                    .background(
                        Teal,
                        RoundedCornerShape(bottomStart = 28.dp * scale, bottomEnd = 28.dp * scale),
                    ),
            ) {
                Box(
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(start = 18.dp * scale, top = 50.dp * scale)
                        .size(58.dp * scale)
                        .background(Canvas, RoundedCornerShape(14.dp * scale)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.brand_emblem),
                        contentDescription = null,
                        modifier = Modifier.size(50.dp * scale),
                    )
                }
                Text(
                    stringResource(R.string.app_name),
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(start = 86.dp * scale, top = 66.dp * scale),
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp * scale,
                        lineHeight = 24.sp * scale,
                        fontFamily = LaunchFont,
                    ),
                )
                if (!state.codeSent) Image(
                    painter = painterResource(R.drawable.phone_route_motif),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.TopEnd)
                        .padding(end = 26.dp * scale, top = 107.dp * scale)
                        .size(112.dp * scale, 88.dp * scale),
                )
                Column(
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(start = 24.dp * scale, end = 24.dp * scale, top = 151.dp * scale),
                ) {
                    Text(
                        stringResource(if (state.codeSent) R.string.code_title else R.string.phone_title),
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 26.sp * scale,
                            lineHeight = 31.sp * scale,
                            fontFamily = LaunchFont,
                        ),
                    )
                    Spacer(Modifier.height(15.dp * scale))
                    Text(
                        if (state.codeSent) stringResource(R.string.code_description, state.phone.takeLast(2))
                        else stringResource(R.string.phone_description),
                        color = Color(0xFFC8E0D9),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp * scale,
                            lineHeight = 17.sp * scale,
                            fontFamily = LaunchFont,
                        ),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp * scale)) {
                Spacer(Modifier.height(32.dp * scale))
                Text(
                    stringResource(if (state.codeSent) R.string.code_step else R.string.phone_step),
                    color = Color(0xFF2D7770),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp * scale,
                        lineHeight = 15.sp * scale,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LaunchFont,
                    ),
                )
                Spacer(Modifier.height(12.dp * scale))
                Text(
                    stringResource(if (state.codeSent) R.string.code_hint else R.string.phone_label),
                    color = Ink,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp * scale,
                        lineHeight = 17.sp * scale,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = LaunchFont,
                    ),
                )
                Spacer(Modifier.height(12.dp * scale))
                if (state.codeSent) AuthField(
                    value = state.code,
                    onValueChange = model::setCode,
                    placeholder = stringResource(R.string.code_placeholder),
                    accessibilityLabel = stringResource(R.string.code_hint),
                    icon = R.drawable.code_field_icon,
                    keyboardType = KeyboardType.NumberPassword,
                    scale = scale,
                    placeholderColor = Ink,
                ) else AuthField(
                    value = state.phone,
                    onValueChange = model::setPhone,
                    placeholder = stringResource(R.string.phone_placeholder),
                    accessibilityLabel = stringResource(R.string.phone_hint),
                    icon = R.drawable.phone_field_icon,
                    keyboardType = KeyboardType.Number,
                    scale = scale,
                    fixedPrefix = "+91",
                )
                Spacer(Modifier.height(12.dp * scale))
                val issue = if (state.codeSent) state.codeIssue else null
                Text(
                    if (issue == null) stringResource(if (state.codeSent) R.string.code_help else R.string.phone_help)
                    else when (issue) {
                        CodeIssue.Required -> stringResource(R.string.code_required_error)
                        CodeIssue.Invalid -> stringResource(R.string.code_invalid_help)
                        CodeIssue.Expired -> stringResource(R.string.code_expired_help)
                        CodeIssue.RateLimited -> stringResource(R.string.code_rate_limited_help)
                        CodeIssue.Offline -> stringResource(R.string.code_offline_help)
                        CodeIssue.Other -> state.error.orEmpty()
                    },
                    color = if (issue == null) Color(0xFF586C68) else Color(0xFFC04E40),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp * scale,
                        lineHeight = 15.sp * scale,
                        fontFamily = LaunchFont,
                    ),
                )
                Spacer(Modifier.height(12.dp * scale))
                PrimaryAction(
                    text = stringResource(when {
                        !state.codeSent -> R.string.send_code
                        issue == CodeIssue.Expired -> R.string.request_new_code
                        issue == CodeIssue.RateLimited -> R.string.temporarily_unavailable
                        issue == CodeIssue.Offline -> R.string.retry_verification
                        else -> R.string.verify
                    }),
                    enabled = !state.busy && issue != CodeIssue.RateLimited,
                    containerColor = Teal,
                    minHeight = 56.dp * scale,
                    cornerRadius = 16.dp * scale,
                    labelStyle = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp * scale,
                        lineHeight = 17.sp * scale,
                        fontFamily = LaunchFont,
                    ),
                    trailingContent = {
                        if (!state.busy) {
                            Image(
                                painter = painterResource(R.drawable.action_arrow),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp * scale),
                            )
                        }
                    },
                ) {
                    if (!state.codeSent) model.requestCode(activity)
                    else if (issue == CodeIssue.Expired) model.requestCode(activity, resend = true)
                    else model.verifyCode()
                }
                if (state.busy) {
                    Spacer(Modifier.height(12.dp * scale))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.error?.takeIf { issue == null }?.let {
                    Spacer(Modifier.height(12.dp * scale))
                    InlineNotice(it, error = true)
                }
                if (state.codeSent) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(48.dp * scale),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            stringResource(if (issue == CodeIssue.Expired || issue == CodeIssue.RateLimited || issue == CodeIssue.Offline) R.string.edit_number else R.string.resend),
                            modifier = Modifier.clickable(role = Role.Button, enabled = !state.busy) {
                                if (issue == CodeIssue.Expired || issue == CodeIssue.RateLimited || issue == CodeIssue.Offline) model.back()
                                else model.requestCode(activity, resend = true)
                            }.padding(vertical = 15.dp * scale),
                            color = Teal,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp * scale,
                                lineHeight = 17.sp * scale,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = LaunchFont,
                            ),
                        )
                    }
                    Spacer(Modifier.height(9.dp * scale + extraHeight))
                } else Spacer(Modifier.height(31.dp * scale + extraHeight))
                LanguagePicker(
                    selected = state.language,
                    launchStyle = true,
                    launchScale = scale,
                    labelGap = 11.dp,
                ) { model.choosePreAuthLanguage(activity, it) }
                if (policyAvailable) {
                    Spacer(Modifier.height((if (state.codeSent) 30.dp else 38.dp) * scale))
                    Text(
                        stringResource(R.string.privacy),
                        color = Ink,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp * scale,
                            lineHeight = 17.sp * scale,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = LaunchFont,
                        ),
                    )
                    Spacer(Modifier.height((if (state.codeSent) 9.dp else 5.dp) * scale))
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp * scale)
                            .background(SoftTeal, RoundedCornerShape(16.dp * scale))
                            .clickable(role = Role.Button, onClick = model::openPrivacyPolicy)
                            .padding(horizontal = 12.dp * scale, vertical = 10.dp * scale),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.view_policy),
                                modifier = Modifier.weight(1f),
                                color = Teal,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp * scale,
                                    lineHeight = 16.sp * scale,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = LaunchFont,
                                ),
                            )
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null,
                                tint = Teal, modifier = Modifier.size(20.dp * scale))
                        }
                    }
                }
                Spacer(Modifier.height((if (state.codeSent) 34.dp else 56.dp) * scale))
            }
        }
    }
}

@Composable
private fun VisualHero(title: String, subtitle: String) {
    Box(Modifier.fillMaxWidth().height(286.dp)
        .background(Teal, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))) {
        Row(Modifier.padding(start = 18.dp, top = 50.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp).background(Canvas, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.brand_emblem), null, Modifier.size(50.dp))
            }
            Text(stringResource(R.string.app_name), Modifier.padding(start = 10.dp), color = Color.White,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontFamily = LaunchFont))
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 151.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 26.sp, lineHeight = 31.sp, fontFamily = LaunchFont))
            Spacer(Modifier.height(15.dp))
            Text(subtitle, color = Color(0xFFC8E0D9), style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp, lineHeight = 17.sp, fontFamily = LaunchFont))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Color(0xFF2D7770), style = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = LaunchFont))
}

@Composable
private fun NameScreen(state: M01UiState, model: M01ViewModel) {
    VisualHero(stringResource(R.string.name_title), stringResource(R.string.name_subtitle))
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(32.dp))
        SectionLabel(stringResource(R.string.profile_setup))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.name_hint), color = Ink, style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = LaunchFont))
        Spacer(Modifier.height(12.dp))
        val nameContentDescription = stringResource(R.string.name_hint)
        OutlinedTextField(
            value = state.name,
            onValueChange = model::setName,
            placeholder = { Text(stringResource(R.string.name_placeholder), color = Ink,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontFamily = LaunchFont)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, fontFamily = LaunchFont, color = Ink),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF2D776F), unfocusedBorderColor = Border,
                focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .semantics { contentDescription = nameContentDescription },
        )
        Spacer(Modifier.height(12.dp))
        Text(state.error ?: stringResource(R.string.name_helper),
            color = if (state.error == null) Color(0xFF667C77) else Color(0xFFC04E40),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontFamily = LaunchFont))
        Spacer(Modifier.height(12.dp))
        PrimaryAction(stringResource(R.string.save_name), enabled = !state.busy && state.name.isNotBlank(),
            containerColor = Teal, trailingContent = {
                if (state.name.isNotBlank()) Image(painterResource(R.drawable.action_arrow), null, Modifier.size(20.dp))
            }) { model.saveName() }
        if (state.busy) CircularProgressIndicator(Modifier.padding(top = 16.dp))
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun StatusCard(badge: String, title: String, detail: String, accent: Color) {
    Column(Modifier.fillMaxWidth().border(1.dp, if (accent == Color(0xFFAD6500)) accent else Border,
        RoundedCornerShape(16.dp)).background(Color.White, RoundedCornerShape(16.dp))
        .padding(18.dp)) {
        Text(badge, color = accent, modifier = Modifier.background(accent.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(10.dp))
        Text(title, color = Ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Color(0xFF667C77), style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp))
    }
}

@Composable
private fun RoleScreen(state: M01UiState, model: M01ViewModel) {
    val status = state.driverAccess?.status ?: state.account?.driverStatus
    val draft = status == "draft" || status == "applicant"
    val pending = status == "pending"
    val approved = status == "approved"
    val needsAttention = status in setOf("needsCorrection", "rejected", "eligibilityLost", "restricted", "suspended")
    DriverStepHeader(stringResource(R.string.role_access),
        stringResource(if (approved) R.string.switch_driver else R.string.driver_access),
        stringResource(R.string.passenger_stays_available), model::back)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(20.dp))
        Text(state.account?.displayName.orEmpty(), color = Ink,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = LaunchFont, fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.passenger_mode_remains), color = Color(0xFF667C77),
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(26.dp))
        StatusCard(
            badge = stringResource(when { approved -> R.string.approved_badge; pending -> R.string.review_badge; needsAttention -> R.string.access_needs_review_badge; draft -> R.string.draft_badge; else -> R.string.not_started_badge }),
            title = stringResource(when { approved -> R.string.driver_mode_available; pending -> R.string.application_under_review; needsAttention -> R.string.driver_access_needs_review; draft -> R.string.application_draft_title; else -> R.string.apply_to_drive }),
            detail = stringResource(when { approved -> R.string.driver_approved_detail; pending -> R.string.driver_pending_detail; needsAttention -> R.string.driver_access_needs_review_detail; draft -> R.string.application_draft_detail; else -> R.string.driver_not_started_detail }),
            accent = if (pending || needsAttention) Color(0xFFAD6500) else Color(0xFF287D65),
        )
        Spacer(Modifier.height(32.dp))
        PrimaryAction(stringResource(when { approved -> R.string.switch_driver; pending || needsAttention -> R.string.view_application_status; draft -> R.string.continue_application; else -> R.string.apply_to_drive }),
            enabled = !state.busy && state.error == null && status != "restricted", containerColor = Teal,
            onClick = model::openDriverDestination)
        if (state.busy) CircularProgressIndicator(Modifier.padding(top = 12.dp))
        if (state.error != null) {
            Spacer(Modifier.height(12.dp))
            InlineNotice(state.error, error = true)
            TextButton(onClick = model::openRole) { Text(stringResource(R.string.try_again)) }
        }
        TextButton(onClick = model::back, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.stay_passenger), color = Color(0xFF2D7770))
        }
        TextButton(onClick = model::openSettings) {
            Text(stringResource(R.string.settings), color = Color(0xFF2D7770))
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun DriverApplyScreen(state: M01UiState, model: M01ViewModel) {
    val started = state.driverApplication?.status != null
    DriverStepHeader(stringResource(R.string.driver_application_step),
        stringResource(R.string.driver_apply_title), stringResource(R.string.passenger_stays_available), model::back)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().background(SoftTeal, RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 18.dp)) {
            Text(stringResource(R.string.driver_required_documents_title), color = Teal,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.driver_required_documents_intro), color = Ink,
                style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(14.dp))
            listOf(
                R.string.profile_photo,
                R.string.driver_required_licence,
                R.string.masked_aadhaar,
                R.string.driver_required_rc,
            ).forEach { label ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.Top) {
                    Text("•", color = Teal, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(label), color = Ink,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Border))
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.driver_required_owner_note), color = Color(0xFF586C68),
                style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.driver_apply_next_title), color = Ink,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.driver_apply_next_detail), color = Color(0xFF586C68),
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
        PrimaryAction(stringResource(if (started) R.string.continue_to_identity else R.string.create_driver_profile),
            enabled = !state.busy && state.account?.accessStatus == "active",
            containerColor = Teal) {
            if (started) model.openDriverIdentity() else model.startDriverApplication()
        }
        if (state.error != null) {
            Spacer(Modifier.height(12.dp))
            InlineNotice(state.error, error = true)
        }
        if (state.busy) {
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        TextButton(onClick = model::returnPassenger,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.return_passenger), color = Color(0xFF2D7770))
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun DriverStepHeader(step: String, title: String, subtitle: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        DriverHeader(title, onBack)
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 14.dp)) {
            Text(step, color = Teal,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = DriverMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun EvidenceUploadRow(label: String, kind: String, uploaded: Boolean, enabled: Boolean,
                              busy: Boolean, uploading: Boolean = false, onUpload: (String) -> Unit) {
    val action = stringResource(if (uploaded) R.string.replace_document else R.string.upload_document)
    val status = stringResource(when {
        uploading -> R.string.evidence_uploading
        uploaded -> R.string.evidence_saved
        else -> R.string.evidence_missing
    })
    Box(Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(14.dp))
        .border(1.dp, Border, RoundedCornerShape(14.dp))
        .background(if (enabled) Color.White else SoftTeal)
        .clickable(enabled = enabled && !busy, role = Role.Button) { onUpload(kind) }
        .semantics { contentDescription = if (uploading) "$label: $status" else "$label: $status. $action" }) {
        Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, color = Color(0xFF586C68), maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp,
                        lineHeight = 17.sp, fontFamily = LaunchFont, fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_document_description), contentDescription = null,
                        tint = Color(0xFF586C68), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(status, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 16.sp, lineHeight = 22.sp, fontFamily = LaunchFont,
                            fontWeight = FontWeight.SemiBold))
                }
            }
            Box(Modifier.size(40.dp).background(if (uploading) Color(0xFFE8F0F4) else SoftTeal, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(when {
                    uploading -> R.drawable.ic_uploading_rounded
                    uploaded -> R.drawable.ic_upload_complete
                    else -> R.drawable.ic_upload_document
                }),
                    contentDescription = null,
                    tint = when {
                        uploading -> Color(0xFF236487)
                        uploaded -> Color(0xFF27735A)
                        else -> Teal
                    },
                    modifier = Modifier.size(24.dp))
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun DriverIdentityScreen(state: M01UiState, model: M01ViewModel) {
    var selectedKind by remember { mutableStateOf("profilePhoto") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.uploadEvidence(selectedKind, uri)
    }
    val applicationStatus = state.m02Draft?.status
    val available = applicationStatus in setOf("draft", "reopened", "needsCorrection", "approved")
    DriverStepHeader(stringResource(R.string.driver_step_one), stringResource(R.string.identity_evidence_title),
        stringResource(R.string.identity_evidence_subtitle), model::back)
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            .background(SoftTeal, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(stringResource(R.string.masked_aadhaar_notice), color = Color(0xFF586C68),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp, lineHeight = 18.sp, fontFamily = LaunchFont))
        }
        Spacer(Modifier.height(20.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            listOf(
                "profilePhoto" to R.string.profile_photo,
                "licenceFront" to R.string.licence_front,
                "licenceBack" to R.string.licence_back,
                "maskedAadhaar" to R.string.masked_aadhaar,
            ).forEach { (kind, label) ->
                val evidence = state.m02Draft?.evidence?.find { it.kind == kind }
                val editable = available && when (applicationStatus) {
                    "needsCorrection" -> evidence?.reviewStatus == "needsCorrection"
                    "approved" -> kind in setOf("profilePhoto", "licenceFront", "licenceBack")
                    else -> true
                }
                EvidenceUploadRow(stringResource(label), kind, kind in state.m02Draft?.evidenceKinds.orEmpty(),
                    editable, state.busy, state.uploadingKind == kind) {
                    selectedKind = it
                    launcher.launch(if (it == "profilePhoto") arrayOf("image/jpeg", "image/png")
                        else arrayOf("image/jpeg", "image/png", "application/pdf"))
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        val context = LocalContext.current
        val locale = LocalConfiguration.current.locales[0]
        val expiryLabel = stringResource(R.string.licence_expiry)
        val expiryText = state.licenceExpiry.takeIf { it.isNotBlank() }?.let { iso ->
            runCatching {
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(iso)
                date?.let { SimpleDateFormat("d MMM yyyy", locale).format(it) }
            }.getOrNull() ?: iso
        } ?: stringResource(R.string.select_date)
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(64.dp)
            .clip(RoundedCornerShape(14.dp)).border(1.dp, Border, RoundedCornerShape(14.dp))
            .background(Color.White).padding(horizontal = 14.dp)
            .clickable(enabled = available && !state.busy, role = Role.Button) {
                val calendar = Calendar.getInstance()
                runCatching {
                    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
                        .parse(state.licenceExpiry)
                }.getOrNull()?.let { calendar.time = it }
                DatePickerDialog(context, R.style.Theme_DriverDatePicker, { _, year, month, day ->
                    model.setLicenceExpiry("%04d-%02d-%02d".format(Locale.US, year, month + 1, day))
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
                    .apply { datePicker.minDate = System.currentTimeMillis() }.show()
            }.semantics { contentDescription = "$expiryLabel: $expiryText" }) {
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.licence_expiry), color = Color(0xFF586C68),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp,
                    lineHeight = 18.sp, fontFamily = LaunchFont, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_schedule_rounded), contentDescription = null,
                    tint = Color(0xFF586C68), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(expiryText, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 16.sp, lineHeight = 22.sp, fontFamily = LaunchFont,
                        fontWeight = FontWeight.SemiBold))
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(35.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            PrimaryAction(stringResource(R.string.save_and_continue), enabled = available && !state.busy &&
                state.licenceExpiry.isNotBlank(), containerColor = Teal,
                labelStyle = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp, fontFamily = LaunchFont)) {
                model.saveIdentityAndContinue()
            }
            if (state.busy) {
                Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            if (state.error != null) InlineNotice(state.error, error = true)
            state.m02Draft?.evidence?.filter { it.kind in setOf("profilePhoto", "licenceFront", "licenceBack", "maskedAadhaar") && it.reviewStatus == "needsCorrection" }?.forEach { item ->
                InlineNotice("${item.kind}: ${item.reason.orEmpty()}")
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = model::returnPassenger, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text(stringResource(R.string.save_draft), color = Teal,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp, fontFamily = LaunchFont))
        }
    }
}

@Composable
private fun VehicleDraftScreen(state: M01UiState, model: M01ViewModel) {
    var selectedKind by remember { mutableStateOf("rc") }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.uploadEvidence(selectedKind, uri)
    }
    val applicationStatus = state.m02Draft?.status
    val additional = applicationStatus == "approved" && state.m02Draft?.vehicleDraftStatus == "draft"
    val additionalCorrection = applicationStatus == "approved" && state.m02Draft?.vehicleDraftStatus == "pending" &&
        state.m02Draft?.evidence?.any { it.subjectId == state.m02Draft?.vehicleDraftId && it.reviewStatus == "needsCorrection" } == true
    val available = applicationStatus in setOf("draft", "reopened", "needsCorrection") || additional || additionalCorrection || state.vehicleRenewal
    val editableDetails = available && applicationStatus != "needsCorrection" && !additionalCorrection && !state.vehicleRenewal
    val documentSubject = if (additional || additionalCorrection) state.m02Draft?.vehicleDraftId else if (state.vehicleRenewal)
        state.selectedVehicleId else null
    val evidenceForVehicle = state.m02Draft?.evidence.orEmpty().filter { item ->
        item.subjectId == (documentSubject ?: state.m02Draft?.evidence?.firstOrNull { it.kind == "profilePhoto" }?.subjectId)
    }
    val ownerMismatch = state.ownerName.isNotBlank() &&
        !state.ownerName.equals(state.account?.displayName, ignoreCase = true)
    val requiredEvidence = (if (additional) emptySet() else setOf("profilePhoto", "licenceFront", "licenceBack", "maskedAadhaar")) + setOf("rc") +
        (if (ownerMismatch) setOf("ownerAuthorization") else emptySet())
    val readyToSubmit = state.vehicleSaved && state.rcExpiry.isNotBlank() &&
        (additional || state.licenceExpiry.isNotBlank()) &&
        (applicationStatus != "reopened" || state.m02Draft?.reopenEvidenceReady == true) &&
        (state.m02Draft?.evidence.orEmpty().filter { it.subjectId == documentSubject || (!additional && it.subjectId == state.m02Draft?.evidence?.firstOrNull { e -> e.kind == "profilePhoto" }?.subjectId) }
            .map { it.kind }.toSet()).containsAll(requiredEvidence)
    DriverStepHeader(stringResource(R.string.driver_step_two), stringResource(R.string.add_vehicle_title),
        stringResource(R.string.vehicle_approval_separate), model::back)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(20.dp))
        state.m02Draft?.let { InlineNotice(stringResource(R.string.owner_mismatch_notice)) }
        Spacer(Modifier.height(24.dp))
        DriverSectionTitle(stringResource(R.string.vehicle_type))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("bike" to R.string.bike, "car" to R.string.car,
                "eRickshaw" to R.string.e_rickshaw).forEach { (type, label) ->
                val selected = state.vehicleType == type
                Box(Modifier.weight(1f).heightIn(min = 50.dp)
                    .border(1.dp, if (selected) Teal else Border, RoundedCornerShape(14.dp))
                    .background(if (selected) SoftTeal else Color.White, RoundedCornerShape(14.dp))
                    .clickable(enabled = editableDetails && !state.busy, role = Role.RadioButton) {
                        model.setVehicleType(type)
                    }.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(label), color = if (selected) Teal else DriverMuted,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.Center)
                }
            }
        }
        OutlinedTextField(value = state.registrationNumber, onValueChange = model::setRegistrationNumber,
            label = { Text(stringResource(R.string.vehicle_registration)) }, singleLine = true,
            enabled = editableDetails && !state.busy, modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            colors = vehicleFieldColors())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = state.vehicleBrand, onValueChange = model::setVehicleBrand,
            label = { Text(stringResource(R.string.vehicle_brand)) }, singleLine = true,
            enabled = editableDetails && !state.busy, modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            colors = vehicleFieldColors())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = state.ownerName, onValueChange = model::setOwnerName,
            label = { Text(stringResource(R.string.owner_name)) }, singleLine = true,
            enabled = editableDetails && !state.busy, modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            colors = vehicleFieldColors())
        Spacer(Modifier.height(16.dp))
        val rcEvidence = evidenceForVehicle.find { it.kind == "rc" }
        EvidenceUploadRow(stringResource(R.string.rc_document), "rc",
            rcEvidence != null, available && ((applicationStatus != "needsCorrection" && !additionalCorrection) ||
                rcEvidence?.reviewStatus == "needsCorrection"), state.busy) {
            selectedKind = it
            launcher.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
        }
        if (ownerMismatch && !state.vehicleRenewal) EvidenceUploadRow(stringResource(R.string.owner_authorization), "ownerAuthorization",
            evidenceForVehicle.any { it.kind == "ownerAuthorization" }, available &&
                ((applicationStatus != "needsCorrection" && !additionalCorrection) ||
                    evidenceForVehicle.any { it.kind == "ownerAuthorization" && it.reviewStatus == "needsCorrection" }), state.busy) {
            selectedKind = it
            launcher.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
        }
        Spacer(Modifier.height(10.dp))
        val context = LocalContext.current
        val rcDateText = state.rcExpiry.ifBlank { stringResource(R.string.select_date) }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .border(1.dp, Border, RoundedCornerShape(14.dp)).background(Color.White)
            .clickable(enabled = available && applicationStatus != "needsCorrection" && !additionalCorrection && !state.busy, role = Role.Button) {
                val calendar = Calendar.getInstance()
                runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(state.rcExpiry) }
                    .getOrNull()?.let { calendar.time = it }
                DatePickerDialog(context, R.style.Theme_DriverDatePicker, { _, year, month, day ->
                    model.setRcExpiry("%04d-%02d-%02d".format(Locale.US, year, month + 1, day))
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
                    .apply { datePicker.minDate = System.currentTimeMillis() }.show()
            }.padding(14.dp)) {
            Text(stringResource(R.string.rc_expiry), color = Ink, style = MaterialTheme.typography.labelMedium)
            Text(rcDateText, color = Ink)
        }
        Spacer(Modifier.height(14.dp))
        if (state.vehicleRenewal) PrimaryAction(stringResource(R.string.submit_rc_renewal),
            enabled = !state.busy && state.rcExpiry.isNotBlank() && rcEvidence?.reviewStatus == "pending",
            containerColor = Teal) { model.saveVehicleRenewal() }
        else if (applicationStatus == "needsCorrection" || additionalCorrection) PrimaryAction(stringResource(R.string.application_status_title),
            enabled = !state.busy, containerColor = Teal) { model.openDriverStatus() }
        else PrimaryAction(stringResource(R.string.save_vehicle_draft), enabled = available && !state.busy &&
            state.registrationNumber.isNotBlank() && state.ownerName.isNotBlank(), containerColor = Teal) {
            model.saveVehicleDraft()
        }
        if (state.vehicleSaved && !state.vehicleRenewal && applicationStatus != "needsCorrection" && !additionalCorrection) {
            Spacer(Modifier.height(12.dp))
            PrimaryAction(stringResource(R.string.submit_for_review), enabled = available && !state.busy && readyToSubmit,
                containerColor = Teal) { model.submitDriverApplication() }
            if (!readyToSubmit) InlineNotice(stringResource(R.string.submit_requirements_error))
            if (applicationStatus == "reopened" && state.m02Draft?.reopenEvidenceReady != true)
                InlineNotice(stringResource(R.string.reopen_replace_notice))
        }
        if (state.error != null) InlineNotice(state.error, error = true)
        if (state.busy) CircularProgressIndicator(Modifier.padding(top = 12.dp))
        TextButton(onClick = model::returnPassenger,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.save_and_return))
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun vehicleFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    disabledTextColor = Ink,
    focusedLabelColor = Teal,
    unfocusedLabelColor = Ink,
    disabledLabelColor = Ink,
    focusedBorderColor = Teal,
    unfocusedBorderColor = Border,
    disabledBorderColor = Border,
    cursorColor = Teal,
    focusedContainerColor = Color.White,
    unfocusedContainerColor = Color.White,
    disabledContainerColor = Color.White,
)

@Composable
private fun DriverStatusScreen(state: M01UiState, model: M01ViewModel) {
    val status = state.m02Draft?.status
    val approved = status == "approved"
    val correction = status == "needsCorrection" || state.m02Draft?.evidence?.any { it.reviewStatus == "needsCorrection" } == true
    val rejected = status == "rejected"
    val badge = stringResource(when { rejected -> R.string.review_rejected_badge; correction -> R.string.correction_badge; approved -> R.string.approved_badge; else -> R.string.review_badge })
    val title = stringResource(when { rejected -> R.string.review_rejected_title; correction -> R.string.review_correction_title; approved -> R.string.review_approved_title; else -> R.string.review_pending_title })
    val detail = stringResource(when { rejected -> R.string.review_rejected_detail; correction -> R.string.review_correction_detail; approved -> R.string.driver_work_pending; else -> R.string.review_pending_detail })
    fun statusLabel(value: String?): Int = when (value) {
        "approved" -> R.string.approved_badge
        "needsCorrection" -> R.string.correction_badge
        else -> R.string.review_pending_title
    }
    DriverStepHeader(stringResource(R.string.review_in_progress), stringResource(R.string.application_status_title),
        stringResource(R.string.application_status_subtitle), model::back)
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(18.dp))
        StatusCard(badge, title, detail, if (rejected) Color(0xFFB44141) else if (correction) Color(0xFFAD6500) else if (approved) Color(0xFF287D65) else Color(0xFFAD6500))
        if (rejected && !state.m02Draft?.rejectionReason.isNullOrBlank()) {
            InlineNotice(state.m02Draft?.rejectionReason.orEmpty(), error = true)
        }
        Spacer(Modifier.height(20.dp))
        DriverApplyRow(stringResource(R.string.person_review), state.account?.displayName.orEmpty(),
            stringResource(statusLabel(state.m02Draft?.personStatus)))
        DriverApplyRow(stringResource(R.string.evidence_label),
            stringResource(R.string.document_count, state.m02Draft?.evidenceKinds?.size ?: 0),
            stringResource(R.string.evidence_summary))
        DriverApplyRow(stringResource(R.string.vehicle_review),
            stringResource(statusLabel(state.m02Draft?.vehicleStatus)))
        state.m02Draft?.evidence?.filter { it.reviewStatus == "needsCorrection" }?.forEach { item ->
            DriverApplyRow(item.kind, item.reason.orEmpty(), stringResource(R.string.correction_badge))
        }
        state.m02Draft?.vehicles?.forEach { vehicle ->
            DriverApplyRow(stringResource(R.string.vehicle_review), vehicle.registrationNumber ?: vehicle.vehicleId.take(12),
                "${vehicle.status} · ${vehicle.rcExpiry.orEmpty()}")
        }
        if (state.busy) CircularProgressIndicator(Modifier.padding(top = 12.dp))
        if (state.error != null) InlineNotice(state.error, error = true)
        Spacer(Modifier.height(28.dp))
        if (correction) PrimaryAction(stringResource(R.string.fix_requested_document),
            containerColor = Teal) {
            val flagged = state.m02Draft?.evidence?.firstOrNull { it.reviewStatus == "needsCorrection" }
            if (flagged?.kind in setOf("rc", "ownerAuthorization")) {
                val vehicle = state.m02Draft?.vehicles?.find { it.vehicleId == flagged?.subjectId }
                if (vehicle != null) model.openVehicleRenewal(vehicle.vehicleId) else model.openVehicleDraft()
            } else model.openDriverIdentity()
        }
        if (status == "reopened") PrimaryAction(stringResource(R.string.continue_to_identity),
            containerColor = Teal) { model.openDriverIdentity() }
        if (approved) PrimaryAction(stringResource(R.string.driver_documents_title),
            containerColor = Teal) { model.openDocuments() }
        PrimaryAction(stringResource(R.string.return_passenger), containerColor = Teal) {
            model.returnPassenger()
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun DriverDocumentsScreen(state: M01UiState, model: M01ViewModel) {
    val draft = state.m02Draft
    val now = System.currentTimeMillis()
    fun daysLeft(value: String?): Long? = runCatching {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(value ?: "")
        ((date!!.time - now) / 86400000L)
    }.getOrNull()
    val licenceDays = daysLeft(draft?.licenceExpiry)
    DriverStepHeader(stringResource(R.string.driver_documents_eyebrow),
        stringResource(R.string.driver_documents_title), stringResource(R.string.driver_documents_subtitle), model::back)
    if (draft == null) {
        Column(Modifier.fillMaxWidth().padding(24.dp)) {
            if (state.busy) CircularProgressIndicator(color = Teal)
            else InlineNotice(state.error ?: stringResource(R.string.duty_loading),
                error = state.error != null)
            if (!state.busy) TextButton(onClick = model::openDocuments) {
                Text(stringResource(R.string.try_again), color = Teal)
            }
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(18.dp))
        if (licenceDays != null && licenceDays <= 30) InlineNotice(
            stringResource(if (licenceDays < 0) R.string.licence_expired_notice else R.string.licence_expiry_notice,
                maxOf(0, licenceDays).toInt()))
        Spacer(Modifier.height(18.dp))
        Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 22.dp)) {
            DriverApplyRow(stringResource(R.string.driving_licence), draft?.licenceExpiry.orEmpty(),
                if (draft?.proposedLicenceExpiry != null) stringResource(R.string.renewal_pending) else
                    stringResource(R.string.approved_badge))
            draft?.vehicles?.forEach { vehicle ->
                DriverApplyRow(stringResource(R.string.vehicle_rc), vehicle.rcExpiry.orEmpty(),
                    "${vehicle.registrationNumber ?: vehicle.vehicleId.take(12)} · ${vehicle.status}")
                val rcDays = daysLeft(vehicle.rcExpiry)
                if (rcDays != null && rcDays <= 30) InlineNotice(
                    stringResource(if (rcDays < 0) R.string.rc_expired_notice else R.string.rc_expiry_notice,
                        maxOf(0, rcDays).toInt()))
                if (vehicle.status == "approved") TextButton(onClick = { model.openVehicleRenewal(vehicle.vehicleId) }) {
                    Text(stringResource(R.string.renew_rc))
                }
            }
            DriverApplyRow(stringResource(R.string.access_label),
                stringResource(when {
                    licenceDays != null && licenceDays < 0 -> R.string.licence_access_block
                    state.work?.personReady == true -> R.string.approved_badge
                    else -> R.string.review_pending_title
                }))
        }
        Spacer(Modifier.height(28.dp))
        PrimaryAction(stringResource(R.string.renew_licence), containerColor = Teal) { model.openDriverIdentity() }
        Spacer(Modifier.height(10.dp))
        PrimaryAction(stringResource(R.string.add_another_vehicle), containerColor = Teal,
            enabled = !state.busy && draft?.vehicleDraftStatus !in setOf("draft", "pending")) {
            model.beginAdditionalVehicle()
        }
        if (draft?.vehicleDraftStatus == "draft") PrimaryAction(stringResource(R.string.continue_vehicle_draft),
            containerColor = Teal) { model.openVehicleDraft() }
        if (state.error != null) InlineNotice(state.error, error = true)
        if (state.busy) CircularProgressIndicator(Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun DriverApplyRow(label: String, value: String, detail: String? = null) {
    Column(Modifier.fillMaxWidth().background(Color.White).padding(vertical = 7.dp, horizontal = 18.dp)) {
        Text(label, color = Color(0xFF667C77), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(3.dp))
        Text(value, color = Ink, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
        if (detail != null) Text(detail, color = Color(0xFF667C77), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Border))
    }
}

@Composable
private fun PrivacyPolicyScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(48.dp))
        Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 16.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back),
                    tint = Ink, modifier = Modifier.size(24.dp))
            }
            Text(stringResource(R.string.privacy_policy_title), modifier = Modifier.padding(start = 8.dp),
                color = Ink, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(24.dp))
            InlineNotice(stringResource(R.string.privacy_policy_demo_notice))
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.privacy_policy_content),
                color = Ink, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp))
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsScreen(state: M01UiState, model: M01ViewModel, activity: Activity) {
    val passengerSettings = state.settingsOrigin == M01Screen.PassengerBoundary
    val driverEntry = driverEntryAction(state.driverAccess?.status ?: state.account?.driverStatus)
    val policyAvailable = stringResource(R.string.privacy_policy_content).isNotBlank()
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(48.dp))
        Row(Modifier.fillMaxWidth().height(48.dp).padding(start = 16.dp, end = 24.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = model::back, enabled = !state.busy, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back),
                    tint = Ink, modifier = Modifier.size(24.dp))
            }
            Text(stringResource(R.string.language_settings), modifier = Modifier.padding(start = 8.dp),
                color = Ink, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold))
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(30.dp))
            Column(Modifier.fillMaxWidth().background(SoftTeal, RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("${state.account?.displayName.orEmpty()} · ${stringResource(if (state.settingsOrigin in setOf(M01Screen.Role, M01Screen.DriverHome, M01Screen.DriverApply, M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus)) R.string.driver_role else R.string.passenger_role)}",
                    color = Ink, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Spacer(Modifier.height(6.dp))
                Text(stringResource(if (state.settingsOrigin in setOf(M01Screen.Role, M01Screen.DriverHome, M01Screen.DriverApply, M01Screen.DriverIdentity, M01Screen.VehicleDraft, M01Screen.DriverStatus)) R.string.language_driver_context else R.string.language_passenger_context),
                    color = Color(0xFF667C77), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.language), color = Ink,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(14.dp))
            LanguagePicker(state.selectedLanguage, launchStyle = true, showLabel = false,
                onSelect = model::selectSettingsLanguage)
            Spacer(Modifier.height(34.dp))
            Text(stringResource(R.string.account_support), color = Ink,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(14.dp))
            val supportRows = buildList {
                if (policyAvailable) add(Triple(R.string.privacy, R.string.view_policy, true))
                add(Triple(R.string.help_short, R.string.contact_pending, false))
                add(Triple(R.string.deletion_request_short, R.string.link_pending, false))
            }
            supportRows.forEach { (title, detail, opensPolicy) ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    .border(1.dp, Border, RoundedCornerShape(12.dp))
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .then(if (opensPolicy) Modifier.clickable(role = Role.Button) {
                        model.openPrivacyPolicy()
                    } else Modifier)
                    .padding(horizontal = 16.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(title), modifier = Modifier.weight(1f), color = Ink,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(stringResource(detail), color = if (opensPolicy) Teal else Color(0xFF667C77),
                        style = MaterialTheme.typography.bodySmall)
                    if (opensPolicy) {
                        Spacer(Modifier.width(8.dp))
                        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null,
                            tint = Teal, modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (passengerSettings) {
                val title = when (driverEntry) {
                    DriverEntryAction.Switch -> R.string.switch_driver
                    DriverEntryAction.Apply -> R.string.apply_to_drive
                    DriverEntryAction.Continue -> R.string.continue_application
                    DriverEntryAction.Status -> R.string.view_application_status
                }
                val detail = when (driverEntry) {
                    DriverEntryAction.Switch -> R.string.driver_profile_found
                    DriverEntryAction.Apply -> R.string.driver_no_profile
                    DriverEntryAction.Continue -> R.string.draft_badge
                    DriverEntryAction.Status -> R.string.review_badge
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .border(1.dp, Border, RoundedCornerShape(12.dp))
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .clickable(enabled = !state.busy, role = Role.Button, onClick = model::openDriverDestination)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(title), modifier = Modifier.weight(1f), color = Ink,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(stringResource(detail), color = Color(0xFF667C77),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(if (passengerSettings) 26.dp else 56.dp))
            PrimaryAction(stringResource(R.string.save_language), !state.busy, containerColor = Teal) {
                model.saveSettings(activity)
            }
            if (state.busy) CircularProgressIndicator(Modifier.padding(top = 12.dp))
            state.error?.let { InlineNotice(it, error = true) }
            TextButton(onClick = model::signOut, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(stringResource(R.string.sign_out), color = Color(0xFF2D7770))
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
