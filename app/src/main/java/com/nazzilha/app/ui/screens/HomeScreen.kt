package com.nazzilha.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nazzilha.app.R
import com.nazzilha.app.UiState
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.engine.MediaInfo
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.ui.Format
import com.nazzilha.app.ui.components.CardShape
import com.nazzilha.app.ui.components.GlassButton
import com.nazzilha.app.ui.components.GlassCard
import com.nazzilha.app.ui.components.GlassIconButton
import com.nazzilha.app.ui.components.GradientButton
import com.nazzilha.app.ui.components.PillShape
import com.nazzilha.app.ui.components.SectionHeader
import com.nazzilha.app.ui.components.VortexaChip
import com.nazzilha.app.ui.theme.Vortexa
import com.nazzilha.app.update.AppUpdateState

/** المواقع دي اتجربت مع yt-dlp ومدعومة فعلاً. الأسماء بس، من غير لوجوهات الشركات */
private val SUPPORTED_SITES = listOf("YouTube", "TikTok", "Instagram", "Facebook", "X", "Vimeo", "SoundCloud", "Reddit")

@Composable
fun HomeScreen(
    state: UiState,
    url: String,
    onUrlChange: (String) -> Unit,
    onFetch: () -> Unit,
    onPaste: () -> Unit,
    clipboardHasLink: Boolean,
    onDownload: (QualityOption) -> Unit,
    onCloseInfo: () -> Unit,
    activeDownloads: List<DownloadEntity>,
    recent: List<DownloadEntity>,
    actions: DownloadActions,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    appUpdate: AppUpdateState,
    updateActions: UpdateActions,
    contentPadding: PaddingValues,
) {
    var preferAudio by rememberSaveable { mutableIntStateOf(0) } // 0 = فيديو، 1 = صوت
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") { Header(onOpenSettings) }
        item(key = "update") {
            AnimatedVisibility(
                visible = appUpdate.hasRelease(),
                enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
            ) { UpdateCard(appUpdate, updateActions) }
        }
        item(key = "input") {
            LinkInput(
                url = url, onUrlChange = onUrlChange, onFetch = onFetch, onPaste = onPaste,
                enabled = state.ready && !state.busy,
            )
        }
        item(key = "status") { StatusLine(state, clipboardHasLink, onPaste) }
        item(key = "info") {
            AnimatedVisibility(
                visible = state.info != null && state.options.isNotEmpty(),
                enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
            ) {
                val info = state.info
                if (info != null) {
                    MediaCard(
                        info = info, options = state.options, preferAudio = preferAudio == 1,
                        enabled = state.ready && !state.busy, onDownload = onDownload, onClose = onCloseInfo,
                    )
                }
            }
        }
        item(key = "audio") {
            AudioModeCard(selected = preferAudio == 1, onToggle = { preferAudio = if (preferAudio == 1) 0 else 1 })
        }
        if (activeDownloads.isNotEmpty()) {
            item(key = "active_h") {
                SectionHeader(stringResource(R.string.section_active, activeDownloads.size))
            }
            items(activeDownloads, key = { "a${it.id}" }) { DownloadItem(it, actions) }
        }
        item(key = "sites") { SupportedSites() }
        if (recent.isNotEmpty()) {
            item(key = "recent_h") {
                SectionHeader(stringResource(R.string.section_recent)) {
                    Text(
                        stringResource(R.string.view_all), color = Vortexa.colors.cyan,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clip(PillShape).clickable(onClick = onOpenDownloads).padding(8.dp),
                    )
                }
            }
            items(recent, key = { "r${it.id}" }) { DownloadItem(it, actions) }
        }
        item(key = "tip") {
            Text(
                stringResource(R.string.tip), color = Vortexa.colors.textMuted,
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    val c = Vortexa.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1C1F26))
                .border(1.5.dp, c.accentBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painterResource(R.mipmap.ic_launcher_foreground), null,
                Modifier.size(84.dp), contentScale = ContentScale.Crop,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), color = c.textPrimary, style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(R.string.app_tagline), color = c.textSecondary, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(c.glass)
                    .border(1.dp, c.glassBorderBrush, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        GlassIconButton(R.drawable.ic_v_settings, stringResource(R.string.nav_settings), onOpenSettings)
    }
}

@Composable
private fun LinkInput(url: String, onUrlChange: (String) -> Unit, onFetch: () -> Unit, onPaste: () -> Unit, enabled: Boolean) {
    val c = Vortexa.colors
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.glassStrong)
            .border(1.5.dp, c.accentBorder, shape)
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_v_link), null, Modifier.size(20.dp), tint = c.textMuted)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (url.isEmpty()) {
                Text(stringResource(R.string.hint_url), color = c.textMuted, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = url,
                onValueChange = onUrlChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.cyan),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { focus.clearFocus(); onFetch() }),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
        }
        if (url.isEmpty()) {
            GlassIconButton(R.drawable.ic_v_paste, stringResource(R.string.paste), onPaste, size = 40.dp)
        } else {
            GlassIconButton(R.drawable.ic_v_close, stringResource(R.string.clear), { onUrlChange("") }, size = 40.dp)
        }
        Spacer(Modifier.width(6.dp))
        GradientButton(
            stringResource(R.string.fetch), onClick = { focus.clearFocus(); onFetch() },
            enabled = enabled && url.isNotBlank(), icon = R.drawable.ic_v_bolt, height = 44.dp,
        )
    }
}

@Composable
private fun StatusLine(state: UiState, clipboardHasLink: Boolean, onPaste: () -> Unit) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!state.ready || state.busy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(PillShape),
                color = c.cyan, trackColor = c.glassStrong,
            )
        }
        Text(
            state.status.resolve(ctx),
            color = if (state.isError) c.error else c.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        AnimatedVisibility(visible = clipboardHasLink && state.ready && !state.busy && state.info == null) {
            Row(
                Modifier
                    .clip(PillShape)
                    .background(c.glass)
                    .border(1.dp, c.glassBorderBrush, PillShape)
                    .clickable(onClick = onPaste)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_v_bolt), null, Modifier.size(16.dp), tint = c.warning)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.clipboard_link_found), color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(8.dp).clip(PillShape).background(c.cyan))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MediaCard(
    info: MediaInfo,
    options: List<QualityOption>,
    preferAudio: Boolean,
    enabled: Boolean,
    onDownload: (QualityOption) -> Unit,
    onClose: () -> Unit,
) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    // الاختيار الافتراضي: أعلى جودة فيديو، أو MP3 لو وضع الصوت شغال
    val defaultIndex = if (preferAudio) options.indexOf(QualityOption.AudioMp3).takeIf { it >= 0 } ?: 0 else 0
    var selected by rememberSaveable(info.id, preferAudio) { mutableIntStateOf(defaultIndex) }
    LaunchedEffect(options) { if (selected !in options.indices) selected = 0 }

    GlassCard(highlighted = true, contentPadding = PaddingValues(14.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(CardShape).background(c.glassStrong),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_v_video), null, Modifier.size(36.dp), tint = c.textMuted)
            if (!info.thumbnail.isNullOrBlank()) {
                AsyncImage(info.thumbnail, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
            if (info.durationSec > 0) {
                Text(
                    Format.time(info.durationSec.toLong()), color = Color.White, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                        .clip(RoundedCornerShape(8.dp)).background(Color(0xB3000000))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            GlassIconButton(
                R.drawable.ic_v_close, stringResource(R.string.close), onClose,
                Modifier.align(Alignment.TopEnd).padding(8.dp), size = 36.dp,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(info.title, color = c.textPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        val meta = listOfNotNull(info.uploader?.takeIf { it.isNotBlank() }, info.extractor?.takeIf { it.isNotBlank() })
            .joinToString("  •  ")
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(meta, color = c.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.choose_quality), color = c.textSecondary, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, opt ->
                val label = Format.optionLabel(ctx, opt) + (Format.optionSize(ctx, opt)?.let { "  $it" } ?: "")
                VortexaChip(
                    label, selected = i == selected, onClick = { selected = i },
                    icon = if (opt == QualityOption.AudioMp3) R.drawable.ic_v_music else R.drawable.ic_v_video,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        GradientButton(
            stringResource(R.string.download),
            onClick = { options.getOrNull(selected)?.let(onDownload) },
            enabled = enabled, icon = R.drawable.ic_v_download,
            modifier = Modifier.fillMaxWidth(), height = 50.dp,
        )
    }
}

/** وضع الصوت: لما يبقى شغال، MP3 بيتختار لوحده لما تجيب أي فيديو */
@Composable
private fun AudioModeCard(selected: Boolean, onToggle: () -> Unit) {
    val c = Vortexa.colors
    GlassCard(highlighted = selected, onClick = onToggle) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_v_music), null, Modifier.size(28.dp), tint = if (selected) c.cyan else c.purple)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.audio_mode_title), color = c.textPrimary, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.audio_mode_body), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            GlassButton(
                stringResource(if (selected) R.string.audio_mode_on else R.string.audio_mode_off),
                onClick = onToggle, tint = if (selected) c.cyan else null,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportedSites() {
    val c = Vortexa.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.works_with))
        GlassCard {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SUPPORTED_SITES.forEach { VortexaChip(it, selected = false, onClick = null, icon = R.drawable.ic_v_globe) }
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.works_with_more), color = c.textMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** آخر التحميلات اللي خلصت أو فشلت (من السجل الحقيقي) */
fun recentOf(history: List<DownloadEntity>, limit: Int = 4): List<DownloadEntity> =
    history.filter { it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED }.take(limit)
