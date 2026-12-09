package com.seatatthetable.app.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.Role
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import com.seatatthetable.app.core.ui.GuestBadge
import com.seatatthetable.app.core.ui.HostBadge
import com.seatatthetable.app.core.ui.icon
import com.seatatthetable.app.core.ui.LocalSnackbarHostState
import com.seatatthetable.app.core.ui.SectionTitle

private data class DemoAccount(val userId: String, val label: String, val detail: String, val type: HostType?)

private val demoAccounts = listOf(
    DemoAccount("u-aisha", "Aisha", "Guest, new to the city", null),
    DemoAccount("u-rahman", "The Rahman family", "Approved host", HostType.FAMILY),
    DemoAccount("u-ali", "The Ali family", "Host waiting for approval", HostType.FAMILY),
    DemoAccount("u-admin", "Imam Yusuf", "Mosque admin, approves hosts", HostType.MOSQUE),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignInRoute(vm: SignInViewModel = hiltViewModel()) {
    Scaffold(snackbarHost = { SnackbarHost(LocalSnackbarHostState.current) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HostBadge(HostType.MOSQUE, size = 72.dp)
            Text(
                "A SEAT AT\nTHE TABLE",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
            )
            Text(
                "No one should break their fast alone. Find an open iftar seat near you, or offer one.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                state = vm.email,
                label = { Text("Email") },
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Go),
                onKeyboardAction = { vm.continueWithEmail() },
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = vm::continueWithEmail,
                enabled = vm.email.text.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) { Text("Continue") }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            SectionTitle("Try a demo account")
            Text(
                "Demo mode: data stays on this phone and resets when the app closes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            demoAccounts.forEach { acc ->
                Surface(
                    onClick = { vm.demoSignIn(acc.userId) },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (acc.type != null) HostBadge(acc.type, size = 40.dp) else GuestBadge(size = 40.dp)
                        Column {
                            Text(acc.label, fontWeight = FontWeight.SemiBold)
                            Text(acc.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingRoute(vm: OnboardingViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()

    Scaffold(snackbarHost = { SnackbarHost(LocalSnackbarHostState.current) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Set up your profile", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(s.email, color = MaterialTheme.colorScheme.onSurfaceVariant)

            OutlinedTextField(
                state = vm.name,
                label = { Text("Your name (or family name)") },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )

            SectionTitle("What brings you here?")
            RoleCard(
                title = "I'm looking for an iftar",
                body = "Find an open seat with a family, mosque or student group.",
                selected = s.role == Role.GUEST,
                onClick = { vm.setRole(Role.GUEST) },
            )
            RoleCard(
                title = "I can host",
                body = "Offer seats at your table. Your mosque approves you first.",
                selected = s.role == Role.HOST,
                onClick = { vm.setRole(Role.HOST) },
            )

            SectionTitle("Your area")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.areas.forEach { a ->
                    FilterChip(selected = s.area == a, onClick = { vm.setArea(a) }, label = { Text(a) })
                }
            }

            if (s.role == Role.HOST) {
                SectionTitle("What kind of host are you?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostType.entries.forEach { t ->
                        FilterChip(
                            selected = s.hostType == t,
                            onClick = { vm.setHostType(t) },
                            label = { Text(t.label) },
                            leadingIcon = { Icon(painterResource(t.icon()), contentDescription = null, Modifier.size(18.dp)) },
                        )
                    }
                }
                SectionTitle("Partner mosque")
                Text(
                    "This mosque checks and approves you before you can post seats.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.mosques.forEach { m ->
                        FilterChip(selected = s.mosqueId == m.id, onClick = { vm.setMosque(m.id) }, label = { Text(m.name) })
                    }
                }
            }

            AdultCheck(s.isAdult, vm::setAdult)

            Button(
                onClick = vm::submit,
                enabled = vm.canSubmit(s),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
            ) { Text("Create profile") }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = vm::back) { Text("Back to sign in") }
            }
        }
    }
}

/** Accounts are for adults. Children join through a parent or guardian's account. */
@Composable
private fun AdultCheck(checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = SemanticsRole.Checkbox, onValueChange = onChange)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(checked = checked, onCheckedChange = null)
            Text("I am 18 or older", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        }
        Text(
            "Under 18? Please ask a parent or guardian to make the account. They can bring you along as part of their group.",
            style = MaterialTheme.typography.bodySmall,
            color = c.onSurfaceVariant,
        )
    }
}

@Composable
private fun RoleCard(title: String, body: String, selected: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        selected = selected,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = if (selected) c.primaryContainer else c.surfaceContainerLowest,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outlineVariant),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
    }
}
