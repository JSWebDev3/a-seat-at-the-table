package com.seatatthetable.app.feature.updates

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.Notice
import com.seatatthetable.app.core.data.NoticeKind
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.EmptyState
import com.seatatthetable.app.core.ui.LoadingState
import com.seatatthetable.app.core.ui.SectionTitle
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import javax.inject.Inject

data class UpdatesUiState(
    val loading: Boolean = true,
    val fresh: List<Notice> = emptyList(),
    val earlier: List<Notice> = emptyList(),
)

@HiltViewModel
class UpdatesViewModel @Inject constructor(private val repo: AppRepository) : ViewModel() {
    /** Unread when the screen opened, so they stay highlighted while the person reads them. */
    private val freshIds: Set<String> = repo.currentUser.value?.id.let { me ->
        repo.notices.value.filter { it.userId == me && !it.read }.map { it.id }.toSet()
    }

    val state: StateFlow<UpdatesUiState> =
        combine(repo.currentUser, repo.notices) { user, notices ->
            val mine = notices.filter { it.userId == user?.id }.sortedByDescending { it.createdAt }
            UpdatesUiState(
                loading = false,
                fresh = mine.filter { it.id in freshIds },
                earlier = mine.filter { it.id !in freshIds },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UpdatesUiState())

    init {
        viewModelScope.launch { repo.markNoticesRead() }
    }
}

@Composable
fun UpdatesRoute(
    onBack: () -> Unit,
    onOpenSeat: (String) -> Unit,
    onOpenPlace: (String) -> Unit = {},
    vm: UpdatesViewModel = hiltViewModel(),
) {
    fun open(n: Notice): (() -> Unit)? = n.seatId?.let { id -> { onOpenSeat(id) } } ?: n.placeId?.let { id -> { onOpenPlace(id) } }
    val s by vm.state.collectAsStateWithLifecycle()
    AppScaffold(title = "Updates", subtitle = if (s.fresh.isNotEmpty()) "${s.fresh.size} new" else null, onBack = onBack) { padding ->
        when {
            s.loading -> LoadingState(Modifier.padding(padding))
            s.fresh.isEmpty() && s.earlier.isEmpty() -> EmptyState(
                R.drawable.ic_notifications,
                "No updates yet",
                "Requests, replies and thank-you notes show up here.",
                Modifier
                    .padding(padding)
                    .fillMaxWidth(),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (s.fresh.isNotEmpty()) {
                    item(key = "h-new") { SectionTitle("New", Modifier.padding(vertical = 4.dp)) }
                    items(s.fresh, key = { it.id }) { n ->
                        NoticeRow(n, isNew = true, onClick = open(n), modifier = Modifier.animateItem())
                    }
                }
                if (s.earlier.isNotEmpty()) {
                    item(key = "h-earlier") { SectionTitle("Earlier", Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                    items(s.earlier, key = { it.id }) { n ->
                        NoticeRow(n, isNew = false, onClick = open(n), modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoticeRow(n: Notice, isNew: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (icon, bg, fg) = n.kind.look()
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (isNew) c.surfaceContainerLowest else c.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (isNew) stateDescription = "New" },
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), contentDescription = null, tint = fg, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(n.text, style = MaterialTheme.typography.bodyLarge, fontWeight = if (isNew) FontWeight.SemiBold else FontWeight.Normal)
                Text(ago(n.createdAt), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
            }
            if (isNew) {
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(c.primary),
                )
            }
        }
    }
}

private data class Look(@DrawableRes val icon: Int, val bg: Color, val fg: Color)

@Composable
private fun NoticeKind.look(): Look {
    val c = MaterialTheme.colorScheme
    return when (this) {
        NoticeKind.NEW_REQUEST -> Look(R.drawable.ic_inbox, c.tertiaryContainer, c.onTertiaryContainer)
        NoticeKind.CANCELLED -> Look(R.drawable.ic_inbox, c.surfaceContainerHighest, c.onSurface)
        NoticeKind.ACCEPTED -> Look(R.drawable.ic_task_alt, c.secondaryContainer, c.onSecondaryContainer)
        NoticeKind.DECLINED -> Look(R.drawable.ic_info, c.surfaceContainerHighest, c.onSurface)
        NoticeKind.SEAT_CHANGED -> Look(R.drawable.ic_edit, c.primaryContainer, c.onPrimaryContainer)
        NoticeKind.SEAT_REMOVED -> Look(R.drawable.ic_delete, c.errorContainer, c.onErrorContainer)
        NoticeKind.THANK_YOU -> Look(R.drawable.ic_volunteer_activism, c.secondaryContainer, c.onSecondaryContainer)
        NoticeKind.REPORT -> Look(R.drawable.ic_flag, c.errorContainer, c.onErrorContainer)
        NoticeKind.APPROVAL -> Look(R.drawable.ic_verified, c.primaryContainer, c.onPrimaryContainer)
        NoticeKind.SEAT_OPENED -> Look(R.drawable.ic_event_seat, c.secondaryContainer, c.onSecondaryContainer)
        NoticeKind.RIDE_REQUEST -> Look(R.drawable.ic_directions_car, c.tertiaryContainer, c.onTertiaryContainer)
        NoticeKind.RIDE_ACCEPTED -> Look(R.drawable.ic_directions_car, c.secondaryContainer, c.onSecondaryContainer)
        NoticeKind.RIDE_DECLINED, NoticeKind.RIDE_CANCELLED -> Look(R.drawable.ic_directions_car, c.surfaceContainerHighest, c.onSurface)
        NoticeKind.RIDE_REMOVED -> Look(R.drawable.ic_delete, c.errorContainer, c.onErrorContainer)
    }
}


fun ago(time: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
    val d = Duration.between(time, now)
    return when {
        d.toMinutes() < 1 -> "Just now"
        d.toMinutes() < 60 -> "${d.toMinutes()} min ago"
        d.toHours() < 24 -> "${d.toHours()} h ago"
        d.toDays() < 2 -> "Yesterday"
        else -> "${d.toDays()} days ago"
    }
}
