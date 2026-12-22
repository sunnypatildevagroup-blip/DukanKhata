package com.dukaankhata.app

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import com.dukaankhata.app.security.AppSettings
import com.dukaankhata.app.ui.navigation.AppRoot
import com.dukaankhata.app.ui.theme.DK
import com.dukaankhata.app.ui.theme.DukaanTheme
import java.util.Locale

// FragmentActivity (a ComponentActivity) is needed for the biometric prompt.
class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels { MainViewModel.Factory }

    override fun attachBaseContext(newBase: Context) {
        val locale = Locale(AppSettings.languageOf(newBase))
        Locale.setDefault(locale)
        val cfg = Configuration(newBase.resources.configuration)
        cfg.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(cfg))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            DukaanTheme {
                Surface(color = DK.Bg, modifier = Modifier.fillMaxSize()) {
                    AppRoot(vm) { recreate() }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.lock.onStart(vm.settings.autoLockMs)
    }

    override fun onStop() {
        vm.lock.onStop()
        super.onStop()
    }
}
