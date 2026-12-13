package com.nazzilha.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nazzilha.app.R
import com.nazzilha.app.UiState
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.ui.components.PillShape
import com.nazzilha.app.ui.components.VortexaBackground
import com.nazzilha.app.ui.theme.Vortexa
import com.nazzilha.app.update.AppUpdateState

enum class Tab { HOME, DOWNLOADS, SETTINGS }

/** الهيكل العام: خلفية، المحتوى، وشريط تنقّل زجاجي تحت */
@Composable
fun VortexaApp(
    state: UiState,
    url: String,
    onUrlChange: (String) -> Unit,
    onFetch: () -> Unit,
    onPaste: () -> Unit,
    clipboardHasLink: Boolean,
    onDownload: (QualityOption) -> Unit,
    onCloseInfo: () -> Unit,
    history: List<DownloadEntity>,
    downloadActions: DownloadActions,
    settings: SettingsState,
    settingsActions: SettingsActions,
    appUpdate: AppUpdateState,
    updateActions: UpdateActions,
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = Tab.entries[tabIndex]
    BackHandler(enabled = tab != Tab.HOME) { tabIndex = Tab.HOME.ordinal }

    val actives = history.filter { it.status.isActive }
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomBarSpace = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 88.dp
    val padding = PaddingValues(top = top, bottom = bottomBarSpace)

    VortexaBackground {
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "tab",
        ) { t ->
            when (t) {
                Tab.HOME -> HomeScreen(
                    state = state, url = url, onUrlChange = onUrlChange, onFetch = onFetch, onPaste = onPaste,
                    clipboardHasLink = clipboardHasLink, onDownload = onDownload, onCloseInfo = onCloseInfo,
                    activeDownloads = actives, recent = recentOf(history), actions = downloadActions,
                    onOpenDownloads = { tabIndex = Tab.DOWNLOADS.ordinal },
                    onOpenSettings = { tabIndex = Tab.SETTINGS.ordinal },
                    appUpdate = appUpdate,
                    updateActions = updateActions,
                    contentPadding = padding,
                )
                Tab.DOWNLOADS -> DownloadsScreen(history, downloadActions, padding)
                Tab.SETTINGS -> SettingsScreen(settings, settingsActions, appUpdate, updateActions, padding)
            }
        }
        BottomBar(
            selected = tab, activeCount = actives.size, updateBadge = appUpdate.hasRelease(),
            onSelect = { tabIndex = it.ordinal },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun BottomBar(selected: Tab, activeCount: Int, updateBadge: Boolean, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val c = Vortexa.colors
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .fillMaxWidth()
            .height(68.dp)
            .clip(shape)
            .background(if (c.isDark) MaterialTheme.colorScheme.surface.copy(alpha = 0.92f) else c.glassStrong)
            .border(1.dp, c.glassBorderBrush, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavItem(Tab.HOME, R.drawable.ic_v_home, R.string.nav_home, selected, 0, onSelect)
        NavItem(Tab.DOWNLOADS, R.drawable.ic_v_download, R.string.nav_downloads, selected, activeCount, onSelect)
        NavItem(Tab.SETTINGS, R.drawable.ic_v_settings, R.string.nav_settings, selected, if (updateBadge) 1 else 0, onSelect)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    tab: Tab, icon: Int, label: Int, selected: Tab, badge: Int, onSelect: (Tab) -> Unit,
) {
    val c = Vortexa.colors
    val isSelected = tab == selected
    val a by animateFloatAsState(if (isSelected) 1f else 0.6f, label = "nav")
    Column(
        Modifier
            .weight(1f)
            .clip(PillShape)
            .clickable(role = Role.Tab) { onSelect(tab) }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(
                painterResource(icon), stringResource(label),
                Modifier.size(24.dp).alpha(a), tint = if (isSelected) c.cyan else c.textSecondary,
            )
            if (badge > 0) {
                Text(
                    badge.toString(), color = c.onAccent, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 12.dp, y = (-6).dp)
                        .clip(PillShape)
                        .background(c.accent)
                        .padding(horizontal = 5.dp),
                )
            }
        }
        Text(
            stringResource(label), color = if (isSelected) c.cyan else c.textSecondary,
            style = MaterialTheme.typography.labelSmall, modifier = Modifier.alpha(a),
        )
        Box(
            Modifier.padding(top = 3.dp).width(if (isSelected) 18.dp else 0.dp).height(3.dp)
                .clip(PillShape).background(c.accent)
        )
    }
}
