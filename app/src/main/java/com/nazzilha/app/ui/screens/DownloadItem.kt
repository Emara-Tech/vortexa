package com.nazzilha.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nazzilha.app.R
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.data.repo.OptionKeys
import com.nazzilha.app.ui.Format
import com.nazzilha.app.ui.components.GlassCard
import com.nazzilha.app.ui.components.GlassIconButton
import com.nazzilha.app.ui.components.GradientProgressBar
import com.nazzilha.app.ui.theme.Vortexa

/** الأوامر اللي تتعمل على تحميل في السجل */
interface DownloadActions {
    fun open(e: DownloadEntity)
    fun pause(id: Long)
    fun resume(id: Long)
    fun cancel(id: Long)
    fun retry(id: Long)
    fun remove(id: Long)
}

/** صف تحميل واحد: صورة مصغّرة، الاسم، الحالة، التقدّم، والأزرار المناسبة لحالته */
@Composable
fun DownloadItem(e: DownloadEntity, actions: DownloadActions, modifier: Modifier = Modifier) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    val active = e.status.isActive
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        highlighted = e.status == DownloadStatus.RUNNING,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        onClick = if (e.status == DownloadStatus.COMPLETED) ({ actions.open(e) }) else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(e, Modifier.width(88.dp).height(56.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    e.title, color = c.textPrimary, style = MaterialTheme.typography.titleSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                val meta = listOfNotNull(
                    Format.optionKeyLabel(ctx, e.optionKey),
                    e.uploader?.takeIf { it.isNotBlank() },
                ).joinToString("  •  ")
                if (meta.isNotEmpty()) {
                    Text(meta, color = c.textMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (active) {
            Spacer(Modifier.height(10.dp))
            GradientProgressBar(e.progress / 100f, paused = e.status == DownloadStatus.PAUSED)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val statusColor = when (e.status) {
                DownloadStatus.FAILED -> c.error
                DownloadStatus.COMPLETED -> c.success
                DownloadStatus.RUNNING -> c.cyan
                else -> c.textSecondary
            }
            Text(
                Format.statusLine(ctx, e), color = statusColor, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (e.status) {
                    DownloadStatus.RUNNING, DownloadStatus.QUEUED -> {
                        GlassIconButton(R.drawable.ic_v_pause, stringResource(R.string.pause), { actions.pause(e.id) }, size = 36.dp)
                        GlassIconButton(R.drawable.ic_v_close, stringResource(R.string.cancel), { actions.cancel(e.id) }, size = 36.dp)
                    }
                    DownloadStatus.PAUSED -> {
                        GlassIconButton(R.drawable.ic_v_play, stringResource(R.string.resume), { actions.resume(e.id) }, size = 36.dp, tint = c.cyan)
                        GlassIconButton(R.drawable.ic_v_close, stringResource(R.string.cancel), { actions.cancel(e.id) }, size = 36.dp)
                    }
                    DownloadStatus.COMPLETED -> {
                        GlassIconButton(R.drawable.ic_v_open, stringResource(R.string.open), { actions.open(e) }, size = 36.dp, tint = c.cyan)
                        GlassIconButton(R.drawable.ic_v_delete, stringResource(R.string.remove_from_history), { actions.remove(e.id) }, size = 36.dp)
                    }
                    DownloadStatus.FAILED -> {
                        if (e.sourceUrl.isNotBlank()) {
                            GlassIconButton(R.drawable.ic_v_refresh, stringResource(R.string.retry), { actions.retry(e.id) }, size = 36.dp, tint = c.cyan)
                        }
                        GlassIconButton(R.drawable.ic_v_delete, stringResource(R.string.remove_from_history), { actions.remove(e.id) }, size = 36.dp)
                    }
                    DownloadStatus.CANCELED -> {
                        GlassIconButton(R.drawable.ic_v_delete, stringResource(R.string.remove_from_history), { actions.remove(e.id) }, size = 36.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumb(e: DownloadEntity, modifier: Modifier) {
    val c = Vortexa.colors
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.clip(shape).background(c.glassStrong), contentAlignment = Alignment.Center) {
        val isAudio = e.optionKey == OptionKeys.AUDIO_MP3
        Icon(
            painterResource(if (isAudio) R.drawable.ic_v_music else R.drawable.ic_v_video), null,
            Modifier.size(22.dp), tint = c.textMuted,
        )
        if (!e.thumbnail.isNullOrBlank()) {
            AsyncImage(
                model = e.thumbnail, contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize(),
            )
        }
        if (e.durationSec > 0) {
            Text(
                Format.time(e.durationSec.toLong()),
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(androidx.compose.ui.graphics.Color(0xB3000000))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
    }
}
