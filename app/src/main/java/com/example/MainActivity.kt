package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.theme.ColorBrandGreen
import com.example.ui.theme.ColorBrandGreenTranslucent
import com.example.ui.theme.ColorCardBackground
import com.example.ui.theme.ColorCardBorder
import com.example.ui.theme.ColorScreenBackground
import com.example.ui.theme.ColorTextSecondary
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.entity.LeadEntity
import com.example.data.datastore.AppSettings
import com.example.data.model.AuditFilter
import com.example.data.model.DateFilter
import com.example.data.model.SortOrder
import com.example.ui.components.AppTopBar
import com.example.ui.dialogs.EditNameDialog
import com.example.ui.dialogs.PhotoScanDialog
import com.example.ui.dialogs.SamsungGuideDialog
import com.example.ui.dialogs.SaveExistingContactsDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LeadDetailsScreen
import com.example.ui.screens.LeadsScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.WALeadSaverTheme
import com.example.ui.theme.WhatsAppTeal
import com.example.util.CsvExportHelper
import com.example.util.PermissionHelper
import com.example.util.WhatsAppHelper
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            WALeadSaverTheme {
                MainScreen(viewModel = mainViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Android permissions may have changed while the user was in Settings.
        mainViewModel.refreshStatuses()
    }
}

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showQueueScreen by remember { mutableStateOf(false) }
    var showPhotoScanDialog by remember { mutableStateOf(false) }
    var showSaveExistingDialog by remember { mutableStateOf(false) }
    var showSamsungGuideDialog by remember { mutableStateOf(false) }
    var leadToEdit by remember { mutableStateOf<LeadEntity?>(null) }

    var showNotificationPermissionDialog by remember { mutableStateOf(false) }

    val queuedLeads by viewModel.queuedLeads.collectAsStateWithLifecycle(emptyList())
    val totalSaved by viewModel.totalSavedCount.collectAsStateWithLifecycle(0)
    val queueCount by viewModel.queueCount.collectAsStateWithLifecycle(0)
    val historyList by viewModel.historyList.collectAsStateWithLifecycle(emptyList())
    val captureStats by viewModel.captureStats.collectAsStateWithLifecycle()
    val selectedAuditFilter by viewModel.selectedAuditFilter.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historyTotalCount by viewModel.historyTotalCount.collectAsStateWithLifecycle()
    val historyIsLoading by viewModel.historyIsLoading.collectAsStateWithLifecycle()
    val historyHasMore by viewModel.historyHasMore.collectAsStateWithLifecycle()
    // A cheap Room COUNT flow is enough for the navigation badge and title.
    // Avoid observing the full customer list in the app-level scaffold.
    val totalLeadsCount by viewModel.totalLeadsCount.collectAsStateWithLifecycle(0)
    val filteredLeads by viewModel.filteredLeads.collectAsStateWithLifecycle(emptyList())
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle("")
    val selectedStatus by viewModel.selectedStatusFilter.collectAsStateWithLifecycle(null)
    val selectedSource by viewModel.selectedSourceFilter.collectAsStateWithLifecycle(null)
    val selectedDateFilter by viewModel.selectedDateFilter.collectAsStateWithLifecycle(DateFilter.ALL)
    val selectedSortOrder by viewModel.selectedSortOrder.collectAsStateWithLifecycle(SortOrder.NEWEST)
    val selectedLead by viewModel.selectedLead.collectAsStateWithLifecycle(null)
    val settings by viewModel.settings.collectAsStateWithLifecycle(AppSettings())
    val isListenerActive by viewModel.isNotificationListenerActive.collectAsStateWithLifecycle(false)
    val hasContactsPermission by viewModel.hasContactsPermission.collectAsStateWithLifecycle(false)
    val isBatteryIgnored by viewModel.isBatteryOptimizationIgnored.collectAsStateWithLifecycle(false)
    val userMessage by viewModel.userMessage.collectAsStateWithLifecycle(null)
    val scannedNumbers by viewModel.scannedNumbers.collectAsStateWithLifecycle(emptyList())
    val isProcessingScan by viewModel.isProcessingScan.collectAsStateWithLifecycle(false)
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle(false)
    val isSavingLeads by viewModel.isSavingLeads.collectAsStateWithLifecycle(false)
    val saveProgress by viewModel.saveProgress.collectAsStateWithLifecycle(null)

    LaunchedEffect(currentTab) {
        if (currentTab == AppTab.HISTORY) viewModel.loadHistoryPage(reset = true)
    }

    androidx.activity.compose.BackHandler(enabled = showQueueScreen) {
        showQueueScreen = false
    }

    androidx.activity.compose.BackHandler(enabled = selectedLead != null) {
        viewModel.selectLead(null)
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.WRITE_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStatuses()
    }

    // Ask for contacts permission only from a user action.

    LaunchedEffect(userMessage) {
        userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearUserMessage()
        }
    }

    val exportHistory = {
        scope.launch {
            try {
                CsvExportHelper.exportHistoryToCsv(context) { beforeTime, beforeId ->
                    viewModel.repository.getHistoryPage(
                        filter = AuditFilter.ALL,
                        beforeTimestamp = beforeTime,
                        beforeId = beforeId,
                        pageSize = 500
                    )
                }
            } catch (e: Exception) {
                snackbarHostState.showSnackbar(
                    "تعذر تصدير السجل: ${e.localizedMessage ?: "خطأ غير متوقع"}"
                )
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(
                isActive = isListenerActive,
                onStatusClick = {
                    if (!isListenerActive) {
                        showNotificationPermissionDialog = true
                    } else {
                        currentTab = AppTab.SETTINGS
                    }
                },
                onCameraClick = { showPhotoScanDialog = true },
                onExportClick = { exportHistory() },
                onWhatsAppClick = { WhatsAppHelper.openWhatsApp(context) },
                onSettingsClick = { currentTab = AppTab.SETTINGS },
                onSearchClick = { currentTab = AppTab.LEADS },
            )
        },
        bottomBar = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = ColorCardBackground,
                        border = BorderStroke(1.dp, ColorCardBorder),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppTab.entries.forEach { tab ->
                                val isSelected = !showQueueScreen && currentTab == tab
                                val badgeCount = if (tab == AppTab.LEADS) totalLeadsCount else 0

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (isSelected) ColorBrandGreenTranslucent else Color.Transparent)
                                        .clickable {
                                            showQueueScreen = false
                                            currentTab = tab
                                            if (tab != AppTab.LEADS) {
                                                viewModel.selectLead(null)
                                            }
                                        }
                                        .testTag("nav_tab_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Box {
                                            Icon(
                                                imageVector = when (tab) {
                                                    AppTab.DASHBOARD -> Icons.Default.Dashboard
                                                    AppTab.LEADS -> Icons.Default.People
                                                    AppTab.HISTORY -> Icons.Default.History
                                                    AppTab.SETTINGS -> Icons.Default.Settings
                                                },
                                                contentDescription = tab.title,
                                                tint = if (isSelected) ColorBrandGreen else ColorTextSecondary,
                                                modifier = Modifier.size(22.dp)
                                            )

                                            if (badgeCount > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .offset(x = 6.dp, y = (-4).dp)
                                                        .clip(CircleShape)
                                                        .background(ColorBrandGreen)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                                ) {
                                                    Text(
                                                        text = "$badgeCount",
                                                        color = Color(0xFF0C1512),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(3.dp))

                                        Text(
                                            text = tab.title,
                                            color = if (isSelected) ColorBrandGreen else ColorTextSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        containerColor = ColorScreenBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ColorScreenBackground)
        ) {
            if (showQueueScreen) {
                QueueScreen(
                    queuedLeads = queuedLeads,
                    onSaveLead = viewModel::saveLead,
                    onRemoveLead = { lead ->
                        viewModel.dismissQueuedLead(lead.id)
                    },
                    onWhatsAppClick = { lead ->
                        viewModel.openWhatsAppChat(context, lead)
                    },
                    onEditLeadName = { lead ->
                        leadToEdit = lead
                    },
                    onSaveAll = viewModel::saveAllQueued,
                    onClearAll = {
                        viewModel.clearQueue()
                    },
                    isSaving = isSavingLeads,
                    saveProgress = saveProgress,
                    onToggleClassification = { lead, isConfirmed ->
                        viewModel.updateLeadClassification(
                            lead.id,
                            if (isConfirmed) com.example.data.model.CaptureDecision.CONFIRMED else com.example.data.model.CaptureDecision.NEEDS_REVIEW
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                )
            } else {
                Crossfade(
                    targetState = currentTab,
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    label = "TabTransition"
                ) { tab ->
                    when (tab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            totalSaved = totalSaved,
                            inQueue = queueCount,
                            stats = captureStats,
                            settings = settings,
                            recentHistory = historyList,
                            isRefreshing = isRefreshing,
                            onRefresh = { viewModel.refreshDashboardData() },
                            isNotificationListenerActive = isListenerActive,
                            onOpenNotificationSettings = {
                                context.startActivity(PermissionHelper.getNotificationListenerSettingsIntent())
                            },
                            onRunBenchmark = {
                                viewModel.runAccuracyBenchmark()
                            },
                            onExportHistory = { exportHistory() },
                            onViewQueue = { showQueueScreen = true },
                            onViewAuditLog = { currentTab = AppTab.HISTORY },
                            onOpenSaveExistingContacts = { showSaveExistingDialog = true },
                            onSnapAndSave = { showPhotoScanDialog = true },
                            onAutoSaveChange = { enabled ->
                                if (enabled && !isListenerActive) {
                                    showNotificationPermissionDialog = true
                                }
                                viewModel.setAutoSave(enabled)
                            },
                            onSimulateIncomingLead = {
                                scope.launch {
                                    val dummyNum = "+96777178691"
                                    viewModel.repository.processIncomingPhoneCandidate(dummyNum, "Simulation")
                                }
                            }
                        )

                    AppTab.LEADS -> {
                        if (selectedLead != null) {
                            LeadDetailsScreen(
                                lead = selectedLead!!,
                                onBackClick = { viewModel.selectLead(null) },
                                onCallClick = { viewModel.openPhoneDialer(context, selectedLead!!) },
                                onWhatsAppClick = { viewModel.openWhatsAppChat(context, selectedLead!!) },
                                onUpdateLead = { updated -> viewModel.updateLead(updated) { _, _ -> } },
                                onUpdateStatus = { st -> viewModel.updateLeadStatus(selectedLead!!.id, st) },
                                onUpdateNotes = { nt -> viewModel.updateLeadNotes(selectedLead!!.id, nt) },
                                onUpdateTags = { tg -> viewModel.updateLeadTags(selectedLead!!.id, tg) },
                                onDeleteLead = { viewModel.deleteLead(selectedLead!!.id) { viewModel.selectLead(null) } }
                            )
                        } else {
                            LeadsScreen(
                                leads = filteredLeads,
                                totalCount = totalLeadsCount,
                                searchQuery = searchQuery,
                                selectedStatus = selectedStatus,
                                selectedSource = selectedSource,
                                selectedDateFilter = selectedDateFilter,
                                selectedSortOrder = selectedSortOrder,
                                onSearchChange = { viewModel.setSearchQuery(it) },
                                onStatusFilterChange = { viewModel.setStatusFilter(it) },
                                onSourceFilterChange = { viewModel.setSourceFilter(it) },
                                onDateFilterChange = { viewModel.setDateFilter(it) },
                                onSortOrderChange = { viewModel.setSortOrder(it) },
                                onLeadClick = { viewModel.selectLead(it) },
                                onCallClick = { viewModel.openPhoneDialer(context, it) },
                                onWhatsAppClick = { viewModel.openWhatsAppChat(context, it) },
                                onUpdateStatus = { id, st -> viewModel.updateLeadStatus(id, st) },
                                onCreateLead = { phone, name, src, st, notes, tags ->
                                    viewModel.createLead(phone, name, src, st, notes, tags) { _, _ -> }
                                }
                            )
                        }
                    }

                    AppTab.HISTORY -> HistoryScreen(
                        historyList = filteredHistory,
                        totalCount = historyTotalCount,
                        isPageLoading = historyIsLoading,
                        hasMore = historyHasMore,
                        onLoadMore = { viewModel.loadHistoryPage() },
                        selectedFilter = selectedAuditFilter,
                        onFilterSelected = { viewModel.setAuditFilter(it) },
                        onExportHistory = { exportHistory() },
                        onClearHistory = { viewModel.clearHistory() }
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        onAutoSaveChange = { enabled ->
                            if (enabled && !isListenerActive) {
                                showNotificationPermissionDialog = true
                            }
                            viewModel.setAutoSave(enabled)
                        },
                        onMonitorWhatsAppChange = { enabled ->
                            if (enabled && !isListenerActive) {
                                showNotificationPermissionDialog = true
                            }
                            viewModel.setMonitorWhatsApp(enabled)
                        },
                        onMonitorWhatsAppBusinessChange = { enabled ->
                            if (enabled && !isListenerActive) {
                                showNotificationPermissionDialog = true
                            }
                            viewModel.setMonitorWhatsAppBusiness(enabled)
                        },
                        onIgnoreGroupMessagesChange = { viewModel.setIgnoreGroupMessages(it) },
                        onCountryCodeChange = { viewModel.setCountryCode(it) },
                        onRequestContactsPermission = {
                            permissionLauncher.launch(permissionsToRequest.toTypedArray())
                        },
                        onOpenSamsungGuide = { showSamsungGuideDialog = true },
                        isNotificationListenerActiveState = isListenerActive,
                        hasContactsPermissionState = hasContactsPermission,
                        isBatteryOptimizationIgnoredState = isBatteryIgnored
                    )
                }
            }
        }
    }
}

    if (showPhotoScanDialog) {
        PhotoScanDialog(
            scannedNumbers = scannedNumbers,
            isProcessing = isProcessingScan,
            onProcessText = { viewModel.processRawTextForNumbers(it) },
            onToggleSelect = { viewModel.toggleScannedNumberSelection(it) },
            onSelectAll = { viewModel.selectAllScannedNumbers(it) },
            onAddToQueue = {
                viewModel.addSelectedToQueue()
                showPhotoScanDialog = false
            },
            onDismiss = {
                viewModel.clearScannedResults()
                showPhotoScanDialog = false
            }
        )
    }

    if (showSaveExistingDialog) {
        SaveExistingContactsDialog(
            onScanText = { text ->
                showSaveExistingDialog = false
                viewModel.processRawTextForNumbers(text)
                showPhotoScanDialog = true
            },
            onDismiss = { showSaveExistingDialog = false }
        )
    }

    if (showSamsungGuideDialog) {
        SamsungGuideDialog(
            onDismiss = { showSamsungGuideDialog = false }
        )
    }

    leadToEdit?.let { lead ->
        EditNameDialog(
            initialName = lead.contactName,
            phoneNumber = lead.phoneNumber,
            onConfirm = { newName ->
                viewModel.updateLeadName(lead.id, newName)
                leadToEdit = null
            },
            onDismiss = { leadToEdit = null }
        )
    }

    if (showNotificationPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationPermissionDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.notification_permission_dialog_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.notification_permission_dialog_message),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = Color(0xFF334155)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotificationPermissionDialog = false
                        try {
                            context.startActivity(PermissionHelper.getNotificationListenerSettingsIntent())
                        } catch (_: Exception) {
                            currentTab = AppTab.SETTINGS
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppTeal),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.notification_permission_dialog_button),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showNotificationPermissionDialog = false }
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = Color.Gray
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("notification_permission_explanation_dialog")
        )
    }
}
