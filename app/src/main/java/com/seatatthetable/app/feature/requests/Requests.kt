package com.seatatthetable.app.feature.requests

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.FakeRepository
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.Seat
import com.seatatthetable.app.core.data.SeatRequest
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.data.canThank
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.BusyButton
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.IconLine
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.ReminderPermissionCard
import com.seatatthetable.app.core.ui.StatusPill
import com.seatatthetable.app.core.ui.reportTo
import com.seatatthetable.app.core.ui.whenLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

data class RequestRow(val request: SeatRequest, val seat: Seat?, val canThank: Boolean = false)

data class RequestsUiState(
    val loading: Boolean = true,
    val user: User? = null,
    val rows: List<RequestRow> = emptyList(),
    /** Request id that is being saved right now. */
    val busyId: String? = null,
) {
    val hasUpcomingAccepted: Boolean
        get() = rows.any {
            it.request.status == RequestStatus.ACCEPTED && it.seat != null && !it.seat.date.isBefore(LocalDate.now())
        }
}

/**
 * Things to act on first ("Say thank you", waiting requests), then upcoming iftars soonest first,
 * then everything past or closed, newest first.
 */
private fun rowOrder(today: LocalDate): Comparator<RequestRow> {
    fun group(r: RequestRow): Int {
        val upcoming = r.seat != null && !r.seat.date.isBefore(today)
        return when {
            r.canThank || (r.request.status == RequestStatus.PENDING && upcoming) -> 0
            r.request.isActive && upcoming -> 1
            else -> 2
        }
    }
    return Comparator { a, b ->
        val ga = group(a)
        val gb = group(b)
        if (ga != gb) return@Comparator ga - gb
        val da = a.seat?.startsAt
        val db = b.seat?.startsAt
        val byDate = compareValues(da, db)
        if (ga == 2) -byDate else byDate
    }
}

@HiltViewModel
class RequestsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val busyId = MutableStateFlow<String?>(null)
    val thankYou = TextFieldState()

    val state: StateFlow<RequestsUiState> =
        combine(repo.currentUser, repo.seats, repo.requests, busyId) { user, seats, requests, busy ->
            if (user == null) return@combine RequestsUiState(loading = false)
            val now = LocalDateTime.now()
            val byId = seats.associateBy { it.id }
            val mine = if (user.role == Role.HOST) {
                val mySeatIds = seats.filter { it.hostId == user.id }.map { it.id }.toSet()
                requests.filter { it.seatId in mySeatIds }
            } else {
                requests.filter { it.guestId == user.id }
            }
            RequestsUiState(
                loading = false,
                user = user,
                rows = mine
                    .map {
                        // Only guests say thank you; hosts receive it.
                        val thank = user.role != Role.HOST && canThank(it, byId[it.seatId], now)
                        RequestRow(it, byId[it.seatId], thank)
                    }
                    .sortedWith(rowOrder(now.toLocalDate())),
                busyId = busy,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RequestsUiState())

    private fun run(id: String, block: suspend () -> Unit) {
        if (busyId.value != null) return
        viewModelScope.launch {
            busyId.value = id
            try {
                block()
            } finally {
                busyId.value = null
            }
        }
    }

    fun respond(id: String, accept: Boolean, onAccepted: () -> Unit = {}) = run(id) {
        repo.respondToRequest(id, accept)
            .reportTo(messenger, if (accept) "Accepted. The guest can now see your address." else "Declined.")
            .onSuccess { if (accept) onAccepted() }
    }

    fun cancel(id: String) = run(id) {
        repo.cancelRequest(id).reportTo(messenger, "Request cancelled.")
    }

    fun thank(id: String, onDone: () -> Unit) = run(id) {
        repo.thankHost(id, thankYou.text.toString())
            .reportTo(messenger, "Thank you sent. It means a lot to your host.")
            .onSuccess {
                thankYou.clearText()
                onDone()
            }
    }
}

@Composable
fun RequestsRoute(onOpenSeat: (String) -> Unit, vm: RequestsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var thanking by remember { mutableStateOf<RequestRow?>(null) }
    val user = s.user
    val isHost = user?.role == Role.HOST
    val pending = s.rows.count { it.request.status == RequestStatus.PENDING }

    AppScaffold(
        title = if (isHost) "Requests" else "My requests",
        subtitle = if (pending > 0) "$pending waiting" else null,
    ) { padding ->
        if (s.loading || user == null) {
            LoadingState(Modifier.padding(padding))
            return@AppScaffold
        }
        if (s.rows.isEmpty()) {
            EmptyState(
                R.drawable.ic_inbox,
                "No requests yet",
                if (isHost) "When a guest asks for one of your seats, it shows up here."
                else "Find an open seat on the Iftars tab and send a request.",
                Modifier
                    .padding(padding)
                    .fillMaxWidth(),
            )
            return@AppScaffold
        }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "reminders") { ReminderPermissionCard(visible = s.hasUpcomingAccepted, modifier = Modifier.animateItem()) }
            items(s.rows, key = { it.request.id }) { row ->
                if (isHost) {
                    HostRequestCard(
                        row.request,
                        row.seat,
                        busy = s.busyId == row.request.id,
                        onAccept = { vm.respond(row.request.id, true) { haptic.performHapticFeedback(HapticFeedbackType.Confirm) } },
                        onDecline = { vm.respond(row.request.id, false) },
                        onClick = row.seat?.let { seat -> { onOpenSeat(seat.id) } },
                        modifier = Modifier.animateItem(),
                    )
                } else {
                    GuestRequestCard(
                        row,
                        busy = s.busyId == row.request.id,
                        onCancel = { vm.cancel(row.request.id) },
                        onThank = { thanking = row },
                        onClick = { row.seat?.let { onOpenSeat(it.id) } },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    thanking?.let { row ->
        ThankYouSheet(
            hostName = row.seat?.hostName ?: "your host",
            text = vm.thankYou,
            busy = s.busyId == row.request.id,
            onSend = { done -> vm.thank(row.request.id) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); done() } },
            onDismiss = { thanking = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GuestRequestCard(
    row: RequestRow,
    busy: Boolean,
    onCancel: () -> Unit,
    onThank: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (request, seat) = row
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                seat?.let { HostBadge(it.hostType, size = 40.dp) }
                Text(
                    seat?.hostName ?: "Removed iftar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                AnimatedContent(request.status, label = "status") { StatusPill(it) }
            }
            seat?.let {
                IconLine(R.drawable.ic_calendar_today, whenLabel(it))
                if (request.status == RequestStatus.ACCEPTED) {
                    IconLine(R.drawable.ic_verified, it.address, emphasis = true)
                } else {
                    IconLine(R.drawable.ic_location_on, it.area)
                }
            }
            if (request.status == RequestStatus.HOST_CANCELLED) {
                Text("The host cancelled this iftar. We are sorry. Have a look at the other open seats.", color = c.onSurfaceVariant)
            }
            request.thankYou?.let {
                IconLine(R.drawable.ic_volunteer_activism, "You said: \"$it\"")
            }
            when {
                row.canThank -> FilledTonalButton(onClick = onThank, shapes = ButtonDefaults.shapes()) {
                    Icon(painterResource(R.drawable.ic_volunteer_activism), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text("Say thank you")
                }
                request.isActive && seat != null && !seat.date.isBefore(LocalDate.now()) ->
                    OutlinedButton(onClick = onCancel, enabled = !busy) { Text(if (busy) "Cancelling..." else "Cancel request") }
            }
        }
    }
}

/** Bottom sheet with one-tap thank-you messages and a text field. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ThankYouSheet(
    hostName: String,
    text: TextFieldState,
    busy: Boolean,
    onSend: (done: () -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    // Opens straight to fully expanded (no half-open step).
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val quick = listOf(
        "JazakAllah khair for having me!",
        "The food was amazing.",
        "I felt at home. Thank you.",
        "May Allah reward your family.",
    )
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Thank $hostName", style = MaterialTheme.typography.headlineSmall)
            Text(
                "A short note means a lot to hosts, and helps them open their table again.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                quick.forEach { q -> SuggestionChip(onClick = { text.setTextAndPlaceCursorAtEnd(q) }, label = { Text(q) }) }
            }
            OutlinedTextField(
                state = text,
                label = { Text("Your message") },
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                inputTransformation = InputTransformation.maxLengthTrim(FakeRepository.MAX_MESSAGE),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            BusyButton(
                "Send thank you",
                busy = busy,
                enabled = text.text.isNotBlank(),
                onClick = { onSend { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } } },
            )
        }
    }
}

/** Used on the host's Requests tab and on the seat detail screen. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HostRequestCard(
    request: SeatRequest,
    seat: Seat?,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.extraLarge,
        color = c.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    request.guestName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                AnimatedContent(request.status, label = "status") { StatusPill(it) }
            }
            val people = "${request.partySize} ${if (request.partySize == 1) "person" else "people"}"
            IconLine(R.drawable.ic_group, people)
            seat?.let { IconLine(R.drawable.ic_calendar_today, whenLabel(it)) }
            if (request.message.isNotBlank()) {
                Text("\"${request.message}\"", color = c.onSurfaceVariant)
            }
            if (request.foodNeeds.isNotBlank()) IconLine(R.drawable.ic_restaurant, "Food needs: ${request.foodNeeds}")
            request.thankYou?.let {
                Surface(color = c.secondaryContainer, contentColor = c.onSecondaryContainer, shape = MaterialTheme.shapes.large) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(painterResource(R.drawable.ic_volunteer_activism), null)
                        Text("${request.guestName} says thank you: \"$it\"")
                    }
                }
            }
            if (request.status == RequestStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Spoken names say whose request it is, since several can be on screen.
                    Button(
                        onClick = onAccept,
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.semantics { contentDescription = "Accept ${request.guestName}" },
                    ) { Text("Accept") }
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.semantics { contentDescription = "Decline ${request.guestName}" },
                    ) { Text("Decline") }
                    if (busy) LoadingIndicator(Modifier.size(36.dp))
                }
            }
        }
    }
}
