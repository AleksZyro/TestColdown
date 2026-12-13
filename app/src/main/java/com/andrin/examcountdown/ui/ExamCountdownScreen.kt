package com.andrin.examcountdown.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocationOn
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import com.andrin.examcountdown.ui.AppFilterChip as FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.andrin.examcountdown.BuildConfig
import com.andrin.examcountdown.data.CollisionRuleSettings
import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.data.SyncStatus
import com.andrin.examcountdown.data.SyncDiagnostics
import com.andrin.examcountdown.data.BackupCrypto
import com.andrin.examcountdown.data.PreparedBackupRestore
import com.andrin.examcountdown.data.readBackupDocument
import com.andrin.examcountdown.data.writeDocumentData
import com.andrin.examcountdown.data.writeDocumentText
import com.andrin.examcountdown.data.previewStudyCalendar
import com.andrin.examcountdown.domain.usecase.PlanStudySessionsUseCase
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.isManual
import com.andrin.examcountdown.reminder.normalizedReminderLeadTimes
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.TimetableChangeEntry
import com.andrin.examcountdown.model.TimetableChangeType
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.ui.tabs.AgendaTabContent
import com.andrin.examcountdown.ui.tabs.ExamsTabContent
import com.andrin.examcountdown.ui.tabs.SavedExamNotice
import com.andrin.examcountdown.ui.tabs.GradesTabContent
import com.andrin.examcountdown.ui.tabs.TimetableTabContent
import com.andrin.examcountdown.ui.tabs.events.AgendaTabEvent
import com.andrin.examcountdown.ui.tabs.events.ExamsTabEvent
import com.andrin.examcountdown.ui.tabs.events.TimetableTabEvent
import com.andrin.examcountdown.util.CollisionRules
import com.andrin.examcountdown.util.formatCountdown
import com.andrin.examcountdown.util.formatCompactDay
import com.andrin.examcountdown.util.formatDayHeader
import com.andrin.examcountdown.util.formatExamDate
import com.andrin.examcountdown.util.formatExamDateShort
import com.andrin.examcountdown.util.formatReminderDateTime
import com.andrin.examcountdown.util.formatReminderLeadTime
import com.andrin.examcountdown.util.formatSyncDateTime
import com.andrin.examcountdown.util.formatTimeRange
import java.net.URI
import java.security.KeyStore
import java.time.LocalTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.format.DateTimeFormatter
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private data class StudyWeekdayOption(
    val dayOfWeek: DayOfWeek,
    val shortLabel: String
)

private fun studyWeekdayOptions(): List<StudyWeekdayOption> = listOf(
    StudyWeekdayOption(DayOfWeek.MONDAY, "Mo"),
    StudyWeekdayOption(DayOfWeek.TUESDAY, "Di"),
    StudyWeekdayOption(DayOfWeek.WEDNESDAY, "Mi"),
    StudyWeekdayOption(DayOfWeek.THURSDAY, "Do"),
    StudyWeekdayOption(DayOfWeek.FRIDAY, "Fr"),
    StudyWeekdayOption(DayOfWeek.SATURDAY, "Sa"),
    StudyWeekdayOption(DayOfWeek.SUNDAY, "So")
)

private const val APP_LOCK_MIN_PIN_DIGITS = 4
private const val APP_LOCK_MAX_PIN_DIGITS = 10
private const val BIOMETRIC_KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val BIOMETRIC_KEY_ALIAS = "examcountdown.app.lock.biometric"
private const val BIOMETRIC_CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
private val BIOMETRIC_UNLOCK_CHALLENGE = "examcountdown-unlock".toByteArray(Charsets.UTF_8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamCountdownScreen(
    initialTab: HomeTab = HomeTab.EXAMS,
    viewModel: ExamViewModel = viewModel()
) {
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val lessons by viewModel.lessons.collectAsStateWithLifecycle()
    val savedIcalUrls by viewModel.savedIcalUrls.collectAsStateWithLifecycle()
    val secureIcalStoreError by viewModel.secureIcalStoreError.collectAsStateWithLifecycle()
    val importEventsEnabled by viewModel.importEventsEnabled.collectAsStateWithLifecycle()
    val onboardingDone by viewModel.onboardingDone.collectAsStateWithLifecycle()
    val onboardingPromptSeen by viewModel.onboardingPromptSeen.collectAsStateWithLifecycle()
    val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val quietHours by viewModel.quietHours.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val syncDiagnostics by viewModel.syncDiagnostics.collectAsStateWithLifecycle()
    val syncIntervalMinutes by viewModel.syncIntervalMinutes.collectAsStateWithLifecycle()
    val showSyncStatusStrip by viewModel.showSyncStatusStrip.collectAsStateWithLifecycle()
    val showTimetableTab by viewModel.showTimetableTab.collectAsStateWithLifecycle()
    val showAgendaTab by viewModel.showAgendaTab.collectAsStateWithLifecycle()
    val showExamCollisionBadges by viewModel.showExamCollisionBadges.collectAsStateWithLifecycle()
    val collisionRuleSettings by viewModel.collisionRuleSettings.collectAsStateWithLifecycle()
    val accessibilityModeEnabled by viewModel.accessibilityModeEnabled.collectAsStateWithLifecycle()
    val simpleModeEnabled by viewModel.simpleModeEnabled.collectAsStateWithLifecycle()
    val lastSeenVersion by viewModel.lastSeenVersion.collectAsStateWithLifecycle()
    val showSetupGuideCard by viewModel.showSetupGuideCard.collectAsStateWithLifecycle()
    val appLockSetting by viewModel.appLockEnabled.collectAsStateWithLifecycle()
    val appLockEnabled = appLockSetting ?: return
    val appLockGraceMillis by viewModel.appLockGraceMillis.collectAsStateWithLifecycle()
    val appLockBiometricEnabled by viewModel.appLockBiometricEnabled.collectAsStateWithLifecycle()
    val screenshotProtectionEnabled by viewModel.screenshotProtectionEnabled.collectAsStateWithLifecycle()
    val examsTabUiState by viewModel.examsTabUiState.collectAsStateWithLifecycle()
    val timetableTabUiState by viewModel.timetableTabUiState.collectAsStateWithLifecycle()
    val agendaTabUiState by viewModel.agendaTabUiState.collectAsStateWithLifecycle()
    val gradesTabUiState by viewModel.gradesTabUiState.collectAsStateWithLifecycle()
    val isDarkMode = isAppDarkTheme()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var savedExamNoticeId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingExamId by rememberSaveable { mutableStateOf<String?>(null) }
    var showIcalDialog by rememberSaveable { mutableStateOf(false) }
    var showOnboardingDialog by rememberSaveable { mutableStateOf(false) }
    var showReminderSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showSyncSettingsDialog by rememberSaveable { mutableStateOf(false) }
    var showPersonalizationDialog by rememberSaveable { mutableStateOf(false) }
    var showAppLockDialog by rememberSaveable { mutableStateOf(false) }
    var showHelpDialog by rememberSaveable { mutableStateOf(false) }
    var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }
    var informationPage by rememberSaveable { mutableStateOf<AppInformationPage?>(null) }
    var showBackupExportDialog by rememberSaveable { mutableStateOf(false) }
    var showBackupImportDialog by remember { mutableStateOf(false) }
    var showSyncDiagnosticsDialog by rememberSaveable { mutableStateOf(false) }
    var showChangelogDialog by rememberSaveable { mutableStateOf(false) }
    var showFullChangelogDialog by rememberSaveable { mutableStateOf(false) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var studyPlanExam by remember { mutableStateOf<Exam?>(null) }
    var studyPlanExamPresentation by remember { mutableStateOf<ExamPresentation?>(null) }
    var iCalUrlPrimary by rememberSaveable { mutableStateOf("") }
    var iCalUrlSecondary by rememberSaveable { mutableStateOf("") }
    var importEventsToggle by rememberSaveable { mutableStateOf(false) }
    var onboardingUrlPrimary by rememberSaveable { mutableStateOf("") }
    var onboardingUrlSecondary by rememberSaveable { mutableStateOf("") }
    var onboardingImportEvents by rememberSaveable { mutableStateOf(false) }
    var onboardingTestedOk by rememberSaveable { mutableStateOf(false) }
    var onboardingInfoMessage by rememberSaveable { mutableStateOf("") }
    var isSyncingIcal by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    var lastContentTab by rememberSaveable { mutableStateOf(HomeTab.EXAMS) }
    val appLockSession: AppLockLifecycle = viewModel()
    var appLockInitialized by appLockSession::isInitialized
    var isAppUnlocked by appLockSession::isUnlocked
    var biometricAutoPromptConsumed by remember { mutableStateOf(false) }
    var biometricUnlockError by remember { mutableStateOf<String?>(null) }
    var pendingNotificationAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hostActivity = remember(context) { context as? FragmentActivity }
    val biometricAvailable = remember(context) { isBiometricUnlockAvailable(context) }
    var pendingBackupImportRaw by remember { mutableStateOf<String?>(null) }
    var pendingBackupRestore by remember { mutableStateOf<PreparedBackupRestore?>(null) }
    var backupRestoreInProgress by remember { mutableStateOf(false) }
    var backupPreviewInProgress by remember { mutableStateOf(false) }
    var backupPasswordError by remember { mutableStateOf<String?>(null) }
    var backupImportJob by remember { mutableStateOf<Job?>(null) }
    var pendingCsvExport by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingPdfExport by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var backupExportPassword by remember { mutableStateOf("") }
    var backupExportAllowUnencrypted by rememberSaveable { mutableStateOf(false) }
    var backupExportUnencryptedWarningConfirmed by rememberSaveable { mutableStateOf(false) }
    var showBackupExportUnencryptedWarningDialog by rememberSaveable { mutableStateOf(false) }
    var backupImportPassword by remember { mutableStateOf("") }
    val hasUnseenChangelog = lastSeenVersion != BuildConfig.VERSION_NAME
    val collectIcalUrls: (String, String) -> List<String> = { primary, secondary ->
        listOf(primary, secondary)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(2)
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingNotificationAction
        pendingNotificationAction = null
        if (granted) {
            action?.invoke()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Benachrichtigungen sind deaktiviert. Du kannst sie später in den App-Einstellungen erlauben."
                )
            }
        }
    }
    val requestNotificationPermissionIfNeeded: (() -> Unit) -> Unit = { onGranted ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onGranted()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onGranted()
            } else {
                pendingNotificationAction = onGranted
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val triggerManualRefresh: () -> Unit = {
        isSyncingIcal = true
        viewModel.refreshFromSavedIcal { message ->
            isSyncingIcal = false
            scope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }

    LaunchedEffect(appLockEnabled) {
        if (!appLockInitialized) {
            appLockInitialized = true
            isAppUnlocked = !appLockEnabled
            biometricAutoPromptConsumed = false
            biometricUnlockError = null
            return@LaunchedEffect
        }
        if (!appLockEnabled) {
            isAppUnlocked = true
            biometricAutoPromptConsumed = false
            biometricUnlockError = null
        }
    }

    ObserveAppLockLifecycle(appLockSession, appLockGraceMillis, onLock = {
        if (appLockEnabled && appLockInitialized && isAppUnlocked) {
            isAppUnlocked = false
            biometricAutoPromptConsumed = false
            biometricUnlockError = null
        }
    })

    val onBiometricUnlockSuccess = rememberUpdatedState(newValue = {
        isAppUnlocked = true
        biometricUnlockError = null
    })
    val onBiometricUnlockFailure = rememberUpdatedState(newValue = { error: String? ->
        biometricUnlockError = error?.takeIf { it.isNotBlank() } ?: "Biometrie fehlgeschlagen."
    })

    LaunchedEffect(
        appLockInitialized,
        appLockEnabled,
        isAppUnlocked,
        appLockBiometricEnabled,
        biometricAvailable,
        biometricAutoPromptConsumed,
        hostActivity
    ) {
        if (!appLockInitialized || !appLockEnabled || isAppUnlocked) return@LaunchedEffect
        if (!appLockBiometricEnabled || !biometricAvailable) return@LaunchedEffect
        if (biometricAutoPromptConsumed) return@LaunchedEffect
        val activity = hostActivity ?: return@LaunchedEffect

        biometricAutoPromptConsumed = true
        runBiometricUnlock(
            activity = activity,
            title = "App entsperren",
            subtitle = "Mit Fingerabdruck oder Face entsperren",
            onSuccess = onBiometricUnlockSuccess.value,
            onFailure = onBiometricUnlockFailure.value
        )
    }

    LaunchedEffect(importEventsEnabled) {
        importEventsToggle = importEventsEnabled
        onboardingImportEvents = importEventsEnabled
    }

    LaunchedEffect(hostActivity, appLockEnabled, screenshotProtectionEnabled) {
        val activity = hostActivity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.setRecentsScreenshotEnabled(!appLockEnabled && !screenshotProtectionEnabled)
        }
        val protectOlderRecents = appLockEnabled && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        if (screenshotProtectionEnabled || protectOlderRecents) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val visibleTabs = remember(showTimetableTab, showAgendaTab) {
        buildList {
            add(HomeTab.EXAMS)
            if (showTimetableTab) add(HomeTab.TIMETABLE)
            if (showAgendaTab) add(HomeTab.EVENTS)
            add(HomeTab.GRADES)
            add(HomeTab.SETTINGS)
        }
    }

    LaunchedEffect(visibleTabs, selectedTab) {
        if (selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.firstOrNull() ?: HomeTab.EXAMS
        }
    }

    fun launchDocumentExport(success: String, failure: String, write: suspend () -> Unit) {
        scope.launch {
            val message = try {
                write()
                success
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val detail = error.message?.takeIf { it.isNotBlank() } ?: "Unbekannter Fehler"
                "$failure: $detail"
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    val backupViewModel: BackupDocumentViewModel = viewModel()
    val backupDocumentRequest by backupViewModel.backupDocument.request.collectAsStateWithLifecycle()
    val backupDocumentNotice by backupViewModel.backupDocument.notice.collectAsStateWithLifecycle()
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = CreateBackupDocument(),
        onResult = { uri ->
            appLockSession.documentResultReceived()
            backupViewModel.finishBackupDocument(uri)
        }
    )
    LaunchedEffect(backupDocumentRequest) {
        val request = backupDocumentRequest ?: return@LaunchedEffect
        if (backupViewModel.backupDocument.claim(request)) {
            try {
                appLockSession.launchDocument { exportBackupLauncher.launch(request) }
            } catch (error: Exception) {
                backupViewModel.backupDocumentFailed(error)
            }
        }
    }
    LaunchedEffect(backupDocumentNotice) {
        val message = backupDocumentNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        backupViewModel.backupDocument.clearNotice(message)
    }

    suspend fun showBackupPreview(raw: String, password: String? = null) {
        backupPreviewInProgress = true
        backupPasswordError = null
        try {
            val decoded = if (password == null) raw else try {
                withContext(Dispatchers.Default) { BackupCrypto.decrypt(raw, password) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                backupPasswordError = "Backup konnte nicht entschlüsselt werden. Prüfe das Passwort."
                return
            }

            pendingBackupRestore = viewModel.prepareBackupRestore(decoded)
            pendingBackupImportRaw = null
            backupImportPassword = ""
            showBackupImportDialog = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val detail = error.message?.takeIf { it.isNotBlank() } ?: "Unbekannter Fehler"
            val message = "Backup konnte nicht gelesen werden: $detail"
            if (password == null) scope.launch { snackbarHostState.showSnackbar(message) }
            else backupPasswordError = message
        } finally {
            backupPreviewInProgress = false
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        appLockSession.documentResultReceived()
        if (uri == null) return@rememberLauncherForActivityResult
        backupImportJob?.cancel()
        pendingBackupImportRaw = null
        pendingBackupRestore = null
        showBackupImportDialog = false
        backupImportPassword = ""
        backupImportJob = scope.launch {
            try {
                val raw = runInterruptible(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.reader(Charsets.UTF_8)
                        ?.use { reader -> readBackupDocument(reader) }
                        ?: error("Datei konnte nicht geöffnet werden.")
                }
                if (BackupCrypto.isEncryptedPayload(raw)) {
                    pendingBackupImportRaw = raw
                    showBackupImportDialog = true
                } else {
                    showBackupPreview(raw)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val detail = error.message?.takeIf { it.isNotBlank() } ?: "Unbekannter Fehler"
                snackbarHostState.showSnackbar("Datei konnte nicht gelesen werden: $detail")
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        appLockSession.documentResultReceived()
        val payload = pendingCsvExport ?: return@rememberLauncherForActivityResult
        pendingCsvExport = null
        if (uri == null) return@rememberLauncherForActivityResult
        launchDocumentExport("${payload.first} exportiert.", "CSV-Export fehlgeschlagen") {
            writeDocumentText({ context.contentResolver.openOutputStream(uri) }, payload.second)
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        appLockSession.documentResultReceived()
        val payload = pendingPdfExport ?: return@rememberLauncherForActivityResult
        pendingPdfExport = null
        if (uri == null) return@rememberLauncherForActivityResult
        launchDocumentExport("${payload.first} als PDF exportiert.", "PDF-Export fehlgeschlagen") {
            writeDocumentData({ context.contentResolver.openOutputStream(uri) }) { output ->
                writeSimplePdf(output, payload.first, payload.second)
            }
        }
    }

    LaunchedEffect(preferencesLoaded, onboardingDone, onboardingPromptSeen, savedIcalUrls) {
        if (!preferencesLoaded) return@LaunchedEffect

        val shouldShowOnboarding = !onboardingDone &&
            !onboardingPromptSeen &&
            savedIcalUrls.isEmpty()

        if (shouldShowOnboarding) {
            showOnboardingDialog = true
            onboardingUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
            onboardingUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
            onboardingImportEvents = importEventsEnabled
            onboardingTestedOk = false
            onboardingInfoMessage = ""
            viewModel.markOnboardingPromptSeen()
        } else {
            showOnboardingDialog = false
        }
    }

    LaunchedEffect(preferencesLoaded, lastSeenVersion) {
        if (!preferencesLoaded) return@LaunchedEffect
        if (lastSeenVersion != BuildConfig.VERSION_NAME) {
            showChangelogDialog = true
        }
    }

    LaunchedEffect(secureIcalStoreError, preferencesLoaded, appLockEnabled, isAppUnlocked) {
        val message = secureIcalStoreError ?: return@LaunchedEffect
        if (!preferencesLoaded || (appLockEnabled && !isAppUnlocked)) return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSecureIcalStoreError()
    }

    val tabStateHolder = rememberSaveableStateHolder()
    val showProtectedContent = AppLockContentGate(
        preferencesLoaded = preferencesLoaded,
        lockEnabled = appLockEnabled,
        lockInitialized = appLockInitialized,
        unlocked = isAppUnlocked
    ) {
        AppUnlockDialog(
            showBiometricButton = appLockBiometricEnabled && biometricAvailable && hostActivity != null,
            biometricError = biometricUnlockError,
            onUseBiometric = {
                val activity = hostActivity ?: return@AppUnlockDialog
                runBiometricUnlock(
                    activity = activity,
                    title = "App entsperren",
                    subtitle = "Mit Fingerabdruck oder Face entsperren",
                    onSuccess = {
                        isAppUnlocked = true
                        biometricUnlockError = null
                    },
                    onFailure = { error ->
                        biometricUnlockError = error
                    }
                )
            },
            onUnlock = { pin, onResult ->
                viewModel.verifyAppLockPin(pin) { result ->
                    if (result.success) {
                        isAppUnlocked = true
                        biometricUnlockError = null
                    }
                    onResult(result.success, result.message)
                }
            }
        )
    }
    if (!showProtectedContent) return

    if (showAddDialog) {
        AddExamDialog(
            onDismiss = { showAddDialog = false },
            onSave = { subject, title, location, examMillis, reminderAtMillis, reminderLeadTimes, studySessions, onSaved ->
                viewModel.addExam(
                    subject = subject,
                    title = title,
                    location = location,
                    startsAtMillis = examMillis,
                    reminderAtMillis = reminderAtMillis,
                    reminderLeadTimesMinutes = reminderLeadTimes,
                    studySessions = studySessions,
                    onSaved = { examId ->
                        savedExamNoticeId = examId ?: savedExamNoticeId
                        onSaved(examId != null)
                    }
                )
            }
        )
    }

    val editingExam = exams.firstOrNull { it.id == editingExamId && it.isManual }
    if (editingExam != null) {
        key(editingExam.id) {
            val original = remember { editingExam }
            AddExamDialog(
                existingExam = original,
                onDismiss = { editingExamId = null },
                onSave = { subject, title, location, examMillis, reminderAtMillis, reminderLeadTimes, _, onSaved ->
                    val updated = editedManualExam(
                        original, subject, title, location, examMillis, reminderAtMillis, reminderLeadTimes
                    )
                    viewModel.editExam(original, updated, onSaved)
                }
            )
        }
    }

    val activeStudyPlanExam = studyPlanExam
    val activeStudyPlanPresentation = studyPlanExamPresentation
    if (activeStudyPlanExam != null && activeStudyPlanPresentation != null) {
        PlanExamStudySessionsDialog(
            exam = activeStudyPlanExam,
            presentation = activeStudyPlanPresentation,
            calendarEvents = agendaTabUiState.events,
            onDismiss = {
                studyPlanExam = null
                studyPlanExamPresentation = null
            },
            onSaveSessions = { sessions, onSaved ->
                viewModel.saveStudySessions(activeStudyPlanExam.id, sessions) { added ->
                    onSaved(added != null)
                    if (added != null) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                when (added) {
                                    0 -> "Diese Lern-Sessions stehen schon im Kalender."
                                    1 -> "1 Lern-Session erstellt."
                                    else -> "$added Lern-Sessions erstellt."
                                }
                            )
                        }
                    }
                }
            }
        )
    }

    if (showIcalDialog) {
        IcalImportDialog(
            primaryUrl = iCalUrlPrimary,
            secondaryUrl = iCalUrlSecondary,
            includeEvents = importEventsToggle,
            isImporting = isSyncingIcal,
            onPrimaryUrlChange = { iCalUrlPrimary = it },
            onSecondaryUrlChange = { iCalUrlSecondary = it },
            onIncludeEventsChange = { enabled ->
                importEventsToggle = enabled
                viewModel.setImportEventsEnabled(enabled)
            },
            onDismiss = {
                if (!isSyncingIcal) showIcalDialog = false
            },
            onImport = {
                isSyncingIcal = true
                viewModel.importFromIcal(
                    urls = collectIcalUrls(iCalUrlPrimary, iCalUrlSecondary),
                    includeEvents = importEventsToggle
                ) { message ->
                    isSyncingIcal = false
                    showIcalDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar(message)
                    }
                }
            }
        )
    }

    if (showOnboardingDialog) {
        OnboardingDialog(
            primaryUrl = onboardingUrlPrimary,
            secondaryUrl = onboardingUrlSecondary,
            includeEvents = onboardingImportEvents,
            statusMessage = onboardingInfoMessage,
            isBusy = isSyncingIcal,
            canFinish = onboardingTestedOk && collectIcalUrls(onboardingUrlPrimary, onboardingUrlSecondary).isNotEmpty(),
            onPrimaryUrlChange = { newUrl ->
                onboardingUrlPrimary = newUrl
                onboardingTestedOk = false
            },
            onSecondaryUrlChange = { newUrl ->
                onboardingUrlSecondary = newUrl
                onboardingTestedOk = false
            },
            onIncludeEventsChange = { onboardingImportEvents = it },
            onTest = {
                isSyncingIcal = true
                viewModel.testIcalConnection(
                    urls = collectIcalUrls(onboardingUrlPrimary, onboardingUrlSecondary),
                    includeEvents = onboardingImportEvents
                ) { ok, message ->
                    isSyncingIcal = false
                    onboardingTestedOk = ok
                    onboardingInfoMessage = message
                }
            },
            onFinish = {
                isSyncingIcal = true
                viewModel.completeOnboarding(
                    urls = collectIcalUrls(onboardingUrlPrimary, onboardingUrlSecondary),
                    includeEvents = onboardingImportEvents
                ) { success, message ->
                    isSyncingIcal = false
                    onboardingInfoMessage = message
                    scope.launch {
                        snackbarHostState.showSnackbar(message)
                    }
                    if (success) {
                        showOnboardingDialog = false
                    }
                }
            },
            onDismiss = {
                showOnboardingDialog = false
                viewModel.dismissOnboardingPrompt()
            }
        )
    }

    if (showReminderSettingsDialog) {
        ReminderSettingsDialog(
            initialConfig = quietHours,
            syncIntervalMinutes = syncIntervalMinutes,
            onDismiss = { showReminderSettingsDialog = false },
            onSave = { config ->
                viewModel.saveQuietHours(config) { message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }
                showReminderSettingsDialog = false
            },
            onSendTestNotification = {
                requestNotificationPermissionIfNeeded {
                    viewModel.sendTestNotification { message ->
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                }
            },
            onOpenSyncSettings = {
                showReminderSettingsDialog = false
                showSyncSettingsDialog = true
            }
        )
    }

    if (showSyncSettingsDialog) {
        SyncSettingsDialog(
            initialIntervalMinutes = syncIntervalMinutes,
            onDismiss = { showSyncSettingsDialog = false },
            onSave = { minutes ->
                viewModel.saveSyncIntervalMinutes(minutes) { message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }
                showSyncSettingsDialog = false
            }
        )
    }

    val onSettingsAction: (SettingsAction) -> Unit = settingsAction@{ action ->
        when (action) {
            SettingsAction.SYNC_NOW -> {
                triggerManualRefresh()
            }
            SettingsAction.REMINDERS -> {
                showReminderSettingsDialog = true
            }
            SettingsAction.SYNC_OPTIONS -> {
                showSyncSettingsDialog = true
            }
            SettingsAction.CALENDAR -> {
                iCalUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
                iCalUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
                importEventsToggle = importEventsEnabled
                showIcalDialog = true
            }
            SettingsAction.HELP -> {
                showHelpDialog = true
            }
            SettingsAction.PRIVACY -> {
                showPrivacyDialog = true
            }
            SettingsAction.ACCESSIBILITY -> {
                informationPage = AppInformationPage.ACCESSIBILITY
            }
            SettingsAction.LICENSES -> {
                informationPage = AppInformationPage.LICENSES
            }
            SettingsAction.DIAGNOSTICS -> {
                showSyncDiagnosticsDialog = true
            }
            SettingsAction.EXPORT -> {
                showExportDialog = true
            }
            SettingsAction.CHANGELOG -> {
                viewModel.setLastSeenVersion(BuildConfig.VERSION_NAME)
                showChangelogDialog = true
            }
            SettingsAction.PERSONALIZE -> {
                showPersonalizationDialog = true
            }
            SettingsAction.WIDGETS -> {
                context.startActivity(Intent(context, com.andrin.examcountdown.widget.WidgetSettingsActivity::class.java))
            }
            SettingsAction.APP_LOCK -> {
                showAppLockDialog = true
            }
            SettingsAction.BACKUP_EXPORT -> {
                if (backupViewModel.backupDocument.isBusy) {
                    scope.launch { snackbarHostState.showSnackbar("Der Backup-Export läuft bereits.") }
                    return@settingsAction
                }
                backupExportPassword = ""
                backupExportAllowUnencrypted = false
                backupExportUnencryptedWarningConfirmed = false
                showBackupExportUnencryptedWarningDialog = false
                showBackupExportDialog = true
            }
            SettingsAction.BACKUP_IMPORT -> {
                if (backupImportJob?.isActive != true && !backupRestoreInProgress) {
                    appLockSession.launchDocument { importBackupLauncher.launch(backupImportMimeTypes()) }
                }
            }
            SettingsAction.SYNC_STATUS -> Unit // The dedicated switch handles this preference.
        }
    }

    if (showAppLockDialog) {
        AppLockSettingsDialog(
            isEnabled = appLockEnabled,
            biometricEnabled = appLockBiometricEnabled,
            graceMillis = appLockGraceMillis,
            onGraceMillisChange = viewModel::setAppLockGraceMillis,
            canUseBiometric = biometricAvailable && hostActivity != null,
            onDismiss = { showAppLockDialog = false },
            onBiometricEnabledChange = { enabled ->
                viewModel.setAppLockBiometricEnabled(enabled)
            },
            onEnable = { pin, biometricEnabled ->
                viewModel.enableAppLock(pin, biometricEnabled = biometricEnabled) { success, message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                    if (success) {
                        isAppUnlocked = true
                        biometricAutoPromptConsumed = false
                        biometricUnlockError = null
                        showAppLockDialog = false
                    }
                }
            },
            onDisable = { pin ->
                viewModel.disableAppLock(pin) { success, message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                    if (success) {
                        isAppUnlocked = true
                        biometricAutoPromptConsumed = false
                        biometricUnlockError = null
                        showAppLockDialog = false
                    }
                }
            }
        )
    }

    if (showHelpDialog) {
        HelpDialog(
            onDismiss = { showHelpDialog = false }
        )
    }

    informationPage?.let { page ->
        AppInformationDialog(page, onDismiss = { informationPage = null }, onPersonalize = {
            informationPage = null
            showPersonalizationDialog = true
        })
    }
    if (showPrivacyDialog) {
        PrivacyDialog(
            screenshotProtectionEnabled = screenshotProtectionEnabled,
            onScreenshotProtectionChange = { enabled ->
                viewModel.setScreenshotProtectionEnabled(enabled)
            },
            onDeleteAllData = {
                viewModel.clearAllLocalData { message ->
                    scope.launch { snackbarHostState.showSnackbar(message) }
                }
            },
            onDismiss = { showPrivacyDialog = false },
            onReadPolicy = {
                showPrivacyDialog = false
                informationPage = AppInformationPage.PRIVACY
            }
        )
    }

    if (showBackupExportDialog) {
        BackupExportDialog(
            title = "Backup Export",
            message = "Standard: verschlüsselt (empfohlen). Leerzeichen am Anfang und Ende zählen zum Passwort. Unverschlüsselt nur nach Bestätigung.",
            password = backupExportPassword,
            allowUnencrypted = backupExportAllowUnencrypted,
            confirmLabel = "Exportieren",
            onPasswordChange = { backupExportPassword = it },
            onAllowUnencryptedChange = {
                backupExportAllowUnencrypted = it
                if (!it) {
                    backupExportUnencryptedWarningConfirmed = false
                    showBackupExportUnencryptedWarningDialog = false
                }
            },
            onDismiss = {
                showBackupExportDialog = false
                backupExportPassword = ""
            },
            onConfirm = confirmExport@{
                val exportMode = resolveBackupExportMode(
                    userRequestedUnencrypted = backupExportAllowUnencrypted,
                    userConfirmedUnencryptedWarning = backupExportUnencryptedWarningConfirmed
                )
                if (
                    exportMode == BackupExportMode.ENCRYPTED &&
                    backupExportAllowUnencrypted &&
                    !backupExportUnencryptedWarningConfirmed
                ) {
                    showBackupExportUnencryptedWarningDialog = true
                    return@confirmExport
                }
                showBackupExportDialog = false
                val password = backupExportPassword
                backupExportPassword = ""
                backupViewModel.prepareBackupDocument(exportMode, password)
            }
        )
    }

    if (showBackupExportUnencryptedWarningDialog) {
        AlertDialog(
            onDismissRequest = { showBackupExportUnencryptedWarningDialog = false },
            title = { Text("Warnung") },
            text = {
                Text(
                    "Unverschlüsseltes Backup kann sensible Daten enthalten. " +
                        "Datei nur in vertrauenswürdiger Umgebung speichern."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        backupExportUnencryptedWarningConfirmed = true
                        showBackupExportUnencryptedWarningDialog = false
                    }
                ) {
                    Text("Trotzdem unverschlüsselt")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        backupExportAllowUnencrypted = false
                        backupExportUnencryptedWarningConfirmed = false
                        showBackupExportUnencryptedWarningDialog = false
                    }
                ) {
                    Text("Abbrechen")
                }
            }
        )
    }

    if (showBackupImportDialog) {
        BackupPasswordDialog(
            title = "Backup öffnen",
            message = "Gib das Passwort ein, um eine Vorschau der Sicherung anzuzeigen.",
            password = backupImportPassword,
            confirmLabel = "Vorschau anzeigen",
            confirmEnabled = backupImportPassword.isNotBlank() && !backupPreviewInProgress,
            errorMessage = backupPasswordError,
            onPasswordChange = {
                backupImportPassword = it
                backupPasswordError = null
            },
            onDismiss = {
                backupImportJob?.cancel()
                pendingBackupImportRaw = null
                backupImportPassword = ""
                showBackupImportDialog = false
            },
            onConfirm = {
                val raw = pendingBackupImportRaw
                val password = backupImportPassword
                if (raw != null && backupImportJob?.isActive != true) {
                    backupImportJob = scope.launch { showBackupPreview(raw, password) }
                }
            }
        )
    }

    pendingBackupRestore?.let { prepared ->
        AlertDialog(
            onDismissRequest = { pendingBackupRestore = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup prüfen")
                    Text(
                        "Vorhandene Einträge werden ersetzt.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Prüfungen: ${prepared.exams.size}")
                    Text("Lektionen: ${prepared.lessons.size}")
                    Text("Termine: ${prepared.events.size}")
                    Text("Änderungen am Stundenplan: ${prepared.changes.size}")
                    Text("Einstellungen aus der Sicherung werden übernommen.")
                }
            },
            dismissButton = { TextButton(onClick = { pendingBackupRestore = null }) { Text("Abbrechen") } },
            confirmButton = {
                TextButton(onClick = {
                    if (pendingBackupRestore === prepared && !backupRestoreInProgress) {
                        pendingBackupRestore = null
                        backupRestoreInProgress = true
                        viewModel.restoreBackup(prepared) { result ->
                            backupRestoreInProgress = false
                            val message = result.fold(
                                onSuccess = { "Backup importiert." },
                                onFailure = { error ->
                                    "Import fehlgeschlagen: ${error.message?.takeIf { it.isNotBlank() } ?: "Unbekannter Fehler"}"
                                }
                            )
                            scope.launch { snackbarHostState.showSnackbar(message) }
                        }
                    }
                }) { Text("Wiederherstellen") }
            }
        )
    }

    if (showSyncDiagnosticsDialog) {
        SyncDiagnosticsDialog(
            diagnostics = syncDiagnostics,
            syncStatus = syncStatus,
            onDismiss = { showSyncDiagnosticsDialog = false }
        )
    }

    if (showChangelogDialog) {
        ChangelogDialog(
            versionName = BuildConfig.VERSION_NAME,
            entries = changelogEntriesFor(BuildConfig.VERSION_NAME),
            onShowFullLog = {
                showChangelogDialog = false
                showFullChangelogDialog = true
            },
            onDismiss = {
                showChangelogDialog = false
                viewModel.setLastSeenVersion(BuildConfig.VERSION_NAME)
            }
        )
    }

    if (showFullChangelogDialog) {
        FullChangelogDialog(
            versions = changelogTimeline(BuildConfig.VERSION_NAME),
            onDismiss = {
                showFullChangelogDialog = false
                viewModel.setLastSeenVersion(BuildConfig.VERSION_NAME)
            }
        )
    }

    if (showExportDialog) {
        ExportDialog(
            onDismiss = { showExportDialog = false },
            onExportExamsCsv = {
                pendingCsvExport = "pruefungen" to buildExamsCsv(exams)
                appLockSession.launchDocument { exportCsvLauncher.launch("pruefungen-${System.currentTimeMillis()}.csv") }
                showExportDialog = false
            },
            onExportTimetableCsv = {
                pendingCsvExport = "stundenplan" to buildTimetableCsv(lessons)
                appLockSession.launchDocument { exportCsvLauncher.launch("stundenplan-${System.currentTimeMillis()}.csv") }
                showExportDialog = false
            },
            onExportExamsPdf = {
                pendingPdfExport = "Prüfungen" to buildExamPdfLines(exams)
                appLockSession.launchDocument { exportPdfLauncher.launch("pruefungen-${System.currentTimeMillis()}.pdf") }
                showExportDialog = false
            },
            onExportTimetablePdf = {
                pendingPdfExport = "Stundenplan" to buildTimetablePdfLines(lessons)
                appLockSession.launchDocument { exportPdfLauncher.launch("stundenplan-${System.currentTimeMillis()}.pdf") }
                showExportDialog = false
            }
        )
    }

    if (showPersonalizationDialog) {
        PersonalizationDialog(
            showTimetableTab = showTimetableTab,
            showAgendaTab = showAgendaTab,
            showExamCollisionBadges = showExamCollisionBadges,
            collisionRules = collisionRuleSettings,
            accessibilityModeEnabled = accessibilityModeEnabled,
            simpleModeEnabled = simpleModeEnabled,
            showSetupGuideCard = showSetupGuideCard,
            onDismiss = { showPersonalizationDialog = false },
            onShowTimetableTabChange = { enabled ->
                if (!enabled && !showAgendaTab) {
                    viewModel.setShowAgendaTab(true)
                }
                viewModel.setShowTimetableTab(enabled)
            },
            onShowAgendaTabChange = { enabled ->
                if (!enabled && !showTimetableTab) {
                    viewModel.setShowTimetableTab(true)
                }
                viewModel.setShowAgendaTab(enabled)
            },
            onShowExamCollisionBadgesChange = { enabled ->
                viewModel.setShowExamCollisionBadges(enabled)
            },
            onCollisionRulesChange = { rules ->
                viewModel.saveCollisionRuleSettings(rules)
            },
            onAccessibilityModeChange = { enabled ->
                viewModel.setAccessibilityModeEnabled(enabled)
            },
            onSimpleModeChange = { enabled ->
                viewModel.setSimpleModeEnabled(enabled)
            },
            onShowSetupGuideCardChange = { enabled ->
                viewModel.setShowSetupGuideCard(enabled)
            }
        )
    }

    val closeSettings = {
        selectedTab = lastContentTab.takeIf { it in visibleTabs && it != HomeTab.SETTINGS } ?: HomeTab.EXAMS
    }
    val selectTab: (HomeTab) -> Unit = { tab ->
        if (tab == HomeTab.SETTINGS && selectedTab != HomeTab.SETTINGS) lastContentTab = selectedTab
        selectedTab = tab
    }
    BackHandler(enabled = selectedTab == HomeTab.SETTINGS) { closeSettings() }

    val scheme = MaterialTheme.colorScheme
    val headerBrush = remember(scheme.background) {
        Brush.verticalGradient(listOf(scheme.background, scheme.background))
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Column {
                Surface(
                    color = Color.Transparent,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(
                        bottomStart = 0.dp,
                        bottomEnd = 0.dp
                    ),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(headerBrush)
                    ) {
                        Column {
                            TopAppBar(
                                navigationIcon = {
                                    if (selectedTab == HomeTab.SETTINGS) IconButton(onClick = closeSettings) {
                                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Zurück")
                                    }
                                },
                                title = {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        AppScreenHeading(selectedTab.title)
                                    }
                                },
                                actions = {
                                    if (selectedTab == HomeTab.EXAMS) {
                                        FilledTonalIconButton(
                                            onClick = { showAddDialog = true },
                                            colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = scheme.primaryContainer,
                                                contentColor = scheme.onPrimaryContainer
                                            )
                                        ) {
                                            Icon(Icons.Outlined.Add, contentDescription = "Neue Prüfung")
                                        }
                                    }
                                    if (selectedTab != HomeTab.GRADES && selectedTab != HomeTab.SETTINGS) {
                                        FilledTonalIconButton(
                                            enabled = !isSyncingIcal,
                                            onClick = triggerManualRefresh,
                                            colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surface.copy(
                                                    alpha = if (isDarkMode) 0.32f else 0.84f
                                                ),
                                                contentColor = MaterialTheme.colorScheme.onSurface
                                            )
                                        ) {
                                            if (isSyncingIcal) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Outlined.Refresh,
                                                    contentDescription = "Jetzt aktualisieren"
                                                )
                                            }
                                        }
                                    }

                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = Color.Transparent,
                                    scrolledContainerColor = Color.Transparent
                                )
                            )

                        }
                    }
                }
                if (showSyncStatusStrip) {
                    SyncStatusStrip(
                        syncStatus = syncStatus,
                        onRepairIcalLink = {
                            iCalUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
                            iCalUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
                            importEventsToggle = importEventsEnabled
                            showIcalDialog = true
                        }
                    )
                }
            }
        },
        bottomBar = {
            HomeNavigationBar(
                visibleTabs = visibleTabs,
                selectedTab = selectedTab,
                onTabSelected = selectTab
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scheme.background)
                .padding(paddingValues)
        ) {
            tabStateHolder.SaveableStateProvider(selectedTab.route) {
                when (selectedTab) {
                    HomeTab.EXAMS -> ExamsTabContent(
                        state = examsTabUiState,
                        savedExamNotice = savedExamNoticeId?.let { examId ->
                            SavedExamNotice(examId) { hidden, reveal ->
                                if (hidden && snackbarHostState.showSnackbar(
                                        message = "Prüfung gespeichert. Aktive Filter blenden sie aus.",
                                        actionLabel = "Einblenden",
                                        duration = SnackbarDuration.Long
                                    ) == SnackbarResult.ActionPerformed
                                ) {
                                    reveal()
                                }
                                if (savedExamNoticeId == examId) savedExamNoticeId = null
                            }
                        },
                        onEvent = { event ->
                            when (event) {
                                ExamsTabEvent.OpenIcalImport -> {
                                    iCalUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
                                    iCalUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
                                    importEventsToggle = importEventsEnabled
                                    showIcalDialog = true
                                }
                                ExamsTabEvent.RefreshNow -> triggerManualRefresh()
                                ExamsTabEvent.OpenHelp -> {
                                    showHelpDialog = true
                                }
                                ExamsTabEvent.OpenSyncDiagnostics -> {
                                    showSyncDiagnosticsDialog = true
                                }
                                ExamsTabEvent.AddExam -> {
                                    showAddDialog = true
                                }
                                ExamsTabEvent.HideSetupGuide -> {
                                    viewModel.onExamsEvent(event)
                                }
                                is ExamsTabEvent.EditExam -> {
                                    if (event.exam.isManual) editingExamId = event.exam.id
                                }
                                is ExamsTabEvent.PlanStudy -> {
                                    studyPlanExam = event.exam
                                    studyPlanExamPresentation = buildExamPresentation(event.exam)
                                }
                                is ExamsTabEvent.DeleteExam -> {
                                    val exam = event.exam
                                    viewModel.onExamsEvent(event)
                                    val deletedTitle = buildExamPresentation(exam).title
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = "\"$deletedTitle\" gelöscht",
                                            actionLabel = "Rückgängig",
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.restoreExam(exam)
                                            snackbarHostState.showSnackbar("Prüfung wiederhergestellt.")
                                        }
                                    }
                                }
                            }
                        }
                    )

                    HomeTab.TIMETABLE -> TimetableTabContent(
                        state = timetableTabUiState,
                        onEvent = { event ->
                            when (event) {
                                TimetableTabEvent.OpenIcalImport -> {
                                    iCalUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
                                    iCalUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
                                    importEventsToggle = importEventsEnabled
                                    showIcalDialog = true
                                }
                                TimetableTabEvent.ClearChanges -> viewModel.onTimetableEvent(event)
                            }
                        }
                    )

                    HomeTab.EVENTS -> AgendaTabContent(
                        state = agendaTabUiState,
                        onEvent = { event ->
                            when (event) {
                                AgendaTabEvent.OpenIcalImport -> {
                                    iCalUrlPrimary = savedIcalUrls.getOrNull(0).orEmpty()
                                    iCalUrlSecondary = savedIcalUrls.getOrNull(1).orEmpty()
                                    importEventsToggle = importEventsEnabled
                                    showIcalDialog = true
                                }
                                AgendaTabEvent.EnableEventsImportAndSync -> {
                                    isSyncingIcal = true
                                    viewModel.enableEventsImportAndRefresh { message ->
                                        isSyncingIcal = false
                                        scope.launch {
                                            snackbarHostState.showSnackbar(message)
                                        }
                                    }
                                }
                                is AgendaTabEvent.AddCustomEvents -> {
                                    viewModel.onAgendaEvent(event)
                                    scope.launch {
                                        val label = if (event.events.size == 1) "Event gespeichert." else "${event.events.size} Events gespeichert."
                                        snackbarHostState.showSnackbar(label)
                                    }
                                }
                                is AgendaTabEvent.DeleteCustomEvent -> {
                                    viewModel.onAgendaEvent(event)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Event gelöscht.")
                                    }
                                }
                                is AgendaTabEvent.UpdateCustomEvent -> {
                                    viewModel.onAgendaEvent(event)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Event aktualisiert.")
                                    }
                                }
                            }
                        }
                    )

                    HomeTab.SETTINGS -> SettingsContent(
                        showSyncStatusStrip = showSyncStatusStrip,
                        hasUnseenChangelog = hasUnseenChangelog,
                        onShowSyncStatusStripChange = viewModel::setShowSyncStatusStrip,
                        onAction = onSettingsAction
                    )
                    HomeTab.GRADES -> GradesTabContent(
                        state = gradesTabUiState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLockSettingsDialog(
    isEnabled: Boolean,
    biometricEnabled: Boolean,
    graceMillis: Long,
    onGraceMillisChange: (Long) -> Unit,
    canUseBiometric: Boolean,
    onDismiss: () -> Unit,
    onBiometricEnabledChange: (Boolean) -> Unit,
    onEnable: (String, Boolean) -> Unit,
    onDisable: (String) -> Unit
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var enableBiometricOnSetup by rememberSaveable { mutableStateOf(canUseBiometric) }
    val normalizedPin = pin.trim()
    val pinPattern = remember {
        Regex("^\\d{$APP_LOCK_MIN_PIN_DIGITS,$APP_LOCK_MAX_PIN_DIGITS}$")
    }
    val pinValid = normalizedPin.matches(pinPattern)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEnabled) "App-Schutz" else "App-Schutz aktivieren")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isEnabled) {
                        "Schutz ist aktiv. Du kannst ihn hier anpassen oder deaktivieren."
                    } else {
                        "Optionaler Schutz: PIN (und optional Biometrie)."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isEnabled) {
                    Text("Sperren nach Verlassen")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Sofort", 30_000L to "30 Sek.", 60_000L to "1 Min.", 300_000L to "5 Min.")
                            .forEach { (millis, label) ->
                                FilterChip(
                                    selected = graceMillis == millis,
                                    onClick = { onGraceMillisChange(millis) },
                                    label = { Text(label) }
                                )
                            }
                    }
                    if (canUseBiometric) {
                        SettingToggleRow(
                            label = "Biometrie zum Entsperren",
                            checked = biometricEnabled,
                            onCheckedChange = onBiometricEnabledChange
                        )
                    } else {
                        Text(
                            text = "Biometrie ist auf diesem Gerät gerade nicht verfügbar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (canUseBiometric) {
                    SettingToggleRow(
                        label = "Biometrie direkt aktivieren",
                        checked = enableBiometricOnSetup,
                        onCheckedChange = { enableBiometricOnSetup = it }
                    )
                }
                AppTextField(
                    value = pin,
                    onValueChange = { value ->
                        pin = value.filter { it.isDigit() }.take(APP_LOCK_MAX_PIN_DIGITS)
                    },
                    label = {
                        Text(
                            if (isEnabled) "Aktuelle PIN" else "Neue PIN ($APP_LOCK_MIN_PIN_DIGITS-$APP_LOCK_MAX_PIN_DIGITS Ziffern)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = pinValid,
                onClick = {
                    if (isEnabled) {
                        onDisable(normalizedPin)
                    } else {
                        onEnable(normalizedPin, enableBiometricOnSetup && canUseBiometric)
                    }
                }
            ) {
                Text(if (isEnabled) "Deaktivieren" else "Aktivieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
private fun AppUnlockDialog(
    showBiometricButton: Boolean,
    biometricError: String?,
    onUseBiometric: (() -> Unit)?,
    onUnlock: (String, (Boolean, String?) -> Unit) -> Unit
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var isChecking by rememberSaveable { mutableStateOf(false) }
    var localErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {},
        title = { Text("App entsperren") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (showBiometricButton) {
                        "Nutze Biometrie oder gib deine PIN ein."
                    } else {
                        "Bitte PIN eingeben, um fortzufahren."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppTextField(
                    value = pin,
                    onValueChange = { value ->
                        pin = value.filter { it.isDigit() }.take(APP_LOCK_MAX_PIN_DIGITS)
                        localErrorMessage = null
                    },
                    label = { Text("PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation()
                )
                if (!localErrorMessage.isNullOrBlank()) {
                    Text(
                        text = localErrorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!biometricError.isNullOrBlank()) {
                    Text(
                        text = biometricError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isChecking && pin.trim().isNotBlank(),
                onClick = {
                    isChecking = true
                    onUnlock(pin.trim()) { success, message ->
                        isChecking = false
                        localErrorMessage = if (success) null else (message ?: "PIN falsch.")
                        if (success) {
                            pin = ""
                        }
                    }
                }
            ) {
                Text(if (isChecking) "Prüfe..." else "Entsperren")
            }
        },
        dismissButton = {
            if (showBiometricButton && onUseBiometric != null) {
                TextButton(onClick = onUseBiometric) {
                    Text("Biometrie")
                }
            }
        }
    )
}

@Composable
private fun PlanExamStudySessionsDialog(
    exam: Exam,
    presentation: ExamPresentation,
    calendarEvents: List<SchoolEvent>,
    onDismiss: () -> Unit,
    onSaveSessions: (List<SchoolEvent>, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val schoolZone = remember { ZoneId.of("Europe/Zurich") }
    val storageKey = remember(exam.id) { exam.id }

    var studyStartWeeksBeforeRaw by rememberSaveable(storageKey) { mutableStateOf("3") }
    var studyDurationMinutesRaw by rememberSaveable(storageKey) { mutableStateOf("60") }
    var studySessionCountRaw by rememberSaveable(storageKey) { mutableStateOf("10") }
    var studyWeekdayValuesRaw by rememberSaveable(storageKey) { mutableStateOf("1,2,3,7") }
    var studyStartMinutesOfDay by rememberSaveable(storageKey) { mutableIntStateOf(17 * 60) }
    var studyValidationError by rememberSaveable(storageKey) { mutableStateOf<String?>(null) }
    val saveState = remember(storageKey) { StudyPlanSaveState() }
    val saving = saveState.saving

    val studyDurationPreview = studyDurationMinutesRaw.toIntOrNull()
    val studyStartWeeksPreview = studyStartWeeksBeforeRaw.toIntOrNull()
    val studySessionCountPreview = studySessionCountRaw.toIntOrNull()
    val selectedStudyWeekdays = remember(studyWeekdayValuesRaw) {
        studyWeekdayValuesRaw
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .distinct()
            .sorted()
            .map { DayOfWeek.of(it) }
    }

    val studyPreview = remember(
        presentation.subject,
        presentation.title,
        exam.location,
        exam.startsAtEpochMillis,
        studyStartWeeksPreview,
        studyDurationPreview,
        studySessionCountPreview,
        selectedStudyWeekdays,
        studyStartMinutesOfDay
    ) {
        if (
            studyStartWeeksPreview == null ||
            studyDurationPreview == null ||
            studySessionCountPreview == null ||
            selectedStudyWeekdays.isEmpty()
        ) {
            null
        } else {
            buildExamStudySessions(
                subject = presentation.subject,
                examTitle = presentation.title,
                examLocation = exam.location,
                examStartsAtMillis = exam.startsAtEpochMillis,
                startWeeksBefore = studyStartWeeksPreview,
                durationMinutes = studyDurationPreview,
                targetSessions = studySessionCountPreview,
                weekdays = selectedStudyWeekdays.toSet(),
                startMinutesOfDay = studyStartMinutesOfDay,
                schoolZone = schoolZone
            )
        }
    }

    val calendarPreview = remember(exam.id, studyPreview, calendarEvents) {
        studyPreview?.let { previewStudyCalendar(exam.id, it, calendarEvents) }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !saving, dismissOnClickOutside = !saving),
        title = { Text("Lern-Sessions planen") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudyPlanSaveError(saveState.failed)
                Text(
                    text = presentation.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Prüfung: ${formatExamDate(exam.startsAtEpochMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                AppTextField(
                    enabled = !saving,
                    value = studyStartWeeksBeforeRaw,
                    onValueChange = {
                        studyStartWeeksBeforeRaw = it.filter(Char::isDigit).take(2)
                    },
                    label = { Text("Start vor Prüfung (Wochen)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                AppTextField(
                    enabled = !saving,
                    value = studyDurationMinutesRaw,
                    onValueChange = {
                        studyDurationMinutesRaw = it.filter(Char::isDigit).take(3)
                    },
                    label = { Text("Dauer pro Session (Min)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                AppTextField(
                    enabled = !saving,
                    value = studySessionCountRaw,
                    onValueChange = {
                        studySessionCountRaw = it.filter(Char::isDigit).take(3)
                    },
                    label = { Text("Anzahl Sessions") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Text(
                    text = "Wochentage",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    studyWeekdayOptions().forEach { option ->
                        val isSelected = option.dayOfWeek in selectedStudyWeekdays
                        FilterChip(
                            enabled = !saving,
                            selected = isSelected,
                            onClick = {
                                val nextValues = selectedStudyWeekdays
                                    .map { it.value }
                                    .toMutableSet()
                                if (isSelected) {
                                    nextValues.remove(option.dayOfWeek.value)
                                } else {
                                    nextValues.add(option.dayOfWeek.value)
                                }
                                studyWeekdayValuesRaw = nextValues
                                    .toList()
                                    .sorted()
                                    .joinToString(",")
                            },
                            label = { Text(option.shortLabel) }
                        )
                    }
                }

                OutlinedButton(
                    enabled = !saving,
                    onClick = {
                        openTimePicker(
                            context = context,
                            initialMinutesOfDay = studyStartMinutesOfDay,
                            onPicked = { picked -> studyStartMinutesOfDay = picked }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Session-Uhrzeit: ${formatMinutesOfDay(studyStartMinutesOfDay)}")
                }

                val previewText = studyPlanPreviewMessage(studyPreview?.size, studySessionCountPreview, calendarPreview?.newCount)
                previewText?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                studyPlanLegacyOverlapMessage(calendarPreview?.possibleLegacyOverlapCount ?: 0)?.let { warning ->
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                studyValidationError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            StudyPlanSaveButton(
                saving = saving,
                onClick = {
                    if (saveState.saving) return@StudyPlanSaveButton
                    val startWeeksBefore = studyStartWeeksBeforeRaw.toIntOrNull()
                    val durationMinutes = studyDurationMinutesRaw.toIntOrNull()
                    val targetSessions = studySessionCountRaw.toIntOrNull()
                    val selectedWeekdays = studyWeekdayValuesRaw
                        .split(',')
                        .mapNotNull { it.trim().toIntOrNull() }
                        .filter { it in 1..7 }
                        .distinct()
                        .sorted()
                        .map { DayOfWeek.of(it) }
                        .toSet()

                    when {
                        startWeeksBefore == null || startWeeksBefore !in 1..26 -> {
                            studyValidationError = "Bitte 1 bis 26 Wochen wählen."
                            return@StudyPlanSaveButton
                        }
                        durationMinutes == null || durationMinutes !in 15..240 -> {
                            studyValidationError = "Bitte 15 bis 240 Minuten wählen."
                            return@StudyPlanSaveButton
                        }
                        targetSessions == null || targetSessions !in 1..400 -> {
                            studyValidationError = "Anzahl Sessions: bitte 1 bis 400."
                            return@StudyPlanSaveButton
                        }
                        selectedWeekdays.isEmpty() -> {
                            studyValidationError = "Wähle mindestens einen Wochentag."
                            return@StudyPlanSaveButton
                        }
                        else -> {
                            val sessions = buildExamStudySessions(
                                subject = presentation.subject,
                                examTitle = presentation.title,
                                examLocation = exam.location,
                                examStartsAtMillis = exam.startsAtEpochMillis,
                                startWeeksBefore = startWeeksBefore,
                                durationMinutes = durationMinutes,
                                targetSessions = targetSessions,
                                weekdays = selectedWeekdays,
                                startMinutesOfDay = studyStartMinutesOfDay,
                                schoolZone = schoolZone
                            )
                            if (sessions.isEmpty()) {
                                studyValidationError = "Keine Lern-Sessions vor der Prüfung möglich. Prüfe Tage/Uhrzeit."
                                return@StudyPlanSaveButton
                            }
                            if (sessions.size < targetSessions) {
                                studyValidationError = "Es passen nur ${sessions.size} von $targetSessions Sessions bis zur Prüfung."
                                return@StudyPlanSaveButton
                            }
                            studyValidationError = null
                            saveState.save(sessions, onSaveSessions, onDismiss)
                        }
                    }
                }
            )
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
private fun AddExamDialog(
    existingExam: Exam? = null,
    onDismiss: () -> Unit,
    onSave: (String?, String, String?, Long, Long?, List<Long>, List<SchoolEvent>, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val schoolZone = remember { ZoneId.of("Europe/Zurich") }
    val existingLeadTimes = existingExam?.normalizedReminderLeadTimes().orEmpty()
    val existingExact = existingExam?.reminderAtEpochMillis
    val defaultExamMillis = remember {
        existingExam?.startsAtEpochMillis ?: System.currentTimeMillis() + 24L * 60L * 60L * 1000L
    }
    var subject by rememberSaveable { mutableStateOf(existingExam?.subject.orEmpty()) }
    var title by rememberSaveable { mutableStateOf(existingExam?.title.orEmpty()) }
    var location by rememberSaveable { mutableStateOf(existingExam?.location.orEmpty()) }
    var selectedExamMillis by rememberSaveable { mutableLongStateOf(defaultExamMillis) }
    var reminderEnabled by rememberSaveable {
        mutableStateOf(existingExam == null || existingLeadTimes.isNotEmpty() || existingExact != null)
    }
    var quickLeadTimesRaw by rememberSaveable {
        mutableStateOf(if (existingExam == null) "30, 1440" else existingLeadTimes.joinToString(", "))
    }
    var exactReminderEnabled by rememberSaveable { mutableStateOf(existingExact != null) }
    var reminderManuallySet by rememberSaveable { mutableStateOf(existingExact != null) }
    var selectedReminderMillis by rememberSaveable {
        mutableLongStateOf(existingExact ?: defaultExamMillis - 30L * 60L * 1000L)
    }
    var studyPlanEnabled by rememberSaveable { mutableStateOf(false) }
    var studyStartWeeksBeforeRaw by rememberSaveable { mutableStateOf("3") }
    var studyDurationMinutesRaw by rememberSaveable { mutableStateOf("60") }
    var studySessionCountRaw by rememberSaveable { mutableStateOf("10") }
    var studyWeekdayValuesRaw by rememberSaveable { mutableStateOf("1,2,3,7") }
    var studyStartMinutesOfDay by rememberSaveable { mutableIntStateOf(17 * 60) }
    var studyValidationError by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by rememberSaveable { mutableStateOf(false) }


    val quickLeadTimes = remember(quickLeadTimesRaw, existingExam) {
        if (existingExam != null) {
            quickLeadTimesRaw.split(',').mapNotNull { it.trim().toLongOrNull() }.sorted()
        } else {
            parseLeadTimesMinutes(quickLeadTimesRaw)
        }
    }
    val selectedLeadTimes = remember(reminderEnabled, quickLeadTimes) {
        if (!reminderEnabled) {
            emptyList()
        } else {
            quickLeadTimes
        }
    }

    val reminderValidationError = manualExamReminderError(
        enabled = reminderEnabled,
        hasRelativeInput = quickLeadTimesRaw.isNotBlank(),
        relativeLeadTimes = selectedLeadTimes,
        exactReminderAt = selectedReminderMillis.takeIf { exactReminderEnabled },
        examStartsAt = selectedExamMillis,
        now = System.currentTimeMillis(),
        permitRetainedElapsedExact = existingExact == selectedReminderMillis
    )
    val studyDurationPreview = studyDurationMinutesRaw.toIntOrNull()
    val studyStartWeeksPreview = studyStartWeeksBeforeRaw.toIntOrNull()
    val studySessionCountPreview = studySessionCountRaw.toIntOrNull()
    val selectedStudyWeekdays = remember(studyWeekdayValuesRaw) {
        studyWeekdayValuesRaw
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .distinct()
            .sorted()
            .map { DayOfWeek.of(it) }
    }
    val studyPreviewCount = remember(
        studyPlanEnabled,
        subject,
        title,
        location,
        selectedExamMillis,
        studyStartWeeksPreview,
        studyDurationPreview,
        studySessionCountPreview,
        selectedStudyWeekdays,
        studyStartMinutesOfDay
    ) {
        if (
            !studyPlanEnabled ||
            studyStartWeeksPreview == null ||
            studyDurationPreview == null ||
            studySessionCountPreview == null ||
            selectedStudyWeekdays.isEmpty()
        ) {
            null
        } else {
            buildExamStudySessions(
                subject = subject,
                examTitle = title.ifBlank { "Prüfung" },
                examLocation = location,
                examStartsAtMillis = selectedExamMillis,
                startWeeksBefore = studyStartWeeksPreview,
                durationMinutes = studyDurationPreview,
                targetSessions = studySessionCountPreview,
                weekdays = selectedStudyWeekdays.toSet(),
                startMinutesOfDay = studyStartMinutesOfDay,
                schoolZone = schoolZone
            ).size
        }
    }

    val configuration = LocalConfiguration.current
    val landscape = configuration.screenWidthDp > configuration.screenHeightDp
    val titleFirst = landscape && configuration.screenHeightDp < 400
    val titleField: @Composable () -> Unit = {
        AppTextField(
            enabled = !saving,
            value = title,
            onValueChange = { title = it },
            label = { Text(if (titleFirst && existingExam == null) "Titel der neuen Prüfung" else "Titel / Prüfung") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
    val dialogHeading: @Composable () -> Unit = { Text(if (existingExam == null) "Neue Prüfung" else "Prüfung bearbeiten") }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        modifier = if (landscape) Modifier.widthIn(max = 560.dp).fillMaxWidth(0.94f) else Modifier,
        properties = DialogProperties(usePlatformDefaultWidth = !landscape, dismissOnBackPress = !saving, dismissOnClickOutside = !saving),
        // The compact view names the action on its first field instead of taking another row.
        // Its layout does not depend on keyboard visibility or stale window insets.
        title = if (titleFirst && existingExam == null) null else dialogHeading,
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (titleFirst) titleField()
                if (saveFailed) {
                    Text(
                        text = if (existingExam == null) "Nicht gespeichert. Versuche es erneut."
                            else "Nicht gespeichert. Prüfe die Prüfungsliste und öffne den Eintrag erneut.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                AppTextField(
                    enabled = !saving,
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Fach (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!titleFirst) titleField()

                AppTextField(
                    enabled = !saving,
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Ort (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    enabled = !saving,
                    onClick = {
                        openDateTimePicker(
                            context = context,
                            initialMillis = selectedExamMillis,
                            onPicked = { pickedMillis ->
                                selectedExamMillis = pickedMillis
                                if (!reminderManuallySet) {
                                    selectedReminderMillis = pickedMillis - 30L * 60L * 1000L
                                }
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(text = "Prüfung: ${formatExamDate(selectedExamMillis)}")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Benachrichtigung aktiv",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Switch(
                        enabled = !saving,
                        checked = reminderEnabled,
                        onCheckedChange = { checked -> reminderEnabled = checked }
                    )
                }

                if (reminderEnabled) {
                    val quickOptions = listOf(
                        10L to "10 Min",
                        30L to "30 Min",
                        60L to "1 Std",
                        120L to "2 Std",
                        24L * 60L to "1 Tag",
                        2L * 24L * 60L to "2 Tage",
                        7L * 24L * 60L to "7 Tage"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickOptions.forEach { option ->
                            val isSelected = option.first in quickLeadTimes
                            FilterChip(
                                enabled = !saving,
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected) quickLeadTimes - option.first
                                    else quickLeadTimes + option.first
                                    quickLeadTimesRaw = next.sorted().joinToString(", ")
                                },
                                label = { Text(option.second) }
                            )
                        }
                    }
                    Text(
                        text = "Mehrere Erinnerungen gleichzeitig möglich.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Exakte Erinnerungszeit",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Switch(
                            enabled = !saving,
                            checked = exactReminderEnabled,
                            onCheckedChange = { checked -> exactReminderEnabled = checked }
                        )
                    }
                }

                if (reminderEnabled && exactReminderEnabled) {
                    OutlinedButton(
                        enabled = !saving,
                        onClick = {
                            openDateTimePicker(
                                context = context,
                                initialMillis = selectedReminderMillis,
                                onPicked = { pickedMillis ->
                                    reminderManuallySet = true
                                    selectedReminderMillis = pickedMillis
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(text = "Erinnerung: ${formatReminderDateTime(selectedReminderMillis)}")
                    }
                }

                reminderValidationError?.let { error ->
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (existingExam == null) Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Lern-Sessions planen",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Switch(
                                enabled = !saving,
                                checked = studyPlanEnabled,
                                onCheckedChange = { checked ->
                                    studyPlanEnabled = checked
                                    if (!checked) {
                                        studyValidationError = null
                                    }
                                }
                            )
                        }

                        if (studyPlanEnabled) {
                            AppTextField(
                                enabled = !saving,
                                value = studyStartWeeksBeforeRaw,
                                onValueChange = {
                                    studyStartWeeksBeforeRaw = it.filter(Char::isDigit).take(2)
                                },
                                label = { Text("Start vor Prüfung (Wochen)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            AppTextField(
                                enabled = !saving,
                                value = studyDurationMinutesRaw,
                                onValueChange = {
                                    studyDurationMinutesRaw = it.filter(Char::isDigit).take(3)
                                },
                                label = { Text("Dauer pro Session (Min)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            AppTextField(
                                enabled = !saving,
                                value = studySessionCountRaw,
                                onValueChange = {
                                    studySessionCountRaw = it.filter(Char::isDigit).take(3)
                                },
                                label = { Text("Anzahl Sessions") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )

                            Text(
                                text = "Wochentage",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                studyWeekdayOptions().forEach { option ->
                                    val isSelected = option.dayOfWeek in selectedStudyWeekdays
                                    FilterChip(
                                        enabled = !saving,
                                        selected = isSelected,
                                        onClick = {
                                            val nextValues = selectedStudyWeekdays
                                                .map { it.value }
                                                .toMutableSet()
                                            if (isSelected) {
                                                nextValues.remove(option.dayOfWeek.value)
                                            } else {
                                                nextValues.add(option.dayOfWeek.value)
                                            }
                                            studyWeekdayValuesRaw = nextValues
                                                .toList()
                                                .sorted()
                                                .joinToString(",")
                                        },
                                        label = { Text(option.shortLabel) }
                                    )
                                }
                            }

                            OutlinedButton(
                                enabled = !saving,
                                onClick = {
                                    openTimePicker(
                                        context = context,
                                        initialMinutesOfDay = studyStartMinutesOfDay,
                                        onPicked = { picked -> studyStartMinutesOfDay = picked }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Session-Uhrzeit: ${formatMinutesOfDay(studyStartMinutesOfDay)}")
                            }

                            val previewText = when {
                                studyPreviewCount == null -> null
                                studyPreviewCount == 0 -> "Aktuell würden keine Lern-Sessions vor der Prüfung entstehen."
                                studyPreviewCount == 1 -> "Es wird 1 Lern-Session erstellt."
                                studySessionCountPreview != null && studyPreviewCount < studySessionCountPreview ->
                                    "Es passen nur $studyPreviewCount von ${studySessionCountPreview} Sessions in den Zeitraum."
                                else -> "Es werden $studyPreviewCount Lern-Sessions erstellt."
                            }
                            previewText?.let { message ->
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            studyValidationError?.let { error ->
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && title.isNotBlank() && reminderValidationError == null,
                onClick = {
                    if (saving) return@TextButton
                    val generatedStudySessions = if (studyPlanEnabled) {
                        val startWeeksBefore = studyStartWeeksBeforeRaw.toIntOrNull()
                        val durationMinutes = studyDurationMinutesRaw.toIntOrNull()
                        val targetSessions = studySessionCountRaw.toIntOrNull()
                        val selectedWeekdays = studyWeekdayValuesRaw
                            .split(',')
                            .mapNotNull { it.trim().toIntOrNull() }
                            .filter { it in 1..7 }
                            .distinct()
                            .sorted()
                            .map { DayOfWeek.of(it) }
                            .toSet()
                        when {
                            startWeeksBefore == null || startWeeksBefore !in 1..26 -> {
                                studyValidationError = "Bitte 1 bis 26 Wochen wählen."
                                return@TextButton
                            }
                            durationMinutes == null || durationMinutes !in 15..240 -> {
                                studyValidationError = "Bitte 15 bis 240 Minuten wählen."
                                return@TextButton
                            }
                            targetSessions == null || targetSessions !in 1..400 -> {
                                studyValidationError = "Anzahl Sessions: bitte 1 bis 400."
                                return@TextButton
                            }
                            selectedWeekdays.isEmpty() -> {
                                studyValidationError = "Wähle mindestens einen Wochentag."
                                return@TextButton
                            }
                            else -> {
                                val sessions = buildExamStudySessions(
                                    subject = subject,
                                    examTitle = title,
                                    examLocation = location,
                                    examStartsAtMillis = selectedExamMillis,
                                    startWeeksBefore = startWeeksBefore,
                                    durationMinutes = durationMinutes,
                                    targetSessions = targetSessions,
                                    weekdays = selectedWeekdays,
                                    startMinutesOfDay = studyStartMinutesOfDay,
                                    schoolZone = schoolZone
                                )
                                if (sessions.isEmpty()) {
                                    studyValidationError = "Keine Lern-Sessions vor der Prüfung möglich. Prüfe Tage/Uhrzeit."
                                    return@TextButton
                                }
                                if (sessions.size < targetSessions) {
                                    studyValidationError = "Es passen nur ${sessions.size} von $targetSessions Sessions bis zur Prüfung."
                                    return@TextButton
                                }
                                studyValidationError = null
                                sessions
                            }
                        }
                    } else {
                        emptyList()
                    }

                    saveFailed = false
                    saving = true
                    onSave(
                        subject.ifBlank { null },
                        title,
                        location.ifBlank { null },
                        selectedExamMillis,
                        if (reminderEnabled && exactReminderEnabled) selectedReminderMillis else null,
                        if (reminderEnabled) selectedLeadTimes else emptyList(),
                        generatedStudySessions
                    ) { saved ->
                        saving = false
                        if (saved) onDismiss() else saveFailed = true
                    }
                }
            ) {
                Text(if (saving) "Wird gespeichert …" else "Speichern")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

private fun buildExamStudySessions(
    subject: String?,
    examTitle: String,
    examLocation: String?,
    examStartsAtMillis: Long,
    startWeeksBefore: Int,
    durationMinutes: Int,
    targetSessions: Int,
    weekdays: Set<DayOfWeek>,
    startMinutesOfDay: Int,
    schoolZone: ZoneId
): List<SchoolEvent> {
    return PlanStudySessionsUseCase().invoke(
        PlanStudySessionsUseCase.Params(
            subject = subject,
            examTitle = examTitle,
            examLocation = examLocation,
            examStartsAtMillis = examStartsAtMillis,
            startWeeksBefore = startWeeksBefore,
            durationMinutes = durationMinutes,
            targetSessions = targetSessions,
            weekdays = weekdays,
            startMinutesOfDay = startMinutesOfDay,
            schoolZone = schoolZone
        )
    )
}

@Composable
private fun DurationPartsInputRow(
    daysRaw: String,
    hoursRaw: String,
    minutesRaw: String,
    onDaysChange: (String) -> Unit,
    onHoursChange: (String) -> Unit,
    onMinutesChange: (String) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTextField(
            value = daysRaw,
            onValueChange = { onDaysChange(it.filter(Char::isDigit).take(2)) },
            label = { Text("Tage") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        AppTextField(
            value = hoursRaw,
            onValueChange = { onHoursChange(it.filter(Char::isDigit).take(2)) },
            label = { Text("Std") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        AppTextField(
            value = minutesRaw,
            onValueChange = { onMinutesChange(it.filter(Char::isDigit).take(2)) },
            label = { Text("Min") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun isBiometricUnlockAvailable(context: Context): Boolean {
    val result = BiometricManager.from(context).canAuthenticate(
        BiometricManager.Authenticators.BIOMETRIC_STRONG
    )
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun runBiometricUnlock(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onFailure: (String?) -> Unit
) {
    val cryptoCipher = runCatching { createBiometricCipher() }
        .getOrElse {
            onFailure("Biometrie konnte nicht sicher initialisiert werden. Bitte PIN verwenden.")
            return
        }

    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .setNegativeButtonText("PIN verwenden")
        .setConfirmationRequired(false)
        .build()

    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val isVerified = runCatching {
                    val cipher = result.cryptoObject?.cipher ?: return@runCatching false
                    cipher.doFinal(BIOMETRIC_UNLOCK_CHALLENGE).isNotEmpty()
                }.getOrDefault(false)

                if (!isVerified) {
                    onFailure("Biometrie-Validierung fehlgeschlagen. Bitte PIN verwenden.")
                    return
                }
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    onFailure(null)
                    return
                }
                onFailure(errString.toString())
            }

            override fun onAuthenticationFailed() {
                onFailure("Biometrie nicht erkannt. Bitte erneut versuchen.")
            }
        }
    )

    prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cryptoCipher))
}

private fun createBiometricCipher(): Cipher {
    val secretKey = getOrCreateBiometricSecretKey()
    return Cipher.getInstance(BIOMETRIC_CIPHER_TRANSFORMATION).apply {
        init(Cipher.ENCRYPT_MODE, secretKey)
    }
}

private fun getOrCreateBiometricSecretKey(): SecretKey {
    val keyStore = KeyStore.getInstance(BIOMETRIC_KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getKey(BIOMETRIC_KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val keyGenerator = KeyGenerator.getInstance(
        KeyProperties.KEY_ALGORITHM_AES,
        BIOMETRIC_KEYSTORE_PROVIDER
    )

    val builder = KeyGenParameterSpec.Builder(
        BIOMETRIC_KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
    )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setUserAuthenticationRequired(true)
        .setInvalidatedByBiometricEnrollment(true)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        builder.setUserAuthenticationParameters(
            0,
            KeyProperties.AUTH_BIOMETRIC_STRONG
        )
    } else {
        @Suppress("DEPRECATION")
        builder.setUserAuthenticationValidityDurationSeconds(-1)
    }

    keyGenerator.init(builder.build())
    return keyGenerator.generateKey()
}
