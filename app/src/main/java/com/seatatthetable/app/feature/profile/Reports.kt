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
import com.seatatthetable.app.core.data.Report
import com.seatatthetable.app.core.data.Seat
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.reportTo
import com.seatatthetable.app.core.ui.whenLabel
import com.seatatthetable.app.feature.updates.ago
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReportRow(val report: Report, val seat: Seat)

data class ReportsUiState(
    val loading: Boolean = true,
    val open: List<ReportRow> = emptyList(),
    val closed: List<ReportRow> = emptyList(),
    val busyId: String? = null,
)

/** Mosque admins see reports about iftars from hosts their mosque approved. */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val repo: AppRepository,
    private val messenger: Messenger,
) : ViewModel() {
    private val busyId = MutableStateFlow<String?>(null)

    val state: StateFlow<ReportsUiState> =
        combine(repo.currentUser, repo.reports, repo.seats, busyId) { user, reports, seats, busy ->
            val mine = seats.filter { user?.isMosqueAdmin == true && it.mosqueId == user.mosqueId }.associateBy { it.id }
            val rows = reports.mapNotNull { r -> mine[r.seatId]?.let { ReportRow(r, it) } }.sortedByDescending { it.report.createdAt }
            ReportsUiState(false, rows.filter { !it.report.resolved }, rows.filter { it.report.resolved }, busy)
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

    fun resolve(id: String) = run(id) { repo.resolveReport(id).reportTo(messenger, "Report closed.") }

    fun removeSeat(row: ReportRow) = run(row.report.id) {
        repo.removeSeat(row.seat.id)
            .reportTo(messenger, "Iftar removed. The host and guests have been told.")
            .onSuccess { repo.resolveReport(row.report.id) }
    }
}

@Composable
fun ReportsRoute(onBack: () -> Unit, onOpenSeat: (String) -> Unit, vm: ReportsViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmRemove by remember { mutableStateOf<ReportRow?>(null) }

    AppScaffold(title = "Reports", subtitle = if (s.open.isNotEmpty()) "${s.open.size} open" else null, onBack = onBack) { padding ->
        if (s.loading) {
            LoadingState(Modifier.padding(padding))
            return@AppScaffold
        }
        if (s.open.isEmpty() && s.closed.isEmpty()) {
            EmptyState(
                R.drawable.ic_shield,
                "No reports",
                "When a guest or host reports a problem with an iftar from your hosts, it shows up here.",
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
                    "Follow up with the people involved. Remove an iftar if guests are not safe.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "h-open") { SectionTitle("Open (${s.open.size})") }
            if (s.open.isEmpty()) item(key = "none") { Text("Nothing to follow up. Well done.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(s.open, key = { it.report.id }) { row ->
                ReportCard(
                    row,
                    busy = s.busyId == row.report.id,
                    onOpen = { onOpenSeat(row.seat.id) },
                    onResolve = { vm.resolve(row.report.id) },
                    onRemove = { confirmRemove = row },
                    modifier = Modifier.animateItem(),
                )
            }
            if (s.closed.isNotEmpty()) {
                item(key = "h-closed") { SectionTitle("Closed (${s.closed.size})", Modifier.padding(top = 8.dp)) }
                items(s.closed, key = { it.report.id }) { row ->
                    ReportCard(row, busy = false, onOpen = { onOpenSeat(row.seat.id) }, modifier = Modifier.animateItem())
                }
            }
        }
    }

    confirmRemove?.let { row ->
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            icon = { Icon(painterResource(R.drawable.ic_delete), null) },
            title = { Text("Remove this iftar?") },
            text = { Text("${row.seat.hostName}'s iftar on ${whenLabel(row.seat)} will be removed. The host and any guests will be told.") },
            confirmButton = { TextButton(onClick = { vm.removeSeat(row); confirmRemove = null }) { Text("Remove") } },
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
    val (report, seat) = row
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (report.resolved) c.surfaceContainerLow else c.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HostBadge(seat.hostType, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(seat.hostName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(whenLabel(seat), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                }
                when {
                    report.resolved -> Pill("Closed")
                    seat.removed -> Pill("Iftar removed", c.errorContainer, c.onErrorContainer)
                    else -> Pill("Open", c.tertiaryContainer, c.onTertiaryContainer)
                }
            }
            Text("\"${report.reason}\"", style = MaterialTheme.typography.bodyLarge)
            Text("From ${report.reporterName}, ${ago(report.createdAt).lowercase()}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            if (onResolve != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onResolve, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Mark as handled") }
                    if (onRemove != null && !seat.removed) {
                        OutlinedButton(onClick = onRemove, enabled = !busy, shapes = ButtonDefaults.shapes()) { Text("Remove iftar") }
                    }
                }
            }
        }
    }
}
