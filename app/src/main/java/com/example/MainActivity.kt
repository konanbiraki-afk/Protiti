package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import com.example.ui.icons.AppIcons
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AuthManager
import com.example.data.AuthManager.authStateFlow
import com.example.data.SettingsDataStore
import com.example.data.UserProgressRepository
import com.example.model.UserSettings
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JsonTemplatesScreen
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.RevisionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.StudySessionScreen
import com.example.ui.theme.LexiQuestTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val icon: ImageVector,
  val testTag: String,
)

private val mainTabs =
  listOf(
    NavTab("home", R.string.nav_home, Icons.Rounded.Home, "nav_home"),
    NavTab("learn", R.string.nav_learn, AppIcons.MenuBook, "nav_learn"),
    NavTab("revision", R.string.nav_revision, AppIcons.Replay, "nav_revision"),
    NavTab("statistics", R.string.nav_statistics, AppIcons.BarChart, "nav_statistics"),
    NavTab("settings", R.string.nav_settings, Icons.Rounded.Settings, "nav_settings"),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    ReminderScheduler.ensureChannels(this)
    setContent { AppNavigation() }
  }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
  val context = LocalContext.current
  val localSettingsStore = remember(context) { SettingsDataStore(context.applicationContext) }
  val localSettings by
    localSettingsStore.localSettings.collectAsStateWithLifecycle(initialValue = UserSettings())
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    LexiQuestTheme(
      themeId = localSettings.resolvedTheme(),
      fontSizeScale = localSettings.resolvedFontScale(),
    ) {
      AuthScreen(onAuthSuccess = {})
    }
  } else {
    key(user.uid) {
      val viewModel: MainViewModel =
        viewModel(
          key = user.uid,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                  repository = UserProgressRepository(db),
                  settingsStore = SettingsDataStore(app.applicationContext),
                  currentUserId = user.uid,
                  userDisplayName = user.displayName ?: "Protiti Learner",
                  userEmail = user.email,
                  appContext = app.applicationContext,
                )
              }
            },
        )
      AuthenticatedAppShell(
        displayName = user.displayName ?: "Protiti Learner",
        email = user.email,
        viewModel = viewModel,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
  displayName: String,
  email: String?,
  viewModel: MainViewModel,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val settings by viewModel.settingsState.collectAsStateWithLifecycle()
  val catalogState by viewModel.catalogState.collectAsStateWithLifecycle()
  val selectedSectionId by viewModel.selectedSectionId.collectAsStateWithLifecycle()
  val templates by viewModel.templatesState.collectAsStateWithLifecycle()
  val progressMap by viewModel.progressState.collectAsStateWithLifecycle()
  val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
  val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(statusBanner) {
    val msg = statusBanner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissBanner()
    }
  }

  LexiQuestTheme(
    themeId = settings.resolvedTheme(),
    fontSizeScale = settings.resolvedFontScale(),
  ) {
    val session = activeSession
    if (session != null) {
      StudySessionScreen(
        session = session,
        progressMap = progressMap,
        preferTypingRecall = settings.preferTypingRecall,
        hapticsEnabled = settings.autoPlayHaptics,
        onClose = viewModel::closeSession,
        onRevealFlashcard = viewModel::revealFlashcard,
        onSelectMcq = viewModel::selectMcqOption,
        onAdvanceFromMcq = viewModel::advanceFromMcq,
        onTypedInputChange = viewModel::updateTypedRecallInput,
        onCheckReverseRecall = viewModel::checkReverseRecall,
        onMatchingTileClick = viewModel::onMatchingTileClicked,
        onRecordRecallAndAdvance = viewModel::recordRecallOutcomeAndAdvance,
      )
      return@LexiQuestTheme
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val catalog = (catalogState as? UiState.Success)?.data
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    fun navigateTab(route: String) {
      navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
      }
    }

    val activeSectionTitle =
      catalog?.sections?.firstOrNull { it.id == selectedSectionId }?.shortTitle ?: "Study Materials"

    val topBarTitle =
      when (currentRoute) {
        "home" -> stringResource(R.string.app_name)
        "learn" -> activeSectionTitle
        "revision" -> stringResource(R.string.nav_revision)
        "statistics" -> stringResource(R.string.nav_statistics)
        "settings" -> stringResource(R.string.nav_settings)
        "json_import" -> "JSON Templates & Import"
        else -> stringResource(R.string.app_name)
      }

    ModalNavigationDrawer(
      drawerState = drawerState,
      drawerContent = {
        ModalDrawerSheet(
          drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
          ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = "Study Materials",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            catalog?.sections?.forEach { sec ->
              val isSelected = currentRoute == "learn" && sec.id == selectedSectionId
              NavigationDrawerItem(
                label = {
                  Text(
                    text = sec.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                badge = {
                  val mcqLabel = if (sec.mcqItems.isNotEmpty()) "${sec.mcqItems.size} MCQ" else "MCQ"
                  Text(
                    text = "${sec.studyItems.size} · $mcqLabel",
                    style = MaterialTheme.typography.labelSmall,
                  )
                },
                icon = {
                  Icon(AppIcons.MenuBook, contentDescription = null)
                },
                selected = isSelected,
                onClick = {
                  viewModel.selectSection(sec.id)
                  scope.launch { drawerState.close() }
                  navigateTab("learn")
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp).testTag("drawer_section_${sec.id}"),
              )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            NavigationDrawerItem(
              label = { Text("JSON Templates & Import") },
              badge = {
                val packCount = catalog?.importedPacks?.size ?: 0
                if (packCount > 0) {
                  Text("$packCount", style = MaterialTheme.typography.labelSmall)
                }
              },
              icon = { Icon(AppIcons.DataObject, contentDescription = null) },
              selected = currentRoute == "json_import",
              onClick = {
                scope.launch { drawerState.close() }
                navController.navigate("json_import") {
                  launchSingleTop = true
                }
              },
              modifier = Modifier.padding(horizontal = 12.dp).testTag("drawer_json_import"),
            )
            Spacer(Modifier.height(16.dp))
          }
        }
      },
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 700.dp

        Scaffold(
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          topBar = {
            TopAppBar(
              colors =
                TopAppBarDefaults.topAppBarColors(
                  containerColor = MaterialTheme.colorScheme.background,
                  titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
              navigationIcon = {
                IconButton(
                  onClick = { scope.launch { drawerState.open() } },
                  modifier = Modifier.size(48.dp).testTag("hamburger_menu_button"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Open study materials menu",
                  )
                }
              },
              title = {
                Text(
                  text = topBarTitle,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              actions = {
                IconButton(
                  onClick = {
                    navController.navigate("json_import") { launchSingleTop = true }
                  },
                  modifier = Modifier.size(48.dp).testTag("topbar_json_button"),
                ) {
                  Icon(
                    imageVector = AppIcons.DataObject,
                    contentDescription = "JSON templates and import",
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              },
            )
          },
          bottomBar = {
            if (!useNavRail && currentRoute != "json_import") {
              NavigationBar {
                mainTabs.forEach { tab ->
                  NavigationBarItem(
                    selected = currentRoute == tab.route,
                    onClick = { navigateTab(tab.route) },
                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }
          },
        ) { innerPadding ->
          Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (useNavRail) {
              NavigationRail {
                mainTabs.forEach { tab ->
                  NavigationRailItem(
                    selected = currentRoute == tab.route,
                    onClick = { navigateTab(tab.route) },
                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
              NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                  HomeScreen(
                    displayName = displayName,
                    metrics = metrics,
                    onStartMode = { mode, secId ->
                      viewModel.startSectionSession(sectionId = secId, mode = mode)
                    },
                    onNavigateToLearn = { navigateTab("learn") },
                  )
                }
                composable("learn") {
                  LearnScreen(
                    catalog = catalog,
                    selectedSectionId = selectedSectionId,
                    categoryPerformance = metrics?.categoryPerformance.orEmpty(),
                    progressMap = progressMap,
                    onSelectSection = viewModel::selectSection,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onOpenJsonManager = {
                      navController.navigate("json_import") { launchSingleTop = true }
                    },
                    onStartSectionSession = { secId, mode, size, skipDups ->
                      viewModel.startSectionSession(
                        sectionId = secId,
                        mode = mode,
                        sessionSize = size,
                        skipDuplicates = skipDups,
                      )
                    },
                  )
                }
                composable("revision") {
                  RevisionScreen(
                    catalog = catalog,
                    progressMap = progressMap,
                    onStartDailyRevision = {
                      viewModel.startSectionSession(
                        sectionId = null,
                        mode = com.example.model.StudyMode.DAILY_REVISION,
                      )
                    },
                    onStartMistakeRevision = {
                      viewModel.startSectionSession(
                        sectionId = null,
                        mode = com.example.model.StudyMode.MISTAKE_REVISION,
                      )
                    },
                  )
                }
                composable("statistics") {
                  StatisticsScreen(metrics = metrics)
                }
                composable("settings") {
                  SettingsScreen(
                    displayName = displayName,
                    email = email,
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings,
                    onSendTestReminder = viewModel::sendTestReminderNotification,
                    onSignOut = { AuthManager.signOut(credentialManager, scope) },
                  )
                }
                composable("json_import") {
                  JsonTemplatesScreen(
                    templates = templates,
                    importedPacks = catalog?.importedPacks.orEmpty(),
                    onImportJson = viewModel::importJsonDatabase,
                    onSaveTemplate = viewModel::saveCustomTemplate,
                    onRemovePack = viewModel::removeImportedPack,
                    onShowMessage = viewModel::showBanner,
                    onBack = { navController.popBackStack() },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
