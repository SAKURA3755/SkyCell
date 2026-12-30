package com.signalmonitor.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.signalmonitor.app.model.ThemeMode
import com.signalmonitor.app.ui.SignalViewModel
import com.signalmonitor.app.ui.i18n.LocalAppStrings
import com.signalmonitor.app.ui.i18n.resolveAppStrings
import com.signalmonitor.app.ui.screens.HomeScreen
import com.signalmonitor.app.ui.screens.SettingsScreen
import com.signalmonitor.app.ui.theme.SignalMonitorTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SignalMonitorApp()
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun SignalMonitorApp(
    viewModel: SignalViewModel = viewModel()
) {
    val settings by viewModel.settingsFlow.collectAsStateWithLifecycle()
    val hasPermissions by viewModel.hasPermissionsFlow.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val view = LocalView.current

    val isSystemDark = isSystemInDarkTheme()
    val effectiveDarkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val systemLocale = if (configuration.locales.isEmpty) {
        Locale.getDefault()
    } else {
        configuration.locales[0] ?: Locale.getDefault()
    }
    val appStrings = remember(settings.language, systemLocale) {
        resolveAppStrings(settings.language, systemLocale)
    }

    DisposableEffect(view, settings.keepScreenOn) {
        val window = view.context.findActivity()?.window
        if (settings.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onForeground()
                Lifecycle.Event.ON_STOP -> viewModel.onBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onBackground()
        }
    }

    val requiredPermissions = arrayOf(
        Manifest.permission.READ_PHONE_STATE,
        Manifest.permission.READ_PHONE_NUMBERS,
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsChanged()
    }

    LaunchedEffect(Unit) {
        if ((!hasPermissions || !viewModel.hasPhoneNumbersPermission()) && !settings.isDemoMode) {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        SignalMonitorTheme(
            darkTheme = effectiveDarkTheme,
            dynamicColor = settings.isMonetEnabled
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surface
            ) {
                NavHost(
                    navController = navController,
                    startDestination = "home",
                    enterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { fullWidth -> (fullWidth * 0.22f).toInt() },
                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                        ) + fadeIn(animationSpec = tween(220))
                    },
                    exitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> -(fullWidth * 0.12f).toInt() },
                            animationSpec = tween(300, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(180))
                    },
                    popEnterTransition = {
                        slideInHorizontally(
                            initialOffsetX = { fullWidth -> -(fullWidth * 0.12f).toInt() },
                            animationSpec = tween(280, easing = FastOutSlowInEasing)
                        ) + fadeIn(animationSpec = tween(200))
                    },
                    popExitTransition = {
                        slideOutHorizontally(
                            targetOffsetX = { fullWidth -> (fullWidth * 0.22f).toInt() },
                            animationSpec = tween(280, easing = FastOutSlowInEasing)
                        ) + fadeOut(animationSpec = tween(180))
                    }
                ) {
                    composable("home") {
                        HomeScreen(
                            viewModel = viewModel,
                            onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                            onOpenSettings = { navController.navigate("settings") }
                        )
                    }

                    composable("settings") {
                        SettingsScreen(
                            settings = settings,
                            isSystemDark = isSystemDark,
                            effectiveDarkTheme = effectiveDarkTheme,
                            onFollowSystemThemeChange = { follow ->
                                viewModel.setFollowSystemTheme(follow, isSystemDark)
                            },
                            onDarkModeChange = viewModel::setDarkMode,
                            onMonetChange = viewModel::setMonetEnabled,
                            onLanguageChange = viewModel::setLanguage,
                            onRefreshIntervalChange = viewModel::setRefreshIntervalSeconds,
                            onKeepScreenOnChange = viewModel::setKeepScreenOn,
                            onDemoModeChange = viewModel::setDemoMode,
                            onNavigateBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
