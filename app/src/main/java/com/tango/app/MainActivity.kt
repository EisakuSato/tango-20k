package com.tango.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tango.app.ui.LicenseScreen
import com.tango.app.ui.MainViewModel
import com.tango.app.ui.SettingsScreen
import com.tango.app.ui.WordListScreen

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TangoTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
                when (screen) {
                    Screen.LIST -> WordListScreen(vm, onOpenSettings = { screen = Screen.SETTINGS })
                    Screen.SETTINGS -> {
                        BackHandler { screen = Screen.LIST }
                        SettingsScreen(
                            vm,
                            onBack = { screen = Screen.LIST },
                            onOpenLicense = { screen = Screen.LICENSE },
                        )
                    }
                    Screen.LICENSE -> {
                        BackHandler { screen = Screen.SETTINGS }
                        LicenseScreen(onBack = { screen = Screen.SETTINGS })
                    }
                }
            }
        }
    }
}

private enum class Screen { LIST, SETTINGS, LICENSE }

@Composable
private fun TangoTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(primary = Color(0xFF9CC4EE))
        else -> lightColorScheme(primary = Color(0xFF2E5E8C))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
