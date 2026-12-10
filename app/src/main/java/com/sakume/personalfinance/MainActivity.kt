package com.sakume.personalfinance

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.sakume.personalfinance.data.BackupWorker
import com.sakume.personalfinance.ui.AppLock
import com.sakume.personalfinance.ui.AppPrefs
import com.sakume.personalfinance.ui.DbState
import com.sakume.personalfinance.ui.FinanceApp
import com.sakume.personalfinance.ui.FinanceViewModel
import com.sakume.personalfinance.ui.Notify
import com.sakume.personalfinance.ui.screens.DbErrorScreen
import com.sakume.personalfinance.ui.screens.DbLoadingScreen
import com.sakume.personalfinance.ui.screens.LockScreen
import com.sakume.personalfinance.ui.theme.NormalizedDensity

private const val APP_STATE_KEY = "app_state"

class MainActivity : FragmentActivity() {
    private val vm: FinanceViewModel by viewModels()

    private var requestedTab by mutableStateOf<String?>(null)
    private var homeBarOverDark by mutableStateOf(true)
    private var appliedBarOverDark = false

    private fun applyStatusBarIcons(overDark: Boolean) {
        appliedBarOverDark = overDark
        enableEdgeToEdge(
            statusBarStyle =
                if (overDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                },
            navigationBarStyle =
                SystemBarStyle.light(
                    Color.TRANSPARENT,
                    Color.argb(0x80, 0x1B, 0x1B, 0x1B),
                ),
        )
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !overDark
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyStatusBarIcons(false)
        if (savedInstanceState == null) requestedTab = intent?.getStringExtra(Notify.EXTRA_OPEN_TAB)
        AppLock.init(this)
        AppLock.applyRecentsPrivacy(this)
        setContent {
            NormalizedDensity {
                val dbState by vm.dbState.collectAsStateWithLifecycle()
                val appStates = rememberSaveableStateHolder()
                val barOverDark = homeBarOverDark && !AppLock.isLocked && dbState == DbState.Ready

                LaunchedEffect(barOverDark) {
                    applyStatusBarIcons(barOverDark)
                }
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !barOverDark
                }

                if (AppLock.isLocked) {
                    LockScreen()
                } else {
                    appStates.SaveableStateProvider(APP_STATE_KEY) {
                        when (val state = dbState) {
                            DbState.Loading -> DbLoadingScreen()
                            is DbState.Failed ->
                                DbErrorScreen(
                                    message = state.message,
                                    onRetry = { vm.openDatabase() },
                                    onClose = { finishAffinity() },
                                )
                            DbState.Ready ->
                                FinanceApp(
                                    vm,
                                    requestedTab = requestedTab,
                                    onStatusBarOverDark = { homeBarOverDark = it },
                                    onTabHandled = {
                                        requestedTab = null
                                        intent?.removeExtra(Notify.EXTRA_OPEN_TAB)
                                    },
                                )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = intent.getStringExtra(Notify.EXTRA_OPEN_TAB)
    }

    override fun onResume() {
        super.onResume()
        applyStatusBarIcons(appliedBarOverDark)
        AppLock.applyRecentsPrivacy(this)
    }

    override fun onPause() {
        AppLock.applyRecentsPrivacy(this)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyStatusBarIcons(appliedBarOverDark)
    }

    override fun onStart() {
        super.onStart()
        AppLock.onForegrounded(this)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) AppLock.onBackgrounded()
        if (AppPrefs.autoBackupEnabled(this)) BackupWorker.enqueueNow(this)
    }
}
