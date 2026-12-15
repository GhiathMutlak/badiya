package com.perfecta.badiya.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perfecta.badiya.android.R
import com.perfecta.badiya.android.platform.GpsQuality
import com.perfecta.badiya.android.ui.theme.Badiya
import com.perfecta.badiya.android.ui.theme.Type

/** Wraps a number or coordinate so it reads left to right inside Arabic text. */
fun ltr(s: String) = "⁦$s⁩"

@Composable
fun LtrText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) =
    Text(text, modifier, color = color, style = style.copy(textDirection = TextDirection.Ltr))

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(horizontal = if (onBack == null) 20.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icon24.Back, stringResource(R.string.back), tint = Badiya.Star, modifier = Modifier.mirrorInRtl())
            }
        }
        Text(title, style = if (onBack == null) Type.screenTitle else Type.screenTitle.copy(fontSize = 24.sp), modifier = Modifier.weight(1f))
        trailing()
    }
}

/** Icons drawn for left-to-right flip in Arabic so "back" points the right way. */
@Composable
fun Modifier.mirrorInRtl(): Modifier =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) this.then(Modifier.rotate(180f)) else this

@Composable
fun GpsChip(quality: GpsQuality, accuracyM: Double?) {
    val (bg, fg, dot, label) = when (quality) {
        GpsQuality.STRONG -> Quad(Badiya.Turquoise.copy(alpha = .14f), Badiya.TurquoiseLight, Badiya.Turquoise, stringResource(R.string.gps_strong))
        GpsQuality.WEAK -> Quad(Badiya.Sand.copy(alpha = .14f), Badiya.Sand, Badiya.Sand, stringResource(R.string.gps_weak))
        GpsQuality.LOST -> Quad(Badiya.Sadu.copy(alpha = .18f), Badiya.SaduLight, Badiya.SaduLight, stringResource(R.string.gps_lost))
        GpsQuality.OFF -> Quad(Badiya.Sadu.copy(alpha = .18f), Badiya.SaduLight, Badiya.SaduLight, stringResource(R.string.gps_off))
    }
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Shape as well as colour: a hollow dot when the signal is not strong.
        Box(Modifier.size(9.dp).clip(CircleShape).then(
            if (quality == GpsQuality.STRONG) Modifier.background(dot) else Modifier.border(2.dp, dot, CircleShape)))
        Text(label, style = Type.label.copy(color = fg, fontWeight = FontWeight.Medium))
        if (accuracyM != null && quality != GpsQuality.LOST && quality != GpsQuality.OFF) {
            LtrText("±${accuracyM.toInt()} m", Type.label.copy(color = fg, fontWeight = FontWeight.Medium))
        }
    }
}

private data class Quad(val a: Color, val b: Color, val c: Color, val d: String)

enum class ButtonKind { GO, RECORD, OUTLINE, QUIET, DANGER, SAND }

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.GO,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(if (height >= 56.dp) 16.dp else 14.dp)
    val content: @Composable RowScope.() -> Unit = {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Type.button.copy(fontSize = if (kind == ButtonKind.GO) 16.sp else 15.sp))
    }
    when (kind) {
        ButtonKind.OUTLINE, ButtonKind.DANGER -> OutlinedButton(
            onClick, modifier.height(height), enabled = enabled, shape = shape,
            border = BorderStroke(1.dp, if (kind == ButtonKind.DANGER) Badiya.Sadu.copy(alpha = .5f) else Badiya.Outline),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (kind == ButtonKind.DANGER) Badiya.SaduLight else Badiya.Star),
            contentPadding = PaddingValues(horizontal = 12.dp), content = content,
        )
        else -> {
            val (bg, fg) = when (kind) {
                ButtonKind.GO -> Badiya.Turquoise to Badiya.TurquoiseInk
                ButtonKind.RECORD -> Badiya.Sadu to Color.White
                ButtonKind.SAND -> Badiya.Sand to Badiya.SandInk
                else -> Badiya.Night2 to Badiya.Star
            }
            Button(onClick, modifier.height(height), enabled = enabled, shape = shape,
                colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg,
                    disabledContainerColor = Badiya.Night2, disabledContentColor = Badiya.Ash),
                contentPadding = PaddingValues(horizontal = 12.dp), content = content)
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, sand: Boolean = false) {
    val bg = when { selected && sand -> Badiya.Sand; selected -> Badiya.Selected; else -> Badiya.Bar }
    val fg = when { selected && sand -> Badiya.SandInk; selected -> Badiya.Star; else -> Badiya.AshLight }
    Box(
        Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(bg)
            .then(if (selected) Modifier else Modifier.border(1.dp, Badiya.Outline, RoundedCornerShape(17.dp)))
            .clickable(role = Role.Tab, onClick = onClick).semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.label.copy(color = fg, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)) }
}

@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, sand: Boolean = false) {
    Row(modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) -> Chip(label, value == selected, { onSelect(value) }, sand) }
    }
}

/** A thin progress bar; [fraction] fills from the reading start. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = Badiya.Sand, track: Color = Badiya.Hairline, height: Dp = 4.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2)).background(track)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(RoundedCornerShape(height / 2)).background(color))
    }
}

/** The direction arrow: an up arrow rotated to the target, never mirrored. */
@Composable
fun DirectionArrow(rotationDeg: Float, size: Dp, color: Color = Badiya.Turquoise, description: String? = null) {
    Icon(Icon24.ArrowUp, description, tint = color, modifier = Modifier.size(size).rotate(rotationDeg)
        .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier))
}

@Composable
fun Stat(label: String, value: String, unit: String?, modifier: Modifier = Modifier, valueColor: Color = Badiya.Star) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Type.caption)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            LtrText(value, Type.number.copy(color = valueColor))
            if (unit != null) Text(unit, style = Type.label.copy(color = Badiya.AshLight, fontSize = 14.sp), modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
fun SheetHandle() {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.padding(vertical = 2.dp).width(32.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Badiya.Outline))
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Badiya.Night2).padding(horizontal = 16.dp, vertical = 14.dp)) { content() }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(Badiya.Hairline))

@Composable
fun EmptyState(title: String, body: String, action: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = Type.name)
        Text(body, style = Type.body.copy(color = Badiya.AshLight))
        if (action != null) BigButton(action, onAction, Modifier.padding(top = 6.dp))
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = Badiya.Star, modifier: Modifier = Modifier) {
    IconButton(onClick, modifier.size(48.dp)) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = Badiya.Sand) =
    Text(text, style = Type.label.copy(color = color), modifier = modifier)
