package com.v2ray.ang.ui.mobile.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.ui.mobile.compose.ThemeManager
import com.v2ray.ang.ui.mobile.compose.resolveDarkTheme
import com.v2ray.ang.vm.ZakiViewModel
import kotlinx.coroutines.delay

/**
 * The one and only V2Zaki screen: connect button, add (+) button, light/dark toggle,
 * remaining traffic and a read-only list of servers. No menus, no drawers.
 */
@Composable
fun ZakiScreen(
    viewModel: ZakiViewModel,
    onToggleConnection: () -> Unit,
) {
    val ui by viewModel.state.collectAsState()
    val dark = resolveDarkTheme()
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Header(
                dark = dark,
                onAdd = { showAdd = true },
                onToggleTheme = { ThemeManager.setThemeMode(if (dark) "1" else "2") },
            )

            Spacer(Modifier.height(28.dp))
            ConnectButton(link = ui.link, onClick = onToggleConnection)
            Spacer(Modifier.height(16.dp))
            Text(
                text = when (ui.link) {
                    ZakiViewModel.Link.Connected -> "Connected"
                    ZakiViewModel.Link.Connecting -> "Connecting…"
                    ZakiViewModel.Link.Disconnected -> "Disconnected"
                },
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = ui.message.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .padding(top = 4.dp),
                textAlign = TextAlign.Center,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(20.dp))
            UsageSection(ui.usage, ui.refreshing)

            Spacer(Modifier.height(20.dp))
            ServersSection(ui.configs, ui.selectedGuid) { viewModel.select(it) }

            Credit()
        }

        if (showAdd) {
            AddSubscriptionDialog(
                onDismiss = { showAdd = false },
                onSubmit = { link, done ->
                    viewModel.addSubscription(link) { error ->
                        if (error == null) showAdd = false
                        done(error)
                    }
                },
            )
        }

        if (showSplash) {
            Splash { showSplash = false }
        }
    }
}

// ------------------------------------------------------------------ header

@Composable
private fun Header(dark: Boolean, onAdd: () -> Unit, onToggleTheme: () -> Unit) {
    val fg = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val soft = MaterialTheme.colorScheme.surfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(fill = fg, description = "Add subscription", onClick = onAdd) {
            Canvas(Modifier.size(18.dp)) {
                val w = 2.2.dp.toPx()
                drawLine(bg, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), w, StrokeCap.Round)
                drawLine(bg, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), w, StrokeCap.Round)
            }
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShieldMark(fg, Modifier.size(15.dp, 18.75.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                text = "V2Zaki",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = fg,
            )
        }
        RoundButton(
            fill = soft,
            description = if (dark) "Switch to light mode" else "Switch to dark mode",
            onClick = onToggleTheme,
        ) {
            Canvas(Modifier.size(20.dp)) {
                val w = 1.8.dp.toPx()
                val c = Offset(size.width / 2, size.height / 2)
                if (dark) {
                    // sun: shown in dark mode, tapping it switches to light
                    drawCircle(fg, radius = size.width * 0.2f, center = c, style = Stroke(width = w))
                    for (i in 0 until 8) {
                        val a = Math.toRadians(i * 45.0)
                        val dx = Math.cos(a).toFloat()
                        val dy = Math.sin(a).toFloat()
                        drawLine(
                            fg,
                            Offset(c.x + dx * size.width * 0.34f, c.y + dy * size.width * 0.34f),
                            Offset(c.x + dx * size.width * 0.46f, c.y + dy * size.width * 0.46f),
                            w,
                            StrokeCap.Round,
                        )
                    }
                } else {
                    // moon: a filled circle with a second circle cut out of it
                    val r = size.width * 0.4f
                    drawCircle(fg, radius = r, center = c)
                    drawCircle(soft, radius = r * 0.85f, center = Offset(c.x + r * 0.55f, c.y - r * 0.45f))
                }
            }
        }
    }
}

/** The V2Zaki logo: a shield. Same shape as the launcher and notification icons. */
@Composable
private fun ShieldMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path()
        p.moveTo(w * 0.5f, 0f)
        p.lineTo(w, h * 0.15f)
        p.lineTo(w, h * 0.475f)
        p.cubicTo(w, h * 0.71f, w * 0.7875f, h * 0.915f, w * 0.5f, h)
        p.cubicTo(w * 0.2125f, h * 0.915f, 0f, h * 0.71f, 0f, h * 0.475f)
        p.lineTo(0f, h * 0.15f)
        p.close()
        drawPath(p, color)
    }
}

@Composable
private fun RoundButton(
    fill: Color,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(fill)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// ------------------------------------------------------------------ connect

@Composable
private fun ConnectButton(link: ZakiViewModel.Link, onClick: () -> Unit) {
    val fg = MaterialTheme.colorScheme.onBackground
    val bg = MaterialTheme.colorScheme.background
    val soft = MaterialTheme.colorScheme.surfaceVariant
    val on = link == ZakiViewModel.Link.Connected
    val busy = link == ZakiViewModel.Link.Connecting
    val fill = if (on) fg else soft
    val icon = if (on) bg else fg

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(190.dp)
                .clip(CircleShape)
                .background(fill)
                .graphicsLayer { alpha = if (busy) 0.55f else 1f }
                .semantics { contentDescription = if (on) "Disconnect" else "Connect" }
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(64.dp)) {
                val sw = 5.dp.toPx()
                val inset = sw / 2 + 2.dp.toPx()
                val top = 4.dp.toPx()
                drawArc(
                    color = icon,
                    startAngle = -50f,
                    sweepAngle = 280f,
                    useCenter = false,
                    topLeft = Offset(inset, inset + top),
                    size = Size(size.width - inset * 2, size.height - inset * 2 - top),
                    style = Stroke(width = sw, cap = StrokeCap.Round),
                )
                drawLine(icon, Offset(size.width / 2, sw / 2), Offset(size.width / 2, size.height * 0.46f), sw, StrokeCap.Round)
            }
        }
    }
}

// ------------------------------------------------------------------ usage

@Composable
private fun SectionTitle(text: String, trailing: String = "") {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
            color = muted,
        )
        if (trailing.isNotEmpty()) {
            Text(text = trailing, fontSize = 11.sp, color = muted)
        }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun CardBox(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(20.dp)
    ) { content() }
}

@Composable
private fun UsageSection(rows: List<ZakiViewModel.UsageRow>, refreshing: Boolean) {
    SectionTitle("DATA REMAINING", if (refreshing) "Updating…" else "")
    val fg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outlineVariant

    if (rows.isEmpty()) {
        CardBox {
            Text(
                text = "Tap + to add your subscription link and see how much data you have left.",
                fontSize = 14.sp,
                color = muted,
            )
        }
        return
    }

    rows.forEach { row ->
        CardBox {
            if (rows.size > 1) {
                Text(text = "Subscription ${row.index}", fontSize = 12.sp, color = muted)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = when {
                    !row.known -> "—"
                    row.unlimited -> "Unlimited"
                    else -> ZakiViewModel.formatBytes(row.remaining)
                },
                fontSize = 38.sp,
                fontWeight = FontWeight.Light,
                color = fg,
            )
            Text(
                text = when {
                    !row.known -> "Not reported by this subscription"
                    row.unlimited -> "No data limit"
                    else -> "left of ${ZakiViewModel.formatBytes(row.total)}"
                },
                fontSize = 13.sp,
                color = muted,
            )
            if (row.known && !row.unlimited && row.total > 0L) {
                val fraction = (row.remaining.toFloat() / row.total.toFloat()).coerceIn(0f, 1f)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(line)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(fg)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

// ------------------------------------------------------------------ servers

@Composable
private fun ServersSection(
    rows: List<ZakiViewModel.ConfigRow>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    SectionTitle("SERVERS")
    val fg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outlineVariant
    val outline = MaterialTheme.colorScheme.outline

    if (rows.isEmpty()) {
        CardBox { Text(text = "No servers yet.", fontSize = 14.sp, color = muted) }
        return
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        rows.forEachIndexed { i, row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(row.guid) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = row.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (row.address.isNotEmpty()) {
                        Text(
                            text = row.address,
                            fontSize = 12.sp,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                val isSelected = row.guid == selected
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .then(
                            if (isSelected) Modifier.background(fg)
                            else Modifier.border(1.5.dp, outline, CircleShape)
                        )
                )
            }
            if (i < rows.size - 1) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(1.dp)
                        .background(line)
                )
            }
        }
    }
}

// ------------------------------------------------------------------ footer

@Composable
private fun Credit() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "DESIGN AND DEVELOPMENT",
            fontSize = 10.sp,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "HASSAN ZAKIZADEH",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 3.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

// ------------------------------------------------------------------ add dialog

/** The field always starts empty; nothing about earlier subscriptions is ever shown here. */
@Composable
private fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, (String?) -> Unit) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Add subscription") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    singleLine = true,
                    enabled = !busy,
                    placeholder = { Text("Paste subscription link") },
                    modifier = Modifier.fillMaxWidth(),
                )
                val message = error
                if (message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(text = message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && text.isNotBlank(),
                onClick = {
                    busy = true
                    error = null
                    onSubmit(text) { err ->
                        busy = false
                        error = err
                    }
                },
            ) { Text(if (busy) "Adding…" else "Add") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ------------------------------------------------------------------ splash

/** Same idea as the ZakiPanel splash: a thin name that rises in, a small line, then fades away. */
@Composable
private fun Splash(onDone: () -> Unit) {
    val intro = remember { Animatable(0f) }
    val line = remember { Animatable(0f) }
    val out = remember { Animatable(1f) }
    val fg = MaterialTheme.colorScheme.onBackground

    LaunchedEffect(Unit) {
        intro.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        line.animateTo(1f, tween(450))
        delay(350)
        out.animateTo(0f, tween(450))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = out.value }
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ShieldMark(
                fg,
                Modifier
                    .size(34.dp, 42.5.dp)
                    .graphicsLayer { alpha = intro.value },
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Hassan Zakizadeh",
                fontSize = 26.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 3.sp,
                color = fg,
                modifier = Modifier.graphicsLayer {
                    alpha = intro.value
                    translationY = (1f - intro.value) * 24f
                },
            )
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier
                    .width((48f * line.value).dp)
                    .height(1.dp)
                    .background(fg.copy(alpha = 0.35f))
            )
        }
    }
}
