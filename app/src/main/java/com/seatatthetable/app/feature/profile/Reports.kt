package com.seatatthetable.app.feature.profile

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.CommunityRepository
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.canManageRide
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.RideBadge
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.dateLabel
import com.seatatthetable.app.core.ui.reportTo
import com.seatatthetable.app.core.ui.timeLabel
import com.seatatthetable.app.core.ui.whenLabel
import com.seatatthetable.app.feature.updates.ago
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

/** One report, about an iftar or about a ride. Built so the screen does not care which. */
data class ReportRow(
    val id: String,
    val isRide: Boolean,
    /** The seat id or the carpool id. */
    val targetId: String,
    val title: String,
    val subtitle: String,
    /** For rides: who the report is about. */
    val about: String?,
    val reason: String,
    val reporterName: String,
    val createdAt: LocalDateTime,
    val resolved: Boolean,
    val removed: Boolean,
    val hostType: HostType?,
    /** What to open on tap: a seat id, or a prayer place id for rides. */
    val openId: String,
)

data class ReportsUiState(
    val loading: Boolean = true,
    val open: List<ReportRow> = emptyList(),
    val closed: List<ReportRow> = emptyList(),
    val busyId: String? = null,
)

/** Mosque admins see reports about iftars from hosts their mosque approved, and about rides they look after. */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val community: CommunityRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val busyId = MutableStateFlow<String?>(null)

    private val seatRows = combine(repo.currentUser, repo.reports, repo.seats) { user, reports, seats ->
        val mine = seats.filter { user?.isMosqueAdmin == true && it.mosqueId == user.mosqueId }.associateBy { it.id }
        reports.mapNotNull { r ->
            val seat = mine[r.seatId] ?: return@mapNotNull null
            ReportRow(
                id = r.id, isRide = false, targetId = seat.id, title = seat.hostName, subtitle = whenLabel(seat), about = null,
                reason = r.reason, reporterName = r.reporterName, createdAt = r.createdAt, resolved = r.resolved,
                removed = seat.removed, hostType = seat.hostType, openId = seat.id,
            )
        }
    }

    private val rideRows = combine(
        repo.currentUser, repo.users, community.rideReports, community.carpools, community.places,
    ) { user, users, reports, carpools, places ->
        val byId = carpools.associateBy { it.id }
        val placeById = places.associateBy { it.id }
        reports.mapNotNull { r ->
            val carpool = byId[r.carpoolId] ?: return@mapNotNull null
            val place = placeById[carpool.placeId] ?: return@mapNotNull null
            if (!canManageRide(user, place, users.firstOrNull { it.id == carpool.driverId })) return@mapNotNull null
            ReportRow(
                id = r.id, isRide = true, targetId = carpool.id, title = "Ride to ${place.name}",
                subtitle = "${carpool.driverName}, ${dateLabel(carpool.date)} at ${timeLabel(carpool.leaveAt)}",
                about = r.aboutName, reason = r.reason, reporterName = r.reporterName, createdAt = r.createdAt,
                resolved = r.resolved, removed = carpool.removed, hostType = null, openId = place.id,
            )
        }
    }

    val state: StateFlow<ReportsUiState> =
        combine(seatRows, rideRows, busyId) { seats, rides, busy ->
            val rows = (seats + rides).sortedByDescending { it.createdAt }
            ReportsUiState(false, rows.filter { !it.resolved }, rows.filter { it.resolved }, busy)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUiState())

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

    fun resolve(row: ReportRow) = run(row.id) {
        val result = if (row.isRide) community.resolveRideReport(row.id) else repo.resolveReport(row.id)
        result.reportTo(messenger, "Report closed.")
    }

    fun remove(row: ReportRow) = run(row.id) {
        if (row.isRide) {
            community.removeRide(row.targetId)
                .reportTo(messenger, "Ride removed. The driver and riders have been told.")
                .onSuccess { community.resolveRideReport(row.id) }
        } else {
            repo.removeSeat(row.targetId)
                .reportTo(messenger, "Iftar removed. The host and guests have been told.")
                .onSuccess { repo.resolveReport(row.id) }
        }
    }
}

@Composable
fun ReportsRoute(
    onBack: () -> Unit,
    onOpenSeat: (String) -> Unit,
    onOpenPlace: (String) -> Unit,
    vm: ReportsViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf<ReportRow?>(null) }
    val open = { row: ReportRow -> if (row.isRide) onOpenPlace(row.openId) else onOpenSeat(row.openId) }

    AppScaffold(title = "Reports", subtitle = if (s.open.isNotEmpty()) "${s.open.size} open" else null, onBack = onBack) { padding ->
        if (s.loading) {
            LoadingState(Modifier.padding(padding))
            return@AppScaffold
        }
        if (s.open.isEmpty() && s.closed.isEmpty()) {
            EmptyState(
                R.drawable.ic_shield,
                "No reports",
                "When someone reports a problem with an iftar or a ride your mosque looks after, it shows up here.",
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
            item(key = "intro") {
                Text(
                    "Follow up with the people involved. Remove an iftar or a ride if people are not safe.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "h-open") { SectionTitle("Open (${s.open.size})") }
            if (s.open.isEmpty()) item(key = "none") { Text("Nothing to follow up. Well done.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.open, key = { it.id }) { row ->
                ReportCard(
                    row,
                    busy = s.busyId == row.id,
                    onOpen = { open(row) },
                    onResolve = { vm.resolve(row) },
                    onRemove = { confirmRemove = row },
                    modifier = Modifier.animateItem(),
                )
            }
            if (s.closed.isNotEmpty()) {
                item(key = "h-closed") { SectionTitle("Closed (${s.closed.size})", Modifier.padding(top = 8.dp)) }
                items(s.closed, key = { it.id }) { row ->
                    ReportCard(row, busy = false, onOpen = { open(row) }, modifier = Modifier.animateItem())
                }
            }
        }
    }

    confirmRemove?.let { row ->
        val what = if (row.isRide) "ride" else "iftar"
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text("Remove this $what?") },
            text = {
                Text(
                    if (row.isRide) "${row.subtitle}. The ride will be removed and anyone who asked will be told."
                    else "${row.title}'s iftar on ${row.subtitle} will be removed. The host and any guests will be told.",
                )
            },
            confirmButton = { TextButton(onClick = { vm.remove(row); confirmRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReportCard(
    row: ReportRow,
    busy: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onResolve: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (row.resolved) c.surfaceContainerLow else c.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (row.hostType != null) HostBadge(row.hostType, size = 40.dp) else RideBadge(size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(row.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                when {
                    row.resolved -> Pill("Closed")
                    row.removed -> Pill(if (row.isRide) "Ride removed" else "Iftar removed", c.errorContainer, c.onErrorContainer)
                    else -> Pill("Open", c.tertiaryContainer, c.onTertiaryContainer)
                }
            }
            row.about?.let { Text("About $it", style = MaterialTheme.typography.labelLarge) }
            Text("\"${row.reason}\"", style = MaterialTheme.typography.bodyLarge)
            Text("From ${row.reporterName}, ${ago(row.createdAt).lowercase()}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            if (onResolve != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onResolve, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Mark as handled") }
                    if (onRemove != null && !row.removed) {
                        OutlinedButton(onClick = onRemove, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                            Text(if (row.isRide) "Remove ride" else "Remove iftar")
                        }
                    }
                }
            }
        }
    }
}
