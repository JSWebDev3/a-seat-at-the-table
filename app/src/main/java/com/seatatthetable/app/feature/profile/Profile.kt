package com.seatatthetable.app.feature.profile

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.DemoStore
import com.seatatthetable.app.core.data.AppRepository
import com.seatatthetable.app.core.data.CommunityRepository
import com.seatatthetable.app.core.data.canManageRide
import com.seatatthetable.app.core.ui.EmergencyCard
import com.seatatthetable.app.core.data.Approval
import com.seatatthetable.app.core.data.Mosque
import com.seatatthetable.app.core.data.Role
import com.seatatthetable.app.core.data.User
import com.seatatthetable.app.core.reminders.ReminderScheduler
import com.seatatthetable.app.core.reminders.ReminderSettings
import com.seatatthetable.app.core.ui.rememberNotificationPermission
import com.seatatthetable.app.core.ui.AppScaffold
import com.seatatthetable.app.core.ui.ElevatedSection
import com.seatatthetable.app.core.ui.GuestBadge
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.Messenger
import com.seatatthetable.app.core.ui.Pill
import com.seatatthetable.app.core.ui.SectionTitle
import com.seatatthetable.app.core.ui.SwitchRow
import com.seatatthetable.app.core.ui.reportTo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: User? = null,
    val mosque: Mosque? = null,
    val pendingHosts: List<User> = emptyList(),
    val reviewedHosts: List<User> = emptyList(),
    val openReports: Int = 0,
    val remindersOn: Boolean = true,
    /** People this user blocked. */
    val blocked: List<User> = emptyList(),
)

/** Shared by the Profile and Approvals screens. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repo: AppRepository,
    private val community: CommunityRepository,
    private val messenger: Messenger,
    private val reminderSettings: ReminderSettings,
    private val reminders: ReminderScheduler,
    private val store: DemoStore,
) : ViewModel() {
    private val base =
        combine(repo.currentUser, repo.users, repo.mosques) { user, users, mosques ->
            val hosts = users.filter { it.role == Role.HOST && it.mosqueId == user?.mosqueId && it.id != user?.id }
            ProfileUiState(
                user = user,
                mosque = mosques.firstOrNull { it.id == user?.mosqueId },
                pendingHosts = if (user?.isMosqueAdmin == true) hosts.filter { it.approval == Approval.PENDING } else emptyList(),
                reviewedHosts = if (user?.isMosqueAdmin == true) hosts.filter { it.approval != Approval.PENDING } else emptyList(),
                blocked = users.filter { user != null && it.id in user.blockedIds }.sortedBy { it.name },
            )
        }

    /** Open ride reports this admin looks after. */
    private val openRideReports =
        combine(repo.currentUser, repo.users, community.rideReports, community.carpools, community.places) { user, users, reports, carpools, places ->
            if (user?.isMosqueAdmin != true) return@combine 0
            reports.count { r ->
                val carpool = carpools.firstOrNull { it.id == r.carpoolId } ?: return@count false
                val place = places.firstOrNull { it.id == carpool.placeId } ?: return@count false
                !r.resolved && canManageRide(user, place, users.firstOrNull { it.id == carpool.driverId })
            }
        }

    val state: StateFlow<ProfileUiState> =
        combine(base, repo.reports, repo.seats, reminderSettings.enabled, openRideReports) { s, reports, seats, on, rideOpen ->
            val mosqueSeats = seats.filter { it.mosqueId == s.user?.mosqueId }.map { it.id }.toSet()
            val seatOpen = if (s.user?.isMosqueAdmin == true) reports.count { !it.resolved && it.seatId in mosqueSeats } else 0
            s.copy(openReports = seatOpen + rideOpen, remindersOn = on)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun setReminders(on: Boolean) = reminderSettings.setEnabled(on)

    fun previewReminder() {
        if (!reminders.showPreview()) messenger.show("Please allow notifications first.")
    }

    fun setMosqueIftarOnly(v: Boolean) = viewModelScope.launch { repo.setMosqueIftarOnly(v).reportTo(messenger) }

    fun setApproval(hostId: String, approval: Approval) = viewModelScope.launch {
        repo.setApproval(hostId, approval)
            .reportTo(messenger, if (approval == Approval.APPROVED) "Host approved." else "Host not approved.")
    }

    fun unblock(user: User) = viewModelScope.launch {
        repo.unblockUser(user.id).reportTo(messenger, "${user.name} is unblocked.")
    }

    fun signOut() = repo.signOut()

    /** Clears everything added on this phone and signs out. */
    fun resetDemo() = viewModelScope.launch {
        store.reset()
        messenger.show("Demo data reset.")
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProfileRoute(
    onApprovals: () -> Unit,
    onReports: () -> Unit,
    onSafety: () -> Unit,
    vm: ProfileViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val user = s.user ?: return
    val c = MaterialTheme.colorScheme
    var showBlocked by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    AppScaffold(title = "Profile") { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ElevatedSection {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        user.hostType?.let { HostBadge(it, size = 56.dp) } ?: GuestBadge(size = 56.dp)
                        Column {
                            Text(user.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(user.email, color = c.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = c.outlineVariant)
                    InfoRow("Role", if (user.role == Role.HOST) "Host" else "Guest")
                    InfoRow("Area", user.area)
                    user.hostType?.let { InfoRow("Host type", it.label) }
                    s.mosque?.let { InfoRow("Partner mosque", it.name) }
                    if (user.role == Role.HOST) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Status", Modifier.weight(1f), color = c.onSurfaceVariant)
                            when (user.approval) {
                                Approval.APPROVED -> Pill("Approved", c.secondaryContainer, c.onSecondaryContainer)
                                Approval.PENDING -> Pill("Waiting for approval", c.tertiaryContainer, c.onTertiaryContainer)
                                Approval.REJECTED -> Pill("Not approved")
                            }
                        }
                    }
                }
            }

            if (user.role == Role.GUEST) {
                ElevatedSection {
                    Column(Modifier.padding(20.dp)) {
                        SwitchRow(
                            "Mosque iftars only",
                            user.mosqueIftarOnly,
                            vm::setMosqueIftarOnly,
                            supporting = "Good for your first visit. You only see iftars hosted at a mosque.",
                        )
                    }
                }
            }

            RemindersSection(s.remindersOn, vm::setReminders, vm::previewReminder)

            ElevatedSection {
                Column {
                    if (user.isMosqueAdmin) {
                        MenuRow(
                            R.drawable.ic_verified,
                            "Host approvals",
                            if (s.pendingHosts.isNotEmpty()) "${s.pendingHosts.size} waiting" else "Nobody waiting",
                            onApprovals,
                        )
                        MenuRow(
                            R.drawable.ic_flag,
                            "Reports",
                            if (s.openReports > 0) "${s.openReports} open" else "No open reports",
                            onReports,
                        )
                    }
                    MenuRow(R.drawable.ic_shield, "Safety and guidelines", "How we keep guests and hosts safe", onSafety)
                    if (s.blocked.isNotEmpty()) {
                        MenuRow(R.drawable.ic_block, "Blocked people", "${s.blocked.size} blocked", { showBlocked = true })
                    }
                    MenuRow(R.drawable.ic_restart, "Reset demo data", "Start again from the sample iftars and rides", { confirmReset = true })
                    MenuRow(R.drawable.ic_logout, "Sign out", null, vm::signOut)
                }
            }
        }
    }
    if (showBlocked) {
        BlockedDialog(s.blocked, onUnblock = vm::unblock, onDismiss = { showBlocked = false })
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            icon = { Icon(painterResource(R.drawable.ic_restart), null) },
            title = { Text("Reset demo data?") },
            text = { Text("Everything added on this phone is cleared, and you are signed out. The sample iftars, rides and accounts come back.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.resetDemo() }) { Text("Reset") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BlockedDialog(blocked: List<User>, onUnblock: (User) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_block), null) },
        title = { Text("Blocked people") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("You don't see their iftars or rides, and they can't ask for yours.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (blocked.isEmpty()) Text("Nobody is blocked.")
                blocked.forEach { u ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(u.name, Modifier.weight(1f))
                        TextButton(onClick = { onUnblock(u) }) { Text("Unblock") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemindersSection(on: Boolean, onChange: (Boolean) -> Unit, onPreview: () -> Unit) {
    val (granted, ask) = rememberNotificationPermission()
    ElevatedSection {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SwitchRow(
                "Iftar reminders",
                on && granted,
                onChange = { if (it && !granted) ask() else onChange(it) },
                supporting = if (granted) "30 minutes before iftar, and a nudge to thank your host after."
                else "Notifications are off for this app. Turn this on to allow them.",
            )
            if (on && granted) {
                TextButton(onClick = onPreview) {
                    Icon(painterResource(R.drawable.ic_alarm), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text("Show a sample reminder")
                }
            }
        }
    }
}

@Composable
private fun MenuRow(@DrawableRes icon: Int, title: String, supporting: String?, onClick: () -> Unit) {
    ListItem(
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) { Text(title) }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ApprovalsRoute(onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val c = MaterialTheme.colorScheme

    AppScaffold(title = "Host approvals", subtitle = s.mosque?.name, onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Approve only people your team knows or has checked.", color = c.onSurfaceVariant)
            SectionTitle("Waiting (${s.pendingHosts.size})")
            if (s.pendingHosts.isEmpty()) Text("Nobody is waiting.", color = c.onSurfaceVariant)
            s.pendingHosts.forEach { host ->
                ElevatedSection {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            host.hostType?.let { HostBadge(it, size = 40.dp) }
                            Column {
                                Text(host.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("${host.hostType?.label ?: "Host"}  |  ${host.area}", color = c.onSurfaceVariant)
                            }
                        }
                        Text(host.email, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { vm.setApproval(host.id, Approval.APPROVED) }, shapes = ButtonDefaults.shapes()) {
                                Text("Approve")
                            }
                            OutlinedButton(onClick = { vm.setApproval(host.id, Approval.REJECTED) }, shapes = ButtonDefaults.shapes()) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }
            SectionTitle("Already reviewed (${s.reviewedHosts.size})")
            s.reviewedHosts.forEach { host ->
                Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(host.name, Modifier.weight(1f))
                    if (host.approval == Approval.APPROVED) {
                        Pill("Approved", c.secondaryContainer, c.onSecondaryContainer)
                    } else {
                        Pill("Not approved")
                    }
                }
            }
        }
    }
}

@Composable
fun SafetyRoute(onBack: () -> Unit) {
    val everyone = listOf(
        "Everyone with an account is 18 or older. Children come with a parent or guardian.",
        "Block anyone you don't want to see again. Use the three-dot menu on their ride or request.",
        "Reports go to the partner mosque team. They can remove an iftar, a ride, or a person from the app.",
    )
    val guests = listOf(
        "For your first visit, choose a mosque iftar (turn on \"Mosque iftars only\").",
        "The exact address is only shown after the host accepts you.",
        "Tell a friend where you are going.",
        "If anything feels wrong, leave and use \"Report a problem\".",
    )
    val hosts = listOf(
        "Your partner mosque approves you before you can post seats.",
        "Only accept guests you are happy to welcome into your home.",
        "Write clear notes: food, kids, pets, stairs, parking.",
        "Never ask guests for money.",
    )
    val rides = listOf(
        "Rides are always free. Never pay or take money, not even for gas.",
        "Drivers confirm they have a valid licence and car insurance.",
        "Meet at a public pickup point, not at home, until you know each other.",
        "Tell a friend the driver's name, the car and when you will be back.",
        "Sisters can choose sisters-only rides.",
    )
    AppScaffold(title = "Safety", subtitle = "For guests, hosts and drivers", onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EmergencyCard()
            GuideSection("For everyone", everyone)
            GuideSection("For guests", guests)
            GuideSection("For hosts", hosts)
            GuideSection("For rides", rides)
        }
    }
}

@Composable
private fun GuideSection(title: String, lines: List<String>) {
    ElevatedSection {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title)
            lines.forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        null,
                        Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Text(line, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
