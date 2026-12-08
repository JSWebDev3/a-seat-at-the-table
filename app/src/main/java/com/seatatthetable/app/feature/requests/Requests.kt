package com.seatatthetable.app.feature.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.Seat
import com.seatatthetable.app.core.data.SeatRequest
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.IconLine
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.StatusPill
import com.seatatthetable.app.core.ui.dateLabel
import com.seatatthetable.app.core.ui.reportTo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RequestRow(val request: SeatRequest, val seat: Seat?)

data class RequestsUiState(val user: User? = null, val rows: List<RequestRow> = emptyList())

@HiltViewModel
class RequestsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    val state: StateFlow<RequestsUiState> =
        combine(repo.currentUser, repo.seats, repo.requests) { user, seats, requests ->
            if (user == null) return@combine RequestsUiState()
            val byId = seats.associateBy { it.id }
            val mine = if (user.role == Role.HOST) {
                val mySeatIds = seats.filter { it.hostId == user.id }.map { it.id }.toSet()
                requests.filter { it.seatId in mySeatIds }
            } else {
                requests.filter { it.guestId == user.id }
            }
            RequestsUiState(
                user = user,
                rows = mine
                    .map { RequestRow(it, byId[it.seatId]) }
                    .sortedWith(compareBy<RequestRow> { it.request.status.ordinal }.thenBy { it.seat?.date }),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RequestsUiState())

    fun respond(id: String, accept: Boolean) = viewModelScope.launch {
        repo.respondToRequest(id, accept)
            .reportTo(messenger, if (accept) "Accepted. The guest can now see your address." else "Declined.")
    }

    fun cancel(id: String) = viewModelScope.launch {
        repo.cancelRequest(id).reportTo(messenger, "Request cancelled.")
    }
}

@Composable
fun RequestsRoute(onOpenSeat: (String) -> Unit, vm: RequestsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    val isHost = user.role == Role.HOST
    val pending = s.rows.count { it.request.status == RequestStatus.PENDING }

    AppScaffold(
        title = if (isHost) "Requests" else "My requests",
        subtitle = if (pending > 0) "$pending waiting" else null,
    ) { padding ->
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
            items(s.rows, key = { it.request.id }) { row ->
                if (isHost) {
                    HostRequestCard(
                        row.request,
                        row.seat,
                        onAccept = { vm.respond(row.request.id, true) },
                        onDecline = { vm.respond(row.request.id, false) },
                        onClick = row.seat?.let { seat -> { onOpenSeat(seat.id) } },
                        modifier = Modifier.animateItem(),
                    )
                } else {
                    GuestRequestCard(
                        row,
                        onCancel = { vm.cancel(row.request.id) },
                        onClick = { row.seat?.let { onOpenSeat(it.id) } },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestRequestCard(row: RequestRow, onCancel: () -> Unit, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (request, seat) = row
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                seat?.let { HostBadge(it.hostType, size = 40.dp) }
                Text(
                    seat?.hostName ?: "Removed iftar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(request.status)
            }
            seat?.let {
                IconLine(R.drawable.ic_calendar_today, "${dateLabel(it.date)}, ${it.iftarTime}")
                if (request.status == RequestStatus.ACCEPTED) {
                    IconLine(R.drawable.ic_verified, it.address, emphasis = true)
                } else {
                    IconLine(R.drawable.ic_location_on, it.area)
                }
            }
            if (request.isActive) OutlinedButton(onClick = onCancel) { Text("Cancel request") }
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
    onClick: (() -> Unit)? = null,
) {
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    request.guestName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(request.status)
            }
            val people = "${request.partySize} ${if (request.partySize == 1) "person" else "people"}"
            IconLine(R.drawable.ic_group, people)
            seat?.let { IconLine(R.drawable.ic_calendar_today, "${dateLabel(it.date)}, ${it.iftarTime}") }
            if (request.message.isNotBlank()) {
                Text("\"${request.message}\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (request.status == RequestStatus.PENDING) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onAccept, shapes = ButtonDefaults.shapes()) { Text("Accept") }
                    OutlinedButton(onClick = onDecline, shapes = ButtonDefaults.shapes()) { Text("Decline") }
                }
            }
        }
    }
}
