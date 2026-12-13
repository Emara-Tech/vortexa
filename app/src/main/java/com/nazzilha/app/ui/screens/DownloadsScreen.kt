package com.nazzilha.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nazzilha.app.R
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.ui.components.GlassCard
import com.nazzilha.app.ui.components.VortexaChip
import com.nazzilha.app.ui.theme.Vortexa

private enum class Filter(val label: Int) {
    ALL(R.string.filter_all), ACTIVE(R.string.filter_active),
    DONE(R.string.filter_done), FAILED(R.string.filter_failed);

    fun matches(e: DownloadEntity): Boolean = when (this) {
        ALL -> true
        ACTIVE -> e.status.isActive
        DONE -> e.status == DownloadStatus.COMPLETED
        FAILED -> e.status == DownloadStatus.FAILED || e.status == DownloadStatus.CANCELED
    }
}

/** سجل التحميلات كله مع فلاتر حقيقية حسب الحالة */
@Composable
fun DownloadsScreen(history: List<DownloadEntity>, actions: DownloadActions, contentPadding: PaddingValues) {
    val c = Vortexa.colors
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val filter = Filter.entries[filterIndex]
    val shown = history.filter(filter::matches)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "title") {
            Text(stringResource(R.string.nav_downloads), color = c.textPrimary, style = MaterialTheme.typography.headlineSmall)
        }
        item(key = "filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Filter.entries) { f ->
                    val count = history.count(f::matches)
                    VortexaChip(
                        stringResource(f.label) + "  $count",
                        selected = f == filter, onClick = { filterIndex = f.ordinal },
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item(key = "empty") {
                GlassCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(R.drawable.ic_v_history), null, Modifier.size(40.dp), tint = c.textMuted)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            stringResource(R.string.history_empty), color = c.textSecondary,
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            items(shown, key = { it.id }) { DownloadItem(it, actions) }
        }
    }
}
