package com.nyosegawa.alarm.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nyosegawa.alarm.system.SystemChecks
import com.nyosegawa.alarm.ui.events.EventSheet
import com.nyosegawa.alarm.ui.events.EventsScreen
import com.nyosegawa.alarm.ui.rules.RulesScreen
import com.nyosegawa.alarm.ui.theme.AppTheme

private enum class Tab(val label: String, val icon: ImageVector) {
    EVENTS("予定", Icons.Rounded.DateRange),
    RULES("ルール", Icons.Rounded.Settings),
}

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.EVENTS) }
    val context = LocalContext.current
    val c = AppTheme.colors

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.reload()
    }
    val requestCalendar = {
        val permissions = buildList {
            add(Manifest.permission.READ_CALENDAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }
    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
        } else {
            context.startActivity(SystemChecks.notificationSettings(context))
        }
    }

    Scaffold(
        containerColor = c.background,
        topBar = {
            // Keeps scrolled content from showing through the transparent status bar.
            Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(c.background))
        },
        bottomBar = {
            NavigationBar(containerColor = c.surface) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = c.onAccentContainer,
                    selectedTextColor = c.ink,
                    indicatorColor = c.accentContainer,
                    unselectedIconColor = c.muted,
                    unselectedTextColor = c.muted,
                )
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, fontWeight = FontWeight.Bold) },
                        colors = itemColors,
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.EVENTS -> EventsScreen(
                state = state,
                contentPadding = padding,
                onRequestCalendar = requestCalendar,
                onOpenRules = { tab = Tab.RULES },
                onRefresh = viewModel::sync,
                onSelectRange = viewModel::selectRange,
                onToggle = viewModel::toggle,
                onOpen = viewModel::openSheet,
                onSkip = viewModel::skipNext,
            )
            Tab.RULES -> RulesScreen(
                state = state,
                contentPadding = padding,
                onUpdate = viewModel::updateSettings,
                onToggleLead = viewModel::toggleRuleLead,
                onToggleCalendar = viewModel::toggleCalendar,
                onRequestCalendar = requestCalendar,
                onRequestNotifications = requestNotifications,
                onTest = viewModel::testRing,
            )
        }
    }

    state.sheet?.let { sheet ->
        EventSheet(
            sheet = sheet,
            onDismiss = viewModel::closeSheet,
            onSetEnabled = { viewModel.sheetSetEnabled(sheet.key, it) },
            onUseRule = { viewModel.sheetUseRule(sheet.key) },
            onUseCustom = { viewModel.sheetUseCustom(sheet.key) },
            onToggleLead = { viewModel.sheetToggleLead(sheet.key, it) },
            onAddLead = { viewModel.sheetAddLead(sheet.key, it) },
        )
    }
}
