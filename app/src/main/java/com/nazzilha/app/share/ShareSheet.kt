package com.nazzilha.app.share

import android.net.Uri
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nazzilha.app.R
import com.nazzilha.app.engine.MediaInfo
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.ui.Format
import com.nazzilha.app.ui.components.GlassButton
import com.nazzilha.app.ui.components.GlassIconButton
import com.nazzilha.app.ui.components.GradientButton
import com.nazzilha.app.ui.components.PillShape
import com.nazzilha.app.ui.components.VortexaChip
import com.nazzilha.app.ui.theme.Vortexa

/** القايمة المنبثقة من تحت، فوق التطبيق اللي اتعمل منه "مشاركة" */
@Composable
fun ShareSheet(
    state: ShareState,
    onDownload: (QualityOption) -> Unit,
    onRetry: () -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Vortexa.colors
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        // تعتيم خفيف؛ الضغط عليه بيقفل القايمة
        AnimatedVisibility(visibleState = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
            )
        }
        AnimatedVisibility(
            visibleState = visible,
            enter = slideInVertically { it } + fadeIn(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .clip(shape)
                    .background(c.background)
                    .background(c.glass)
                    .border(1.dp, c.glassBorderBrush, shape)
                    // يمنع إن الضغط جوه القايمة يقفلها
                    .clickable(remember { MutableInteractionSource() }, null) { }
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 16.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(PillShape)
                        .background(c.glassBorder)
                )
                Spacer(Modifier.height(12.dp))
                Header(onDismiss)
                Spacer(Modifier.height(14.dp))
                AnimatedContent(
                    targetState = state,
                    contentKey = { it::class },
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "share",
                ) { s ->
                    when (s) {
                        is ShareState.Loading -> LoadingBody(s.url, s.preparing, s.startedAt)
                        is ShareState.Ready -> ReadyBody(s.info, s.options, onDownload, onOpenApp)
                        is ShareState.Failed -> FailedBody(s, onRetry, onOpenApp)
                        ShareState.Enqueued -> LoadingBody(null, preparing = false, startedAt = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(onDismiss: () -> Unit) {
    val c = Vortexa.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1C1F26))
                .border(1.dp, c.accentBorder, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.mipmap.ic_launcher_foreground), null,
                Modifier.size(54.dp), contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            stringResource(R.string.app_name), color = c.textPrimary,
            style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f),
        )
        GlassIconButton(R.drawable.ic_v_close, stringResource(R.string.close), onDismiss, size = 36.dp)
    }
}

@Composable
private fun LoadingBody(url: String?, preparing: Boolean, startedAt: Long?) {
    val c = Vortexa.colors
    // عدّاد ثواني بسيط، عشان المستخدم يشوف إن فيه حاجة شغالة
    var seconds by remember(startedAt) { mutableIntStateOf(0) }
    LaunchedEffect(startedAt) {
        if (startedAt == null) return@LaunchedEffect
        while (true) {
            seconds = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            delay(500)
        }
    }
    val host = url?.let { runCatching { Uri.parse(it).host?.removePrefix("www.")?.removePrefix("m.") }.getOrNull() }
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(PillShape),
            color = c.cyan, trackColor = c.glassStrong,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    preparing -> stringResource(R.string.share_preparing_engine)
                    host != null -> stringResource(R.string.share_fetching_from, host)
                    else -> stringResource(R.string.status_fetching)
                },
                color = c.textSecondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
            )
            if (startedAt != null && seconds > 0) {
                Text(stringResource(R.string.share_seconds, seconds), color = c.textMuted, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (url != null) {
            Spacer(Modifier.height(4.dp))
            Text(url, color = c.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyBody(
    info: MediaInfo,
    options: List<QualityOption>,
    onDownload: (QualityOption) -> Unit,
    onOpenApp: () -> Unit,
) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    var selected by rememberSaveable(info.id) { mutableIntStateOf(0) }
    LaunchedEffect(options) { if (selected !in options.indices) selected = 0 }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(112.dp).height(64.dp).clip(RoundedCornerShape(12.dp)).background(c.glassStrong),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_v_video), null, Modifier.size(22.dp), tint = c.textMuted)
                if (!info.thumbnail.isNullOrBlank()) {
                    AsyncImage(info.thumbnail, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
                if (info.durationSec > 0) {
                    Text(
                        Format.time(info.durationSec.toLong()), color = Color.White, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                            .clip(RoundedCornerShape(6.dp)).background(Color(0xB3000000))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(info.title, color = c.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(info.uploader?.takeIf { it.isNotBlank() }, info.extractor?.takeIf { it.isNotBlank() })
                    .joinToString("  •  ")
                if (meta.isNotEmpty()) {
                    Text(meta, color = c.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.choose_quality), color = c.textSecondary, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        // لو الجودات كتير، الجزء ده بس اللي بيتسكرول
        FlowRow(
            Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEachIndexed { i, opt ->
                val label = Format.optionLabel(ctx, opt) + (Format.optionSize(ctx, opt)?.let { "  $it" } ?: "")
                VortexaChip(
                    label, selected = i == selected, onClick = { selected = i },
                    icon = if (opt == QualityOption.AudioMp3) R.drawable.ic_v_music else R.drawable.ic_v_video,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        GradientButton(
            stringResource(R.string.download),
            onClick = { options.getOrNull(selected)?.let(onDownload) },
            icon = R.drawable.ic_v_download,
            modifier = Modifier.fillMaxWidth(), height = 52.dp,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(R.string.share_background_hint), color = c.textMuted,
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.share_open_app), color = c.cyan, style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(PillShape)
                .clickable(onClick = onOpenApp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun FailedBody(s: ShareState.Failed, onRetry: () -> Unit, onOpenApp: () -> Unit) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.ic_v_error), null, Modifier.size(22.dp), tint = c.error)
            Spacer(Modifier.width(10.dp))
            Text(s.message.resolve(ctx), color = c.textPrimary, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (s.url != null) {
                GradientButton(stringResource(R.string.retry), onClick = onRetry, icon = R.drawable.ic_v_refresh)
            }
            GlassButton(stringResource(R.string.share_open_app), onClick = onOpenApp)
        }
    }
}
