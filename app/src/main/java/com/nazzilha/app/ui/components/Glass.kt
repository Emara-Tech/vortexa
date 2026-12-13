package com.nazzilha.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nazzilha.app.ui.theme.Vortexa

val CardShape = RoundedCornerShape(22.dp)
val PillShape = RoundedCornerShape(50)

/** الخلفية: لون داكن (أو فاتح) مع توهّج سماوي فوق وبنفسجي تحت زي التصميم */
@Composable
fun VortexaBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Vortexa.colors
    Box(modifier.fillMaxSize().background(c.background)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(c.backgroundGlowA.copy(alpha = if (c.isDark) 0.55f else 0.8f), Color.Transparent),
                    center = Offset(0f, size.height * 0.18f), radius = size.width * 0.9f,
                ),
                radius = size.width * 0.9f, center = Offset(0f, size.height * 0.18f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(c.backgroundGlowB.copy(alpha = if (c.isDark) 0.55f else 0.8f), Color.Transparent),
                    center = Offset(size.width, size.height * 0.72f), radius = size.width * 0.95f,
                ),
                radius = size.width * 0.95f, center = Offset(size.width, size.height * 0.72f),
            )
        }
        content()
    }
}

/** كارت زجاجي: خلفية شفافة وحدود رفيعة (أو متدرّجة لو highlighted) */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    shape: Shape = CardShape,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Vortexa.colors
    Column(
        modifier
            .clip(shape)
            .background(if (highlighted) c.glassStrong else c.glass)
            .border(if (highlighted) 1.5.dp else 1.dp, if (highlighted) c.accentBorder else c.glassBorderBrush, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** زرار أساسي بتدرّج سماوي/بنفسجي، بيصغر سنة لما تدوس عليه */
@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    height: Dp = 48.dp,
) {
    val c = Vortexa.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(), label = "press")
    Row(
        modifier
            .scale(scale)
            .height(height)
            .clip(PillShape)
            .background(if (enabled) c.accent else Brush.linearGradient(listOf(c.glassStrong, c.glassStrong)))
            .clickable(interaction, null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val fg = if (enabled) c.onAccent else c.textMuted
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = fg)
            Box(Modifier.size(8.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** زرار ثانوي زجاجي */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    tint: Color? = null,
    enabled: Boolean = true,
) {
    val c = Vortexa.colors
    val fg = if (enabled) tint ?: c.textPrimary else c.textMuted
    Row(
        modifier
            .height(40.dp)
            .clip(PillShape)
            .background(c.glass)
            .border(1.dp, c.glassBorderBrush, PillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = fg)
            Box(Modifier.size(6.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** زرار أيقونة دايري زجاجي */
@Composable
fun GlassIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    size: Dp = 42.dp,
    badge: Boolean = false,
) {
    val c = Vortexa.colors
    Box(modifier.size(size)) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(c.glass)
                .border(1.dp, c.glassBorderBrush, CircleShape)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription, Modifier.size(size * 0.48f), tint = tint ?: c.textPrimary)
        }
        if (badge) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(10.dp)
                    .clip(CircleShape).background(c.accent)
            )
        }
    }
}

/** شريحة صغيرة (جودة، فلتر) — بتتلوّن لما تتختار */
@Composable
fun VortexaChip(
    text: String,
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    val c = Vortexa.colors
    Row(
        modifier
            .height(36.dp)
            .clip(PillShape)
            .background(if (selected) c.glassStrong else c.glass)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) c.accentBorder else c.glassBorderBrush, PillShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.RadioButton, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(16.dp), tint = if (selected) c.cyan else c.textSecondary)
            Box(Modifier.size(6.dp))
        }
        Text(
            text,
            color = if (selected) c.textPrimary else c.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

/** شريط تقدّم بتدرّج، والقيمة بتتحرك بنعومة */
@Composable
fun GradientProgressBar(progress: Float, modifier: Modifier = Modifier, paused: Boolean = false) {
    val c = Vortexa.colors
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(450), label = "progress")
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(PillShape)
            .background(c.glassStrong)
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(6.dp)
                .clip(PillShape)
                .background(
                    if (paused) Brush.linearGradient(listOf(c.textMuted, c.textMuted)) else c.accent
                )
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    val c = Vortexa.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, color = c.textPrimary, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        action?.invoke(this)
    }
}
