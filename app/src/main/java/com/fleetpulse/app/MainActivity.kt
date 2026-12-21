package com.fleetpulse.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fleetpulse.app.data.prefs.AppPreferencesState
import com.fleetpulse.app.data.db.SOURCE_ELECTRICITY
import com.fleetpulse.app.ui.MainViewModel
import com.fleetpulse.app.ui.UiSnapshot
import com.fleetpulse.app.ui.screens.AnalysisScreen
import com.fleetpulse.app.ui.screens.AboutScreen
import com.fleetpulse.app.ui.screens.BugReportScreen
import com.fleetpulse.app.ui.screens.CalibrationScreen
import com.fleetpulse.app.ui.screens.DashboardScreen
import com.fleetpulse.app.ui.screens.DataManagementScreen
import com.fleetpulse.app.ui.screens.EmailFeedbackScreen
import com.fleetpulse.app.ui.screens.FeatureRequestScreen
import com.fleetpulse.app.ui.screens.FeedbackHubScreen
import com.fleetpulse.app.ui.screens.GeneralFeedbackScreen
import com.fleetpulse.app.ui.screens.MaintenanceScreen
import com.fleetpulse.app.ui.screens.MoreScreen
import com.fleetpulse.app.ui.screens.OnboardingFloatingCompanion
import com.fleetpulse.app.ui.screens.OnboardingScreen
import com.fleetpulse.app.ui.screens.OnboardingState
import com.fleetpulse.app.ui.screens.QuickEntryScreen
import com.fleetpulse.app.ui.screens.SettingsScreen
import com.fleetpulse.app.ui.screens.SupportFleetPulseScreen
import com.fleetpulse.app.ui.screens.TripPlanScreen
import com.fleetpulse.app.ui.screens.UsageLogScreen
import com.fleetpulse.app.ui.screens.UserGuideScreen
import com.fleetpulse.app.ui.screens.VehiclesScreen
import com.fleetpulse.app.ui.screens.VehicleSetupWizard
import com.fleetpulse.app.ui.screens.VerificationScreen
import com.fleetpulse.app.ui.theme.FleetAmber
import com.fleetpulse.app.ui.theme.FleetBlue
import com.fleetpulse.app.ui.theme.FleetGreen
import com.fleetpulse.app.ui.theme.FleetOrange
import com.fleetpulse.app.ui.theme.FleetPulseTheme
import com.fleetpulse.app.ui.theme.FleetRadius
import com.fleetpulse.app.ui.theme.FleetViolet
import java.net.URLEncoder

/** A notification Done action asking Maintenance to open a prefilled form. */
data class PendingCompletion(val vehicleId: String, val category: String)

class MainActivity : ComponentActivity() {

    private val pendingRoute = mutableStateOf<String?>(null)
    private val pendingCompletion = mutableStateOf<PendingCompletion?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        readIntent(intent)
        enableEdgeToEdge()
        setContent {
            AppRoot(
                pendingRoute = pendingRoute.value,
                pendingCompletion = pendingCompletion.value,
                onPendingRouteConsumed = { pendingRoute.value = null },
                onPendingCompletionConsumed = { pendingCompletion.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    private fun readIntent(intent: Intent?) {
        pendingRoute.value = intent?.getStringExtra("navigate")
        val vehicleId = intent?.getStringExtra("doneVehicle")
        val category = intent?.getStringExtra("doneCategory")
        pendingCompletion.value = if (!vehicleId.isNullOrBlank() && !category.isNullOrBlank()) {
            PendingCompletion(vehicleId, category)
        } else {
            null
        }
    }
}

private data class BottomDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
)

/**
 * Five destinations is the Material 3 maximum. Analysis is intentionally not a
 * tab: it opens from a dashboard chart or from More. The two longest labels use
 * short forms ("Home", "Service") so all five stay at labelMedium (12sp) and
 * remain complete at 320dp width with font scale 1.3.
 */
private val bottomDestinations = listOf(
    BottomDestination("dashboard", R.string.nav_home, Icons.Default.Home),
    BottomDestination("vehicles", R.string.nav_vehicles, Icons.Default.DirectionsBike),
    BottomDestination("usage", R.string.nav_usage, Icons.Default.ListAlt),
    BottomDestination("maintenance", R.string.nav_service, Icons.Default.Build),
    BottomDestination("more", R.string.nav_more, Icons.Default.MoreHoriz),
)

@Composable
private fun AppRoot(
    pendingRoute: String?,
    pendingCompletion: PendingCompletion?,
    onPendingRouteConsumed: () -> Unit,
    onPendingCompletionConsumed: () -> Unit,
    vm: MainViewModel = viewModel(),
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val isCreating by vm.creating.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) vm.setNotificationsEnabled(false)
    }
    var askedForNotifications by rememberSaveable { mutableStateOf(false) }
    var onboardingPendingRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var onboardingState by remember { mutableStateOf(OnboardingState()) }
    LaunchedEffect(prefs.onboardingComplete) {
        if (prefs.onboardingComplete) onboardingState = OnboardingState()
        if (prefs.onboardingComplete && !askedForNotifications && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            askedForNotifications = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val darkTheme = when (prefs.themeMode) {
        "light" -> false
        "dark" -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    FleetPulseTheme(darkTheme = darkTheme) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (isCreating) {
                VehicleSetupWizard(vm = vm, onComplete = { vm.setCreating(false) })
            } else {
            when {
                !prefs.loaded -> LoadingScreen()
                !prefs.onboardingComplete -> {
                    if (onboardingState.minimized) {
                        val snap = snapshot
                        if (snap != null) {
                            MainScaffold(
                                navController = navController,
                                vm = vm,
                                snapshot = snap,
                                prefs = prefs,
                                pendingRoute = pendingRoute ?: onboardingPendingRoute,
                                pendingCompletion = pendingCompletion,
                                onPendingRouteConsumed = {
                                    onPendingRouteConsumed()
                                    onboardingPendingRoute = null
                                },
                                onPendingCompletionConsumed = onPendingCompletionConsumed,
                                onVehicleAdded = {
                                    onboardingState = onboardingState.copy(vehicleAdded = true)
                                },
                            )
                        }
                        OnboardingFloatingCompanion(
                            state = onboardingState,
                            onRestore = { onboardingState = onboardingState.copy(minimized = false) },
                            hint = when {
                                onboardingState.vehicleAdded -> "Vehicle added — tap to resume onboarding"
                                onboardingPendingRoute == "vehicles" -> "Tap to resume: add a vehicle"
                                onboardingPendingRoute == "maintenance" -> "Tap to resume: track maintenance"
                                else -> "Tap to resume onboarding"
                            },
                        )
                    } else {
                        OnboardingScreen(
                            state = onboardingState,
                            onSetState = { onboardingState = it },
                            onAddVehicle = {
                                onboardingState = onboardingState.copy(minimized = true)
                                onboardingPendingRoute = "vehicles"
                            },
                            onRecordUsage = {
                                onboardingState = onboardingState.copy(minimized = true)
                                onboardingPendingRoute = "usage"
                            },
                            onLoadDemo = { vm.completeOnboarding(true) },
                            onSkip = { vm.completeOnboarding(false) },
                            onFinish = { vm.completeOnboarding(false) },
                            onMinimize = { onboardingState = onboardingState.copy(minimized = true) },
                        )
                    }
                }
                else -> {
                    val snap = snapshot
                    if (snap == null) {
                        LoadingScreen()
                    } else {
                        MainScaffold(
                            navController = navController,
                            vm = vm,
                            snapshot = snap,
                            prefs = prefs,
                            pendingRoute = pendingRoute ?: onboardingPendingRoute,
                            pendingCompletion = pendingCompletion,
                            onPendingRouteConsumed = {
                                onPendingRouteConsumed()
                                onboardingPendingRoute = null
                            },
                            onPendingCompletionConsumed = onPendingCompletionConsumed,
                            onVehicleAdded = {
                                onboardingState = onboardingState.copy(vehicleAdded = true)
                            },
                            isCreating = isCreating,
                        )
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Bolt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(16.dp))
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            "Opening your local database…",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    navController: NavHostController,
    vm: MainViewModel,
    snapshot: UiSnapshot,
    prefs: AppPreferencesState,
    pendingRoute: String?,
    pendingCompletion: PendingCompletion?,
    onPendingRouteConsumed: () -> Unit,
    onPendingCompletionConsumed: () -> Unit,
    onVehicleAdded: () -> Unit = {},
    isCreating: Boolean = false,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route?.substringBefore("?")
    val isTopLevel = bottomDestinations.any { it.route == currentRoute }
    var showQuickSheet by remember { mutableStateOf(false) }
    var autoOpenMaintenance by remember { mutableStateOf(false) }
    var autoOpenDone by remember { mutableStateOf<PendingCompletion?>(null) }
    val sheetState = rememberModalBottomSheetState()

    /**
     * Every top-level destination is reached with the same back-stack flags.
     * Without this, a quick action could push a second copy of Maintenance and
     * both copies would race to consume the one-shot auto-open event.
     */
    fun navigateTopLevel(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(pendingRoute) {
        val route = pendingRoute ?: return@LaunchedEffect
        if (bottomDestinations.any { it.route == route }) {
            navigateTopLevel(route)
        }
        onPendingRouteConsumed()
    }

    LaunchedEffect(pendingCompletion) {
        val request = pendingCompletion ?: return@LaunchedEffect
        autoOpenDone = request
        onPendingCompletionConsumed()
    }

    fun entryRoute(mode: String, vehicleId: String? = null, entryId: String? = null): String {
        val v = URLEncoder.encode(vehicleId.orEmpty(), "UTF-8")
        val e = URLEncoder.encode(entryId.orEmpty(), "UTF-8")
        return "entry?mode=${URLEncoder.encode(mode, "UTF-8")}&vehicleId=$v&entryId=$e"
    }

    fun openEntry(mode: String, vehicleId: String? = null, entryId: String? = null) {
        // Remember the form the person actually uses so the quick-entry action
        // can open it directly next time.
        if (entryId == null && mode != "quick") vm.setLastEntryMode(mode)
        navController.navigate(entryRoute(mode, vehicleId, entryId))
    }

    fun openDetail(route: String) {
        if (currentRoute != route) navController.navigate(route)
    }

    fun openFeedbackDetail(detail: String, origin: String) {
        navController.navigate("feedback/$detail?origin=${Uri.encode(origin)}")
    }

    val state = snapshot.state
    val sampleTotal = state.usageEntries.count { it.isSample } +
        state.maintenanceEntries.count { it.isSample } +
        state.calibration.count { it.isSample }

    val activeVehicles = state.vehicles.filter { !it.archived }
    val hasElectricVehicle = activeVehicles.any { it.energySource == SOURCE_ELECTRICITY }
    val hasFuelVehicle = activeVehicles.any { it.energySource != SOURCE_ELECTRICITY }

    fun openLastEntry() {
        when (prefs.lastEntryMode) {
            "ev_charge" -> if (hasElectricVehicle) openEntry("ev_charge") else showQuickSheet = true
            "petrol_fill" -> if (hasFuelVehicle) openEntry("petrol_fill") else showQuickSheet = true
            "ride_only" -> if (activeVehicles.isNotEmpty()) openEntry("ride_only") else showQuickSheet = true
            "maintenance" -> if (activeVehicles.isNotEmpty()) {
                vm.setLastEntryMode("maintenance")
                autoOpenMaintenance = true
                navigateTopLevel("maintenance")
            } else {
                showQuickSheet = true
            }
            else -> showQuickSheet = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The app draws edge-to-edge. safeDrawing includes the IME, so forms are
        // laid out above the keyboard instead of being covered by it. Scaffold
        // unions this with the navigation bar, avoiding double bottom padding.
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (isTopLevel) {
                NavigationBar(tonalElevation = 3.dp) {
                    bottomDestinations.forEach { destination ->
                        val selected = currentRoute == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navigateTopLevel(destination.route)
                            },
                            icon = {
                                Icon(
                                    destination.icon,
                                    contentDescription = stringResource(destination.labelRes),
                                    modifier = Modifier.size(21.dp),
                                )
                            },
                            label = {
                                Text(
                                    stringResource(destination.labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            // The quick-entry action only appears where logging usage makes
            // sense, and only once a vehicle exists: an empty fleet has exactly
            // one primary action, the add-vehicle CTA.
            val hasActiveVehicles = snapshot.state.vehicles.any { !it.archived }
            if (!isCreating && hasActiveVehicles &&
                (currentRoute == "dashboard" || currentRoute == "usage")
            ) {
                QuickEntryAction(
                    onClick = { openLastEntry() },
                    onLongClick = { showQuickSheet = true },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "dashboard",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable("dashboard") {
                DashboardScreen(
                    snapshot = snapshot,
                    onVehicleFilter = vm::setVehicleFilter,
                    onPeriodFilter = vm::setPeriodFilter,
                    onCustomRange = vm::setCustomRange,
                    onAddEntry = { vehicleId, mode -> openEntry(mode ?: "quick", vehicleId) },
                    onEditEntry = { id -> openEntry("quick", null, id) },
                    onOpenUsage = { navigateTopLevel("usage") },
                    onOpenMaintenance = { navigateTopLevel("maintenance") },
                    onOpenAnalysis = { tab -> openDetail("analysis?tab=$tab") },
                    onOpenVehicles = { navigateTopLevel("vehicles") },
                    onOpenVehicle = { id ->
                        navController.navigate("vehicles?focus=${Uri.encode(id)}") {
                            launchSingleTop = true
                        }
                    },
                    onAddVehicle = { vm.setCreating(true) },
                    onRemoveSamples = { vm.removeSampleData() },
                    onSaveReserve = vm::saveReserveEvent,
                    onDeleteReserve = { id, name -> vm.deleteReserveEvent(id, name) },
                )
            }
            composable(
                route = "vehicles?focus={focus}",
                arguments = listOf(navArgument("focus") {
                    type = NavType.StringType
                    defaultValue = ""
                }),
            ) { entry ->
                VehiclesScreen(
                    vm = vm,
                    vehicles = state.vehicles,
                    focusVehicleId = entry.arguments?.getString("focus").orEmpty().ifBlank { null },
                    evaluation = snapshot.evaluation,
                    nextId = vm::nextVehicleId,
                    onSave = { vehicle, isNew ->
                        val saved = vm.saveVehicle(vehicle, isNew)
                        if (saved && isNew) onVehicleAdded()
                        saved
                    },
                    onArchive = vm::setVehicleArchived,
                    onDelete = vm::deleteVehicleCascade,
                    onAddEntry = { vehicleId ->
                        val vehicle = state.vehicles.firstOrNull { it.id == vehicleId }
                        val mode = if (vehicle?.energySource == "Electricity") "ev_charge" else "petrol_fill"
                        openEntry(mode, vehicleId)
                    },
                )
            }
            composable("usage") {
                UsageLogScreen(
                    vehicles = state.vehicles,
                    evaluated = snapshot.evaluation.evaluatedUsage,
                    selectedVehicle = snapshot.filter.vehicleId,
                    onVehicleFilter = vm::setVehicleFilter,
                    onAdd = { vehicleId -> openEntry("quick", vehicleId) },
                    onEditEntry = { id -> openEntry("quick", null, id) },
                    onDeleteEntry = vm::deleteUsage,
                    onReportProblem = { openFeedbackDetail("bug", "Usage log") },
                    onPreviewImport = vm::previewUsageImport,
                    onCommitImport = vm::commitUsageImport,
                )
            }
            composable(
                route = "analysis?tab={tab}",
                arguments = listOf(navArgument("tab") {
                    type = NavType.StringType
                    defaultValue = "mileage"
                }),
            ) { entry ->
                AnalysisScreen(
                    snapshot = snapshot,
                    initialTab = entry.arguments?.getString("tab").orEmpty().ifBlank { "mileage" },
                    onVehicleFilter = vm::setVehicleFilter,
                    onPeriodFilter = vm::setPeriodFilter,
                    onReportProblem = { context -> openFeedbackDetail("bug", context) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable("maintenance") {
                MaintenanceScreen(
                    vehicles = state.vehicles.filter { !it.archived },
                    items = snapshot.evaluation.evaluatedMaintenance,
                    settings = state.settings,
                    selectedVehicle = snapshot.filter.vehicleId,
                    onVehicleFilter = vm::setVehicleFilter,
                    currentOdometer = vm::currentOdometer,
                    autoOpenAdd = autoOpenMaintenance,
                    onConsumeAutoOpen = { autoOpenMaintenance = false },
                    autoOpenDone = autoOpenDone,
                    onConsumeAutoDone = { autoOpenDone = null },
                    servicePlans = snapshot.evaluation.servicePlanByVehicle,
                    schedules = state.maintenanceSchedules,
                    onSaveSchedule = vm::saveMaintenanceSchedule,
                    onDeleteSchedule = vm::deleteMaintenanceSchedule,
                    onSave = vm::saveMaintenance,
                    onDelete = vm::deleteMaintenance,
                    onReportProblem = { openFeedbackDetail("bug", "Maintenance") },
                )
            }
            composable("more") {
                val referenceVersion by vm.referenceDatabaseVersion.collectAsStateWithLifecycle()
                MoreScreen(
                    prefs = prefs,
                    sampleTotal = sampleTotal,
                    referenceDatabaseVersion = referenceVersion,
                    onRefreshReferenceData = { vm.refreshReferenceData(manual = true) },
                    onCalibration = { openDetail("calibration") },
                    onSettings = { openDetail("settings") },
                    onData = { openDetail("data") },
                    onGuide = { openDetail("guide") },
                    onGettingStarted = vm::replayOnboarding,
                    onVerification = { openDetail("verification") },
                    onFeedback = { openDetail("feedback") },
                    onAbout = { openDetail("about") },
                    onAnalysis = { openDetail("analysis") },
                    onTripPlan = { openDetail("trip") },
                )
            }
            composable("calibration") {
                CalibrationScreen(
                    vehicles = state.vehicles.filter { !it.archived },
                    calibration = state.calibration,
                    evaluation = snapshot.evaluation,
                    selectedVehicle = snapshot.filter.vehicleId,
                    onSelectVehicle = vm::setVehicleFilter,
                    onSave = vm::saveCalibration,
                    onDelete = vm::deleteCalibration,
                    onApplyTemplate = vm::applyCalibrationTemplate,
                    onImportCurve = vm::importCalibrationCurve,
                    onClearCurve = vm::clearCalibrationCurve,
                    onBack = { navController.popBackStack() },
                    vm = vm,
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = state.settings,
                    prices = state.priceHistory,
                    vehicles = state.vehicles,
                    prefs = prefs,
                    onSaveSettings = vm::saveSettings,
                    onSavePrice = vm::savePrice,
                    onDeletePrice = vm::deletePrice,
                    onTheme = vm::setThemeMode,
                    onNotifications = vm::setNotificationsEnabled,
                    onReplayOnboarding = vm::replayOnboarding,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("data") {
                DataManagementScreen(
                    vm = vm,
                    sampleUsage = state.usageEntries.count { it.isSample },
                    sampleMaintenance = state.maintenanceEntries.count { it.isSample },
                    sampleCalibration = state.calibration.count { it.isSample },
                    vehicleCount = state.vehicles.size,
                    usageCount = state.usageEntries.size,
                    onBack = { navController.popBackStack() },
                    onReportProblem = { openFeedbackDetail("bug", "Data management · import error") },
                )
            }
            composable("guide") {
                UserGuideScreen(onBack = { navController.popBackStack() })
            }
            composable("verification") {
                val results by vm.verification.collectAsStateWithLifecycle()
                VerificationScreen(
                    results = results,
                    onRun = vm::runVerification,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("feedback") {
                FeedbackHubScreen(
                    onBack = { navController.popBackStack() },
                    onBugReport = { openFeedbackDetail("bug", "Feedback & Support") },
                    onFeatureRequest = { openFeedbackDetail("feature", "Feedback & Support") },
                    onGeneralFeedback = { openFeedbackDetail("general", "Feedback & Support") },
                    onEmailFeedback = { openDetail("feedback/email") },
                    onSupport = { openDetail("support") },
                )
            }
            composable("feedback/email") {
                EmailFeedbackScreen(
                    origin = "Feedback & Support",
                    onBack = { navController.popBackStack() },
                )
            }
            composable("about") {
                val updateState by vm.appUpdateState.collectAsStateWithLifecycle()
                AboutScreen(
                    onBack = { navController.popBackStack() },
                    updateState = updateState,
                    onCheckUpdate = { vm.checkForAppUpdate(manual = true) },
                )
            }
            composable("trip") {
                TripPlanScreen(
                    state = state,
                    evaluation = snapshot.evaluation,
                    onBack = { navController.popBackStack() },
                )
            }
            composable("support") {
                SupportFleetPulseScreen(onBack = { navController.popBackStack() })
            }
            composable(
                route = "feedback/bug?origin={origin}",
                arguments = listOf(navArgument("origin") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                BugReportScreen(
                    origin = entry.arguments?.getString("origin").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "feedback/feature?origin={origin}",
                arguments = listOf(navArgument("origin") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                FeatureRequestScreen(
                    origin = entry.arguments?.getString("origin").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "feedback/general?origin={origin}",
                arguments = listOf(navArgument("origin") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                GeneralFeedbackScreen(
                    origin = entry.arguments?.getString("origin").orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = "entry?mode={mode}&vehicleId={vehicleId}&entryId={entryId}",
                arguments = listOf(
                    navArgument("mode") { type = NavType.StringType; defaultValue = "quick" },
                    navArgument("vehicleId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("entryId") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val mode = entry.arguments?.getString("mode").orEmpty().ifBlank { "quick" }
                val vehicleId = entry.arguments?.getString("vehicleId").orEmpty().ifBlank { null }
                val entryId = entry.arguments?.getString("entryId").orEmpty().ifBlank { null }
                QuickEntryScreen(
                    state = state,
                    mode = mode,
                    presetVehicleId = vehicleId,
                    editEntryId = entryId,
                    lastVehicleId = prefs.lastVehicleId,
                    filterVehicleId = prefs.filterVehicleId,
                    vm = vm,
                    onDone = { navController.popBackStack() },
                    onAddVehicle = { vm.setCreating(true) },
                    onReportProblem = {
                        val label = when (mode) {
                            "ev_charge" -> "EV charge"
                            "petrol_fill" -> "Petrol refill"
                            "ride_only" -> "Ride only"
                            else -> "Quick entry"
                        }
                        openFeedbackDetail("bug", "Usage entry · $label")
                    },
                    onOpenCalibration = { openDetail("calibration") },
                    onOpenSettings = { openDetail("settings") },
                )
            }
        }
    }

    if (showQuickSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.quick_entry_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.quick_entry_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))

                if (activeVehicles.isEmpty()) {
                    QuickActionRow(
                        icon = Icons.Default.DirectionsBike,
                        tint = FleetBlue,
                        title = stringResource(R.string.quick_entry_add_vehicle),
                        subtitle = stringResource(R.string.quick_entry_add_vehicle_subtitle),
                        onClick = {
                            showQuickSheet = false
                            vm.setCreating(true)
                        },
                    )
                } else {
                    QuickActionRow(
                        icon = Icons.Default.Bolt,
                        tint = FleetBlue,
                        title = "EV charge",
                        subtitle = if (hasElectricVehicle) {
                            "Battery voltage or metered kWh"
                        } else {
                            stringResource(R.string.quick_entry_no_ev)
                        },
                        enabled = hasElectricVehicle,
                        onClick = {
                            showQuickSheet = false
                            openEntry("ev_charge")
                        },
                    )
                    QuickActionRow(
                        icon = Icons.Default.LocalGasStation,
                        tint = FleetOrange,
                        title = "Fuel refill",
                        subtitle = if (hasFuelVehicle) {
                            "Litres, price and full-tank flag"
                        } else {
                            stringResource(R.string.quick_entry_no_fuel)
                        },
                        enabled = hasFuelVehicle,
                        onClick = {
                            showQuickSheet = false
                            openEntry("petrol_fill")
                        },
                    )
                    QuickActionRow(
                        icon = Icons.Default.Speed,
                        tint = FleetGreen,
                        title = "Odometer / ride only",
                        subtitle = "Distance without a fill",
                        onClick = {
                            showQuickSheet = false
                            openEntry("ride_only")
                        },
                    )
                    QuickActionRow(
                        icon = Icons.Default.Build,
                        tint = FleetViolet,
                        title = "Maintenance record",
                        subtitle = "Service, repair or part replacement",
                        onClick = {
                            showQuickSheet = false
                            vm.setLastEntryMode("maintenance")
                            autoOpenMaintenance = true
                            navigateTopLevel("maintenance")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(42.dp)
                .background(tint.copy(alpha = if (enabled) 0.13f else 0.06f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                tint = tint.copy(alpha = if (enabled) 1f else 0.4f),
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (enabled) {
            Icon(
                Icons.Default.ChevronRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * The quick-entry action opens the last-used form on tap. A long-press (and
 * the chevron affordance) opens the four-entry sheet.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickEntryAction(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(56.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = "Show all entry types",
            ),
        shape = RoundedCornerShape(FleetRadius.action),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shadowElevation = 6.dp,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = stringResource(R.string.quick_entry_action_description),
                    modifier = Modifier.size(24.dp),
                )
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
