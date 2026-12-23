package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.AuthScreen
import com.example.auth.configureAppCheck
import com.example.auth.signOut
import com.example.data.TradeRepository
import com.example.model.RiskStrategy
import com.example.model.TradeEntry
import com.example.model.UiState
import com.example.ui.screens.JournalDashboardScreen
import com.example.ui.screens.LogTradeScreen
import com.example.ui.screens.RiskCalculatorScreen
import com.example.ui.screens.RulesStrategyScreen
import com.example.ui.screens.TradeDetailScreen
import com.example.ui.theme.LocalTradeGuardColors
import com.example.ui.theme.TradeGuardTheme
import com.example.viewmodel.TradeGuardViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val JOURNAL = "journal"
    const val RULES = "rules"
    const val CALCULATOR = "calculator"
    const val LOG_TRADE = "log_trade"
    const val TRADE_DETAIL = "trade_detail/{tradeId}"
    fun tradeDetail(tradeId: String) = "trade_detail/$tradeId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            TradeGuardTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            TradeGuardMainShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: user.email ?: "Trader"
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TradeGuardMainShell(
    currentUserId: String,
    userDisplayName: String
) {
    val viewModel: TradeGuardViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TradeGuardViewModel(TradeRepository(db), currentUserId)
            }
        }
    )

    val strategyState by viewModel.strategyState.collectAsStateWithLifecycle()
    val rulesState by viewModel.rulesState.collectAsStateWithLifecycle()
    val tradesState by viewModel.tradesState.collectAsStateWithLifecycle()
    val analytics by viewModel.analytics.collectAsStateWithLifecycle()
    val aiAuditState by viewModel.aiAuditState.collectAsStateWithLifecycle()

    val strategy = (strategyState as? UiState.Success)?.data ?: RiskStrategy(userId = currentUserId)
    val rules = (rulesState as? UiState.Success)?.data ?: emptyList()
    val trades = (tradesState as? UiState.Success)?.data ?: emptyList()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = remember {
        listOf(
            NavTab(Routes.JOURNAL, "Journal", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavTab(Routes.RULES, "Rules", Icons.Filled.Checklist, Icons.Outlined.Checklist),
            NavTab(Routes.CALCULATOR, "Risk Calc", Icons.Filled.Calculate, Icons.Outlined.Calculate)
        )
    }

    val isTopLevelRoute = currentRoute in setOf(Routes.JOURNAL, Routes.RULES, Routes.CALCULATOR)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showAccountMenu by remember { mutableStateOf(false) }
    val tradeColors = LocalTradeGuardColors.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isTopLevelRoute) {
                    Column {
                        TopAppBar(
                            title = {
                                Text(
                                    text = when (currentRoute) {
                                        Routes.RULES -> "Rules & Strategy"
                                        Routes.CALCULATOR -> "Position Calculator"
                                        else -> stringResource(R.string.app_name)
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_launcher_art),
                                    contentDescription = stringResource(R.string.app_name),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .padding(start = 14.dp, end = 6.dp)
                                        .size(28.dp)
                                )
                            },
                            actions = {
                                Box {
                                    IconButton(
                                        onClick = { showAccountMenu = true },
                                        modifier = Modifier.testTag("account_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = "Account menu"
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showAccountMenu,
                                        onDismissRequest = { showAccountMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Signed in as $userDisplayName") },
                                            onClick = { showAccountMenu = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.sign_out)) },
                                            leadingIcon = {
                                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                            },
                                            onClick = {
                                                showAccountMenu = false
                                                signOut(credentialManager, scope)
                                            }
                                        )
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == Routes.JOURNAL) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            viewModel.clearAiAudit()
                            navController.navigate(Routes.LOG_TRADE)
                        },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.log_trade)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_log_trade")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevelRoute && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.JOURNAL,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.JOURNAL) {
                        JournalDashboardScreen(
                            strategyState = strategyState,
                            tradesState = tradesState,
                            analytics = analytics,
                            activeRulesCount = rules.count { it.active },
                            onOpenLogTrade = {
                                viewModel.clearAiAudit()
                                navController.navigate(Routes.LOG_TRADE)
                            },
                            onOpenRules = {
                                navController.navigate(Routes.RULES) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onSelectTrade = { tradeId ->
                                navController.navigate(Routes.tradeDetail(tradeId))
                            }
                        )
                    }

                    composable(Routes.RULES) {
                        RulesStrategyScreen(
                            strategyState = strategyState,
                            rulesState = rulesState,
                            onSaveStrategy = { viewModel.saveStrategy(it) },
                            onAddRule = { title, cat -> viewModel.addRule(title, cat) },
                            onUpdateRule = { id, title, cat -> viewModel.updateRule(id, title, cat) },
                            onToggleRule = { id, active -> viewModel.toggleRuleActive(id, active) },
                            onDeleteRule = { id -> viewModel.deleteRule(id) },
                            onSeedStarterRules = { viewModel.seedStarterRules() }
                        )
                    }

                    composable(Routes.CALCULATOR) {
                        RiskCalculatorScreen(strategy = strategy)
                    }

                    composable(Routes.LOG_TRADE) {
                        LogTradeScreen(
                            strategy = strategy,
                            rules = rules,
                            todayTradeCount = analytics.todayTradeCount,
                            todayLossPercent = analytics.todayLossPercent,
                            aiAuditState = aiAuditState,
                            onAnalyzeScreenshot = { localPath ->
                                viewModel.analyzeTradeScreenshot(
                                    localPath = localPath,
                                    rules = rules,
                                    strategy = strategy,
                                    todayTradeCount = analytics.todayTradeCount,
                                    todayLossPercent = analytics.todayLossPercent
                                )
                            },
                            onClearAiAudit = { viewModel.clearAiAudit() },
                            onNavigateBack = {
                                viewModel.clearAiAudit()
                                navController.popBackStack()
                            },
                            onOpenRules = {
                                viewModel.clearAiAudit()
                                navController.navigate(Routes.RULES) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onSaveTrade = { trade: TradeEntry, cb: (Boolean) -> Unit ->
                                viewModel.logTrade(trade) { ok ->
                                    if (ok) viewModel.clearAiAudit()
                                    cb(ok)
                                }
                            }
                        )
                    }

                    composable(
                        route = Routes.TRADE_DETAIL,
                        arguments = listOf(navArgument("tradeId") { type = NavType.StringType })
                    ) { entry ->
                        val tradeId = entry.arguments?.getString("tradeId") ?: ""
                        val trade = trades.firstOrNull { it.id == tradeId }
                        TradeDetailScreen(
                            trade = trade,
                            currencySymbol = strategy.currencySymbol,
                            onNavigateBack = { navController.popBackStack() },
                            onUpdateOutcome = { id, exit, pnl, out, refl ->
                                viewModel.updateTradeOutcome(id, exit, pnl, out, refl)
                            },
                            onDeleteTrade = { id -> viewModel.deleteTrade(id) }
                        )
                    }
                }
            }
        }
    }
}
