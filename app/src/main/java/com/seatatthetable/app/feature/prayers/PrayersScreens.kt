package com.seatatthetable.app.feature.prayers

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.Carpool
import com.seatatthetable.app.core.data.FakeCommunityRepository
import com.seatatthetable.app.core.data.PrayerKind
import com.seatatthetable.app.core.data.PrayerPlace
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.RideRequest
import com.seatatthetable.app.core.ui.FitText
import com.seatatthetable.app.core.ui.BlockDialog
import com.seatatthetable.app.core.ui.PersonMenu
import com.seatatthetable.app.core.ui.ReportDialog
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.Banner
import com.seatatthetable.app.core.ui.BusyButton
import com.seatatthetable.app.core.ui.ElevatedSection
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.IconLine
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.PrayerBadge
import com.seatatthetable.app.core.ui.RideBadge
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.StatusPill
import com.seatatthetable.app.core.ui.Stepper
import com.seatatthetable.app.core.ui.SwitchRow
import com.seatatthetable.app.core.ui.dateLabel
import com.seatatthetable.app.core.ui.timeLabel
import com.seatatthetable.app.feature.seats.IftarTimeDialog
import java.time.LocalDate
import androidx.compose.ui.semantics.Role as SemanticsRole

// ---------------------------------------------------------------------------------------------
// Labels
// ---------------------------------------------------------------------------------------------

private fun timesLabel(place: PrayerPlace): String {
    val t = place.times.map(::timeLabel)
    return if (t.size <= 1) t.firstOrNull().orEmpty() else t.dropLast(1).joinToString(", ") + " and " + t.last()
}

private fun whenLabel(place: PrayerPlace): String = when (place.kind) {
    PrayerKind.TARAWEEH -> "Every night of Ramadan"
    PrayerKind.JUMUAH -> "Every Friday"
    PrayerKind.EID -> place.eidDate?.let { "Eid day, ${dateLabel(it)}" } ?: "Eid day"
}

private fun PrayerKind.blurb(): String = when (this) {
    PrayerKind.TARAWEEH -> "Night prayers in Ramadan"
    PrayerKind.JUMUAH -> "Friday prayer and khutbah"
    PrayerKind.EID -> "Eid prayer, with family and friends"
}

/** "today", "tomorrow" or "on Fri 11 Dec". */
private fun leaveDay(date: LocalDate): String {
    val label = dateLabel(date)
    return if (date == LocalDate.now() || date == LocalDate.now().plusDays(1)) label.lowercase() else "on $label"
}

private fun seatsWord(n: Int) = if (n == 1) "seat" else "seats"

// ---------------------------------------------------------------------------------------------
// Places
// ---------------------------------------------------------------------------------------------

@Composable
fun PrayersRoute(onOpenPlace: (String) -> Unit, vm: PrayersViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    AppScaffold(title = "Prayers and rides", subtitle = s.kind.blurb()) { padding ->
        if (s.loading) {
            LoadingState(Modifier.padding(padding))
            return@AppScaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            KindToggle(
                s.kind,
                vm::setKind,
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            )
            AnimatedContent(
                targetState = s.kind,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "prayer kind",
                modifier = Modifier.weight(1f),
            ) { kind ->
                val items = s.items.takeIf { s.kind == kind }.orEmpty()
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "info") {
                        Banner(
                            R.drawable.ic_directions_car,
                            "Need a ride? Rides are free and drivers are approved by a partner mosque.",
                        )
                    }
                    if (items.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                R.drawable.ic_mosque,
                                "No ${kind.label} places yet",
                                "Partner mosques add their times here.",
                                Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    items(items, key = { it.place.id }) { item ->
                        PlaceCard(item, onClick = { onOpenPlace(item.place.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

/** Material 3 Expressive connected toggle buttons: Taraweeh, Jumuah, Eid. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KindToggle(selected: PrayerKind, onSelect: (PrayerKind) -> Unit, modifier: Modifier = Modifier) {
    val kinds = PrayerKind.entries
    Row(
        modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        kinds.forEachIndexed { i, kind ->
            ToggleButton(
                checked = kind == selected,
                onCheckedChange = { onSelect(kind) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    kinds.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = SemanticsRole.RadioButton },
            ) {
                FitText(if (kind == PrayerKind.EID) "Eid" else kind.label)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceCard(item: PlaceItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val place = item.place
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrayerBadge(place.kind)
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(place.area, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
            IconLine(R.drawable.ic_calendar_today, whenLabel(place))
            IconLine(R.drawable.ic_schedule, timesLabel(place))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.rides > 0) {
                    Pill(
                        "${item.rides} ${if (item.rides == 1) "ride" else "rides"}, ${item.seatsLeft} ${seatsWord(item.seatsLeft)} free",
                        c.secondaryContainer,
                        c.onSecondaryContainer,
                    )
                } else {
                    Pill("No rides yet")
                }
                if (place.sistersSection) Pill("Sisters' section")
                if (place.wheelchairAccess) Pill("Wheelchair access")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// One place and its rides
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaceDetailRoute(placeId: String, onBack: () -> Unit, onOfferRide: (String) -> Unit, onSafety: () -> Unit) {
    val vm = hiltViewModel<PlaceDetailViewModel, PlaceDetailViewModel.Factory>(key = placeId) { it.create(placeId) }
    val s by vm.state.collectAsStateWithLifecycle()
    val place = s.place
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var askFor by remember { mutableStateOf<Carpool?>(null) }
    var confirmRemove by remember { mutableStateOf<Carpool?>(null) }
    var reportAbout by remember { mutableStateOf<PersonOnRide?>(null) }
    var blockWho by remember { mutableStateOf<PersonOnRide?>(null) }

    AppScaffold(
        title = place?.name ?: "Prayer",
        subtitle = place?.kind?.label,
        onBack = onBack,
        floatingActionButton = {
            if (s.canOffer) {
                ExtendedFloatingActionButton(
                    onClick = { onOfferRide(placeId) },
                    icon = { Icon(painterResource(R.drawable.ic_directions_car), contentDescription = null) },
                    text = { Text("Offer a ride") },
                    modifier = Modifier.semantics { contentDescription = "Offer a ride" },
                )
            }
        },
    ) { padding ->
        if (place == null) {
            if (s.loading) {
                LoadingState(Modifier.padding(padding))
            } else {
                EmptyState(R.drawable.ic_mosque, "Place not found", "It may have been removed.", Modifier.padding(padding))
            }
            return@AppScaffold
        }
        val c = MaterialTheme.colorScheme
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                PrayerBadge(place.kind, size = 64.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(place.area)
                    if (place.sistersSection) Pill("Sisters' section")
                    if (place.wheelchairAccess) Pill("Wheelchair access")
                }
            }

            ElevatedSection {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconLine(R.drawable.ic_calendar_today, whenLabel(place))
                    IconLine(R.drawable.ic_schedule, timesLabel(place))
                    // Mosques and Eid grounds are public places, so everyone sees the address.
                    IconLine(R.drawable.ic_location_on, place.address, emphasis = true)
                    if (place.parking.isNotBlank()) IconLine(R.drawable.ic_directions_car, place.parking)
                    if (place.notes.isNotBlank()) {
                        HorizontalDivider(color = c.outlineVariant)
                        Text(place.notes, style = MaterialTheme.typography.bodyLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = "geo:0,0?q=${android.net.Uri.encode("${place.name}, ${place.address}")}".toUri()
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_map), null, Modifier.size(ButtonDefaults.IconSize))
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text("Directions")
                    }
                }
            }

            SectionTitle("Rides")
            Text(
                "Free rides from drivers approved by a partner mosque. The pickup point is shared once the driver accepts you.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant,
            )
            if (s.rides.isEmpty()) {
                ElevatedSection {
                    Text(
                        if (s.canOffer) "No rides yet. Be the first to offer one." else "No rides yet. Check back closer to the time.",
                        modifier = Modifier.padding(20.dp),
                        color = c.onSurfaceVariant,
                    )
                }
            }
            s.rides.forEach { ride ->
                RideCard(
                    ride = ride,
                    isDriver = s.isDriver(ride.carpool),
                    busy = s.busy,
                    onAsk = { askFor = ride.carpool },
                    onCancel = { vm.cancel(it) },
                    onAnswer = { id, accept -> vm.answer(id, accept) { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } },
                    onRemove = { confirmRemove = ride.carpool },
                    onReport = { reportAbout = it },
                    onBlock = { blockWho = it },
                )
            }
            if (!s.canOffer && s.user != null) {
                Text(
                    "Want to drive? Drivers are approved by a partner mosque, the same way as iftar hosts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSafety) {
                Icon(painterResource(R.drawable.ic_shield), null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Safety")
            }
            Spacer(Modifier.height(72.dp))
        }
    }

    askFor?.let { carpool ->
        AskRideDialog(
            carpool = carpool,
            onDismiss = { askFor = null },
            onSend = { seats, message ->
                vm.request(carpool.id, seats, message)
                askFor = null
            },
        )
    }
    reportAbout?.let { who ->
        ReportDialog(
            title = "Report ${who.name}",
            body = "Tell the mosque team what happened on this ride. They will follow up.",
            onDismiss = { reportAbout = null },
            onSend = { vm.report(who.carpoolId, who.userId, it); reportAbout = null },
        )
    }
    blockWho?.let { who ->
        BlockDialog(who.name, onDismiss = { blockWho = null }, onBlock = { vm.block(who.userId, who.name); blockWho = null })
    }
    confirmRemove?.let { carpool ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text("Remove this ride?") },
            text = { Text("Riders who asked will be told the ride is cancelled.") },
            confirmButton = { TextButton(onClick = { vm.remove(carpool.id); confirmRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Keep it") } },
        )
    }
}

/** Someone on a ride that the signed-in person can report or block. */
private data class PersonOnRide(val carpoolId: String, val userId: String, val name: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RideCard(
    ride: RideItem,
    isDriver: Boolean,
    busy: RideBusy?,
    onAsk: () -> Unit,
    onCancel: (String) -> Unit,
    onAnswer: (String, Boolean) -> Unit,
    onRemove: () -> Unit,
    onReport: (PersonOnRide) -> Unit,
    onBlock: (PersonOnRide) -> Unit,
) {
    val carpool = ride.carpool
    val c = MaterialTheme.colorScheme
    ElevatedSection {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RideBadge()
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isDriver) "Your ride" else carpool.driverName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Leaves ${leaveDay(carpool.date)} at ${timeLabel(carpool.leaveAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.onSurfaceVariant,
                    )
                }
                if (!isDriver) {
                    val driver = PersonOnRide(carpool.id, carpool.driverId, carpool.driverName)
                    PersonMenu(carpool.driverName, onReport = { onReport(driver) }, onBlock = { onBlock(driver) })
                }
            }
            IconLine(R.drawable.ic_location_on, "From ${carpool.fromArea}")
            AnimatedContent(
                targetState = ride.showPickup,
                transitionSpec = { (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically()) },
                label = "pickup",
            ) { show ->
                if (show) {
                    IconLine(R.drawable.ic_verified, carpool.pickupPoint, emphasis = true)
                } else {
                    IconLine(R.drawable.ic_lock, "Pickup point shared once the driver accepts you.")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnimatedContent(carpool.seatsLeft, label = "seats left") { left ->
                    Pill(
                        if (left == 0) "Full" else "$left of ${carpool.totalSeats} ${seatsWord(carpool.totalSeats)} free",
                        if (left == 0) c.surfaceContainerHighest else c.secondaryContainer,
                        if (left == 0) c.onSurface else c.onSecondaryContainer,
                    )
                }
                if (carpool.returnRide) Pill("Ride back too")
                if (carpool.sistersOnly) Pill("Sisters only")
            }
            if (carpool.notes.isNotBlank()) {
                Text(carpool.notes, style = MaterialTheme.typography.bodyMedium)
            }

            when {
                isDriver -> {
                    HorizontalDivider(color = c.outlineVariant)
                    if (ride.driverRequests.isEmpty()) {
                        Text("No one has asked yet.", color = c.onSurfaceVariant)
                    }
                    ride.driverRequests.forEach { r ->
                        val rider = PersonOnRide(carpool.id, r.riderId, r.riderName)
                        DriverRequestRow(
                            r,
                            busy = busy == RideBusy.Answer(r.id),
                            onAnswer = onAnswer,
                            onReport = { onReport(rider) },
                            onBlock = { onBlock(rider) },
                        )
                    }
                    TextButton(onClick = onRemove, enabled = busy != RideBusy.Remove(carpool.id)) {
                        Icon(painterResource(R.drawable.ic_delete), null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Remove ride")
                    }
                }
                ride.myRequest?.isActive == true -> {
                    val r = ride.myRequest
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("You asked for ${r.seats} ${seatsWord(r.seats)}", Modifier.weight(1f))
                        AnimatedContent(r.status, label = "ride status") { StatusPill(it, forRide = true) }
                    }
                    val cancelling = busy == RideBusy.Cancel(r.id)
                    OutlinedButton(onClick = { onCancel(r.id) }, enabled = !cancelling) {
                        Text(if (cancelling) "Cancelling..." else "Cancel request")
                    }
                }
                carpool.seatsLeft == 0 -> Unit
                else -> {
                    ride.myRequest?.status?.takeIf { it == RequestStatus.DECLINED }?.let {
                        Text("The driver couldn't take you last time.", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                    }
                    BusyButton("Ask for a seat", busy = busy == RideBusy.Request(carpool.id), onClick = onAsk)
                }
            }
        }
    }
}

@Composable
private fun DriverRequestRow(
    r: RideRequest,
    busy: Boolean,
    onAnswer: (String, Boolean) -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${r.riderName}, ${r.seats} ${seatsWord(r.seats)}", Modifier.weight(1f), fontWeight = FontWeight.Medium)
            AnimatedContent(r.status, label = "request status") { StatusPill(it, forRide = true) }
            PersonMenu(r.riderName, onReport = onReport, onBlock = onBlock)
        }
        if (r.message.isNotBlank()) {
            Text("\"${r.message}\"", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (r.status == RequestStatus.PENDING) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Spoken names say whose request it is, since several can be on screen.
                Button(
                    onClick = { onAnswer(r.id, true) },
                    enabled = !busy,
                    modifier = Modifier.semantics { contentDescription = "Accept ${r.riderName}" },
                ) { Text("Accept") }
                OutlinedButton(
                    onClick = { onAnswer(r.id, false) },
                    enabled = !busy,
                    modifier = Modifier.semantics { contentDescription = "Decline ${r.riderName}" },
                ) { Text("Decline") }
            }
        }
    }
}

@Composable
private fun AskRideDialog(carpool: Carpool, onDismiss: () -> Unit, onSend: (Int, String) -> Unit) {
    var seats by remember { mutableStateOf(1) }
    val message = rememberTextFieldState()
    val max = minOf(FakeCommunityRepository.MAX_RIDE_PARTY, carpool.seatsLeft).coerceAtLeast(1)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_directions_car), null) },
        title = { Text("Ask ${carpool.driverName} for a ride") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Stepper(seats, { seats = it.coerceIn(1, max) }, min = 1, max = max, label = "Seats (including you)")
                OutlinedTextField(
                    state = message,
                    label = { Text("Say salaam (optional)") },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                    inputTransformation = InputTransformation.maxLengthTrim(FakeCommunityRepository.MAX_NOTE),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "Rides are free. Please don't offer money.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSend(seats, message.text.toString()) }) { Text("Send request") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------------
// Offer a ride
// ---------------------------------------------------------------------------------------------

@Composable
fun OfferRideRoute(placeId: String, onBack: () -> Unit) {
    val vm = hiltViewModel<OfferRideViewModel, OfferRideViewModel.Factory>(key = placeId) { it.create(placeId) }
    val s by vm.state.collectAsStateWithLifecycle()
    var pickTime by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val c = MaterialTheme.colorScheme

    AppScaffold(title = "Offer a ride", subtitle = s.place?.let { "To ${it.name}" }, onBack = onBack) { padding ->
        if (s.days.isEmpty()) {
            EmptyState(R.drawable.ic_directions_car, "No days to offer", "This prayer has passed.", Modifier.padding(padding))
            return@AppScaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle(if (s.place?.kind == PrayerKind.JUMUAH) "Which Friday?" else "Which day?")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.days) { i, d ->
                    FilterChip(selected = s.dayIndex == i, onClick = { vm.setDay(i) }, label = { Text(dateLabel(d, today)) })
                }
            }
            Surface(
                onClick = { pickTime = true },
                shape = MaterialTheme.shapes.large,
                color = c.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_schedule), null, tint = c.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Leaving at", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                        AnimatedContent(s.time, label = "time") { Text(timeLabel(it), style = MaterialTheme.typography.titleLarge) }
                        s.place?.let {
                            Text("Prayer starts ${timesLabel(it)}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        }
                    }
                    Text("Change", color = c.primary)
                }
            }
            Stepper(s.seats, vm::setSeats, min = 1, max = FakeCommunityRepository.MAX_RIDE_SEATS, label = "Free seats in your car")
            OutlinedTextField(
                state = vm.fromArea,
                label = { Text("Leaving from (everyone sees this)") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                state = vm.pickup,
                label = { Text("Pickup point (only accepted riders see this)") },
                supportingText = { Text("A public spot is best, like a library or a bus stop.") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                state = vm.notes,
                label = { Text("Notes for riders (car, return time)") },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                inputTransformation = InputTransformation.maxLengthTrim(FakeCommunityRepository.MAX_NOTE),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow("Ride back too", s.returnRide, vm::setReturn)
            SwitchRow("Sisters only", s.sistersOnly, vm::setSisters)
            // One checkbox for the whole card, so TalkBack reads the sentence with it.
            Surface(
                checked = s.licenceAndInsurance,
                onCheckedChange = vm::setLicence,
                shape = MaterialTheme.shapes.large,
                color = c.surfaceContainerLowest,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { role = SemanticsRole.Checkbox },
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = s.licenceAndInsurance, onCheckedChange = null)
                    Text("I have a valid driver's licence and car insurance.", Modifier.weight(1f))
                }
            }
            Text(
                "Rides are free. Please don't ask riders for money, and offer one ride a day.",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
            )
            BusyButton(
                text = "Offer ride",
                busy = s.busy,
                onClick = { vm.save(onBack) },
                enabled = s.licenceAndInsurance && vm.pickup.text.isNotBlank() && vm.fromArea.text.isNotBlank(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (pickTime) {
        IftarTimeDialog(
            initial = s.time,
            onDismiss = { pickTime = false },
            onPick = { vm.setTime(it); pickTime = false },
            title = "Leaving at",
        )
    }
}
