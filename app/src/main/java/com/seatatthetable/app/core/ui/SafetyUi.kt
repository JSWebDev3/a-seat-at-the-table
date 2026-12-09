package com.seatatthetable.app.core.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.seatatthetable.app.R

/** Longest report the app accepts. Matches the repositories. */
const val MAX_REPORT = 300

/** Asks what went wrong. The mosque team gets it. */
@Composable
fun ReportDialog(
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
    title: String = "Report a problem",
    body: String = "Tell the mosque team what happened. They will follow up.",
) {
    val reason = rememberTextFieldState()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_flag), null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(body)
                Text(
                    "If someone is in danger, call 911 first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedTextField(
                    state = reason,
                    label = { Text("What happened?") },
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
                    inputTransformation = InputTransformation.maxLengthTrim(MAX_REPORT),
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

/** Confirms a block, and says plainly what it does. */
@Composable
fun BlockDialog(name: String, onDismiss: () -> Unit, onBlock: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ic_block), null) },
        title = { Text("Block $name?") },
        text = {
            Text(
                "You won't see each other's iftars or rides, and you can't ask each other for a seat. " +
                    "Open requests between you are closed. They are not told. You can unblock them in Profile.",
            )
        },
        confirmButton = { TextButton(onClick = onBlock) { Text("Block") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Three-dot menu with "Report" and "Block" for one person. */
@Composable
fun PersonMenu(
    name: String,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options for $name")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Report a problem") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_flag), null) },
                onClick = { open = false; onReport() },
            )
            DropdownMenuItem(
                text = { Text("Block $name") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_block), null) },
                onClick = { open = false; onBlock() },
            )
        }
    }
}

/** "Call 911 first" card. Opens the phone app with 911 filled in; the person still taps call. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmergencyCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.extraLarge, color = c.errorContainer, contentColor = c.onErrorContainer, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "In an emergency, call 911 first",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text("If you or someone else is hurt or in danger, call 911 before anything else. Then tell the mosque team with \"Report a problem\".")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, "tel:911".toUri())) } },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.error, contentColor = c.onError),
                ) {
                    Icon(painterResource(R.drawable.ic_call), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text("Call 911")
                }
            }
        }
    }
}
