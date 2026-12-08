package com.seatatthetable.app.feature.seats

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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
import com.seatatthetable.app.core.ui.ElevatedSection
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.IconLine
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.StatusPill
import com.seatatthetable.app.core.ui.Stepper
import com.seatatthetable.app.core.ui.SwitchRow
import com.seatatthetable.app.core.ui.dateLabel
import com.seatatthetable.app.core.ui.theme.SeatTheme
import com.seatatthetable.app.feature.requests.HostRequestCard
import androidx.compose.material3.ExtendedFloatingActionButton
import java.time.LocalDate

// ---------------------------------------------------------------------------------------------
// List
// ---------------------------------------------------------------------------------------------

@Composable
fun SeatsRoute(onOpenSeat: (String) -> Unit, onOfferSeats: () -> Unit, vm: SeatsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    val isHost = user.role == Role.HOST

    AppScaffold(
        title = "Open iftar seats",
        subtitle = "${s.items.size} open ${if (s.items.size == 1) "iftar" else "iftars"} near you",
        floatingActionButton = {
            if (isHost) {
                ExtendedFloatingActionButton(
                    onClick = { if (vm.canOfferSeats()) onOfferSeats() },
                    icon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text("Offer seats") },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            s.pendingMosqueName?.let { mosque ->
                item {
                    Banner(
                        R.drawable.ic_info,
                        "Waiting for $mosque to approve you. You can look around, but you can't post seats yet.",
                    )
                }
            }
            if (s.rejected) {
                item { Banner(R.drawable.ic_info, "Your mosque did not approve this profile. Please contact them.") }
            }
            item {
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
            if (s.items.isEmpty()) {
                item {
                    EmptyState(
                        R.drawable.ic_event_seat,
                        "No open seats match",
                        "Try another day or remove a filter. New seats are added every day of Ramadan.",
                        Modifier.fillMaxWidth(),
                    )
                }
            }
            items(s.items, key = { it.seat.id }) { item ->
                SeatCard(item, onClick = { onOpenSeat(item.seat.id) }, modifier = Modifier.animateItem())
            }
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
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HostBadge(seat.hostType)
                Column(Modifier.weight(1f)) {
                    Text(seat.hostName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(seat.hostType.label, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
            }
            IconLine(R.drawable.ic_calendar_today, "${dateLabel(seat.date, today)}, ${seat.iftarTime}")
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

@Composable
private fun SeatsLeftPill(seat: Seat) {
    val c = MaterialTheme.colorScheme
    if (seat.seatsLeft == 0) {
        Pill("Full")
    } else {
        Pill("${seat.seatsLeft} of ${seat.totalSeats} seats left", c.secondaryContainer, c.onSecondaryContainer)
    }
}

// ---------------------------------------------------------------------------------------------
// Detail
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeatDetailRoute(seatId: String, onBack: () -> Unit, onSafety: () -> Unit) {
    val vm = hiltViewModel<SeatDetailViewModel, SeatDetailViewModel.Factory>(key = seatId) { it.create(seatId) }
    val s by vm.state.collectAsStateWithLifecycle()
    val party by vm.partySize.collectAsStateWithLifecycle()
    var showReport by remember { mutableStateOf(false) }
    val seat = s.seat

    AppScaffold(title = seat?.hostName ?: "Iftar", subtitle = seat?.let { dateLabel(it.date) }, onBack = onBack) { padding ->
        if (seat == null) {
            if (!s.loading) {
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                HostBadge(seat.hostType, size = 64.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.mosque?.let { Pill("Approved by ${it.name}") }
                    SeatsLeftPill(seat)
                    if (seat.familyFriendly) Pill("Family friendly")
                    if (seat.sistersOnly) Pill("Sisters only")
                }
            }

            ElevatedSection {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconLine(R.drawable.ic_calendar_today, dateLabel(seat.date))
                    IconLine(R.drawable.ic_schedule, seat.iftarTime)
                    IconLine(R.drawable.ic_location_on, seat.area)
                    if (s.showAddress) {
                        IconLine(R.drawable.ic_verified, seat.address, emphasis = true)
                    } else {
                        IconLine(R.drawable.ic_lock, "The exact address is shared after the host accepts your request.")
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
                        HostRequestCard(r, seat = null, onAccept = { vm.respond(r.id, true) }, onDecline = { vm.respond(r.id, false) })
                    }
                }
                user?.role == Role.HOST -> Text("You are signed in as a host. Sign in as a guest to request seats.", color = c.onSurfaceVariant)
                s.myActiveRequest != null -> MyRequestCard(s.myActiveRequest!!, onCancel = { vm.cancel(s.myActiveRequest!!.id) })
                seat.seatsLeft == 0 -> Banner(R.drawable.ic_info, "This iftar is full. Try another day or host.")
                else -> RequestForm(vm, party, s.maxParty)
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RequestForm(vm: SeatDetailViewModel, party: Int, maxParty: Int) {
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
            Button(
                onClick = { vm.request() },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) { Text("Send request") }
        }
    }
}

@Composable
fun MyRequestCard(request: SeatRequest, onCancel: () -> Unit) {
    ElevatedSection {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Your request", Modifier.weight(1f))
                StatusPill(request.status)
            }
            Text("${request.partySize} ${if (request.partySize == 1) "person" else "people"}")
            if (request.message.isNotBlank()) {
                Text("\"${request.message}\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (request.isActive) OutlinedButton(onClick = onCancel) { Text("Cancel request") }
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
// Post seats
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PostSeatRoute(onBack: () -> Unit, vm: PostSeatViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    AppScaffold(title = "Offer iftar seats", subtitle = "Your mosque has approved you", onBack = onBack) { padding ->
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(s.days) { i, d ->
                    FilterChip(selected = s.dayIndex == i, onClick = { vm.setDay(i) }, label = { Text(dateLabel(d, today)) })
                }
            }
            OutlinedTextField(
                state = vm.time,
                label = { Text("Iftar time") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            Stepper(s.seats, vm::setSeats, min = 1, max = 50, label = "Open seats")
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
            Button(
                onClick = { vm.post(onBack) },
                enabled = vm.address.text.isNotBlank() && vm.area.text.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) { Text("Post seats") }
            Spacer(Modifier.height(16.dp))
        }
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
                    "s1", "h", "The Rahman family", HostType.FAMILY, "m1", today, "4:48 PM", "Downtown",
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
