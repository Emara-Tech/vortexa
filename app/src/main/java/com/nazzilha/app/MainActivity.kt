package com.nazzilha.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.textclassifier.TextClassifier
import android.widget.Toast
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import android.provider.Settings
import androidx.core.content.FileProvider
import com.nazzilha.app.ui.screens.UpdateActions
import com.nazzilha.app.update.AppUpdateState
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nazzilha.app.data.db.DownloadEntity
import com.nazzilha.app.data.db.DownloadStatus
import com.nazzilha.app.data.settings.ThemeMode
import com.nazzilha.app.engine.EngineDiagnostics
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.ui.screens.DownloadActions
import com.nazzilha.app.ui.screens.SettingsActions
import com.nazzilha.app.ui.screens.SettingsState
import com.nazzilha.app.ui.screens.VortexaApp
import com.nazzilha.app.ui.theme.VortexaTheme
import java.io.File

/**
 * الشاشة الوحيدة في التطبيق. الواجهة كلها Compose (ui/screens)، والـ Activity بتتعامل بس
 * مع حاجات النظام: الأذونات، المشاركة، الحافظة، فتح الملفات، واللغة.
 */
class MainActivity : AppCompatActivity() {

    private val vm: MainViewModel by viewModels()
    private var pendingOption: QualityOption? = null

    /** فيه لينك في الحافظة؟ (من غير ما نقرا محتواها، عشان أندرويد مايطلعش تنبيه "اتلصق") */
    private val clipboardHasLink = mutableStateOf(false)

    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val opt = pendingOption
            pendingOption = null
            if (granted && opt != null) enqueueWithNotificationPermission(opt)
            else toast(getString(R.string.toast_storage_needed))
        }

    /** من Android 13 الإشعار محتاج إذن. التحميل بيشتغل في الحالتين، الإذن للإشعار بس */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            pendingOption?.let { opt -> pendingOption = null; vm.download(opt) }
        }

    private val downloadActions = object : DownloadActions {
        override fun open(e: DownloadEntity) = openRecord(e)
        override fun pause(id: Long) { vm.pause(id) }
        override fun resume(id: Long) { vm.resume(id) }
        override fun cancel(id: Long) { vm.cancel(id) }
        override fun retry(id: Long) { vm.retry(id) }
        override fun remove(id: Long) { vm.removeFromHistory(id) }
    }

    private val updateActions = object : UpdateActions {
        override fun check() = vm.checkAppUpdate(manual = true)
        override fun download() = vm.downloadAppUpdate()
        override fun cancel() = vm.cancelAppUpdate()
        override fun install() = installReadyUpdate()
        override fun dismiss() = vm.dismissAppUpdate()
    }

    /** آخر ملف تحديث فتحنا له شاشة التثبيت تلقائيًا، عشان مانفتحهاش كل شوية */
    private var autoInstalledFile: String? = null

    /** بعد ما المستخدم يرجع من إعداد "السماح بالتثبيت من المصدر ده" */
    private val unknownSourcesSettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (canInstallPackages()) installReadyUpdate()
            else toast(getString(R.string.update_install_permission))
        }

    private val settingsActions = object : SettingsActions {
        override fun setTheme(mode: ThemeMode) { vm.setThemeMode(mode) }
        override fun setLanguage(tag: String) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        override fun setMaxConcurrent(value: Int) { vm.setMaxConcurrent(value) }
        override fun setAutoUpdate(enabled: Boolean) { vm.setAutoUpdateEngine(enabled) }
        override fun updateEngine() = vm.updateEngine()
        override suspend fun diagnostics(): EngineDiagnostics = vm.diagnostics()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val url by vm.url.collectAsStateWithLifecycle()
            val history by vm.history.collectAsStateWithLifecycle()
            val theme by vm.themeMode.collectAsStateWithLifecycle()
            val maxConcurrent by vm.maxConcurrentState.collectAsStateWithLifecycle()
            val autoUpdate by vm.autoUpdateEngine.collectAsStateWithLifecycle()
            val hasLink by clipboardHasLink
            val appUpdate by vm.appUpdate.collectAsStateWithLifecycle()

            // التحميل خلص: نفتح شاشة التثبيت بتاعة أندرويد مرة واحدة تلقائيًا
            LaunchedEffect(appUpdate) {
                val ready = appUpdate as? AppUpdateState.Ready ?: return@LaunchedEffect
                if (autoInstalledFile != ready.file.path) {
                    autoInstalledFile = ready.file.path
                    installReadyUpdate()
                }
            }

            // أيقونات شريط الحالة والتنقّل لازم تتقري على خلفية التطبيق، مش على وضع الموبايل
            val dark = when (theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }

            VortexaTheme(theme) {
                VortexaApp(
                    state = state,
                    url = url,
                    onUrlChange = vm::setUrl,
                    onFetch = { vm.fetchInfo() },
                    onPaste = ::pasteAndFetch,
                    clipboardHasLink = hasLink,
                    onDownload = ::startDownload,
                    onCloseInfo = vm::clearInfo,
                    history = history,
                    downloadActions = downloadActions,
                    settings = SettingsState(
                        themeMode = theme,
                        languageTag = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
                        maxConcurrent = maxConcurrent,
                        autoUpdate = autoUpdate,
                        saveDir = vm.saveDir.absolutePath,
                        versionName = versionName(),
                        busy = state.busy,
                    ),
                    settingsActions = settingsActions,
                    appUpdate = appUpdate,
                    updateActions = updateActions,
                )
            }
        }

        handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** الحافظة بتتقري بس والتطبيق قدّام المستخدم (شرط أندرويد 10+) */
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) clipboardHasLink.value = clipboardLooksLikeLink()
    }

    /**
     * من أندرويد 12 النظام بيصنّف محتوى الحافظة، فنقدر نعرف إن فيه لينك من الوصف بس
     * من غير ما نقرا النص. على الإصدارات الأقدم مابنظهرش التلميح (زرار اللصق موجود دايمًا).
     */
    private fun clipboardLooksLikeLink(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val d = getSystemService(ClipboardManager::class.java)?.primaryClipDescription ?: return false
        if (d.classificationStatus != ClipDescription.CLASSIFICATION_COMPLETE) return false
        return runCatching { d.getConfidenceScore(TextClassifier.TYPE_URL) >= 0.5f }.getOrDefault(false)
    }

    /** لما المستخدم يعمل "مشاركة" لفيديو من يوتيوب أو غيره */
    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val url = MainViewModel.extractUrl(intent.getStringExtra(Intent.EXTRA_TEXT)) ?: return
        vm.setUrl(url)
        vm.fetchInfo(url)
        intent.action = null // عشان ميتكررش لو الشاشة لفّت
    }

    private fun pasteAndFetch() {
        val cm = getSystemService(ClipboardManager::class.java)
        val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(this)?.toString()
        if (text.isNullOrBlank()) {
            toast(getString(R.string.toast_clipboard_empty))
            return
        }
        clipboardHasLink.value = false
        val url = MainViewModel.extractUrl(text)
        vm.setUrl(url ?: text.trim())
        vm.fetchInfo(url ?: text)
    }

    private fun startDownload(opt: QualityOption) {
        val needsPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingOption = opt
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            enqueueWithNotificationPermission(opt)
        }
    }

    private fun enqueueWithNotificationPermission(opt: QualityOption) {
        val ask = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (ask) {
            pendingOption = opt
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.download(opt)
        }
    }

    /** فتح ملف خلص تحميله بالتطبيق المناسب */
    private fun openRecord(e: DownloadEntity) {
        if (e.status != DownloadStatus.COMPLETED) return
        val path = e.filePath
        if (path == null || !File(path).isFile) {
            toast(getString(R.string.history_file_missing))
            return
        }
        MediaScannerConnection.scanFile(this, arrayOf(path), null) { _, uri ->
            runOnUiThread { if (uri != null) openUri(uri) else toast(getString(R.string.history_cant_open)) }
        }
    }

    private fun openUri(uri: Uri) {
        val type = contentResolver.getType(uri) ?: "*/*"
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, type)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: ActivityNotFoundException) {
            toast(getString(R.string.toast_no_app))
        }
    }

    private fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || packageManager.canRequestPackageInstalls()

    /** بيفتح مثبّت أندرويد على ملف التحديث. أندرويد نفسه بيتأكد إن التوقيع زي النسخة المتثبتة */
    private fun installReadyUpdate() {
        val ready = vm.appUpdate.value as? AppUpdateState.Ready ?: return
        if (!ready.file.isFile) {
            vm.downloadAppUpdate()
            return
        }
        if (!canInstallPackages()) {
            toast(getString(R.string.update_install_permission))
            unknownSourcesSettings.launch(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
            )
            return
        }
        val uri = FileProvider.getUriForFile(this, "$packageName.updates", ready.file)
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (e: ActivityNotFoundException) {
            toast(getString(R.string.toast_no_app))
        }
    }

    @Suppress("DEPRECATION")
    private fun versionName(): String =
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "?"

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
