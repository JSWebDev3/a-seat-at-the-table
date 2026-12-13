package com.seatatthetable.app.feature.seats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.seatatthetable.app.BuildConfig
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AreaPin
import com.seatatthetable.app.core.data.AreaSummary
import com.seatatthetable.app.core.data.Areas
import com.seatatthetable.app.core.data.areaSummaries
import com.seatatthetable.app.core.ui.ElevatedSection
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.SectionTitle
import kotlinx.coroutines.launch

private const val CITY_ZOOM = 11f
private const val AREA_ZOOM = 13f

private fun AreaPin.latLng() = LatLng(lat, lng)

/**
 * Open iftars by area. With a Maps API key this is a Google map with one pin per area.
 * Without a key it shows the same areas as a list, so the app still works for the demo.
 */
@Composable
fun AreaMapView(items: List<SeatItem>, onOpenSeat: (String) -> Unit, modifier: Modifier = Modifier) {
    val byId = remember(items) { items.associateBy { it.seat.id } }
    val summaries = remember(items) { areaSummaries(items.map { it.seat }) }
    if (items.isEmpty()) {
        EmptyState(
            R.drawable.ic_map,
            "No open seats match",
            "Try another day or remove a filter.",
            modifier.fillMaxWidth(),
        )
        return
    }
    val context = LocalContext.current
    // Google Maps runs inside Google Play services. Some phones and online emulators don't have it
    // (or have an old copy); then the map would crash, so show the same areas as a list instead.
    val playServicesReady = remember {
        runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
    }
    if (BuildConfig.MAPS_ENABLED && playServicesReady) {
        GoogleAreaMap(summaries, byId, onOpenSeat, modifier)
    } else {
        AreasWithoutMap(summaries, byId, onOpenSeat, modifier, missingKey = !BuildConfig.MAPS_ENABLED)
    }
}

@Composable
private fun GoogleAreaMap(
    summaries: List<AreaSummary>,
    byId: Map<String, SeatItem>,
    onOpenSeat: (String) -> Unit,
    modifier: Modifier,
) {
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = summaries.firstOrNull { it.area == selectedName }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(Areas.center.latLng(), CITY_ZOOM)
    }
    val scope = rememberCoroutineScope()
    val unmapped = summaries.filter { it.pin == null }
    val circleFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val circleStroke = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)

    // If filters remove the selected area, close its panel.
    LaunchedEffect(summaries) { if (selected == null) selectedName = null }

    fun select(summary: AreaSummary) {
        selectedName = summary.area
        summary.pin?.let { pin ->
            scope.launch { camera.animate(CameraUpdateFactory.newLatLngZoom(pin.latLng(), AREA_ZOOM), 600) }
        }
    }

    Box(modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            properties = MapProperties(isMyLocationEnabled = false, isBuildingEnabled = false),
            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false, myLocationButtonEnabled = false),
            mapColorScheme = ComposeMapColorScheme.FOLLOW_SYSTEM,
            onMapClick = { selectedName = null },
            contentPadding = PaddingValues(bottom = if (selected != null) 220.dp else 0.dp),
        ) {
            summaries.forEach { summary ->
                val pin = summary.pin ?: return@forEach
                // A soft circle shows "somewhere in this area", never a street.
                Circle(
                    center = pin.latLng(),
                    radius = Areas.CIRCLE_RADIUS_M,
                    fillColor = circleFill,
                    strokeColor = circleStroke,
                    strokeWidth = 3f,
                    clickable = true,
                    onClick = { select(summary) },
                )
                MarkerComposable(
                    summary.area,
                    summary.seats.size,
                    summary.area == selectedName,
                    state = rememberUpdatedMarkerState(position = pin.latLng()),
                    title = summary.area,
                    onClick = {
                        select(summary)
                        true
                    },
                ) {
                    AreaPinLabel(summary, selected = summary.area == selectedName)
                }
            }
        }

        if (unmapped.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 8.dp),
            ) {
                items(unmapped, key = { it.area }) { summary ->
                    AssistChip(
                        onClick = { select(summary) },
                        label = { Text("${summary.area} (${summary.seats.size})") },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_location_on), null, Modifier.size(18.dp)) },
                    )
                }
            }
        }

        val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
        AnimatedContent(
            targetState = selected,
            contentKey = { it?.area },
            transitionSpec = {
                (slideInVertically(slideSpec) { it } + fadeIn()) togetherWith
                    (slideOutVertically { it } + fadeOut()) using SizeTransform(clip = false)
            },
            modifier = Modifier.align(Alignment.BottomCenter),
            label = "area panel",
        ) { summary ->
            if (summary != null) {
                AreaPanel(summary, byId, onOpenSeat, onClose = { selectedName = null })
            }
        }
    }
}

/** The label drawn on the map for one area: name plus how many iftars are open there. */
@Composable
private fun AreaPinLabel(summary: AreaSummary, selected: Boolean) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(50),
        shadowElevation = 4.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(painterResource(R.drawable.ic_restaurant), null, Modifier.size(16.dp))
            Text(
                "${summary.area}  ${summary.seats.size}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun AreaPanel(
    summary: AreaSummary,
    byId: Map<String, SeatItem>,
    onOpenSeat: (String) -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionTitle(summary.area)
                    Text(
                        areaCountLine(summary) + ". Area only: the address is shared once the host accepts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close ${summary.area}" }) {
                    Icon(painterResource(R.drawable.ic_close), null)
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(summary.seats, key = { it.id }) { seat ->
                    byId[seat.id]?.let { item ->
                        SeatCard(item, onClick = { onOpenSeat(seat.id) }, modifier = Modifier.width(300.dp))
                    }
                }
            }
        }
    }
}

/** Used until a Maps API key is added: the same areas, as a list. */
@Composable
private fun AreasWithoutMap(
    summaries: List<AreaSummary>,
    byId: Map<String, SeatItem>,
    onOpenSeat: (String) -> Unit,
    modifier: Modifier,
    /** True when there is no Maps key; false when the phone has no (or an old) Google Play services. */
    missingKey: Boolean,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "no-key") {
            ElevatedSection {
                Row(
                    Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_map),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (missingKey) "The map is almost ready" else "Open iftars by area",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            if (missingKey) {
                                "It turns on once the Google Maps key is added. For now, here are the open iftars by area."
                            } else {
                                "The map needs Google Play services, which this phone doesn't have. Here are the same iftars as a list."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        summaries.forEach { summary ->
            item(key = "area-${summary.area}") {
                Column(Modifier.padding(top = 8.dp).animateItem()) {
                    SectionTitle(summary.area)
                    Text(
                        areaCountLine(summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(summary.seats, key = { it.id }) { seat ->
                byId[seat.id]?.let { item ->
                    SeatCard(item, onClick = { onOpenSeat(seat.id) }, modifier = Modifier.animateItem())
                }
            }
        }
    }
}

private fun areaCountLine(summary: AreaSummary): String {
    val iftars = summary.seats.size
    return "$iftars open ${if (iftars == 1) "iftar" else "iftars"}, ${summary.seatsLeft} ${if (summary.seatsLeft == 1) "seat" else "seats"} left"
}
