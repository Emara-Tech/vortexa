package com.nazzilha.app.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nazzilha.app.R
import com.nazzilha.app.data.settings.ThemeMode
import com.nazzilha.app.engine.EngineDiagnostics
import com.nazzilha.app.ui.components.GlassButton
import com.nazzilha.app.ui.components.GlassCard
import com.nazzilha.app.ui.components.VortexaChip
import com.nazzilha.app.ui.theme.Vortexa
import com.nazzilha.app.update.AppUpdateState

/** كل اللي الشاشة دي محتاجاه من برّه */
class SettingsState(
    val themeMode: ThemeMode,
    val languageTag: String,
    val maxConcurrent: Int,
    val autoUpdate: Boolean,
    val saveDir: String,
    val versionName: String,
    val busy: Boolean,
)

interface SettingsActions {
    fun setTheme(mode: ThemeMode)
    fun setLanguage(tag: String)
    fun setMaxConcurrent(value: Int)
    fun setAutoUpdate(enabled: Boolean)
    fun updateEngine()
    suspend fun diagnostics(): EngineDiagnostics
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: SettingsState,
    actions: SettingsActions,
    appUpdate: AppUpdateState,
    updateActions: UpdateActions,
    contentPadding: PaddingValues,
) {
    val c = Vortexa.colors
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.nav_settings), color = c.textPrimary, style = MaterialTheme.typography.headlineSmall)

        Group(R.drawable.ic_v_theme, R.string.settings_appearance) {
            Label(R.string.theme_title)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.DARK to R.string.theme_dark,
                    ThemeMode.LIGHT to R.string.theme_light,
                ).forEach { (mode, label) ->
                    VortexaChip(stringResource(label), selected = s.themeMode == mode, onClick = { actions.setTheme(mode) })
                }
            }
            Spacer(Modifier.height(14.dp))
            Label(R.string.menu_language)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("" to R.string.lang_system, "ar" to R.string.lang_ar, "en" to R.string.lang_en).forEach { (tag, label) ->
                    val selected = if (tag.isEmpty()) s.languageTag.isEmpty() else s.languageTag.startsWith(tag)
                    VortexaChip(stringResource(label), selected = selected, onClick = { actions.setLanguage(tag) })
                }
            }
        }

        Group(R.drawable.ic_v_layers, R.string.settings_downloads) {
            Label(R.string.menu_concurrent)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { n ->
                    VortexaChip(n.toString(), selected = s.maxConcurrent == n, onClick = { actions.setMaxConcurrent(n) })
                }
            }
            Spacer(Modifier.height(14.dp))
            Label(R.string.menu_where)
            Text(s.saveDir, color = c.textPrimary, style = MaterialTheme.typography.bodyMedium)
        }

        Group(R.drawable.ic_v_refresh, R.string.settings_engine) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.auto_update_title), color = c.textPrimary, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.auto_update_body), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = s.autoUpdate, onCheckedChange = actions::setAutoUpdate,
                    colors = SwitchDefaults.colors(checkedTrackColor = c.cyan, checkedThumbColor = c.onAccent),
                )
            }
            Spacer(Modifier.height(12.dp))
            GlassButton(
                stringResource(R.string.menu_update), onClick = actions::updateEngine,
                icon = R.drawable.ic_v_refresh, enabled = !s.busy,
            )
            Spacer(Modifier.height(14.dp))
            EngineInfo(actions, refreshKey = s.busy)
        }

        Group(R.drawable.ic_v_download, R.string.settings_app_updates) {
            Text(stringResource(R.string.version_label, s.versionName), color = c.textPrimary, style = MaterialTheme.typography.bodyMedium)
            val line = when (appUpdate) {
                AppUpdateState.Checking -> stringResource(R.string.update_checking)
                AppUpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                is AppUpdateState.Failed -> if (appUpdate.release == null) appUpdate.message.resolve(LocalContext.current) else null
                else -> null
            }
            if (line != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    line, style = MaterialTheme.typography.bodySmall,
                    color = if (appUpdate is AppUpdateState.Failed) c.error else c.textSecondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (appUpdate.hasRelease()) {
                UpdateCard(appUpdate, updateActions, dismissible = false)
            } else {
                GlassButton(
                    stringResource(R.string.update_check), onClick = updateActions::check,
                    icon = R.drawable.ic_v_refresh, enabled = appUpdate !is AppUpdateState.Checking,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.update_source_note), color = c.textMuted, style = MaterialTheme.typography.bodySmall)
        }

        Group(R.drawable.ic_v_info, R.string.settings_about) {
            Text(stringResource(R.string.about_body), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** معلومات المحرك الحقيقية، وبتتحدّث بعد ما التحديث يخلص */
@Composable
private fun EngineInfo(actions: SettingsActions, refreshKey: Boolean) {
    val c = Vortexa.colors
    val ctx = LocalContext.current
    var text by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(refreshKey) {
        if (refreshKey) return@LaunchedEffect
        text = runCatching { actions.diagnostics() }.fold(
            onSuccess = { d ->
                val last = if (d.lastUpdateMillis > 0) DateUtils.getRelativeTimeSpanString(d.lastUpdateMillis).toString()
                else ctx.getString(R.string.engine_never)
                ctx.getString(
                    R.string.engine_info_body,
                    d.ytDlpVersion ?: ctx.getString(R.string.engine_unknown),
                    ctx.getString(if (d.jsRuntimeBundled) R.string.engine_yes else R.string.engine_no),
                    last,
                )
            },
            onFailure = { ctx.getString(R.string.toast_engine_info_failed, it.message ?: "") },
        )
    }
    Text(text ?: "…", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Group(icon: Int, title: Int, content: @Composable () -> Unit) {
    val c = Vortexa.colors
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = c.cyan)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(title), color = c.textPrimary, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun Label(res: Int) {
    Text(
        stringResource(res), color = Vortexa.colors.textMuted, style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
