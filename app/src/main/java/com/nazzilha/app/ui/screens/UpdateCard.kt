package com.nazzilha.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nazzilha.app.R
import com.nazzilha.app.ui.Format
import com.nazzilha.app.ui.components.GlassButton
import com.nazzilha.app.ui.components.GlassCard
import com.nazzilha.app.ui.components.GlassIconButton
import com.nazzilha.app.ui.components.GradientButton
import com.nazzilha.app.ui.components.GradientProgressBar
import com.nazzilha.app.ui.theme.Vortexa
import com.nazzilha.app.update.AppUpdateState
import com.nazzilha.app.update.ReleaseInfo

interface UpdateActions {
    fun check()
    fun download()
    fun cancel()
    fun install()
    fun dismiss()
}

/** هل الحالة دي فيها إصدار جديد يستاهل يتعرض في كارت؟ */
fun AppUpdateState.hasRelease(): Boolean = when (this) {
    is AppUpdateState.Available, is AppUpdateState.Downloading, is AppUpdateState.Ready -> true
    is AppUpdateState.Failed -> release != null
    else -> false
}

/** كارت "فيه إصدار جديد": الإصدار، أهم التغييرات، وزرار التحديث بالتقدّم */
@Composable
fun UpdateCard(state: AppUpdateState, actions: UpdateActions, modifier: Modifier = Modifier, dismissible: Boolean = true) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    val release: ReleaseInfo = when (state) {
        is AppUpdateState.Available -> state.release
        is AppUpdateState.Downloading -> state.release
        is AppUpdateState.Ready -> state.release
        is AppUpdateState.Failed -> state.release
        else -> null
    } ?: return

    GlassCard(modifier.fillMaxWidth(), highlighted = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_v_download), null, Modifier.size(24.dp), tint = c.cyan)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.update_available_title, release.version),
                    color = c.textPrimary, style = MaterialTheme.typography.titleSmall,
                )
                if (release.apkSize > 0) {
                    Text(Format.size(ctx, release.apkSize), color = c.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (dismissible && state !is AppUpdateState.Downloading) {
                GlassIconButton(R.drawable.ic_v_close, stringResource(R.string.update_later), actions::dismiss, size = 34.dp)
            }
        }
        val notes = release.notes.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(5).joinToString("\n")
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(notes, color = c.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(12.dp))
        when (state) {
            is AppUpdateState.Downloading -> {
                GradientProgressBar(state.percent / 100f)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.update_downloading, state.percent), color = c.cyan,
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                    )
                    GlassButton(stringResource(R.string.cancel), onClick = actions::cancel)
                }
            }
            is AppUpdateState.Ready -> GradientButton(
                stringResource(R.string.update_install), onClick = actions::install,
                icon = R.drawable.ic_v_check, modifier = Modifier.fillMaxWidth(),
            )
            is AppUpdateState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(state.message.resolve(ctx), color = c.error, style = MaterialTheme.typography.bodySmall)
                GradientButton(
                    stringResource(R.string.retry), onClick = actions::download,
                    icon = R.drawable.ic_v_refresh, modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> GradientButton(
                stringResource(R.string.update_now), onClick = actions::download,
                icon = R.drawable.ic_v_download, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
