package com.seatatthetable.app.feature.seats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.DayFilter
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.Seat
import com.seatatthetable.app.core.data.SeatRequest
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.Banner
import com.seatatthetable.app.core.ui.BusyButton
import com.seatatthetable.app.core.ui.ElevatedSection
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.IconLine
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.SharedKeys
import com.seatatthetable.app.core.ui.StatusPill
import com.seatatthetable.app.core.ui.Stepper
import com.seatatthetable.app.core.ui.SwitchRow
import com.seatatthetable.app.core.ui.dateLabel
import com.seatatthetable.app.core.ui.morphBounds
import com.seatatthetable.app.core.ui.morphElement
import com.seatatthetable.app.core.ui.theme.SeatTheme
import com.seatatthetable.app.core.ui.timeLabel
import com.seatatthetable.app.core.ui.whenLabel
import com.seatatthetable.app.feature.requests.HostRequestCard
import java.time.LocalDate
import java.time.LocalTime

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SeatsRoute(
    onOpenSeat: (String) -> Unit,
    onOfferSeats: () -> Unit,
    onUpdates: () -> Unit,
    vm: SeatsViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    // The FAB shows its label at the top of the list and shrinks to an icon while scrolling.
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val user = s.user
    val isHost = user?.role == Role.HOST
    var showMap by rememberSaveable { mutableStateOf(false) }

    AppScaffold(
        title = "Open iftar seats",
        subtitle = if (s.loading) null else "${s.items.size} open ${if (s.items.size == 1) "iftar" else "iftars"} near you",
        actions = { UpdatesButton(s.unreadNotices, onUpdates) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { if (vm.canOfferSeats()) onOfferSeats() },
                expanded = fabExpanded,
                icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                text = { Text("Offer seats") },
                modifier = Modifier
                    .animateFloatingActionButton(visible = isHost && !showMap, alignment = Alignment.BottomEnd)
                    .semantics { contentDescription = "Offer seats" },
            )
        },
    ) { padding ->
        if (s.loading || user == null) {
            LoadingState(Modifier.padding(padding))
            return@AppScaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            // Fixed header: List / Map switch and the filters, shared by both views.
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ListMapToggle(showMap, onChange = { showMap = it })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DayFilter.entries) { f ->
                        FilterChip(selected = s.filters.day == f, onClick = { vm.setDay(f) }, label = { Text(f.label) })
                    }
                    item {
                        FilterChip(s.filters.familyFriendly, onClick = vm::toggleFamily, label = { Text("Family friendly") })
                    }
                    item {
                        FilterChip(s.filters.sistersOnly, onClick = vm::toggleSisters, label = { Text("Sisters only") })
                    }
                    item {
                        if (isHost) {
                            FilterChip(s.filters.mineOnly, onClick = vm::toggleMine, label = { Text("My seats") })
                        } else {
                            FilterChip(
                                selected = user.mosqueIftarOnly,
                                onClick = vm::toggleMosqueOnly,
                                label = { Text("Mosque iftars only") },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_mosque), null, Modifier.size(18.dp)) },
                            )
                        }
                    }
                }
            }
            val fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = showMap,
                transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
                label = "list or map",
                modifier = Modifier.weight(1f),
            ) { map ->
                if (map) {
                    AreaMapView(
                        s.items,
                        onOpenSeat = onOpenSeat,
                        modifier = Modifier.padding(bottom = padding.calculateBottomPadding()),
                    )
                } else {
                    SeatList(s, listState, padding, onOpenSeat)
                }
            }
        }
    }
}

@Composable
private fun SeatList(s: SeatsUiState, listState: LazyListState, padding: PaddingValues, onOpenSeat: (String) -> Unit) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        s.pendingMosqueName?.let { mosque ->
            item(key = "pending") {
                Banner(
                    R.drawable.ic_info,
                    "Waiting for $mosque to approve you. You can look around, but you can't post seats yet.",
                )
            }
        }
        if (s.rejected) {
            item(key = "rejected") { Banner(R.drawable.ic_info, "Your mosque did not approve this profile. Please contact them.") }
        }
        if (s.items.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    R.drawable.ic_event_seat,
                    "No open seats match",
                    "Try another day or remove a filter. New seats are added every day of Ramadan.",
                    Modifier
                        .fillMaxWidth()
                        .animateItem(),
                )
            }
        }
        items(s.items, key = { it.seat.id }) { item ->
            SeatCard(item, onClick = { onOpenSeat(item.seat.id) }, modifier = Modifier.animateItem())
        }
    }
}

/** Material 3 Expressive connected toggle buttons: List or Map. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListMapToggle(showMap: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        ToggleButton(
            checked = !showMap,
            onCheckedChange = { onChange(false) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            modifier = Modifier
                .weight(1f)
                .semantics { role = SemanticsRole.RadioButton },
        ) {
            Icon(painterResource(R.drawable.ic_list), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text("List")
        }
        ToggleButton(
            checked = showMap,
            onCheckedChange = { onChange(true) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            modifier = Modifier
                .weight(1f)
                .semantics { role = SemanticsRole.RadioButton },
        ) {
            Icon(painterResource(R.drawable.ic_map), null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text("Map")
        }
    }
}

@Composable
fun UpdatesButton(unread: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                AnimatedVisibility(unread > 0, enter = fadeIn(), exit = fadeOut()) {
                    Badge { Text(unread.coerceAtMost(99).toString()) }
                }
            },
        ) {
            Icon(
                painterResource(if (unread > 0) R.drawable.ic_notifications_filled else R.drawable.ic_notifications),
                contentDescription = if (unread > 0) "Updates, $unread new" else "Updates",
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeatCard(item: SeatItem, onClick: () -> Unit, modifier: Modifier = Modifier, today: LocalDate = LocalDate.now()) {
    val seat = item.seat
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier
            .morphBounds(SharedKeys.seatCard(seat.id))
            .fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HostBadge(seat.hostType, modifier = Modifier.morphElement(SharedKeys.seatBadge(seat.id)))
                Column(Modifier.weight(1f)) {
                    Text(seat.hostName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(seat.hostType.label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
            IconLine(R.drawable.ic_calendar_today, whenLabel(seat, today))
            IconLine(R.drawable.ic_location_on, seat.area)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SeatsLeftPill(seat)
                if (seat.familyFriendly) Pill("Family friendly")
                if (seat.sistersOnly) Pill("Sisters only")
                item.myStatus?.let { StatusPill(it) }
                if (item.newRequests > 0) {
                    Pill("${item.newRequests} new request${if (item.newRequests > 1) "s" else ""}", c.tertiaryContainer, c.onTertiaryContainer)
                }
            }
        }
    }
}

/** "2 of 3 seats left", animating when the number changes. */
@Composable
private fun SeatsLeftPill(seat: Seat) {
    val c = MaterialTheme.colorScheme
    AnimatedContent(
        targetState = seat.seatsLeft,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "seatsLeft",
    ) { left ->
        if (left == 0) {
            Pill(if (seat.removed) "Cancelled" else "Full")
        } else {
            Pill("$left of ${seat.totalSeats} seats left", c.secondaryContainer, c.onSecondaryContainer)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Detail
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeatDetailRoute(seatId: String, onBack: () -> Unit, onSafety: () -> Unit, onEdit: (String) -> Unit) {
    val vm = hiltViewModel<SeatDetailViewModel, SeatDetailViewModel.Factory>(key = seatId) { it.create(seatId) }
    val s by vm.state.collectAsStateWithLifecycle()
    val party by vm.partySize.collectAsStateWithLifecycle()
    var showReport by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val seat = s.seat

    AppScaffold(
        title = seat?.hostName ?: "Iftar",
        subtitle = seat?.let { dateLabel(it.date) },
        onBack = onBack,
        actions = {
            if (s.canEdit) {
                IconButton(onClick = { onEdit(seatId) }) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = "Edit iftar")
                }
            }
            if (s.canRemove) {
                IconButton(onClick = { confirmRemove = true }) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = "Remove iftar")
                }
            }
        },
    ) { padding ->
        if (seat == null) {
            if (s.loading) {
                LoadingState(Modifier.padding(padding))
            } else {
                EmptyState(R.drawable.ic_event_seat, "Seat not found", "It may have been removed by the host.", Modifier.padding(padding))
            }
            return@AppScaffold
        }
        val c = MaterialTheme.colorScheme
        val user = s.user
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (seat.removed) {
                Banner(R.drawable.ic_info, "This iftar was cancelled. Have a look at the other open seats.")
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HostBadge(seat.hostType, size = 64.dp, modifier = Modifier.morphElement(SharedKeys.seatBadge(seat.id)))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.mosque?.let { Pill("Approved by ${it.name}") }
                    SeatsLeftPill(seat)
                    if (seat.familyFriendly) Pill("Family friendly")
                    if (seat.sistersOnly) Pill("Sisters only")
                }
            }

            ElevatedSection(Modifier.morphBounds(SharedKeys.seatCard(seat.id))) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconLine(R.drawable.ic_calendar_today, dateLabel(seat.date))
                    IconLine(R.drawable.ic_schedule, timeLabel(seat.iftarTime))
                    IconLine(R.drawable.ic_location_on, seat.area)
                    // The address "unlocks" with a spring when the host accepts.
                    AnimatedContent(
                        targetState = s.showAddress,
                        transitionSpec = {
                            (fadeIn() + expandVertically()) togetherWith (fadeOut() + shrinkVertically())
                        },
                        label = "address",
                    ) { show ->
                        if (show) {
                            IconLine(R.drawable.ic_verified, seat.address, emphasis = true)
                        } else if (!seat.removed) {
                            IconLine(R.drawable.ic_lock, "The exact address is shared after the host accepts your request.")
                        }
                    }
                    if (seat.notes.isNotBlank()) {
                        HorizontalDivider(color = c.outlineVariant)
                        Text(seat.notes, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }

            when {
                s.isMine -> {
                    SectionTitle("Requests for this iftar")
                    if (s.hostRequests.isEmpty()) Text("No requests yet.", color = c.onSurfaceVariant)
                    s.hostRequests.forEach { r ->
                        HostRequestCard(
                            r,
                            seat = null,
                            busy = s.busy == Busy.Respond(r.id),
                            onAccept = { vm.respond(r.id, true) { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } },
                            onDecline = { vm.respond(r.id, false) },
                        )
                    }
                }
                seat.removed -> Unit
                user?.role == Role.HOST -> Text("You are signed in as a host. Sign in as a guest to request seats.", color = c.onSurfaceVariant)
                s.myActiveRequest != null -> MyRequestCard(
                    s.myActiveRequest!!,
                    busy = s.busy == Busy.Cancel,
                    onCancel = { vm.cancel(s.myActiveRequest!!.id) },
                )
                seat.date.isBefore(LocalDate.now()) -> Banner(R.drawable.ic_info, "This iftar has passed.")
                seat.seatsLeft == 0 -> Banner(R.drawable.ic_info, "This iftar is full. Try another day or host.")
                else -> RequestForm(vm, party, s.maxParty, busy = s.busy == Busy.Request)
            }

            Row {
                TextButton(onClick = onSafety) {
                    Icon(painterResource(R.drawable.ic_shield), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Safety")
                }
                if (!s.isMine) {
                    TextButton(onClick = { showReport = true }) {
                        Icon(painterResource(R.drawable.ic_flag), null, Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Report a problem")
                    }
                }
            }
        }
    }

    if (showReport) {
        ReportDialog(onDismiss = { showReport = false }, onSend = { vm.report(it); showReport = false })
    }
    if (confirmRemove) {
        val guests = s.hostRequests.count { it.isActive }
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text("Remove this iftar?") },
            text = {
                Text(
                    if (s.isMine && guests > 0) "$guests guest request${if (guests > 1) "s" else ""} will be cancelled and the guests will be told."
                    else "Guests who asked for a seat will be told it was cancelled.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; vm.remove(onBack) }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep it") } },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RequestForm(vm: SeatDetailViewModel, party: Int, maxParty: Int, busy: Boolean) {
    ElevatedSection {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SectionTitle("Ask for a seat")
            Stepper(party, vm::setPartySize, min = 1, max = maxParty, label = "People (including you)")
            OutlinedTextField(
                state = vm.message,
                label = { Text("Say salaam to your host (optional)") },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                inputTransformation = InputTransformation.maxLengthTrim(300),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            BusyButton("Send request", busy = busy, onClick = { vm.request() })
        }
    }
}

@Composable
fun MyRequestCard(request: SeatRequest, onCancel: () -> Unit, busy: Boolean = false) {
    ElevatedSection {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Your request", Modifier.weight(1f))
                AnimatedContent(request.status, label = "status") { StatusPill(it) }
            }
            Text("${request.partySize} ${if (request.partySize == 1) "person" else "people"}")
            if (request.message.isNotBlank()) {
                Text("\"${request.message}\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (request.isActive) {
                OutlinedButton(onClick = onCancel, enabled = !busy) { Text(if (busy) "Cancelling..." else "Cancel request") }
            }
        }
    }
}

@Composable
private fun ReportDialog(onDismiss: () -> Unit, onSend: (String) -> Unit) {
    val reason = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_flag), null) },
        title = { Text("Report a problem") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tell the mosque team what happened. They will follow up.")
                OutlinedTextField(
                    state = reason,
                    label = { Text("What happened?") },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(reason.text.toString()) }, enabled = reason.text.isNotBlank()) { Text("Send") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------------
// Offer or edit seats
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PostSeatRoute(editSeatId: String?, onBack: () -> Unit) {
    val vm = hiltViewModel<PostSeatViewModel, PostSeatViewModel.Factory>(key = editSeatId ?: "new") { it.create(editSeatId) }
    val s by vm.state.collectAsStateWithLifecycle()
    var pickTime by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val dayList = rememberLazyListState(initialFirstVisibleItemIndex = s.dayIndex)

    AppScaffold(
        title = if (s.editing) "Edit iftar" else "Offer iftar seats",
        subtitle = if (s.editing) "Guests who asked will be told" else "Your mosque has approved you",
        onBack = onBack,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SectionTitle("Which day?")
            LazyRow(state = dayList, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.days) { i, d ->
                    FilterChip(selected = s.dayIndex == i, onClick = { vm.setDay(i) }, label = { Text(dateLabel(d, today)) })
                }
            }
            Surface(
                onClick = { pickTime = true },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_schedule), null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Iftar time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AnimatedContent(s.time, label = "time") { Text(timeLabel(it), style = MaterialTheme.typography.titleLarge) }
                    }
                    Text("Change", color = MaterialTheme.colorScheme.primary)
                }
            }
            Stepper(s.seats, vm::setSeats, min = s.minSeats, max = 50, label = "Open seats")
            if (s.minSeats > 1) {
                Text(
                    "You already accepted ${s.minSeats} guests, so you can't go below ${s.minSeats}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedTextField(
                state = vm.area,
                label = { Text("Area (everyone sees this)") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                state = vm.address,
                label = { Text("Exact address (only accepted guests see this)") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                state = vm.notes,
                label = { Text("Notes for guests (food, kids, pets, parking)") },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                inputTransformation = InputTransformation.maxLengthTrim(300),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            SwitchRow("Family friendly", s.familyFriendly, vm::setFamily)
            SwitchRow("Sisters only", s.sistersOnly, vm::setSisters)
            BusyButton(
                text = if (s.editing) "Save changes" else "Post seats",
                busy = s.busy,
                onClick = { vm.save(onBack) },
                enabled = vm.address.text.isNotBlank() && vm.area.text.isNotBlank(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (pickTime) {
        IftarTimeDialog(initial = s.time, onDismiss = { pickTime = false }, onPick = { vm.setTime(it); pickTime = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun IftarTimeDialog(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onPick: (LocalTime) -> Unit,
    title: String = "Iftar time (Maghrib)",
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        TimePicker(state)
    }
}

// ---------------------------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------------------------

@Preview(showBackground = true)
@Composable
private fun SeatCardPreview() {
    val today = LocalDate.now()
    SeatTheme {
        SeatCard(
            item = SeatItem(
                Seat(
                    "s1", "h", "The Rahman family", HostType.FAMILY, "m1", today, LocalTime.of(16, 48), "Downtown",
                    "12 Cedar Lane", totalSeats = 3, seatsLeft = 2, familyFriendly = true,
                ),
                myStatus = RequestStatus.PENDING,
                newRequests = 0,
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
