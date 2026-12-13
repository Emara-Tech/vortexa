package com.nazzilha.app.share

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nazzilha.app.MainActivity
import com.nazzilha.app.R
import com.nazzilha.app.engine.QualityOption
import com.nazzilha.app.ui.theme.VortexaTheme

/**
 * بتظهر فوق التطبيق اللي المستخدم عمل منه "مشاركة" (يوتيوب، تيك توك…):
 * قايمة صغيرة تختار منها الصيغة وتبدأ التحميل، وبعدها بتقفل لوحدها
 * والتحميل بيكمّل في الخلفية ويظهر في الإشعارات. مابتفتحش الشاشة الرئيسية.
 */
class ShareActivity : AppCompatActivity() {

    private val vm: ShareViewModel by viewModels()
    private var pendingOption: QualityOption? = null

    private val storagePermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val opt = pendingOption
            pendingOption = null
            if (granted && opt != null) withNotificationPermission(opt)
            else Toast.makeText(this, R.string.toast_storage_needed, Toast.LENGTH_LONG).show()
        }

    /** الإذن للإشعار بس؛ التحميل بيبدأ في الحالتين */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            pendingOption?.let { opt -> pendingOption = null; vm.download(opt) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        vm.start(sharedText(intent))

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val theme by vm.themeMode.collectAsStateWithLifecycle()

            LaunchedEffect(state) {
                if (state is ShareState.Enqueued) {
                    Toast.makeText(this@ShareActivity, R.string.share_added, Toast.LENGTH_LONG).show()
                    finish()
                }
            }

            VortexaTheme(theme) {
                ShareSheet(
                    state = state,
                    onDownload = ::startDownload,
                    onRetry = vm::retry,
                    onOpenApp = ::openInApp,
                    onDismiss = ::finish,
                )
            }
        }
    }

    private fun sharedText(intent: Intent?): String? =
        intent?.getStringExtra(Intent.EXTRA_TEXT) ?: intent?.dataString

    private fun startDownload(opt: QualityOption) {
        val needsStorage = Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        if (needsStorage) {
            pendingOption = opt
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            withNotificationPermission(opt)
        }
    }

    private fun withNotificationPermission(opt: QualityOption) {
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

    /** لو المستخدم عايز الشاشة الكاملة: نفتح التطبيق بنفس اللينك */
    private fun openInApp() {
        val text = when (val s = vm.state.value) {
            is ShareState.Ready -> s.url
            is ShareState.Loading -> s.url
            is ShareState.Failed -> s.url
            ShareState.Enqueued -> null
        } ?: sharedText(intent)
        startActivity(
            Intent(this, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        finish()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}
