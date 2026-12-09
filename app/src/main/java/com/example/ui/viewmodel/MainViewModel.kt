package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JsonImportResult
import com.example.data.JsonTemplateManager
import com.example.data.LocalProgressStore
import com.example.data.SettingsDataStore
import com.example.data.SpacedRepetitionEngine
import com.example.data.UserProgressRepository
import com.example.data.VocabularyAssetLoader
import com.example.model.DailyStat
import com.example.model.ItemProgress
import com.example.model.JsonTemplateSpec
import com.example.model.StudyItem
import com.example.model.StudyMode
import com.example.model.StudySection
import com.example.model.StudySectionIds
import com.example.model.StudySessionRecord
import com.example.model.UserProfile
import com.example.model.UserSettings
import com.example.model.VocabularyCatalog
import com.example.notifications.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class CategoryPerformance(
  val sectionId: String,
  val sectionTitle: String,
  val shortTitle: String,
  val isBuiltIn: Boolean,
  val totalUnique: Int,
  val rawCount: Int,
  val mcqCount: Int,
  val learnedCount: Int,
  val dueCount: Int,
  val mistakeCount: Int,
  val highDifficultyCount: Int,
  val accuracyPercent: Int,
)

data class DayActivityPoint(
  val dateKey: String,
  val shortLabel: String,
  val studiedCount: Int,
  val xpEarned: Int,
)

data class DashboardMetrics(
  val todayStudied: Int,
  val dailyTarget: Int,
  val currentStreak: Int,
  val longestStreak: Int,
  val totalXp: Long,
  val level: Int,
  val xpInLevel: Long,
  val xpForNextLevel: Long,
  val wordsLearned: Int,
  val totalUniqueVocabulary: Int,
  val revisionDueCount: Int,
  val mistakeCount: Int,
  val overallAccuracyPercent: Int,
  val revisionSuccessPercent: Int,
  val totalQuestionsAnswered: Long,
  val totalStudySeconds: Long,
  val dailyChallengeDone: Boolean,
  val unlockedAchievements: Set<String>,
  val weeklyActivity: List<DayActivityPoint>,
  val categoryPerformance: List<CategoryPerformance>,
  val frequentlyForgotten: List<Pair<StudyItem, ItemProgress>>,
)

data class McqOptionDisplay(
  val key: String,
  val text: String,
)

data class MatchingTile(
  val pairId: String,
  val text: String,
  val isMatched: Boolean = false,
)

data class MatchingRoundState(
  val items: List<StudyItem>,
  val leftTiles: List<MatchingTile>,
  val rightTiles: List<MatchingTile>,
  val selectedLeftId: String? = null,
  val selectedRightId: String? = null,
  val wrongPairIds: Set<String> = emptySet(),
  val mismatchFeedback: String? = null,
)

data class StudySessionState(
  val sessionId: String,
  val mode: StudyMode,
  val sectionId: String?,
  val sectionTitle: String?,
  val queue: List<StudyItem>,
  val currentIndex: Int = 0,
  val isRevealed: Boolean = false,
  val currentMcqOptions: List<McqOptionDisplay> = emptyList(),
  val currentMcqCorrectKey: String? = null,
  val selectedMcqKey: String? = null,
  val autoRecordedCorrect: Boolean? = null,
  val typedRecallInput: String = "",
  val reverseRecallMatches: Boolean? = null,
  val matchingRound: MatchingRoundState? = null,
  val itemsPracticed: Int = 0,
  val correctCount: Int = 0,
  val xpEarned: Long = 0L,
  val startedAtMillis: Long = System.currentTimeMillis(),
  val lastItemAtMillis: Long = System.currentTimeMillis(),
  val isCompleted: Boolean = false,
  val isSaving: Boolean = false,
) {
  val currentItem: StudyItem? get() = queue.getOrNull(currentIndex)
}

class MainViewModel(
  private val repository: UserProgressRepository,
  private val settingsStore: SettingsDataStore,
  private val currentUserId: String,
  private val userDisplayName: String,
  private val userEmail: String?,
  private val appContext: Context,
) : ViewModel() {

  private val _catalogState = MutableStateFlow<UiState<VocabularyCatalog>>(UiState.Loading)
  val catalogState: StateFlow<UiState<VocabularyCatalog>> = _catalogState.asStateFlow()

  private val _selectedSectionId = MutableStateFlow(StudySectionIds.TERMINOLOGY)
  val selectedSectionId: StateFlow<String> = _selectedSectionId.asStateFlow()

  private val _templatesState =
    MutableStateFlow<List<JsonTemplateSpec>>(JsonTemplateManager.builtInTemplates)
  val templatesState: StateFlow<List<JsonTemplateSpec>> = _templatesState.asStateFlow()

  private val _localProgressState =
    MutableStateFlow<Map<String, ItemProgress>>(emptyMap())

  private val _activeSession = MutableStateFlow<StudySessionState?>(null)
  val activeSession: StateFlow<StudySessionState?> = _activeSession.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  val profileState: StateFlow<UiState<UserProfile?>> =
    repository
      .observeProfile(currentUserId)
      .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "Profile stream error", fsErr ?: error)
        emit(UiState.Error((fsErr ?: error).localizedMessage ?: "Failed to sync profile"))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val settingsState: StateFlow<UserSettings> =
    combine(
      settingsStore.localSettings,
      repository.observeSettings(currentUserId).catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "Settings sync stream error", fsErr ?: error)
        emit(null)
      },
    ) { local, remote ->
      remote ?: local
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

  private val remoteProgressFlow =
    repository
      .observeProgress(currentUserId)
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "Progress stream error", fsErr ?: error)
        emit(emptyMap())
      }

  val progressState: StateFlow<Map<String, ItemProgress>> =
    combine(_localProgressState, remoteProgressFlow) { local, remote ->
      mergeProgressMaps(local, remote)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

  val dailyStatsState: StateFlow<List<DailyStat>> =
    repository
      .observeDailyStats(currentUserId)
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "DailyStats stream error", fsErr ?: error)
        emit(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val historyState: StateFlow<List<StudySessionRecord>> =
    repository
      .observeHistory(currentUserId)
      .catch { error ->
        val fsErr = unwrapFirestoreError(error)
        if (fsErr == null && error is CancellationException) throw error
        Log.w(TAG, "History stream error", fsErr ?: error)
        emit(emptyList())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val dashboardMetrics: StateFlow<DashboardMetrics?> =
    combine(
      catalogState,
      profileState,
      settingsState,
      progressState,
      dailyStatsState,
    ) { catState, profState, settings, progressMap, dailyStats ->
      val catalog = (catState as? UiState.Success)?.data ?: return@combine null
      val profile = (profState as? UiState.Success)?.data
      computeMetrics(catalog, profile, settings, progressMap, dailyStats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  init {
    loadCatalog()
    loadLocalProgress()
    loadTemplates()
    initializeCloudUser()
  }

  private fun loadLocalProgress() {
    viewModelScope.launch {
      val cached = withContext(Dispatchers.IO) { LocalProgressStore.loadProgress(appContext, currentUserId) }
      _localProgressState.value = cached
    }
  }

  private fun loadTemplates() {
    viewModelScope.launch {
      val list = withContext(Dispatchers.IO) { JsonTemplateManager.getAllTemplates(appContext) }
      _templatesState.value = list
    }
  }

  fun loadCatalog() {
    viewModelScope.launch {
      try {
        val loaded = withContext(Dispatchers.IO) { VocabularyAssetLoader.loadAllFromApp(appContext) }
        _catalogState.value = UiState.Success(loaded)
        if (loaded.sections.none { it.id == _selectedSectionId.value }) {
          _selectedSectionId.value = loaded.sections.firstOrNull()?.id ?: StudySectionIds.TERMINOLOGY
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load JSON vocabulary assets", e)
        _catalogState.value = UiState.Error(e.localizedMessage ?: "Failed to load learning database.")
      }
    }
  }

  private fun initializeCloudUser() {
    viewModelScope.launch {
      val local = settingsStore.localSettings.first()
      repository.ensureUserInitialized(
        userId = currentUserId,
        displayName = userDisplayName,
        email = userEmail,
        defaultSettings = local,
      )
    }
  }

  fun selectSection(sectionId: String) {
    _selectedSectionId.value = sectionId
  }

  fun dismissBanner() {
    _statusBanner.value = null
  }

  fun showBanner(message: String) {
    _statusBanner.value = message
  }

  suspend fun importJsonDatabase(rawJson: String): JsonImportResult {
    val result = withContext(Dispatchers.IO) { JsonTemplateManager.importAndPersistJson(appContext, rawJson) }
    if (result is JsonImportResult.Success) {
      val reloaded = withContext(Dispatchers.IO) { VocabularyAssetLoader.loadAllFromApp(appContext) }
      _catalogState.value = UiState.Success(reloaded)
      val firstImportedSec = result.detectedSections.firstOrNull()
      if (firstImportedSec != null) {
        reloaded.sections.firstOrNull { it.title == firstImportedSec }?.let {
          _selectedSectionId.value = it.id
        }
      }
      _statusBanner.value =
        "Imported ${result.importedCount} items & ${result.mcqCount} MCQs into ${result.detectedSections.joinToString(", ")}"
    }
    return result
  }

  suspend fun saveCustomTemplate(name: String, rawJson: String): Result<Unit> {
    val res = withContext(Dispatchers.IO) { JsonTemplateManager.saveCustomTemplate(appContext, name, rawJson) }
    if (res.isSuccess) {
      loadTemplates()
      _statusBanner.value = "Saved reusable template '$name'."
    }
    return res
  }

  fun removeImportedPack(packId: String) {
    viewModelScope.launch {
      withContext(Dispatchers.IO) { JsonTemplateManager.removeImportedPack(appContext, packId) }
      loadCatalog()
      _statusBanner.value = "Imported JSON pack removed. Built-in databases untouched."
    }
  }

  fun updateSettings(transform: (UserSettings) -> UserSettings) {
    val updated = transform(settingsState.value)
    viewModelScope.launch {
      settingsStore.saveLocal(updated)
      ReminderScheduler.scheduleDailyReminder(
        context = appContext,
        enabled = updated.reminderEnabled,
        hour = updated.reminderHour.toInt(),
        minute = updated.reminderMinute.toInt(),
        mode = updated.resolvedNotificationMode(),
      )
      val res = repository.saveSettings(currentUserId, updated)
      if (res.isFailure) {
        _statusBanner.value = "Saved locally; cloud sync will retry when online."
      }
    }
  }

  fun sendTestReminderNotification() {
    val mode = settingsState.value.resolvedNotificationMode()
    ReminderScheduler.showStudyNotification(appContext, mode)
    _statusBanner.value = "Test ${mode.label.lowercase()} reminder sent."
  }

  fun startSectionSession(
    sectionId: String?,
    mode: StudyMode,
    sessionSize: Int = 15,
    skipDuplicates: Boolean = true,
  ): Boolean {
    val catalog = (_catalogState.value as? UiState.Success)?.data ?: return false
    val progress = progressState.value
    val todayEpoch = LocalDate.now().toEpochDay()
    val section: StudySection? =
      sectionId?.let { id -> catalog.sections.firstOrNull { it.id == id } }
        ?: catalog.sections.firstOrNull()

    val rawPool: List<StudyItem> =
      when (mode) {
        StudyMode.DAILY_REVISION ->
          SpacedRepetitionEngine.buildDailyRevisionQueue(catalog.allItems, progress, todayEpoch)
        StudyMode.MISTAKE_REVISION ->
          SpacedRepetitionEngine.buildMistakeQueue(catalog.allItems, progress)
        StudyMode.MCQ ->
          if (section != null) {
            SpacedRepetitionEngine.buildSectionMcqQueue(
              section = section,
              progressMap = progress,
              todayEpochDay = todayEpoch,
              includeGeneratedFromStudyItems = true,
            )
          } else {
            emptyList()
          }
        else ->
          if (section != null) {
            SpacedRepetitionEngine.buildSectionStudyQueue(
              section = section,
              progressMap = progress,
              todayEpochDay = todayEpoch,
              skipDuplicates = skipDuplicates,
            )
          } else {
            emptyList()
          }
      }

    val queue =
      if (mode == StudyMode.MATCHING) {
        rawPool.filter { it.meaningPrimary.isNotBlank() }.take(sessionSize.coerceAtLeast(8))
      } else {
        rawPool.take(sessionSize)
      }

    if (queue.isEmpty()) {
      _statusBanner.value =
        when (mode) {
          StudyMode.DAILY_REVISION -> "No items due for revision right now — great work!"
          StudyMode.MISTAKE_REVISION -> "No active mistakes in your queue yet!"
          StudyMode.MCQ -> "No MCQs available in this section yet."
          else -> "No study items available in this section."
        }
      return false
    }

    val initialSession =
      StudySessionState(
        sessionId = "sess_${UUID.randomUUID().toString().replace("-", "").take(16)}",
        mode = mode,
        sectionId = section?.id,
        sectionTitle = section?.shortTitle,
        queue = queue,
      )
    _activeSession.value = prepareCurrentQuestion(initialSession, catalog)
    return true
  }

  fun closeSession() {
    _activeSession.value = null
  }

  fun revealFlashcard() {
    val s = _activeSession.value ?: return
    _activeSession.value = s.copy(isRevealed = true)
  }

  fun updateTypedRecallInput(text: String) {
    val s = _activeSession.value ?: return
    _activeSession.value = s.copy(typedRecallInput = text)
  }

  fun checkReverseRecall() {
    val s = _activeSession.value ?: return
    val item = s.currentItem ?: return
    val input = s.typedRecallInput.trim()
    val matches =
      if (input.isBlank()) {
        null
      } else {
        val normInput = input.lowercase().replace(Regex("\\s+"), " ")
        val candidates = listOf(item.promptPrimary) + item.meaningAlternatives
        candidates.any {
          val normTarget = it.trim().lowercase().replace(Regex("\\s+"), " ")
          normTarget == normInput ||
            (normInput.length >= 3 && normTarget.contains(normInput))
        }
      }
    _activeSession.value = s.copy(isRevealed = true, reverseRecallMatches = matches)
  }

  /**
   * Automatic MCQ evaluation: checks answer immediately and records difficulty priority
   * without manual Easy/Hard/Again buttons.
   */
  fun selectMcqOption(optionKey: String) {
    val s = _activeSession.value ?: return
    if (s.selectedMcqKey != null || s.isSaving) return
    val item = s.currentItem ?: return
    val wasCorrect = optionKey == s.currentMcqCorrectKey

    _activeSession.value =
      s.copy(
        selectedMcqKey = optionKey,
        isRevealed = true,
        autoRecordedCorrect = wasCorrect,
        isSaving = true,
      )

    recordOutcomeInternal(s, item, wasCorrect, advanceAfter = false)
  }

  /**
   * Advance after MCQ feedback is reviewed.
   */
  fun advanceFromMcq() {
    val s = _activeSession.value ?: return
    val catalog = (_catalogState.value as? UiState.Success)?.data ?: return
    if (s.isSaving) return

    val nextIndex = s.currentIndex + 1
    if (nextIndex >= s.queue.size) {
      viewModelScope.launch { finishSession(s.copy(currentIndex = nextIndex)) }
    } else {
      val nextState =
        s.copy(
          currentIndex = nextIndex,
          isRevealed = false,
          selectedMcqKey = null,
          autoRecordedCorrect = null,
          typedRecallInput = "",
          reverseRecallMatches = null,
          lastItemAtMillis = System.currentTimeMillis(),
        )
      _activeSession.value = prepareCurrentQuestion(nextState, catalog)
    }
  }

  /**
   * Used by Flashcard and Reverse Recall modes after reveal: records factual recall outcome
   * ("Got It" vs "Missed It") and automatically adjusts difficulty & spaced repetition schedule.
   */
  fun recordRecallOutcomeAndAdvance(wasCorrect: Boolean) {
    val s = _activeSession.value ?: return
    if (s.isSaving) return
    val item = s.currentItem ?: return

    _activeSession.value = s.copy(isSaving = true, autoRecordedCorrect = wasCorrect)
    recordOutcomeInternal(s, item, wasCorrect, advanceAfter = true)
  }

  private fun recordOutcomeInternal(
    sessionSnapshot: StudySessionState,
    item: StudyItem,
    wasCorrect: Boolean,
    advanceAfter: Boolean,
  ) {
    val catalog = (_catalogState.value as? UiState.Success)?.data ?: return
    val now = System.currentTimeMillis()
    val elapsedDelta = ((now - sessionSnapshot.lastItemAtMillis) / 1000L).coerceIn(1L, 180L)
    val isRevision =
      sessionSnapshot.mode == StudyMode.DAILY_REVISION || sessionSnapshot.mode == StudyMode.MISTAKE_REVISION
    val attemptToken = "${sessionSnapshot.sessionId}_${sessionSnapshot.currentIndex}_${item.id}"
    val dailyTarget = settingsState.value.dailyTarget
    val todayEpoch = LocalDate.now().toEpochDay()
    val progressSnapshot = progressState.value
    val existingProg = progressSnapshot[item.id]
    val learnedBefore = progressSnapshot.values.count { it.repetitions >= 1L }

    // Optimistically update local progress & persist immediately
    val nextLocalProg =
      SpacedRepetitionEngine.computeAutomaticSchedule(
        existing = existingProg,
        item = item,
        wasCorrect = wasCorrect,
        todayEpochDay = todayEpoch,
        attemptToken = attemptToken,
      )
    val optimisticXp =
      SpacedRepetitionEngine.computeXpAward(
        existing = existingProg,
        todayEpochDay = todayEpoch,
        wasCorrect = wasCorrect,
        isRevisionMode = isRevision,
      )

    viewModelScope.launch {
      val nextLocalMap = _localProgressState.value.toMutableMap()
      nextLocalMap[item.id] = nextLocalProg
      _localProgressState.value = nextLocalMap
      withContext(Dispatchers.IO) {
        LocalProgressStore.saveProgress(appContext, currentUserId, nextLocalMap)
      }

      val xpResult =
        repository.recordItemReview(
          userId = currentUserId,
          item = item,
          wasCorrect = wasCorrect,
          elapsedSecondsDelta = elapsedDelta,
          isRevisionMode = isRevision,
          attemptToken = attemptToken,
          dailyTarget = dailyTarget,
          learnedCountBefore = learnedBefore,
          clearedMistakesCount = 0,
        )
      val gainedXp = if (xpResult.isSuccess) xpResult.getOrDefault(optimisticXp) else optimisticXp

      val latest = _activeSession.value ?: return@launch
      val nextPracticed = latest.itemsPracticed + 1
      val nextCorrect = latest.correctCount + if (wasCorrect) 1 else 0
      val nextXp = latest.xpEarned + gainedXp

      if (!advanceAfter) {
        _activeSession.value =
          latest.copy(
            itemsPracticed = nextPracticed,
            correctCount = nextCorrect,
            xpEarned = nextXp,
            isSaving = false,
          )
        return@launch
      }

      val nextIndex = latest.currentIndex + 1
      if (nextIndex >= latest.queue.size) {
        finishSession(
          latest.copy(
            currentIndex = nextIndex,
            itemsPracticed = nextPracticed,
            correctCount = nextCorrect,
            xpEarned = nextXp,
            isSaving = false,
          ),
        )
      } else {
        val nextState =
          latest.copy(
            currentIndex = nextIndex,
            isRevealed = false,
            selectedMcqKey = null,
            autoRecordedCorrect = null,
            typedRecallInput = "",
            reverseRecallMatches = null,
            itemsPracticed = nextPracticed,
            correctCount = nextCorrect,
            xpEarned = nextXp,
            lastItemAtMillis = System.currentTimeMillis(),
            isSaving = false,
          )
        _activeSession.value = prepareCurrentQuestion(nextState, catalog)
      }
    }
  }

  fun onMatchingTileClicked(isLeft: Boolean, pairId: String) {
    val s = _activeSession.value ?: return
    val round = s.matchingRound ?: return

    val updatedRound =
      if (isLeft) {
        if (round.leftTiles.firstOrNull { it.pairId == pairId }?.isMatched == true) return
        round.copy(selectedLeftId = pairId, mismatchFeedback = null)
      } else {
        if (round.rightTiles.firstOrNull { it.pairId == pairId }?.isMatched == true) return
        round.copy(selectedRightId = pairId, mismatchFeedback = null)
      }

    val left = updatedRound.selectedLeftId
    val right = updatedRound.selectedRightId
    if (left != null && right != null) {
      if (left == right) {
        val nextLeft = updatedRound.leftTiles.map { if (it.pairId == left) it.copy(isMatched = true) else it }
        val nextRight = updatedRound.rightTiles.map { if (it.pairId == right) it.copy(isMatched = true) else it }
        val resolvedRound =
          updatedRound.copy(
            leftTiles = nextLeft,
            rightTiles = nextRight,
            selectedLeftId = null,
            selectedRightId = null,
            mismatchFeedback = null,
          )
        _activeSession.value = s.copy(matchingRound = resolvedRound)

        if (nextLeft.all { it.isMatched }) {
          completeMatchingRound(s.copy(matchingRound = resolvedRound))
        }
      } else {
        _activeSession.value =
          s.copy(
            matchingRound =
              updatedRound.copy(
                selectedLeftId = null,
                selectedRightId = null,
                wrongPairIds = updatedRound.wrongPairIds + left + right,
                mismatchFeedback = "Not a match — try pairing carefully.",
              ),
          )
      }
    } else {
      _activeSession.value = s.copy(matchingRound = updatedRound)
    }
  }

  private fun completeMatchingRound(session: StudySessionState) {
    val round = session.matchingRound ?: return
    val catalog = (_catalogState.value as? UiState.Success)?.data ?: return
    val now = System.currentTimeMillis()
    val todayEpoch = LocalDate.now().toEpochDay()
    val secondsPerItem =
      ((now - session.lastItemAtMillis) / 1000L / round.items.size.coerceAtLeast(1)).coerceIn(2L, 30L)
    val dailyTarget = settingsState.value.dailyTarget

    viewModelScope.launch {
      var gainedXp = 0L
      var roundCorrect = 0
      val progressSnapshot = progressState.value
      var learnedBefore = progressSnapshot.values.count { it.repetitions >= 1L }
      val nextLocalMap = _localProgressState.value.toMutableMap()

      for (item in round.items) {
        val wasCorrect = !round.wrongPairIds.contains(item.id)
        if (wasCorrect) roundCorrect++
        val token = "${session.sessionId}_${item.id}_match"

        val localProg =
          SpacedRepetitionEngine.computeAutomaticSchedule(
            existing = progressSnapshot[item.id],
            item = item,
            wasCorrect = wasCorrect,
            todayEpochDay = todayEpoch,
            attemptToken = token,
          )
        nextLocalMap[item.id] = localProg

        val res =
          repository.recordItemReview(
            userId = currentUserId,
            item = item,
            wasCorrect = wasCorrect,
            elapsedSecondsDelta = secondsPerItem,
            isRevisionMode = false,
            attemptToken = token,
            dailyTarget = dailyTarget,
            learnedCountBefore = learnedBefore,
            clearedMistakesCount = 0,
          )
        gainedXp += res.getOrDefault(if (wasCorrect) 10L else 2L)
        if (wasCorrect && progressSnapshot[item.id] == null) learnedBefore++
      }

      _localProgressState.value = nextLocalMap
      withContext(Dispatchers.IO) {
        LocalProgressStore.saveProgress(appContext, currentUserId, nextLocalMap)
      }

      val nextIndex = session.currentIndex + round.items.size
      val updatedPracticed = session.itemsPracticed + round.items.size
      val updatedCorrect = session.correctCount + roundCorrect
      val updatedXp = session.xpEarned + gainedXp

      if (nextIndex >= session.queue.size) {
        finishSession(
          session.copy(
            currentIndex = nextIndex,
            itemsPracticed = updatedPracticed,
            correctCount = updatedCorrect,
            xpEarned = updatedXp,
          ),
        )
      } else {
        val nextSession =
          session.copy(
            currentIndex = nextIndex,
            itemsPracticed = updatedPracticed,
            correctCount = updatedCorrect,
            xpEarned = updatedXp,
            lastItemAtMillis = System.currentTimeMillis(),
          )
        _activeSession.value = prepareCurrentQuestion(nextSession, catalog)
      }
    }
  }

  private suspend fun finishSession(session: StudySessionState) {
    val duration = ((System.currentTimeMillis() - session.startedAtMillis) / 1000L).coerceAtLeast(1L)
    val safeCat = SpacedRepetitionEngine.sanitizeCategoryId(session.sectionId ?: "ALL")
    repository.recordCompletedSession(
      userId = currentUserId,
      sessionId = session.sessionId,
      mode = session.mode,
      categoryId = safeCat,
      itemsPracticed = session.itemsPracticed.coerceAtLeast(1),
      correctCount = session.correctCount,
      xpAwarded = session.xpEarned,
      durationSeconds = duration,
    )
    _activeSession.value = session.copy(isCompleted = true, isSaving = false)
  }

  private fun prepareCurrentQuestion(
    session: StudySessionState,
    catalog: VocabularyCatalog,
  ): StudySessionState {
    if (session.mode == StudyMode.MATCHING) {
      val batch = session.queue.drop(session.currentIndex).take(4)
      val left = batch.map { MatchingTile(pairId = it.id, text = it.promptPrimary) }.shuffled()
      val right = batch.map { MatchingTile(pairId = it.id, text = it.meaningPrimary) }.shuffled()
      return session.copy(
        matchingRound = MatchingRoundState(items = batch, leftTiles = left, rightTiles = right),
      )
    }

    val item = session.currentItem ?: return session
    val shouldUseMcq =
      session.mode == StudyMode.MCQ ||
        ((session.mode == StudyMode.DAILY_REVISION || session.mode == StudyMode.MISTAKE_REVISION) && item.isMcqItem)

    if (!shouldUseMcq) {
      return session.copy(
        currentMcqOptions = emptyList(),
        currentMcqCorrectKey = null,
        selectedMcqKey = null,
        autoRecordedCorrect = null,
        isRevealed = false,
      )
    }

    if (item.isMcqItem && item.mcqOptions.isNotEmpty()) {
      return session.copy(
        currentMcqOptions = item.mcqOptions.entries.map { McqOptionDisplay(it.key, it.value) },
        currentMcqCorrectKey = item.mcqCorrectKey,
        selectedMcqKey = null,
        autoRecordedCorrect = null,
        isRevealed = false,
      )
    }

    // Synthesize 4-option MCQ from same-section (or fallback global) distractors
    val sectionPool =
      catalog.sections.firstOrNull { it.id == item.sectionId }?.studyItems.orEmpty()
    val sameSecDistractors =
      sectionPool
        .filter { it.id != item.id && it.meaningPrimary != item.meaningPrimary && it.meaningPrimary.isNotBlank() }
        .shuffled()
        .distinctBy { it.meaningPrimary }
        .take(3)
    val finalDistractors =
      if (sameSecDistractors.size >= 3) {
        sameSecDistractors
      } else {
        (sameSecDistractors +
          catalog.allItems
            .filter {
              !it.isMcqItem &&
                it.id != item.id &&
                it.meaningPrimary != item.meaningPrimary &&
                it.meaningPrimary.isNotBlank()
            }
            .shuffled()
            .distinctBy { it.meaningPrimary })
          .distinctBy { it.meaningPrimary }
          .take(3)
      }

    val choices = (finalDistractors.map { it.meaningPrimary } + item.meaningPrimary).shuffled()
    val keys = listOf("A", "B", "C", "D")
    val displays = choices.mapIndexed { idx, text -> McqOptionDisplay(keys[idx], text) }
    val correctKey = displays.firstOrNull { it.text == item.meaningPrimary }?.key ?: "A"
    return session.copy(
      currentMcqOptions = displays,
      currentMcqCorrectKey = correctKey,
      selectedMcqKey = null,
      autoRecordedCorrect = null,
      isRevealed = false,
    )
  }

  private fun computeMetrics(
    catalog: VocabularyCatalog,
    profile: UserProfile?,
    settings: UserSettings,
    progressMap: Map<String, ItemProgress>,
    dailyStats: List<DailyStat>,
  ): DashboardMetrics {
    val today = LocalDate.now()
    val todayEpoch = today.toEpochDay()
    val todayKey = today.toString()

    val todayStudied =
      if (profile != null && profile.todayEpochDay == todayEpoch) profile.todayStudiedCount.toInt()
      else 0
    val totalXp = profile?.totalXp ?: 0L
    val level = SpacedRepetitionEngine.levelForXp(totalXp)
    val (xpInLevel, xpForNext) = SpacedRepetitionEngine.xpProgressInCurrentLevel(totalXp)

    val effectiveStreak =
      when {
        profile == null -> 0
        profile.lastStudyEpochDay == todayEpoch || profile.lastStudyEpochDay == todayEpoch - 1L ->
          profile.currentStreak.toInt()
        else -> 0
      }

    val learnedCount = progressMap.values.count { it.repetitions >= 1L }
    val dueCount =
      catalog.allItems.count { item ->
        !item.isDuplicate && item.isAnswerableMcq &&
          (progressMap[item.id]?.let { it.dueEpochDay <= todayEpoch } == true)
      }
    val mistakeCount =
      progressMap.values.count { it.activeMistake || it.wrongCount > it.correctCount }

    val totalQ = profile?.totalQuestionsAnswered ?: 0L
    val totalC = profile?.totalCorrectAnswers ?: 0L
    val accuracy = if (totalQ > 0L) ((totalC * 100L) / totalQ).toInt() else 0

    val revAtt = profile?.revisionAttempts ?: 0L
    val revSucc = profile?.revisionSuccesses ?: 0L
    val revAccuracy = if (revAtt > 0L) ((revSucc * 100L) / revAtt).toInt() else 0

    val statsByDate = dailyStats.associateBy { it.dateKey }
    val formatter = DateTimeFormatter.ofPattern("EEE")
    val weekly =
      (6 downTo 0).map { daysAgo ->
        val d = today.minusDays(daysAgo.toLong())
        val key = d.toString()
        val stat = statsByDate[key]
        DayActivityPoint(
          dateKey = key,
          shortLabel = d.format(formatter).take(2),
          studiedCount = (stat?.studiedCount ?: 0L).toInt(),
          xpEarned = (stat?.xpEarned ?: 0L).toInt(),
        )
      }

    val catPerf =
      catalog.sections.map { sec ->
        val secAll = (sec.studyItems + sec.mcqItems)
        val uniqueCount = secAll.count { !it.isDuplicate }
        val catProg = secAll.filter { !it.isDuplicate }.mapNotNull { progressMap[it.id] }
        val catCorrect = catProg.sumOf { it.correctCount }
        val catWrong = catProg.sumOf { it.wrongCount }
        val catTotal = catCorrect + catWrong
        val catAcc = if (catTotal > 0L) ((catCorrect * 100L) / catTotal).toInt() else 0
        CategoryPerformance(
          sectionId = sec.id,
          sectionTitle = sec.title,
          shortTitle = sec.shortTitle,
          isBuiltIn = sec.isBuiltIn,
          totalUnique = uniqueCount,
          rawCount = secAll.size,
          mcqCount = sec.mcqItems.size,
          learnedCount = catProg.count { it.repetitions >= 1L },
          dueCount = catProg.count { it.dueEpochDay <= todayEpoch },
          mistakeCount = catProg.count { it.activeMistake || it.wrongCount > it.correctCount },
          highDifficultyCount =
            catProg.count { SpacedRepetitionEngine.difficultyPriorityScore(it) >= 4.0 },
          accuracyPercent = catAcc,
        )
      }

    val forgotten =
      progressMap.values
        .filter { it.lapses > 0L || it.wrongCount > 0L }
        .sortedByDescending { SpacedRepetitionEngine.difficultyPriorityScore(it) }
        .mapNotNull { prog -> catalog.itemsById[prog.id]?.let { it to prog } }
        .take(12)

    return DashboardMetrics(
      todayStudied = todayStudied,
      dailyTarget = settings.dailyTarget.toInt(),
      currentStreak = effectiveStreak,
      longestStreak = (profile?.longestStreak ?: 0L).toInt(),
      totalXp = totalXp,
      level = level,
      xpInLevel = xpInLevel,
      xpForNextLevel = xpForNext,
      wordsLearned = learnedCount,
      totalUniqueVocabulary = catalog.summary.totalUniqueItems,
      revisionDueCount = dueCount,
      mistakeCount = mistakeCount,
      overallAccuracyPercent = accuracy,
      revisionSuccessPercent = revAccuracy,
      totalQuestionsAnswered = totalQ,
      totalStudySeconds = profile?.totalStudySeconds ?: 0L,
      dailyChallengeDone = profile?.dailyChallengeDate == todayKey && profile.dailyChallengeCompleted,
      unlockedAchievements = profile?.unlockedAchievements?.toSet().orEmpty(),
      weeklyActivity = weekly,
      categoryPerformance = catPerf,
      frequentlyForgotten = forgotten,
    )
  }

  private fun mergeProgressMaps(
    local: Map<String, ItemProgress>,
    remote: Map<String, ItemProgress>,
  ): Map<String, ItemProgress> {
    if (local.isEmpty()) return remote
    if (remote.isEmpty()) return local
    val merged = LinkedHashMap<String, ItemProgress>(local.size + remote.size)
    merged.putAll(local)
    remote.forEach { (id, remoteProg) ->
      val localProg = merged[id]
      if (localProg == null) {
        merged[id] = remoteProg
      } else {
        val remoteAttempts = remoteProg.correctCount + remoteProg.wrongCount + remoteProg.lapses
        val localAttempts = localProg.correctCount + localProg.wrongCount + localProg.lapses
        merged[id] = if (remoteAttempts >= localAttempts) remoteProg else localProg
      }
    }
    return merged
  }

  private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
    generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()

  private companion object {
    const val TAG = "MainViewModel"
  }
}
