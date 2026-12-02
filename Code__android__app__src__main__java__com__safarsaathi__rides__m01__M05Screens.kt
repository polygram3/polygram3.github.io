package com.safarsaathi.rides.m01

import android.location.Location
import android.graphics.Point
import android.view.View
import androidx.annotation.DrawableRes
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.MapColorScheme
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.safarsaathi.rides.BuildConfig
import com.safarsaathi.rides.R
import com.safarsaathi.rides.ui.components.InlineNotice
import com.safarsaathi.rides.ui.components.PrimaryAction
import com.safarsaathi.rides.ui.theme.Border
import com.safarsaathi.rides.ui.theme.Ink
import com.safarsaathi.rides.ui.theme.Teal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.roundToInt

private val muted = Color(0xFF607773)
private val mapFallback = Color(0xFFE8F0EC)
private const val PASSENGER_MAP_INITIAL_ZOOM = 15f

internal fun curvedRoutePoints(pickup: RidePoint, destination: RidePoint): List<RidePoint> {
    val middleLat = (pickup.lat + destination.lat) / 2
    val middleLng = (pickup.lng + destination.lng) / 2
    val longitudeScale = cos(Math.toRadians(middleLat)).coerceAtLeast(0.2)
    val east = (destination.lng - pickup.lng) * longitudeScale
    val north = destination.lat - pickup.lat
    val controlLat = middleLat + east * 0.3
    val controlLng = middleLng - north * 0.3 / longitudeScale
    return (0..32).map { step ->
        val t = step / 32.0
        val inverse = 1 - t
        RidePoint(
            inverse * inverse * pickup.lat + 2 * inverse * t * controlLat + t * t * destination.lat,
            inverse * inverse * pickup.lng + 2 * inverse * t * controlLng + t * t * destination.lng
        )
    }
}

internal fun routeCameraBearing(pickup: RidePoint, destination: RidePoint): Float {
    val latitude = (pickup.lat + destination.lat) / 2
    val east = (destination.lng - pickup.lng) * cos(Math.toRadians(latitude))
    val north = destination.lat - pickup.lat
    return ((Math.toDegrees(atan2(east, north)) - 90 + 360) % 360).toFloat()
}

private fun frameRoute(map: GoogleMap, mapView: MapView,
    route: Pair<RidePoint, RidePoint>, initialZoom: Float) {
    val density = mapView.resources.displayMetrics.density
    val topInset = minOf((88f * density).roundToInt(), mapView.height / 3)
    val bottomInset = minOf((24f * density).roundToInt(), mapView.height / 10)
    val boundsPadding = minOf((28f * density).roundToInt(), mapView.height / 10)
    map.setPadding(0, topInset, 0, bottomInset)
    if (route.first == route.second) {
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(
            LatLng(route.first.lat, route.first.lng), initialZoom))
    } else {
        val points = curvedRoutePoints(route.first, route.second)
        val bounds = LatLngBounds.builder().apply {
            points.forEach {
                include(LatLng(it.lat, it.lng))
            }
        }.build()
        map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds,
            mapView.width, mapView.height, boundsPadding))
        map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(map.cameraPosition)
            .bearing(routeCameraBearing(route.first, route.second))
            .zoom(minOf(map.cameraPosition.zoom, 16f)).build()))
        val projected = points.map { map.projection.toScreenLocation(LatLng(it.lat, it.lng)) }
        val width = (projected.maxOf { it.x } - projected.minOf { it.x }).toFloat()
        val height = (projected.maxOf { it.y } - projected.minOf { it.y }).toFloat()
        val availableWidth = (mapView.width - 2 * boundsPadding).coerceAtLeast(1)
        val availableHeight = (mapView.height - topInset - bottomInset - 2 * boundsPadding)
            .coerceAtLeast(1)
        val scale = maxOf(width / availableWidth, height / availableHeight, 1f)
        if (scale > 1f) map.moveCamera(CameraUpdateFactory.zoomTo(
            (map.cameraPosition.zoom - log2(scale.toDouble())).toFloat()))
        val centered = points.map { map.projection.toScreenLocation(LatLng(it.lat, it.lng)) }
        val midpoint = Point((centered.minOf { it.x } + centered.maxOf { it.x }) / 2,
            (centered.minOf { it.y } + centered.maxOf { it.y }) / 2)
        val routeCenter = map.projection.fromScreenLocation(midpoint)
        map.moveCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder(map.cameraPosition)
            .target(routeCenter).build()))
    }
}

@Composable
private fun ColumnScope.RideMapStage(title: String, center: RidePoint?, back: (() -> Unit)? = null,
    subtitle: String? = null,
    settings: (() -> Unit)? = null, pin: RidePoint? = null,
    @DrawableRes centerPin: Int? = null,
    currentLocation: RidePoint? = null,
    collapseNearPickupMarker: Boolean = false,
    showPickupAtCurrentLocation: Boolean = false,
    drivers: List<NearbyDriver> = emptyList(), route: Pair<RidePoint, RidePoint>? = null,
    onPoint: ((RidePoint) -> Unit)? = null,
    onDriverGroup: ((List<NearbyDriver>) -> Unit)? = null,
    status: String? = null, search: (@Composable () -> Unit)? = null,
    searchResults: (@Composable () -> Unit)? = null,
    searchInHeader: Boolean = false,
    homeHeader: Boolean = false,
    searchActive: Boolean = false,
    searchIconDescription: String? = null,
    onSearchClick: (() -> Unit)? = null,
    onMapGesture: (() -> Unit)? = null,
    onExpandSheet: (() -> Unit)? = null,
    requirePassengerLocation: Boolean = true,
    onLocationReady: (() -> Unit)? = null,
    onLocationReadinessChanged: ((Boolean) -> Unit)? = null,
    bottomControlInset: Dp = 0.dp,
    initialZoom: Float = 14f,
    fitRouteOnLoad: Boolean = false,
    mapWeight: Float = 0.55f) {
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var permissionVersion by remember { mutableIntStateOf(0) }
    val locationReadiness = remember(activity, permissionVersion, requirePassengerLocation) {
        if (!requirePassengerLocation) PermissionReadiness.Ready
        else activity?.let { PermissionGate.readiness(it, PermissionPurpose.PassengerLocation) }
            ?: PermissionReadiness.ServiceUnavailable
    }
    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionVersion++
        if (activity != null && PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) ==
            PermissionReadiness.Ready) onLocationReady?.invoke()
    }
    val locationSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        permissionVersion++
        if (activity != null && PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) ==
            PermissionReadiness.Ready) onLocationReady?.invoke()
    }
    DisposableEffect(lifecycle, requirePassengerLocation) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && requirePassengerLocation) permissionVersion++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val mapReady = locationReadiness == PermissionReadiness.Ready
    val latestReadinessCallback by rememberUpdatedState(onLocationReadinessChanged)
    LaunchedEffect(mapReady) { latestReadinessCallback?.invoke(mapReady) }
    Box(Modifier.fillMaxWidth().weight(mapWeight).background(mapFallback)) {
        if (mapReady && center != null) RideMap(center, pin, currentLocation, collapseNearPickupMarker,
            drivers, route, onPoint, onDriverGroup, onMapGesture, centerPin, bottomControlInset,
            showPickupAtCurrentLocation, initialZoom, fitRouteOnLoad)
        if (!mapReady) {
            Column(Modifier.align(Alignment.Center).fillMaxWidth(0.82f),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(96.dp).background(Teal.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_location_permission), contentDescription = null,
                        tint = Teal, modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.height(22.dp))
                val locationOff = locationReadiness in setOf(PermissionReadiness.GpsOff,
                    PermissionReadiness.ServiceUnavailable)
                Text(stringResource(if (locationOff) R.string.m05_location_services_title
                    else R.string.m05_location_permission_title), color = Ink,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(stringResource(when (locationReadiness) {
                    PermissionReadiness.GpsOff -> R.string.gps_off
                    PermissionReadiness.ServiceUnavailable -> R.string.location_service_unavailable
                    else -> R.string.m05_location_permission_detail
                }), color = muted, style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center)
                if (activity != null) {
                    Spacer(Modifier.height(24.dp))
                    val openSettings = locationReadiness in setOf(PermissionReadiness.Blocked,
                        PermissionReadiness.GpsOff, PermissionReadiness.ServiceUnavailable)
                    PrimaryAction(stringResource(if (openSettings) R.string.open_device_settings
                        else R.string.m05_grant_access),
                        trailingContent = {
                            Icon(painterResource(R.drawable.ic_location_permission),
                                contentDescription = null, modifier = Modifier.size(20.dp))
                        }) {
                        if (openSettings) locationSettings.launch(
                            PermissionGate.settingsIntent(activity, locationReadiness))
                        else {
                            RecoveryStore.markPermissionAsked(activity, PermissionPurpose.PassengerLocation)
                            permissionRequest.launch(PermissionGate.requiredPermissions(
                                PermissionPurpose.PassengerLocation))
                        }
                    }
                }
            }
            if (back != null) IconButton(onClick = back,
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding()
                    .padding(start = 16.dp, top = 14.dp)
                    .size(52.dp).background(Color.White, RoundedCornerShape(15.dp))) {
                Icon(painterResource(R.drawable.ic_arrow_back),
                    contentDescription = stringResource(R.string.back), tint = Teal)
            }
        }
        if (mapReady) Column(Modifier.fillMaxWidth().statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f)
                    .then(if (homeHeader) Modifier.shadow(6.dp, RoundedCornerShape(22.dp)) else Modifier)
                    .background(Color.White, RoundedCornerShape(if (homeHeader) 22.dp else 15.dp))
                    .height(if (subtitle == null || homeHeader) 52.dp else 64.dp)
                    .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (back != null) IconButton(onClick = back, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back), tint = Teal)
                    }
                    if (homeHeader && search != null) {
                        Icon(painterResource(R.drawable.ic_search), contentDescription = null,
                            tint = Ink, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.width(12.dp))
                    }
                    if (search != null && (back == null || searchInHeader && searchActive))
                        Box(Modifier.weight(1f)) { search() }
                    else Column(Modifier.weight(1f)) {
                        Text(title, color = Ink, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        if (subtitle != null) Text(subtitle, color = muted,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    if (searchInHeader && !searchActive && onSearchClick != null)
                        IconButton(onClick = onSearchClick, modifier = Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_search),
                                contentDescription = searchIconDescription,
                                tint = Teal)
                        }
                }
                if (settings != null) TextButton(onClick = settings,
                    modifier = Modifier
                        .then(if (homeHeader) Modifier.shadow(6.dp, RoundedCornerShape(20.dp)) else Modifier)
                        .background(Color.White, RoundedCornerShape(if (homeHeader) 20.dp else 15.dp))
                        .height(52.dp)) {
                    Text("☰", color = Ink)
                }
            }
            if (back != null && search != null && !searchInHeader) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(52.dp)
                    .background(Color.White, RoundedCornerShape(15.dp))
                    .padding(horizontal = 16.dp), contentAlignment = Alignment.CenterStart) {
                    search()
                }
            }
            if (searchResults != null) searchResults()
            if (status != null && searchResults == null) {
                Spacer(Modifier.height(16.dp))
                Row(Modifier
                    .then(if (homeHeader) Modifier.shadow(4.dp, RoundedCornerShape(20.dp)) else Modifier)
                    .background(Color.White, RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (homeHeader) {
                        Box(Modifier.size(10.dp).background(Color(0xFF0DAA76), CircleShape))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(status, color = if (homeHeader) Ink else Teal,
                        style = if (homeHeader) MaterialTheme.typography.labelMedium
                            else MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (mapReady && onExpandSheet != null) TextButton(onClick = onExpandSheet,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(bottom = 20.dp).background(Color.White, RoundedCornerShape(20.dp))) {
            Text(stringResource(R.string.m05_show_ride_options), color = Teal)
        }
    }
}

@Composable
private fun ColumnScope.RideSheet(eyebrow: String?, title: String, detail: String? = null,
                      sheetWeight: Float = 0.45f,
                      sheetHeight: Dp? = null,
                      wrapContent: Boolean = false,
                      onCollapse: (() -> Unit)? = null,
                      handleDescription: String? = null,
                      scrollState: ScrollState = rememberScrollState(),
                      sheetModifier: Modifier = Modifier,
                      uppercaseEyebrow: Boolean = true,
                      headerTrailing: (@Composable () -> Unit)? = null,
                      content: @Composable () -> Unit) {
    val sizeModifier = when {
        sheetHeight != null -> Modifier.height(sheetHeight)
        wrapContent -> Modifier
        else -> Modifier.weight(sheetWeight)
    }
    Column(Modifier.fillMaxWidth().then(sizeModifier).then(sheetModifier).background(Color.White,
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
        .verticalScroll(scrollState).padding(20.dp).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(16.dp)
            .then(if (handleDescription != null) Modifier.semantics {
                contentDescription = handleDescription
            } else Modifier)
            .clickable(enabled = onCollapse != null, role = Role.Button) { onCollapse?.invoke() },
            contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(40.dp).height(4.dp)
                .background(Border, RoundedCornerShape(4.dp)))
        }
        Spacer(Modifier.height(16.dp))
        if (eyebrow != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (uppercaseEyebrow) eyebrow.uppercase() else eyebrow, color = Teal,
                    style = if (uppercaseEyebrow) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                headerTrailing?.invoke()
            }
            Spacer(Modifier.height(5.dp))
        }
        Text(title, color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (detail != null) {
            Spacer(Modifier.height(5.dp))
            Text(detail, color = muted, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun HomeRideSheet(title: String, detail: String?, showRideBanner: Boolean,
                          onCollapse: () -> Unit, content: @Composable () -> Unit) {
    val expandMapLabel = stringResource(R.string.m05_home_expand_map)
    Column(Modifier.fillMaxWidth()
        .background(Color.White, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
        .navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(28.dp)
            .clickable(role = Role.Button, onClick = onCollapse)
            .semantics { contentDescription = expandMapLabel },
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(54.dp).height(5.dp)
                .background(Color(0xFF9AAEB3), RoundedCornerShape(4.dp)))
        }
        if (showRideBanner) {
            Image(painterResource(R.drawable.home_ride_banner),
                contentDescription = listOfNotNull(title, detail).joinToString(". "),
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxWidth().aspectRatio(1280f / 462f))
        } else {
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(86.dp)) {
                HomeCityArtwork(Modifier.align(Alignment.BottomEnd).size(width = 150.dp, height = 86.dp))
                Column(Modifier.align(Alignment.CenterStart).padding(end = 64.dp)) {
                    Text(title, color = Ink, style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                    if (detail != null) {
                        Spacer(Modifier.height(5.dp))
                        Text(detail, color = muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) { content() }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HomeCityArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val mint = Color(0xFFB9EDE4)
        val skyline = Color(0xFF8EDDD4)
        val bottom = size.height
        val unit = size.width / 174f
        listOf(30f to 38f, 49f to 62f, 70f to 80f, 94f to 55f,
            113f to 68f, 134f to 43f).forEach { (x, height) ->
            drawRect(skyline.copy(alpha = 0.55f),
                topLeft = Offset(x * unit, bottom - height * unit),
                size = androidx.compose.ui.geometry.Size(15f * unit, height * unit))
        }
        val hill = Path().apply {
            moveTo(0f, bottom)
            cubicTo(size.width * 0.35f, bottom * 0.65f,
                size.width * 0.62f, bottom * 0.69f, size.width, bottom * 0.47f)
            lineTo(size.width, bottom)
            close()
        }
        drawPath(hill, mint.copy(alpha = 0.75f))
    }
}

@Composable
private fun HomeRideRoute(pickup: RidePoint?, destination: RidePoint?,
                          pickupName: String?, destinationName: String?,
                          onPickup: (() -> Unit)?, onDestination: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(20.dp))
        .border(1.dp, Color(0xFFE4ECE9), RoundedCornerShape(20.dp))
        .background(Color.White, RoundedCornerShape(20.dp))) {
        HomeRouteRow(stringResource(R.string.pickup_label),
            pickupName ?: if (pickup == null) stringResource(R.string.pickup_not_selected)
                else stringResource(R.string.m05_home_current_location),
            pickup = true, onClick = onPickup)
        Box(Modifier.fillMaxWidth().padding(start = 70.dp, end = 18.dp)
            .height(1.dp).background(Color(0xFFE1E9E6)))
        HomeRouteRow(stringResource(R.string.destination_label),
            destinationName ?: if (destination == null) stringResource(R.string.destination_not_selected)
                else stringResource(R.string.m05_home_pinned_on_map),
            pickup = false, onClick = onDestination)
    }
}

@Composable
private fun HomeRouteRow(label: String, value: String, pickup: Boolean, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().clickable(enabled = onClick != null, role = Role.Button) {
        onClick?.invoke()
    }.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            if (pickup) Box(Modifier.size(18.dp).background(Color(0xFF0DAA76), CircleShape)
                .border(3.dp, Color(0xFFE4F5EE), CircleShape))
            else Icon(painterResource(R.drawable.ic_home_destination), contentDescription = null,
                tint = Color(0xFFEF3B46), modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), color = muted, style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(value, color = Ink, style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) {
            if (pickup) Box(Modifier.size(42.dp)
                .background(Color(0xFFE6F8F1), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_home_navigation), contentDescription = null,
                    tint = Teal, modifier = Modifier.size(23.dp))
            } else Text("›", color = Ink, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun HomeRideAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White,
            disabledContainerColor = Color(0xFFE3EBE7), disabledContentColor = Color(0xFF516C65)),
        shape = RoundedCornerShape(28.dp)) {
        Icon(painterResource(R.drawable.ic_home_navigation), contentDescription = null,
            modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RideAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White,
            disabledContainerColor = Color(0xFFE3EBE7), disabledContentColor = Color(0xFF516C65)),
        shape = RoundedCornerShape(12.dp)) { Text(label) }
}

@Composable
private fun RideError(message: String?) {
    if (message != null) {
        InlineNotice(message, error = true)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun RideRoute(pickup: RidePoint?, destination: RidePoint?,
                      pickupName: String? = null, destinationName: String? = null,
                      onPickup: (() -> Unit)? = null, onDestination: (() -> Unit)? = null,
                      showCoordinates: Boolean = true) {
    Column(Modifier.fillMaxWidth().border(1.dp, Border, RoundedCornerShape(14.dp))) {
        RouteInputRow(stringResource(R.string.pickup_label),
            pickupName ?: if (pickup == null) stringResource(R.string.pickup_not_selected)
                else stringResource(R.string.m05_map_pin), pickup?.takeIf { showCoordinates }?.label(), onPickup)
        Box(Modifier.fillMaxWidth().height(1.dp).background(Border))
        RouteInputRow(stringResource(R.string.destination_label),
            destinationName ?: if (destination == null) stringResource(R.string.destination_not_selected)
                else stringResource(R.string.m05_map_pin), destination?.takeIf { showCoordinates }?.label(), onDestination)
    }
}

@Composable
private fun RouteInputRow(label: String, value: String, coordinates: String?, onClick: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
        .padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = Teal, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), color = muted, style = MaterialTheme.typography.labelSmall)
            Text(value, color = Ink, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold)
            if (coordinates != null) Text(coordinates, color = muted,
                style = MaterialTheme.typography.labelSmall)
        }
        if (onClick != null) Text("›", color = Teal, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
internal fun RideMap(center: RidePoint, pin: RidePoint? = null, currentLocation: RidePoint? = null,
                    collapseNearPickupMarker: Boolean = false,
                    drivers: List<NearbyDriver> = emptyList(),
                    route: Pair<RidePoint, RidePoint>? = null, onPoint: ((RidePoint) -> Unit)? = null,
                    onDriverGroup: ((List<NearbyDriver>) -> Unit)? = null,
                    onMapGesture: (() -> Unit)? = null, @DrawableRes centerPin: Int? = null,
                    bottomControlInset: Dp = 0.dp,
                    showPickupAtCurrentLocation: Boolean = false,
                    initialZoom: Float = 14f,
                    fitRouteOnLoad: Boolean = false) {
    if (!BuildConfig.HAS_MAPS_KEY) {
        Box(Modifier.fillMaxSize().background(mapFallback), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.m05_map_key_needed), color = muted,
                style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    val context = LocalContext.current
    val vehicleIcons = remember { M05VehicleMarkerIcons() }
    val pickupLabel = stringResource(R.string.pickup_label)
    val destinationLabel = stringResource(R.string.destination_label)
    val currentLocationLabel = stringResource(R.string.m05_current_location)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val mapView = remember(context) { MapView(context) }
    var map by remember { mutableStateOf<GoogleMap?>(null) }
    var cameraInitialized by remember(mapView) { mutableStateOf(false) }
    var centerSelectionPending by remember(mapView) { mutableStateOf(false) }
    val staticMarkers = remember { mutableListOf<Marker>() }
    val liveMarkers = remember { mutableMapOf<String, Marker>() }
    val routeLines = remember { mutableListOf<Polyline>() }
    val markerMotion = remember { M05VehicleMarkerMotion() }
    var locationPixel by remember { mutableStateOf<android.graphics.Point?>(null) }
    val currentLocationNow by rememberUpdatedState(currentLocation)
    val onPointNow by rememberUpdatedState(onPoint)
    val centerPinNow by rememberUpdatedState(centerPin)
    val onDriverGroupNow by rememberUpdatedState(onDriverGroup)
    val onMapGestureNow by rememberUpdatedState(onMapGesture)
    val routeNow by rememberUpdatedState(route)
    val fitRouteOnLoadNow by rememberUpdatedState(fitRouteOnLoad)
    val initialZoomNow by rememberUpdatedState(initialZoom)
    DisposableEffect(mapView, lifecycle) {
        mapView.onCreate(null)
        var started = false
        var resumed = false
        var destroyed = false
        fun updateLocationPixel() {
            locationPixel = currentLocationNow?.let { point ->
                map?.projection?.toScreenLocation(LatLng(point.lat, point.lng))
            }
        }
        val layoutListener = View.OnLayoutChangeListener { _, left, top, right, bottom,
            oldLeft, oldTop, oldRight, oldBottom ->
            val sizeChanged = right - left != oldRight - oldLeft ||
                bottom - top != oldBottom - oldTop
            mapView.post {
                if (!destroyed) {
                    updateLocationPixel()
                    if (sizeChanged && fitRouteOnLoadNow) {
                        val activeMap = map
                        val activeRoute = routeNow
                        if (activeMap != null && activeRoute != null) {
                            frameRoute(activeMap, mapView, activeRoute, initialZoomNow)
                            cameraInitialized = true
                        }
                    }
                }
            }
        }
        mapView.addOnLayoutChangeListener(layoutListener)
        fun start() { if (!started) { mapView.onStart(); started = true } }
        fun resume() { start(); if (!resumed) { mapView.onResume(); resumed = true } }
        fun pause() { if (resumed) { mapView.onPause(); resumed = false } }
        fun stop() { pause(); if (started) { mapView.onStop(); started = false } }
        fun destroy() { if (!destroyed) { stop(); mapView.onDestroy(); destroyed = true } }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) start()
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resume()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> start()
                Lifecycle.Event.ON_RESUME -> resume()
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP -> stop()
                Lifecycle.Event.ON_DESTROY -> destroy()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        mapView.getMapAsync { googleMap ->
            if (destroyed) return@getMapAsync
            googleMap.uiSettings.isMapToolbarEnabled = false
            googleMap.uiSettings.isMyLocationButtonEnabled = false
            googleMap.setMapColorScheme(MapColorScheme.LIGHT)
            googleMap.setOnCameraMoveListener {
                updateLocationPixel()
            }
            googleMap.setOnCameraMoveStartedListener { reason ->
                if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                    if (centerPinNow != null) centerSelectionPending = true
                    onMapGestureNow?.invoke()
                }
            }
            googleMap.setOnCameraIdleListener {
                updateLocationPixel()
                if (centerSelectionPending && centerPinNow != null) {
                    centerSelectionPending = false
                    val target = googleMap.cameraPosition.target
                    onPointNow?.invoke(RidePoint(target.latitude, target.longitude))
                }
            }
            googleMap.setOnMapClickListener { position ->
                if (centerPinNow != null) {
                    onMapGestureNow?.invoke()
                    centerSelectionPending = true
                    googleMap.animateCamera(CameraUpdateFactory.newLatLng(position))
                } else if (onPointNow == null) onMapGestureNow?.invoke()
                else onPointNow?.invoke(RidePoint(position.latitude, position.longitude))
            }
            googleMap.setOnMarkerClickListener { marker ->
                val group = marker.tag as? List<*>
                val selected = group?.filterIsInstance<NearbyDriver>().orEmpty()
                if (selected.isNotEmpty()) { onDriverGroupNow?.invoke(selected); true } else false
            }
            map = googleMap
            mapView.post { if (!destroyed) updateLocationPixel() }
        }
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.removeOnLayoutChangeListener(layoutListener)
            map?.setOnMapClickListener(null)
            map?.setOnMarkerClickListener(null)
            map?.setOnCameraMoveListener(null)
            map?.setOnCameraMoveStartedListener(null)
            map?.setOnCameraIdleListener(null)
            markerMotion.cancelAll()
            destroy()
        }
    }
    LaunchedEffect(map, center, initialZoom, route, fitRouteOnLoad) {
        if (fitRouteOnLoad && route != null) return@LaunchedEffect
        val activeMap = map ?: return@LaunchedEffect
        val target = LatLng(center.lat, center.lng)
        if (!cameraInitialized) {
            activeMap.moveCamera(CameraUpdateFactory.newLatLngZoom(target, initialZoom))
            cameraInitialized = true
        } else {
            val shown = activeMap.cameraPosition.target
            if (abs(shown.latitude - center.lat) > 1e-7 || abs(shown.longitude - center.lng) > 1e-7)
                activeMap.animateCamera(CameraUpdateFactory.newLatLng(target))
        }
    }
    LaunchedEffect(map, route, fitRouteOnLoad) {
        val activeMap = map ?: return@LaunchedEffect
        val activeRoute = route?.takeIf { fitRouteOnLoad } ?: return@LaunchedEffect
        mapView.doOnLayout {
            mapView.post {
                if (map === activeMap && mapView.width > 0 && mapView.height > 0) {
                    frameRoute(activeMap, mapView, activeRoute, initialZoom)
                    cameraInitialized = true
                }
            }
        }
    }
    LaunchedEffect(map, currentLocation) {
        locationPixel = if (currentLocation == null) null else map?.projection?.toScreenLocation(
            LatLng(currentLocation.lat, currentLocation.lng))
    }
    LaunchedEffect(map, pin, currentLocation, collapseNearPickupMarker, route,
        pickupLabel, destinationLabel) {
        staticMarkers.forEach { it.remove() }
        staticMarkers.clear()
        routeLines.forEach { it.remove() }
        routeLines.clear()
        if (route == null) pin?.let { pickup ->
            val distance = FloatArray(1)
            if (currentLocation != null) Location.distanceBetween(pickup.lat, pickup.lng,
                currentLocation.lat, currentLocation.lng, distance)
            if (!collapseNearPickupMarker || currentLocation == null || distance[0] > 150f) {
                map?.addMarker(MarkerOptions().position(LatLng(pickup.lat, pickup.lng))
                    .title(pickupLabel)
                    .icon(BitmapDescriptorFactory.fromResource(R.drawable.map_pickup))
                    .anchor(0.5f, 1f))?.let(staticMarkers::add)
            }
        }
        route?.let { (a, b) ->
            map?.addMarker(MarkerOptions().position(LatLng(a.lat, a.lng))
                .title(pickupLabel)
                .icon(BitmapDescriptorFactory.fromResource(R.drawable.map_pickup))
                .anchor(0.5f, 1f))?.let(staticMarkers::add)
            map?.addMarker(MarkerOptions().position(LatLng(b.lat, b.lng))
                .title(destinationLabel)
                .icon(BitmapDescriptorFactory.fromResource(R.drawable.map_destination))
                .anchor(0.5f, 1f))?.let(staticMarkers::add)
            map?.addPolyline(PolylineOptions()
                .addAll(curvedRoutePoints(a, b).map { LatLng(it.lat, it.lng) })
                .width(5f * context.resources.displayMetrics.density)
                .color(android.graphics.Color.rgb(18, 73, 68)))?.let(routeLines::add)
        }
    }
    LaunchedEffect(map, drivers) {
        val activeMap = map ?: return@LaunchedEffect
        val groups = groupNearbyDrivers(drivers)
        fun keyFor(group: List<NearbyDriver>): String =
            if (group.size == 1) "driver:${group.first().driverId}:${group.first().vehicleType}"
            else "cluster:${group.first().vehicleType}:${group.map { it.driverId }.sorted().joinToString(",")}"
        val activeKeys = groups.map(::keyFor).toSet()
        liveMarkers.keys.toList().filterNot(activeKeys::contains).forEach { key ->
            markerMotion.cancel(key)
            liveMarkers.remove(key)?.remove()
        }
        groups.forEach { group ->
            val key = keyFor(group)
            val lat = group.map { it.point.lat }.average()
            val lng = group.map { it.point.lng }.average()
            val title = if (group.size == 1) group.first().displayName else "${group.size} drivers"
            val existing = liveMarkers[key]
            if (existing == null) {
                activeMap.addMarker(MarkerOptions().position(LatLng(lat, lng)).title(title)
                    .icon(vehicleIcons.icon(group.first().vehicleType))
                    .anchor(0.5f, 0.5f).flat(true))?.let { marker ->
                        marker.tag = group
                        liveMarkers[key] = marker
                    }
            } else {
                existing.title = title
                existing.tag = group
                val target = RidePoint(lat, lng)
                if (group.size == 1) markerMotion.glide(key, existing, target)
                else existing.position = LatLng(lat, lng)
            }
        }
    }
    val recenterLabel = stringResource(R.string.m05_recenter)
    val pulse by rememberInfiniteTransition(label = "location pulse").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse progress")
    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
        if (showPickupAtCurrentLocation && currentLocation != null) locationPixel?.let { pixel ->
            Image(painterResource(R.drawable.map_pickup), contentDescription = pickupLabel,
                modifier = Modifier.align(Alignment.TopStart).offset {
                    IntOffset(pixel.x - 12.dp.roundToPx(), pixel.y - 48.dp.roundToPx())
                }.size(width = 24.dp, height = 40.dp))
        }
        if (currentLocation != null) Canvas(Modifier.fillMaxSize()
            .semantics { contentDescription = currentLocationLabel }) {
            locationPixel?.let { pixel ->
                val point = Offset(pixel.x.toFloat(), pixel.y.toFloat())
                val green = Color(0xFF0D9B67)
                drawCircle(green.copy(alpha = 0.28f * (1f - pulse)),
                    radius = (12.dp.toPx() + 19.dp.toPx() * pulse), center = point)
                drawCircle(Color.White, radius = 11.dp.toPx(), center = point)
                drawCircle(green, radius = 8.dp.toPx(), center = point)
            }
        }
        if (centerPin != null) Image(painterResource(centerPin),
            contentDescription = stringResource(if (centerPin == R.drawable.map_pickup)
                R.string.pickup_label else R.string.destination_label),
            modifier = Modifier.align(Alignment.Center).offset(y = (-20).dp)
                .size(width = 24.dp, height = 40.dp))
        IconButton(onClick = {
            val target = currentLocation ?: center
            if (centerPin != null) centerSelectionPending = true
            val activeMap = map
            if (fitRouteOnLoad && route != null && activeMap != null)
                frameRoute(activeMap, mapView, route, initialZoom)
            else activeMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(
                LatLng(target.lat, target.lng), initialZoom))
        }, modifier = Modifier.align(Alignment.BottomEnd)
            .then(if (bottomControlInset > 0.dp) Modifier.navigationBarsPadding()
                .padding(bottom = bottomControlInset) else Modifier)
            .padding(16.dp)
            .size(48.dp).background(Color.White, RoundedCornerShape(14.dp))) {
            Icon(painterResource(R.drawable.ic_my_location), contentDescription = recenterLabel,
                tint = Teal)
        }
    }
}

@Composable
fun ColumnScope.PassengerM05Home(state: M01UiState, model: M01ViewModel) {
    val ride = state.ride
    val activity = LocalActivity.current
    val context = LocalContext.current
    val citySearch = remember(context) { M05CitySearch(context) }
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var session by remember { mutableStateOf(AutocompleteSessionToken.newInstance()) }
    var suggestions by remember { mutableStateOf<List<CitySuggestion>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selecting by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var mapExpanded by remember { mutableStateOf(false) }
    var locationReady by remember(activity) { mutableStateOf(activity != null &&
        PermissionGate.readiness(activity, PermissionPurpose.PassengerLocation) == PermissionReadiness.Ready) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(search, retry) {
        val query = search.trim()
        suggestions = emptyList()
        searchError = false
        if (query.length < 2) {
            searching = false
        } else {
            searching = true
            delay(300)
            citySearch.predict(query, session).fold(
                onSuccess = { suggestions = it },
                onFailure = { searchError = true },
            )
            searching = false
        }
    }
    LaunchedEffect(Unit) { if (ride.towns.isEmpty()) model.refreshRideTowns() }
    LaunchedEffect(lifecycle, activity, ride.selectedTownId) {
        if (ride.selectedTownId != null && activity != null)
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.refreshHomeAvailability(activity)
            }
    }
    LaunchedEffect(lifecycle, ride.pickup, ride.towns, ride.radiusKm, ride.request?.status) {
        if (ride.pickup != null &&
            serviceTownForCity(ride.towns, ride.pickup) != null &&
            ride.request?.status !in setOf("pending", "accepted")) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(15_000)
                    model.refreshHomeDrivers(ride.radiusKm, background = true)
                }
            }
        }
    }
    val center = ride.pickup ?: ride.towns.firstOrNull { it.townId == ride.selectedTownId }?.center
    val showTownResults = search.trim().length >= 2
    val active = ride.request?.status in setOf("pending", "accepted")
    Column(Modifier.fillMaxWidth().weight(1f)) {
            RideMapStage(stringResource(R.string.nearby_erickshaws), center, settings = model::openSettings,
                homeHeader = true,
                onLocationReady = { activity?.let(model::refreshHomeAvailability) },
                onLocationReadinessChanged = { ready ->
                    locationReady = ready
                    if (!ready) mapExpanded = false
                },
                pin = ride.pickup, currentLocation = ride.currentLocation, collapseNearPickupMarker = true,
                showPickupAtCurrentLocation = true,
                drivers = ride.drivers,
                status = if (ride.drivers.isNotEmpty())
                    stringResource(R.string.m05_available_now, ride.drivers.size) else null,
                search = {
                    BasicTextField(search, { search = it; suggestions = emptyList(); searchError = false },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
                        decorationBox = { inner ->
                            Box {
                                if (search.isEmpty()) Text(stringResource(R.string.m05_search_town), color = muted)
                                inner()
                            }
                        })
                }, searchResults = if (showTownResults) {{
                    Column(Modifier.fillMaxWidth(0.80f).padding(top = 8.dp)
                        .background(Color.White, RoundedCornerShape(15.dp)).padding(vertical = 4.dp)) {
                        if (searching || selecting) Text(stringResource(R.string.m05_searching_cities),
                            color = muted, modifier = Modifier.padding(14.dp))
                        else if (searchError) TextButton(onClick = { retry++ }) {
                            Text(stringResource(R.string.m05_city_search_error), color = Teal)
                        }
                        else if (suggestions.isEmpty()) Text(stringResource(R.string.m05_no_matching_towns),
                            color = muted, modifier = Modifier.padding(14.dp))
                        suggestions.forEach { city ->
                            Column(Modifier.fillMaxWidth()
                                .clickable {
                                    if (!selecting) scope.launch {
                                        selecting = true
                                        citySearch.resolve(city, session).fold(
                                            onSuccess = { selected ->
                                                model.selectSearchedCity(selected)
                                                search = ""
                                                session = AutocompleteSessionToken.newInstance()
                                                focusManager.clearFocus()
                                                keyboard?.hide()
                                            },
                                            onFailure = { searchError = true },
                                        )
                                        selecting = false
                                    }
                                }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(city.name, color = Ink)
                                if (city.detail.isNotBlank()) Text(city.detail, color = muted,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }} else null, onMapGesture = {
                    mapExpanded = true
                    search = ""
                    focusManager.clearFocus()
                    keyboard?.hide()
                },
                onExpandSheet = if (mapExpanded) {{ mapExpanded = false }} else null,
                initialZoom = PASSENGER_MAP_INITIAL_ZOOM,
                mapWeight = 1f)
            if (locationReady && !mapExpanded) HomeRideSheet(when {
                active -> stringResource(R.string.m05_active_title)
                ride.drivers.isEmpty() -> stringResource(R.string.m05_searching_title)
                else -> stringResource(R.string.m05_home_book_ride)
            }, when {
                active -> stringResource(R.string.m05_active_request)
                ride.drivers.isEmpty() -> stringResource(R.string.m05_searching_hint)
                else -> stringResource(R.string.m05_home_ride_hint)
            }, showRideBanner = !active && ride.drivers.isNotEmpty(),
                onCollapse = { mapExpanded = true }) {
                RideError(state.error)
                if (ride.towns.isEmpty()) Text(stringResource(R.string.m05_no_towns), color = muted)
                if (active || ride.drivers.isNotEmpty()) {
                    HomeRideRoute(ride.pickup, ride.destination, ride.pickupLabel, ride.destinationLabel,
                        onPickup = if (active || state.busy) null else model::openRidePickup,
                        onDestination = if (active || state.busy || ride.pickup == null) null
                            else model::confirmRidePickup)
                    Spacer(Modifier.height(14.dp))
                }
                when {
                    state.fare.agreement?.status == "booked" -> HomeRideAction(
                        stringResource(R.string.m06_resume_booking), onClick = model::openAssignedRide)
                    active -> HomeRideAction(stringResource(R.string.m05_resume_request), onClick = model::resumeRideRequest)
                    ride.drivers.isEmpty() -> HomeRideAction(stringResource(R.string.m05_searching_button), enabled = false) {}
                    else -> HomeRideAction(stringResource(if (ride.pickup == null) R.string.choose_pickup
                        else R.string.m05_set_destination),
                        enabled = !state.busy && ride.towns.isNotEmpty() &&
                            state.account?.accessStatus == "active",
                        onClick = if (ride.pickup == null) model::openRidePickup
                            else model::confirmRidePickup)
                }
            }
    }
}

@Composable
fun PassengerM05ComingSoon(state: M01UiState, model: M01ViewModel) {
    Column(Modifier.fillMaxSize().background(Color(0xFFF6F8F6))
        .statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        TextButton(onClick = model::openPassengerHome) {
            Text(stringResource(R.string.m05_search_again), color = Teal)
        }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.m05_soon_title), color = Ink,
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.m05_soon_detail,
            state.ride.unavailableCity.orEmpty()), color = muted,
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        RideAction(stringResource(R.string.m05_search_again), onClick = model::openPassengerHome)
    }
}

@Composable
fun ColumnScope.PassengerM05Pin(state: M01UiState, model: M01ViewModel, pickupStep: Boolean) {
    val ride = state.ride
    val context = LocalContext.current
    val placeSearch = remember(context) { M05CitySearch(context) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember(pickupStep) { mutableStateOf("") }
    var session by remember(pickupStep) { mutableStateOf(AutocompleteSessionToken.newInstance()) }
    var suggestions by remember(pickupStep) { mutableStateOf<List<CitySuggestion>>(emptyList()) }
    var searching by remember(pickupStep) { mutableStateOf(false) }
    var selecting by remember(pickupStep) { mutableStateOf(false) }
    var searchError by remember(pickupStep) { mutableStateOf(false) }
    var retry by remember(pickupStep) { mutableIntStateOf(0) }
    var searchActive by remember(pickupStep) { mutableStateOf(false) }
    val searchFocusRequester = remember(pickupStep) { FocusRequester() }
    LaunchedEffect(searchActive) {
        if (searchActive) {
            searchFocusRequester.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(query, retry) {
        val text = query.trim()
        suggestions = emptyList()
        searchError = false
        if (text.length < 2) searching = false
        else {
            searching = true
            delay(300)
            placeSearch.predict(text, session, citiesOnly = false).fold(
                onSuccess = { suggestions = it }, onFailure = { searchError = true })
            searching = false
        }
    }
    val town = ride.towns.firstOrNull { it.townId == ride.selectedTownId }
    val center = if (pickupStep) ride.pickup ?: ride.currentLocation ?: town?.center
        else ride.destination ?: ride.pickup ?: town?.center
    Box(Modifier.fillMaxWidth().weight(1f)) {
        Column(Modifier.fillMaxSize()) {
            RideMapStage(stringResource(if (pickupStep) R.string.m05_set_pickup else R.string.m05_set_destination),
                center, back = model::back, pin = if (pickupStep) null else ride.pickup,
                centerPin = if (pickupStep) R.drawable.map_pickup else R.drawable.map_destination,
                currentLocation = ride.currentLocation,
                onPoint = if (pickupStep) model::setRidePickup else model::setRideDestination,
                searchInHeader = true, searchActive = searchActive,
                searchIconDescription = stringResource(if (pickupStep)
                    R.string.m05_search_pickup else R.string.m05_search_destination),
                onSearchClick = { searchActive = true },
                search = {
                    BasicTextField(query, { query = it; suggestions = emptyList(); searchError = false },
                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocusRequester), singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Ink),
                        decorationBox = { inner -> Box {
                            if (query.isEmpty()) Text(stringResource(
                                if (pickupStep) R.string.m05_search_pickup else R.string.m05_search_destination),
                                color = muted)
                            inner()
                        } })
                }, searchResults = if (searchActive && query.trim().length >= 2) {{
            Column(Modifier.fillMaxWidth(0.80f).padding(top = 8.dp)
                .background(Color.White, RoundedCornerShape(15.dp)).padding(vertical = 4.dp)) {
                if (searching || selecting) Text(stringResource(R.string.m05_searching_places),
                    color = muted, modifier = Modifier.padding(14.dp))
                else if (searchError) TextButton(onClick = { retry++ }) {
                    Text(stringResource(R.string.m05_city_search_error), color = Teal)
                }
                else if (suggestions.isEmpty()) Text(stringResource(R.string.m05_no_places),
                    color = muted, modifier = Modifier.padding(14.dp))
                suggestions.forEach { place ->
                    Column(Modifier.fillMaxWidth().clickable {
                        if (!selecting) scope.launch {
                            selecting = true
                            placeSearch.resolve(place, session).fold(onSuccess = { selected ->
                                if (pickupStep) model.selectRidePickupPlace(selected)
                                else model.selectRideDestinationPlace(selected)
                                query = ""
                                session = AutocompleteSessionToken.newInstance()
                                searchActive = false
                                focusManager.clearFocus()
                                keyboard?.hide()
                            }, onFailure = { searchError = true })
                            selecting = false
                        }
                    }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(place.name, color = Ink)
                        if (place.detail.isNotBlank()) Text(place.detail, color = muted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
                }} else null,
                onMapGesture = {
                    searchActive = false
                    query = ""
                    focusManager.clearFocus()
                    keyboard?.hide()
                }, bottomControlInset = 66.dp,
                initialZoom = PASSENGER_MAP_INITIAL_ZOOM,
                mapWeight = 1f)
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp)) {
            RideError(state.error)
            RideAction(stringResource(if (pickupStep) R.string.m05_confirm_pickup
                else R.string.m05_confirm_drop),
                enabled = !state.busy && if (pickupStep) ride.pickup != null else ride.destination != null,
                onClick = if (pickupStep) model::confirmRidePickup else model::confirmRideDestination)
        }
    }
}

@Composable
fun ColumnScope.PassengerM05Drivers(state: M01UiState, model: M01ViewModel) {
    val ride = state.ride
    var selectedGroup by remember(ride.drivers) { mutableStateOf<List<NearbyDriver>?>(null) }
    var sheetExpanded by remember { mutableStateOf(false) }
    val sheetScroll = rememberScrollState()
    val dragThreshold = with(LocalDensity.current) { 24.dp.toPx() }
    val sheetDrag = remember(sheetExpanded, sheetScroll, dragThreshold) {
        object : NestedScrollConnection {
            private var dragged = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !sheetExpanded && available.y < 0f) {
                    dragged -= available.y
                    if (dragged >= dragThreshold) {
                        sheetExpanded = true
                        return available
                    }
                } else dragged = 0f
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset,
                                      source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && sheetExpanded &&
                    sheetScroll.value == 0 && available.y > 0f) {
                    dragged += available.y
                    if (dragged >= dragThreshold) {
                        sheetExpanded = false
                        return available
                    }
                } else dragged = 0f
                return Offset.Zero
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val sheetHeight by animateDpAsState(
            if (sheetExpanded) maxHeight - minOf(136.dp, maxHeight * 0.2f)
            else maxHeight * 0.45f,
            animationSpec = tween(300), label = "driver sheet height")
        Column(Modifier.fillMaxSize()) {
            RideMapStage(stringResource(R.string.m05_choose_driver), ride.pickup, back = model::back,
                subtitle = stringResource(R.string.m05_choose_driver_detail),
                pin = ride.pickup, currentLocation = ride.currentLocation,
                drivers = ride.drivers, onDriverGroup = { group ->
                    if (group.size == 1) model.selectRideDriver(group.first().driverId)
                    else selectedGroup = group
                }, onMapGesture = { sheetExpanded = false },
                status = if (sheetExpanded) null else
                    stringResource(R.string.m05_available_now, ride.drivers.size),
                initialZoom = PASSENGER_MAP_INITIAL_ZOOM, mapWeight = 1f)
            RideSheet(stringResource(R.string.m05_grouped_markers),
                if (ride.drivers.size == 1) stringResource(R.string.m05_driver_count_one)
                    else stringResource(R.string.m05_driver_count, ride.drivers.size),
                stringResource(R.string.m05_approximate_notice), uppercaseEyebrow = false,
                sheetHeight = sheetHeight, scrollState = sheetScroll,
                sheetModifier = Modifier.nestedScroll(sheetDrag),
                onCollapse = { sheetExpanded = !sheetExpanded },
                handleDescription = stringResource(if (sheetExpanded) R.string.m05_show_map
                    else R.string.m05_expand_driver_list),
                headerTrailing = {
                    Text(stringResource(R.string.m05_sort_nearest), color = Teal,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.background(Teal.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp))
                }) {
                RideError(state.error)
                if (state.busy) Text(stringResource(R.string.checking_account), color = muted)
                if (!state.busy && ride.drivers.isEmpty()) {
                    Text(stringResource(R.string.m05_no_drivers), color = muted)
                    Spacer(Modifier.height(10.dp))
                    if (ride.radiusKm == 3) RideAction(stringResource(R.string.m05_expand_search)) {
                        model.searchRideDrivers(5)
                    } else TextButton(onClick = model::back) {
                        Text(stringResource(R.string.m05_change_pickup))
                    }
                }
                (selectedGroup ?: ride.drivers).sortedBy { it.distanceKm }.forEach { driver ->
                    NearbyDriverCard(driver, onSelect = { model.selectRideDriver(driver.driverId) })
                }
                if (selectedGroup != null) TextButton(onClick = { selectedGroup = null }) {
                    Text(stringResource(R.string.m05_view_all_drivers), color = Teal)
                }
            }
        }
    }
}

@Composable
private fun NearbyDriverCard(driver: NearbyDriver, onSelect: (() -> Unit)? = null) {
    val typeLabel = stringResource(when (driver.vehicleType) {
        RideVehicleType.TWO_WHEELER -> R.string.bike
        RideVehicleType.AUTO_RICKSHAW -> R.string.e_rickshaw
        RideVehicleType.CAR -> R.string.car
    })
    val vehicleArtwork = when (driver.vehicleType) {
        RideVehicleType.TWO_WHEELER -> R.drawable.choose_driver_bike
        RideVehicleType.AUTO_RICKSHAW -> R.drawable.choose_driver_auto
        RideVehicleType.CAR -> R.drawable.choose_driver_car
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)
        .border(1.dp, Teal, RoundedCornerShape(18.dp))
        .background(Color(0xFFF8FCFA), RoundedCornerShape(18.dp))
        .padding(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).background(Teal.copy(alpha = 0.10f), CircleShape),
                contentAlignment = Alignment.Center) {
                Text(driver.displayName.trim().take(1).uppercase(), color = Teal,
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(driver.displayName, color = Ink, style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(typeLabel, color = Teal, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                driver.vehicleBrand?.trim()?.takeIf { it.isNotEmpty() }?.let { brand ->
                    Text(brand, color = muted, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(5.dp))
                Text("${driver.distanceKm} km", color = muted,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Image(painterResource(vehicleArtwork), contentDescription = null,
                modifier = Modifier.size(width = 104.dp, height = 72.dp), contentScale = ContentScale.Fit)
        }
        if (onSelect != null) {
            Spacer(Modifier.height(12.dp))
            RideAction(stringResource(R.string.m05_select_driver), onClick = onSelect)
        }
    }
}

@Composable
fun ColumnScope.PassengerM05Review(state: M01UiState, model: M01ViewModel) {
    val ride = state.ride
    val driver = ride.selectedDriver
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val reviewSheetMaxHeight = maxHeight * 0.8f
        Column(Modifier.fillMaxSize()) {
            RideMapStage(stringResource(R.string.m05_review_request), ride.pickup, back = model::back,
                pin = ride.pickup,
                drivers = listOfNotNull(driver),
                route = if (ride.pickup != null && ride.destination != null)
                    ride.pickup to ride.destination else null,
                fitRouteOnLoad = true,
                mapWeight = 1f)
            RideSheet(stringResource(R.string.m05_ready), stringResource(R.string.m05_review_request),
                wrapContent = true, uppercaseEyebrow = false,
                sheetModifier = Modifier.heightIn(max = reviewSheetMaxHeight)
                    .testTag("review_request_sheet")) {
                RideError(state.error)
                if (state.error != null) {
                    TextButton(onClick = { model.searchRideDrivers(ride.radiusKm) }) {
                        Text(stringResource(R.string.m05_choose_another), color = Teal)
                    }
                    TextButton(onClick = model::refreshPassengerRide) {
                        Text(stringResource(R.string.m05_check_status), color = Teal)
                    }
                }
                if (driver != null) {
                    NearbyDriverCard(driver)
                    Spacer(Modifier.height(14.dp))
                }
                HomeRideRoute(ride.pickup, ride.destination, ride.pickupLabel, ride.destinationLabel,
                    onPickup = null, onDestination = null)
                Spacer(Modifier.height(14.dp))
                HomeRideAction(stringResource(R.string.m05_request_ride),
                    enabled = !state.busy && driver != null,
                    onClick = model::sendRideRequest)
            }
        }
    }
}

@Composable
fun ColumnScope.PassengerM05Status(state: M01UiState, model: M01ViewModel) {
    val request = state.ride.request
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(request?.requestId, request?.status) {
        while (request?.status == "pending") {
            delay(2_000)
            now = System.currentTimeMillis()
            model.refreshRideRequest()
        }
    }
    val seconds = request?.let { maxOf(0, ((it.acceptBy - now + 999) / 1000).toInt()) } ?: 0
    val statusLabel = when {
        state.error != null -> stringResource(R.string.m05_reconnecting)
        request?.status == "pending" -> stringResource(R.string.m05_waiting_seconds, seconds)
        request?.status == "accepted" -> stringResource(R.string.m05_request_accepted)
        request?.status == "declined" -> stringResource(R.string.m05_request_declined)
        request?.status == "expired" -> stringResource(R.string.m05_request_expired)
        request?.status == "cancelled" -> stringResource(R.string.m05_request_cancelled)
        else -> stringResource(R.string.m05_request_status)
    }
    val title = when {
        state.error != null -> stringResource(R.string.m05_status_unavailable)
        request?.status == "pending" -> stringResource(R.string.m05_request_sent)
        else -> statusLabel
    }
    val detail = when {
        state.error != null -> null
        request?.status == "pending" -> stringResource(R.string.m05_wait_detail)
        request?.status == "accepted" -> stringResource(R.string.m05_accepted_next)
        else -> null
    }
    val selectedDriver = state.ride.selectedDriver?.takeIf { it.driverId == request?.driverId }
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
        val statusSheetMaxHeight = maxHeight * 0.8f
        Column(Modifier.fillMaxSize()) {
            RideMapStage(stringResource(R.string.m05_request_status), request?.pickup,
                currentLocation = state.ride.currentLocation,
                route = request?.let { it.pickup to it.destination },
                status = statusLabel, fitRouteOnLoad = true, mapWeight = 1f)
            RideSheet(if (request?.status == "pending" || state.error != null) statusLabel
                else stringResource(R.string.m05_request_status), title, detail, wrapContent = true,
                uppercaseEyebrow = false,
                sheetModifier = Modifier.heightIn(max = statusSheetMaxHeight)
                    .testTag("request_status_sheet")) {
                RideError(state.error)
                if (selectedDriver != null) {
                    NearbyDriverCard(selectedDriver)
                    Spacer(Modifier.height(14.dp))
                }
                HomeRideRoute(request?.pickup, request?.destination,
                    state.ride.pickupLabel?.takeIf { state.ride.pickup == request?.pickup }
                        ?: stringResource(R.string.m05_home_pinned_on_map),
                    state.ride.destinationLabel?.takeIf { state.ride.destination == request?.destination }
                        ?: stringResource(R.string.m05_home_pinned_on_map),
                    onPickup = null, onDestination = null)
                Spacer(Modifier.height(14.dp))
                if (state.error != null) {
                    RideAction(stringResource(R.string.m05_check_status), onClick = model::refreshRideRequest)
                } else if (request?.status == "accepted") {
                    RideAction(stringResource(R.string.m06_continue_fare), onClick = model::openFareAgreement)
                } else if (request?.status in setOf("pending", "accepted")) {
                    Button(onClick = model::cancelRideRequest, enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White,
                            disabledContainerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.38f),
                            disabledContentColor = Color.White.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(28.dp)) {
                        Text(stringResource(R.string.m05_cancel_request),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    RideAction(stringResource(if (request?.status == "cancelled")
                        R.string.m05_back_to_map else R.string.m05_choose_another), onClick = {
                        if (request?.status == "cancelled") model.openPassengerHome()
                        else model.searchRideDrivers()
                    })
                }
            }
        }
    }
}

@Composable
fun ColumnScope.DriverM05Incoming(state: M01UiState, model: M01ViewModel) {
    val request = state.ride.incomingSelected
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(request?.requestId, request?.status) {
        while (request?.status == "pending") {
            delay(2_000)
            now = System.currentTimeMillis()
            model.refreshIncomingSelected()
        }
    }
    val seconds = request?.let { maxOf(0, ((it.acceptBy - now + 999) / 1000).toInt()) } ?: 0
    RideMapStage(stringResource(R.string.m05_incoming_title), request?.pickup,
        requirePassengerLocation = false,
        back = if (request?.status == "pending") null else model::back,
        route = request?.let { it.pickup to it.destination },
        status = if (request?.status == "pending") stringResource(R.string.m05_respond_seconds, seconds)
            else request?.status.orEmpty(), mapWeight = 0.50f)
    RideSheet(stringResource(R.string.m05_new_request),
        stringResource(R.string.m05_incoming_title), sheetWeight = 0.50f) {
        RideError(state.error)
        RideRoute(request?.pickup, request?.destination)
        if (!request?.passengerName.isNullOrBlank()) Text(request!!.passengerName!!, color = Ink,
            style = MaterialTheme.typography.bodyMedium)
        if (!request?.vehicleRegistration.isNullOrBlank()) Text(request!!.vehicleRegistration!!,
            color = muted, style = MaterialTheme.typography.bodySmall)
        request?.landmark?.takeIf { it.isNotBlank() }?.let { Text(it, color = muted) }
        Spacer(Modifier.height(12.dp))
        InlineNotice(if (request?.status == "accepted") stringResource(R.string.m05_accepted_next)
            else stringResource(R.string.m05_respond_seconds, seconds) + "\n" +
                stringResource(R.string.m05_fare_next))
        Text(stringResource(R.string.m05_locked_alert_note), color = muted,
            style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(14.dp))
        val canRespond = request?.status == "pending" && seconds > 0 && !state.busy && state.error == null
        if (request?.status == "pending") {
            RideAction(stringResource(R.string.m05_accept_request), enabled = canRespond) {
                model.respondIncomingRide(true)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { model.respondIncomingRide(false) }, enabled = canRespond,
                modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.m05_decline_request)) }
        }
        if (state.error != null) TextButton(onClick = model::refreshIncomingSelected) {
            Text(stringResource(R.string.m05_check_status), color = Teal)
        }
        if (request?.status == "accepted") TextButton(onClick = model::openFareAgreement) {
            Text(stringResource(R.string.m06_continue_fare), color = Teal)
        } else if (request?.status != "pending") Text(stringResource(R.string.m05_request_no_longer_pending), color = muted)
    }
}
