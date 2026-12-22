package com.example

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.prefs.AppPrefs
import com.example.ui.App
import com.example.ui.viewmodel.VaultViewModel

class MainActivity : ComponentActivity() {
    private val vm: VaultViewModel by viewModels()
    private var locked by mutableStateOf(false)
    private var openAdd by mutableStateOf(false)
    private var asking = false

    private val confirm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        asking = false
        if (result.resultCode == RESULT_OK) {
            locked = false
            leftAt = 0L
        }
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppPrefs.localized(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash stays only for as long as the database needs, never for show.
        installSplashScreen().setKeepOnScreenCondition { vm.state.value == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applySecureFlag()
        // A fresh process is always locked. A rotation or language change inside the app is not.
        locked = vm.prefs.lockEnabled && (savedInstanceState == null || savedInstanceState.getBoolean(LOCKED, true) || !seen)
        seen = true
        if (savedInstanceState == null) handle(intent)
        setContent {
            App(
                vm, locked, openAdd && !locked, onAddOpened = { openAdd = false }, onUnlock = ::askToUnlock,
                onLanguage = { language ->
                    vm.prefs.language = language
                    if (vm.state.value?.settings?.isSetupCompleted == false) vm.relabelDefaults(language == "ar")
                    recreate()
                }
            )
        }
        if (locked) askToUnlock()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(LOCKED, locked)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_ADD) openAdd = true
    }

    override fun onStart() {
        super.onStart()
        val away = leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > GRACE_MS
        if (vm.prefs.lockEnabled && away && !locked && !asking) {
            locked = true
            askToUnlock()
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onResume()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !locked) leftAt = SystemClock.elapsedRealtime()
    }

    /** Hides balances from screenshots and the recent apps list while the lock is on. */
    fun applySecureFlag() {
        if (vm.prefs.lockEnabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    @Suppress("DEPRECATION") // Works with fingerprint, face, PIN and pattern on every version this app supports.
    private fun askToUnlock() {
        if (asking) return
        val intent = getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(getString(R.string.app_name), getString(R.string.lock_title))
        // Null means the phone has no screen lock any more, so there is nothing left to check against.
        if (intent == null) locked = false else {
            asking = true
            confirm.launch(intent)
        }
    }

    companion object {
        const val ACTION_ADD = "com.example.action.ADD"
        private const val LOCKED = "locked"
        private const val GRACE_MS = 30_000L
        private var seen = false
        private var leftAt = 0L
    }
}
