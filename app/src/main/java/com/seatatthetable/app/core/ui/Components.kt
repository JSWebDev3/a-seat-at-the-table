package com.seatatthetable.app.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.seatatthetable.app.R
import com.seatatthetable.app.core.data.HostType
import com.seatatthetable.app.core.data.RequestStatus
import com.seatatthetable.app.core.data.Seat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private val timeFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

fun timeLabel(time: LocalTime): String = time.format(timeFormat)

/** "Today, 4:48 PM" */
fun whenLabel(seat: Seat, today: LocalDate = LocalDate.now()): String = "${dateLabel(seat.date, today)}, ${timeLabel(seat.iftarTime)}"

fun dateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    today.minusDays(1) -> "Yesterday"
    else -> date.format(dayFormat)
}

/**
 * Standard screen frame: a flexible (collapsing) Material 3 Expressive top app bar with an
 * optional subtitle, the shared snackbar host, and an optional FAB.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(title) },
                subtitle = subtitle?.let { { Text(it) } },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = { SnackbarHost(LocalSnackbarHostState.current) },
        content = content,
    )
}

@DrawableRes
fun HostType.icon(): Int = when (this) {
    HostType.FAMILY -> R.drawable.ic_family_restroom
    HostType.MOSQUE -> R.drawable.ic_mosque
    HostType.MSA -> R.drawable.ic_school
}

/** Host icon on an expressive "cookie" shape, echoing the badge style of the competition cards. */
@Composable
fun HostBadge(type: HostType, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (type) {
        HostType.FAMILY -> c.tertiaryContainer to c.onTertiaryContainer
        HostType.MOSQUE -> c.secondaryContainer to c.onSecondaryContainer
        HostType.MSA -> c.primaryContainer to c.onPrimaryContainer
    }
    ShapeBadge(type.icon(), bg, fg, size, type.label, modifier)
}

/** Badge for a prayer place, in the same style as host badges. */
@Composable
fun PrayerBadge(kind: com.seatatthetable.app.core.data.PrayerKind, size: Dp = 48.dp, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (icon, colors) = when (kind) {
        com.seatatthetable.app.core.data.PrayerKind.TARAWEEH -> R.drawable.ic_mosque to (c.secondaryContainer to c.onSecondaryContainer)
        com.seatatthetable.app.core.data.PrayerKind.JUMUAH -> R.drawable.ic_group to (c.primaryContainer to c.onPrimaryContainer)
        com.seatatthetable.app.core.data.PrayerKind.EID -> R.drawable.ic_volunteer_activism to (c.tertiaryContainer to c.onTertiaryContainer)
    }
    ShapeBadge(icon, colors.first, colors.second, size, kind.label, modifier)
}

/** Badge for a ride. */
@Composable
fun RideBadge(size: Dp = 48.dp) {
    val c = MaterialTheme.colorScheme
    ShapeBadge(R.drawable.ic_directions_car, c.primaryContainer, c.onPrimaryContainer, size, "Ride")
}

/** Guest avatar in the same badge style. */
@Composable
fun GuestBadge(size: Dp = 48.dp) {
    val c = MaterialTheme.colorScheme
    ShapeBadge(R.drawable.ic_person, c.surfaceContainerHighest, c.onSurface, size, "Guest")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShapeBadge(
    @DrawableRes icon: Int,
    bg: Color,
    fg: Color,
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = fg, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun Pill(
    text: String,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(50)) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun StatusPill(status: RequestStatus, forRide: Boolean = false) {
    val c = MaterialTheme.colorScheme
    when (status) {
        RequestStatus.PENDING -> Pill(if (forRide) "Waiting for driver" else "Waiting for host", c.tertiaryContainer, c.onTertiaryContainer)
        RequestStatus.ACCEPTED -> Pill("Accepted", c.secondaryContainer, c.onSecondaryContainer)
        RequestStatus.DECLINED -> Pill("Declined")
        RequestStatus.CANCELLED -> Pill("Cancelled")
        RequestStatus.HOST_CANCELLED -> Pill(if (forRide) "Ride cancelled" else "Iftar cancelled", c.errorContainer, c.onErrorContainer)
        RequestStatus.WAITLISTED -> Pill("On the waitlist", c.primaryContainer, c.onPrimaryContainer)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun IconLine(@DrawableRes icon: Int, text: String, emphasis: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, min: Int, max: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(
            onClick = { onChange(value - 1) },
            enabled = value > min,
            shapes = IconButtonDefaults.shapes(),
        ) { Icon(painterResource(R.drawable.ic_remove), contentDescription = "Fewer: $label") }
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                val up = targetState > initialState
                (fadeIn() + scaleIn(initialScale = if (up) 0.6f else 1.4f)) togetherWith fadeOut()
            },
            label = "stepper",
        ) { v ->
            Text(
                v.toString(),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(44.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        FilledTonalIconButton(
            onClick = { onChange(value + 1) },
            enabled = value < max,
            shapes = IconButtonDefaults.shapes(),
        ) { Icon(painterResource(R.drawable.ic_add), contentDescription = "More: $label") }
    }
}

/**
 * One line of text that shrinks to fit its space. For tight spots (bottom bar, connected toggles) so labels stay
 * whole at large font sizes instead of wrapping or being cut. At normal sizes it looks like plain [Text].
 */
@Composable
fun FitText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current) {
    val color = if (style.color.isSpecified) style.color else LocalContentColor.current
    val max = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    BasicText(
        text = text,
        modifier = modifier,
        style = style.merge(TextStyle(color = color)),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = max, stepSize = 0.5.sp),
    )
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null) {
    // The whole row is one switch, so TalkBack reads the label with it and the tap area is large.
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            supporting?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun Banner(@DrawableRes icon: Int, text: String) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.tertiaryContainer, contentColor = c.onTertiaryContainer, shape = MaterialTheme.shapes.large) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(painterResource(icon), contentDescription = null)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Rounded, borderless card surface used for list items. */
@Composable
fun ElevatedSection(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.extraLarge,
        content = content,
    )
}

/** Full-screen Material 3 Expressive loading indicator (shape-morphing). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(Modifier.size(64.dp))
    }
}

/**
 * Full-width primary button that morphs into an expressive loading indicator while [busy].
 * The button keeps its size so the layout does not jump.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BusyButton(
    text: String,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = { if (!busy) onClick() },
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        AnimatedContent(targetState = busy, label = "busy") { isBusy ->
            if (isBusy) {
                LoadingIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp),
                )
            } else {
                Text(text)
            }
        }
    }
}
