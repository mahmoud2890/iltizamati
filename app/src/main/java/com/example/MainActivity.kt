package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppDatabase
import com.example.data.local.ObligationEntity
import com.example.data.local.ObligationGroupEntity
import com.example.data.local.PaymentRecordEntity
import com.example.data.local.SettingsStore
import com.example.data.model.DarkModePref
import com.example.data.repository.GroupDeletionPreview
import com.example.data.repository.UndoDeleteSnapshot
import com.example.notifications.NotificationHelper
import com.example.ui.components.DeleteGroupConfirmDialog
import com.example.ui.components.GroupEditorSheet
import com.example.ui.components.HeroBreakdownSheet
import com.example.ui.components.ImportBackupConfirmDialog
import com.example.ui.components.ObligationEditorSheet
import com.example.ui.components.PaymentConfirmSheet
import com.example.ui.components.QuickExpenseSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.GroupDetailScreen
import com.example.ui.screens.HistoryGroupDetailScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PaymentHistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.IltizamatiTheme
import com.example.ui.viewmodel.HeroBreakdownType
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.MonthlyObligationUi
import com.example.util.AppLockHelper
import com.example.util.BackupManager
import com.example.util.BackupPayload
import com.example.util.DateUtils
import com.example.util.PdfReportManager
import com.example.widget.WidgetSnapshotStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("التزاماتي", Icons.Rounded.GridView, Icons.Outlined.GridView, "tab_home"),
    HISTORY("المدفوعات", Icons.Rounded.History, Icons.Outlined.History, "tab_history"),
    ANALYTICS("التحليلات", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "tab_analytics"),
    SETTINGS("التنبيهات", Icons.Rounded.Notifications, Icons.Outlined.Notifications, "tab_settings")
}

private data class PaymentSheetTarget(
    val title: String,
    val obligationId: Long?,
    val categoryKey: String,
    val expectedAmount: Double,
    val periodYear: Int,
    val periodMonth: Int,
    val dueDateMillis: Long,
    val existingPayment: PaymentRecordEntity?
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)

        val appContext = applicationContext
        val repository = com.example.data.repository.ObligationsRepository(
            context = appContext,
            db = AppDatabase.getInstance(appContext),
            settingsStore = SettingsStore(appContext)
        )

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { MainViewModel(repository) }
                }
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (DarkModePref.fromKey(state.settings.darkModePref)) {
                DarkModePref.SYSTEM -> systemDark
                DarkModePref.LIGHT -> false
                DarkModePref.DARK -> true
            }

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                IltizamatiTheme(darkTheme = useDark) {
                    IltizamatiApp(viewModel = viewModel, state = state)
                }
            }
        }
    }
}

@Composable
private fun IltizamatiApp(
    viewModel: MainViewModel,
    state: com.example.ui.viewmodel.AppUiState
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasUnlockedThisSession by remember { mutableStateOf(false) }
    var lastBackgroundAtMillis by remember { mutableLongStateOf(0L) }
    var autoPromptAttempted by remember { mutableStateOf(false) }
    var lockErrorText by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner, state.settings.appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    lastBackgroundAtMillis = System.currentTimeMillis()
                }
                Lifecycle.Event.ON_START -> {
                    if (state.settings.appLockEnabled &&
                        lastBackgroundAtMillis > 0L &&
                        System.currentTimeMillis() - lastBackgroundAtMillis > 30_000L
                    ) {
                        hasUnlockedThisSession = false
                        autoPromptAttempted = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep home screen widget synced with the latest balance & next urgent due item
    LaunchedEffect(
        state.selectedCycleLabel,
        state.totalRemainingMonth,
        state.totalDueMonth,
        state.urgentHighlights,
        state.settings.currencySymbol
    ) {
        val remainingText = DateUtils.formatCurrency(
            state.totalRemainingMonth,
            state.settings.currencySymbol
        )
        val nextDueItem = state.urgentHighlights.firstOrNull()
        val nextDueText = when {
            nextDueItem != null -> {
                val dayLabel = when {
                    nextDueItem.daysUntilDue < 0 -> "متأخر ${-nextDueItem.daysUntilDue} يوم"
                    nextDueItem.daysUntilDue == 0 -> "اليوم"
                    nextDueItem.daysUntilDue == 1 -> "غداً"
                    else -> "خلال ${nextDueItem.daysUntilDue} أيام"
                }
                "التالي: ${nextDueItem.entity.title} • $dayLabel"
            }
            state.totalRemainingMonth <= 0.0 && state.totalDueMonth > 0.0 ->
                "جميع مستحقات الشهر مدفوعة"
            else ->
                "لا توجد مستحقات عاجلة حالياً"
        }
        WidgetSnapshotStore.saveAndRefresh(
            context = context,
            cycleLabel = state.selectedCycleLabel,
            remainingText = remainingText,
            nextDueText = nextDueText
        )
    }

    val isLocked = state.settings.appLockEnabled && !hasUnlockedThisSession
    LaunchedEffect(isLocked) {
        if (isLocked && !autoPromptAttempted && activity != null) {
            autoPromptAttempted = true
            lockErrorText = null
            kotlinx.coroutines.delay(150L)
            if (!activity.isFinishing && !activity.isDestroyed) {
                AppLockHelper.authenticate(
                    activity = activity,
                    onSuccess = {
                        hasUnlockedThisSession = true
                        lockErrorText = null
                    },
                    onError = { msg -> lockErrorText = msg }
                )
            }
        }
    }

    if (isLocked) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "التطبيق مقفل",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "التزاماتي مقفل",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = lockErrorText ?: "تحقق بالبصمة أو رمز الجهاز لعرض التزاماتك",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(28.dp))
                Button(
                    onClick = {
                        if (activity != null) {
                            lockErrorText = null
                            AppLockHelper.authenticate(
                                activity = activity,
                                onSuccess = {
                                    hasUnlockedThisSession = true
                                    lockErrorText = null
                                },
                                onError = { msg -> lockErrorText = msg }
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("unlock_app_button")
                ) {
                    Text("فتح التطبيق", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "تم تفعيل الإشعارات بنجاح"
                else "يمكنك تفعيل الإشعارات لاحقاً من إعدادات الهاتف"
            )
        }
    }

    val requestPermissionAction: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasPermission = NotificationHelper.hasNotificationPermission(context)
        }
    }

    // Modal Sheet States
    var showObligationSheet by remember { mutableStateOf(false) }
    var editingObligation by remember { mutableStateOf<ObligationEntity?>(null) }
    var preselectedGroupId by remember { mutableStateOf<Long?>(null) }

    var showGroupSheet by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<ObligationGroupEntity?>(null) }

    var showQuickExpenseSheet by remember { mutableStateOf(false) }
    var editingFlexibleExpense by remember { mutableStateOf<PaymentRecordEntity?>(null) }
    var quickExpenseGroupId by remember { mutableStateOf<Long?>(null) }

    var paymentTarget by remember { mutableStateOf<PaymentSheetTarget?>(null) }
    var heroBreakdownType by remember { mutableStateOf<HeroBreakdownType?>(null) }
    var pendingGroupDeletePreview by remember { mutableStateOf<GroupDeletionPreview?>(null) }
    var pendingImportPayload by remember { mutableStateOf<BackupPayload?>(null) }

    val showUndoSnackbar: (UndoDeleteSnapshot) -> Unit = { snapshot ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = snapshot.messageAr,
                actionLabel = "تراجع",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoDelete(snapshot) {
                    scope.launch {
                        snackbarHostState.showSnackbar("تم التراجع واستعادة البيانات بنجاح")
                    }
                }
            }
        }
    }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupCsv { csv ->
                scope.launch {
                    val savedOk = withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                stream.write(csv.toByteArray(Charsets.UTF_8))
                                stream.flush()
                            } ?: error("تعذر فتح ملف الحفظ")
                        }
                    }
                    if (savedOk.isSuccess) {
                        viewModel.recordBackupCompleted()
                    }
                    snackbarHostState.showSnackbar(
                        if (savedOk.isSuccess) "تم حفظ النسخة الاحتياطية بنجاح"
                        else "تعذر حفظ الملف: ${savedOk.exceptionOrNull()?.localizedMessage ?: "خطأ غير متوقع"}"
                    )
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        val content = context.contentResolver.openInputStream(uri)?.use { stream ->
                            stream.bufferedReader(Charsets.UTF_8).readText()
                        } ?: error("تعذر قراءة الملف")
                        BackupManager.parseCsv(content).getOrThrow()
                    }
                }
                parsed.onSuccess { payload ->
                    pendingImportPayload = payload
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(
                        "تعذر استيراد الملف: ${err.localizedMessage ?: "تنسيق غير صالح"}"
                    )
                }
            }
        }
    }

    val shareBackupAction: () -> Unit = {
        viewModel.exportBackupCsv { csv ->
            scope.launch {
                val uriResult = withContext(Dispatchers.IO) {
                    runCatching {
                        BackupManager.writeTempBackupForSharing(context, csv)
                    }
                }
                uriResult.onSuccess { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "نسخة احتياطية - تطبيق التزاماتي")
                        putExtra(Intent.EXTRA_TEXT, "ملف النسخة الاحتياطية لبيانات تطبيق التزاماتي (متوافق مع Excel).")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(
                            Intent.createChooser(shareIntent, "مشاركة النسخة الاحتياطية عبر...")
                        )
                        viewModel.recordBackupCompleted()
                    }.onFailure {
                        snackbarHostState.showSnackbar("لا يوجد تطبيق متاح للمشاركة حالياً")
                    }
                }.onFailure {
                    snackbarHostState.showSnackbar("تعذر تجهيز ملف النسخة الاحتياطية للمشاركة")
                }
            }
        }
    }

    val openPayForMonthlyItem: (MonthlyObligationUi) -> Unit = { item ->
        paymentTarget = PaymentSheetTarget(
            title = item.entity.title,
            obligationId = item.entity.id,
            categoryKey = item.entity.category,
            expectedAmount = item.entity.amount,
            periodYear = item.duePeriodYear,
            periodMonth = item.duePeriodMonth,
            dueDateMillis = item.dueDateMillis,
            existingPayment = item.payment
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentTab == AppTab.HOME) {
                FloatingActionButton(
                    onClick = {
                        editingObligation = null
                        preselectedGroupId = state.selectedGroupId
                        showObligationSheet = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_obligation_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "إضافة بند جديد"
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (tab == AppTab.HOME && currentTab == AppTab.HOME && state.selectedGroupId != null) {
                                viewModel.closeGroup()
                            } else if (tab == AppTab.HISTORY && currentTab == AppTab.HISTORY && state.selectedHistoryGroupKey != null) {
                                viewModel.closeHistoryGroup()
                            }
                            currentTab = tab
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val activeKey = Triple(currentTab, state.selectedGroupId, state.selectedHistoryGroupKey)
            AnimatedContent(
                targetState = activeKey,
                transitionSpec = { fadeIn(androidx.compose.animation.core.tween(120)) togetherWith fadeOut(androidx.compose.animation.core.tween(90)) },
                label = "main_nav_transition"
            ) { (tab, groupId, historyGroupKey) ->
                val groupCard = groupId?.let { id -> state.groupCards.firstOrNull { it.group.id == id } }
                val historyGroupCard = historyGroupKey?.let { key -> state.historyGroupCards.firstOrNull { it.key == key } }
                when (tab) {
                    AppTab.HOME -> {
                        if (groupCard != null) {
                            GroupDetailScreen(
                                card = groupCard,
                                selectedMonth = state.selectedMonth,
                                selectedCycleLabel = state.selectedCycleLabel,
                                currency = state.settings.currencySymbol,
                                onBack = { viewModel.closeGroup() },
                                onEditGroup = {
                                    editingGroup = groupCard.group
                                    showGroupSheet = true
                                },
                                onAddScheduledItem = {
                                    editingObligation = null
                                    preselectedGroupId = groupCard.group.id
                                    showObligationSheet = true
                                },
                                onAddQuickExpense = {
                                    editingFlexibleExpense = null
                                    quickExpenseGroupId = groupCard.group.id
                                    showQuickExpenseSheet = true
                                },
                                onPayItem = openPayForMonthlyItem,
                                onEditItem = { item ->
                                    editingObligation = item.entity
                                    preselectedGroupId = item.entity.groupId
                                    showObligationSheet = true
                                },
                                onEditFlexibleExpense = { exp ->
                                    editingFlexibleExpense = exp
                                    quickExpenseGroupId = exp.groupId
                                    showQuickExpenseSheet = true
                                }
                            )
                        } else {
                            HomeScreen(
                                state = state,
                                hasNotificationPermission = hasPermission,
                                onRequestPermission = requestPermissionAction,
                                onPrevMonth = { viewModel.selectPreviousMonth() },
                                onNextMonth = { viewModel.selectNextMonth() },
                                onResetMonth = { viewModel.selectCurrentMonth() },
                                onOpenGroup = { viewModel.openGroup(it) },
                                onAddGroup = {
                                    editingGroup = null
                                    showGroupSheet = true
                                },
                                onAddQuickExpense = {
                                    editingFlexibleExpense = null
                                    quickExpenseGroupId = null
                                    showQuickExpenseSheet = true
                                },
                                onAddScheduledObligation = {
                                    editingObligation = null
                                    preselectedGroupId = null
                                    showObligationSheet = true
                                },
                                onPayObligation = openPayForMonthlyItem,
                                onEditObligation = { item ->
                                    editingObligation = item.entity
                                    preselectedGroupId = item.entity.groupId
                                    showObligationSheet = true
                                },
                                onEditFlexibleExpense = { exp ->
                                    editingFlexibleExpense = exp
                                    quickExpenseGroupId = exp.groupId
                                    showQuickExpenseSheet = true
                                },
                                onHeroPillClick = { breakdownType ->
                                    heroBreakdownType = breakdownType
                                },
                                onAddTemplates = {
                                    viewModel.addCommonTemplates()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("تمت إضافة بنود جاهزة داخل المفاتيح ويمكنك تعديلها بحرية")
                                    }
                                }
                            )
                        }
                    }

                    AppTab.HISTORY -> {
                        val openHistoryPayment: (PaymentRecordEntity) -> Unit = { record ->
                            if (record.isFlexible) {
                                editingFlexibleExpense = record
                                quickExpenseGroupId = record.groupId
                                showQuickExpenseSheet = true
                            } else {
                                paymentTarget = PaymentSheetTarget(
                                    title = record.obligationTitle,
                                    obligationId = record.obligationId,
                                    categoryKey = record.category,
                                    expectedAmount = record.expectedAmount,
                                    periodYear = record.periodYear,
                                    periodMonth = record.periodMonth,
                                    dueDateMillis = record.dueDateMillis,
                                    existingPayment = record
                                )
                            }
                        }
                        if (historyGroupCard != null) {
                            HistoryGroupDetailScreen(
                                state = state,
                                card = historyGroupCard,
                                onBack = { viewModel.closeHistoryGroup() },
                                onSearchChange = { viewModel.setHistorySearch(it) },
                                onPeriodFilterChange = { viewModel.setHistoryPeriodFilter(it) },
                                onCustomRangeSelected = { startMillis, endMillis ->
                                    viewModel.setHistoryCustomRange(startMillis, endMillis)
                                },
                                onTypeFilterChange = { viewModel.setHistoryTypeFilter(it) },
                                onEditPayment = openHistoryPayment
                            )
                        } else {
                            PaymentHistoryScreen(
                                state = state,
                                onSearchChange = { viewModel.setHistorySearch(it) },
                                onCategoryFilterChange = { viewModel.setHistoryCategoryFilter(it) },
                                onPeriodFilterChange = { viewModel.setHistoryPeriodFilter(it) },
                                onCustomRangeSelected = { startMillis, endMillis ->
                                    viewModel.setHistoryCustomRange(startMillis, endMillis)
                                },
                                onTypeFilterChange = { viewModel.setHistoryTypeFilter(it) },
                                onOpenGroup = { viewModel.openHistoryGroup(it) },
                                onEditPayment = openHistoryPayment,
                                onMergeTitles = { sourceTitles, targetTitle ->
                                    viewModel.mergeItemTitlesWithSnapshot(sourceTitles, targetTitle) { snapshot ->
                                        if (snapshot != null) {
                                            showUndoSnackbar(snapshot)
                                        } else {
                                            scope.launch {
                                                snackbarHostState.showSnackbar("لا توجد دفعات لتغيير مسماها")
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }

                    AppTab.ANALYTICS -> {
                        AnalyticsScreen(
                            state = state,
                            onPeriodChange = { viewModel.setAnalyticsPeriod(it) },
                            onCustomRangeSelected = { startMillis, endMillis ->
                                viewModel.setAnalyticsCustomRange(startMillis, endMillis)
                            },
                            onExportPdf = {
                                val analytics = state.analytics
                                val periodLabel = analytics.customRangeLabel ?: analytics.period.titleAr
                                val deltaText = analytics.monthOverMonthDeltaPercent?.let { d ->
                                    val ratio = if (analytics.previousCycleTotalPaid > 0.0) {
                                        kotlin.math.round(analytics.currentCycleTotalPaid / analytics.previousCycleTotalPaid).toInt()
                                    } else 0
                                    when {
                                        d > 300 && ratio >= 2 -> {
                                            val ratioPhrase = when {
                                                ratio == 2 -> "نحو ضعفين"
                                                ratio in 3..10 -> "نحو $ratio أضعاف"
                                                else -> "نحو $ratio ضعفاً"
                                            }
                                            "ارتفاع بـ $ratioPhrase عن الشهر السابق"
                                        }
                                        d > 0 -> "ارتفاع +$d% عن الشهر السابق"
                                        d < 0 -> "انخفاض ${-d}% عن الشهر السابق"
                                        else -> "مطابق للشهر السابق"
                                    }
                                }
                                scope.launch {
                                    val uriResult = withContext(Dispatchers.IO) {
                                        runCatching {
                                            PdfReportManager.generateAnalyticsReportUri(
                                                context = context,
                                                periodLabel = periodLabel,
                                                currencySymbol = state.settings.currencySymbol,
                                                totalPaid = analytics.totalPaid,
                                                monthlyAverage = analytics.monthlyAverage,
                                                onTimeRatePercent = analytics.onTimeRatePercent,
                                                scheduledPaymentCount = analytics.scheduledPaymentCount,
                                                previousCycleDeltaText = deltaText,
                                                payments = analytics.scopedPayments
                                            )
                                        }
                                    }
                                    uriResult.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "تقرير التزاماتي - $periodLabel")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "تصدير تقرير PDF عبر...")
                                            )
                                        }.onFailure {
                                            snackbarHostState.showSnackbar("لا يوجد تطبيق متاح لمشاركة ملف PDF حالياً")
                                        }
                                    }.onFailure {
                                        snackbarHostState.showSnackbar("تعذر إنشاء تقرير PDF حالياً")
                                    }
                                }
                            }
                        )
                    }

                    AppTab.SETTINGS -> {
                        SettingsScreen(
                            state = state,
                            hasNotificationPermission = hasPermission,
                            onRequestPermission = requestPermissionAction,
                            onToggleNotifications = { viewModel.setNotificationsEnabled(it) },
                            onToggleLeadDay = { viewModel.toggleLeadDay(it) },
                            onSelectReminderTime = { h, m -> viewModel.setReminderTime(h, m) },
                            onSendTestNotification = {
                                NotificationHelper.showTestNotification(
                                    context = context,
                                    currency = state.settings.currencySymbol,
                                    leadDays = state.settings.reminderLeadDays
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar("تم إرسال تنبيه تجريبي")
                                }
                            },
                            onSelectCurrency = { viewModel.setCurrencySymbol(it) },
                            onSaveMonthlyIncome = { income ->
                                viewModel.setMonthlyIncome(income)
                                scope.launch {
                                    snackbarHostState.showSnackbar("تم تحديث الدخل الشهري")
                                }
                            },
                            onSelectDarkMode = { viewModel.setDarkModePref(it) },
                            onSelectMonthStartDay = { day ->
                                viewModel.setMonthStartDay(day)
                                scope.launch {
                                    snackbarHostState.showSnackbar("تم تعيين بداية الشهر المالي: يوم $day")
                                }
                            },
                            onToggleAppLock = { enabled ->
                                if (enabled) {
                                    if (activity == null || !AppLockHelper.canAuthenticate(context)) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                "يرجى تفعيل البصمة أو قفل الشاشة في إعدادات الهاتف أولاً"
                                            )
                                        }
                                    } else {
                                        AppLockHelper.authenticate(
                                            activity = activity,
                                            title = "تفعيل قفل التطبيق",
                                            subtitle = "تأكد من هويتك لتفعيل الحماية بالبصمة",
                                            onSuccess = {
                                                hasUnlockedThisSession = true
                                                viewModel.setAppLockEnabled(true)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("تم تفعيل قفل التطبيق بالبصمة")
                                                }
                                            },
                                            onError = { msg ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    if (activity != null && AppLockHelper.canAuthenticate(context)) {
                                        AppLockHelper.authenticate(
                                            activity = activity,
                                            title = "إلغاء قفل التطبيق",
                                            subtitle = "تحقق بالبصمة أو رمز الجهاز لإلغاء الحماية",
                                            onSuccess = {
                                                viewModel.setAppLockEnabled(false)
                                                hasUnlockedThisSession = true
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("تم إلغاء قفل التطبيق")
                                                }
                                            },
                                            onError = { msg ->
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            }
                                        )
                                    } else {
                                        viewModel.setAppLockEnabled(false)
                                        hasUnlockedThisSession = true
                                        scope.launch {
                                            snackbarHostState.showSnackbar("تم إلغاء قفل التطبيق")
                                        }
                                    }
                                }
                            },
                            onToggleBackupReminder = { viewModel.setBackupReminderEnabled(it) },
                            onExportSaveToDevice = {
                                saveBackupLauncher.launch(BackupManager.defaultFileName())
                            },
                            onExportShare = shareBackupAction,
                            onImportBackup = {
                                importBackupLauncher.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/vnd.ms-excel",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showGroupSheet) {
        GroupEditorSheet(
            editingGroup = editingGroup,
            onDismiss = { showGroupSheet = false },
            onSave = { group ->
                viewModel.saveGroup(group)
                showGroupSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("تم حفظ المفتاح")
                }
            },
            onDelete = if (editingGroup != null && state.groups.size > 1) {
                { id ->
                    showGroupSheet = false
                    viewModel.getGroupDeletionPreview(id) { preview ->
                        if (preview != null) {
                            pendingGroupDeletePreview = preview
                        }
                    }
                }
            } else null
        )
    }

    if (showObligationSheet) {
        ObligationEditorSheet(
            groups = state.groups,
            initialGroupId = preselectedGroupId,
            editingObligation = editingObligation,
            selectedMonth = state.selectedMonth,
            currency = state.settings.currencySymbol,
            isCurrentCycle = state.isCurrentCycle,
            cycleStartMillis = state.selectedCycleRange.startMillis,
            onDismiss = { showObligationSheet = false },
            onSave = { entity ->
                viewModel.saveObligation(entity)
                showObligationSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("تم حفظ البند وجدولة التذكير تلقائياً")
                }
            },
            onDelete = if (editingObligation != null) {
                { id ->
                    showObligationSheet = false
                    viewModel.deleteObligation(id) { snapshot ->
                        showUndoSnackbar(snapshot)
                    }
                }
            } else null
        )
    }

    if (showQuickExpenseSheet) {
        QuickExpenseSheet(
            groups = state.groups,
            initialGroupId = quickExpenseGroupId,
            editingExpense = editingFlexibleExpense,
            selectedMonth = state.selectedMonth,
            currency = state.settings.currencySymbol,
            isCurrentCycle = state.isCurrentCycle,
            cycleStartMillis = state.selectedCycleRange.startMillis,
            recentPayments = state.allPayments,
            onDismiss = { showQuickExpenseSheet = false },
            onSave = { record ->
                viewModel.recordPayment(record)
                showQuickExpenseSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("تمت إضافة المصروف إلى إجمالي التزامات الشهر")
                }
            },
            onDelete = if (editingFlexibleExpense != null) {
                { id ->
                    showQuickExpenseSheet = false
                    viewModel.deletePayment(id) { snapshot ->
                        showUndoSnackbar(snapshot)
                    }
                }
            } else null
        )
    }

    paymentTarget?.let { target ->
        PaymentConfirmSheet(
            title = target.title,
            obligationId = target.obligationId,
            categoryKey = target.categoryKey,
            expectedAmount = target.expectedAmount,
            periodYear = target.periodYear,
            periodMonth = target.periodMonth,
            dueDateMillis = target.dueDateMillis,
            existingPayment = target.existingPayment,
            currency = state.settings.currencySymbol,
            onDismiss = { paymentTarget = null },
            onSave = { record ->
                viewModel.recordPayment(record)
                paymentTarget = null
                scope.launch {
                    snackbarHostState.showSnackbar("تم تسجيل الدفع وإضافته لسجل التحليلات")
                }
            },
            onDelete = if (target.existingPayment != null) {
                { id ->
                    paymentTarget = null
                    viewModel.deletePayment(id) { snapshot ->
                        showUndoSnackbar(snapshot)
                    }
                }
            } else null
        )
    }

    pendingGroupDeletePreview?.let { preview ->
        DeleteGroupConfirmDialog(
            preview = preview,
            currency = state.settings.currencySymbol,
            onDismiss = { pendingGroupDeletePreview = null },
            onConfirm = { keepPayments ->
                pendingGroupDeletePreview = null
                viewModel.deleteGroup(preview.group.id, keepPayments = keepPayments) { snapshot ->
                    showUndoSnackbar(snapshot)
                }
            }
        )
    }

    pendingImportPayload?.let { payload ->
        ImportBackupConfirmDialog(
            payload = payload,
            currency = state.settings.currencySymbol,
            onDismiss = { pendingImportPayload = null },
            onConfirm = { replaceExisting ->
                pendingImportPayload = null
                viewModel.restoreBackup(payload, replaceExisting = replaceExisting) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (replaceExisting) "تمت استعادة النسخة الاحتياطية بنجاح"
                            else "تم دمج بيانات النسخة الاحتياطية بنجاح"
                        )
                    }
                }
            }
        )
    }

    heroBreakdownType?.let { type ->
        HeroBreakdownSheet(
            type = type,
            cycleLabel = state.selectedCycleLabel,
            monthlyItems = state.monthlyItems,
            flexibleExpenses = state.allFlexibleMonth,
            groups = state.groups,
            currency = state.settings.currencySymbol,
            onDismiss = { heroBreakdownType = null },
            onPayObligation = openPayForMonthlyItem,
            onEditObligation = { item ->
                editingObligation = item.entity
                preselectedGroupId = item.entity.groupId
                showObligationSheet = true
            },
            onEditFlexibleExpense = { exp ->
                editingFlexibleExpense = exp
                quickExpenseGroupId = exp.groupId
                showQuickExpenseSheet = true
            }
        )
    }
}
