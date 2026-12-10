package com.ibng.typemaster.ui.typing

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ibng.typemaster.data.local.TypeMasterDatabase
import com.ibng.typemaster.data.repository.TypeMasterRepository
import com.ibng.typemaster.domain.engine.ContentProvider
import com.ibng.typemaster.domain.engine.Metrics
import com.ibng.typemaster.domain.engine.TypingEngine
import com.ibng.typemaster.domain.engine.UnitState
import com.ibng.typemaster.domain.models.Lesson
import com.ibng.typemaster.domain.models.TestConfig
import com.ibng.typemaster.domain.models.TestMode
import com.ibng.typemaster.domain.models.TestResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Phase { IDLE, READY, RUNNING, PAUSED, FINISHED }

data class PassageState(
    val units: List<String> = emptyList(),
    val states: List<UnitState> = emptyList(),
    val cursor: Int = 0,
    /** The unit the user should type next (null in Zen mode or when finished). */
    val next: String? = null
)

data class LiveStats(
    val elapsedMs: Long = 0L,
    val timeLeftMs: Long? = null,
    val wpm: Double = 0.0,
    val cpm: Double = 0.0,
    val accuracy: Double? = null,
    val correct: Int = 0,
    val errors: Int = 0
)

data class KeyboardPrefs(
    val show: Boolean = true,
    val fingerZones: Boolean = true,
    val homeRow: Boolean = true
)

data class KeyPress(val unit: String, val seq: Int)

class TypingViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TypeMasterDatabase.getInstance(application)
    private val repository = TypeMasterRepository(database.typeMasterDao(), database)
    val recentSessions = repository.recentSessions
    val lessonProgress = repository.lessonProgress

    private val _config = MutableStateFlow(TestConfig())
    val config: StateFlow<TestConfig> = _config.asStateFlow()

    private val _phase = MutableStateFlow(Phase.IDLE)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    private val _passage = MutableStateFlow(PassageState())
    val passage: StateFlow<PassageState> = _passage.asStateFlow()

    private val _live = MutableStateFlow(LiveStats())
    val live: StateFlow<LiveStats> = _live.asStateFlow()

    private val _result = MutableStateFlow<TestResult?>(null)
    val result: StateFlow<TestResult?> = _result.asStateFlow()

    /** Incremented on every new/restarted test so the UI can reset its input field. */
    private val _session = MutableStateFlow(0)
    val session: StateFlow<Int> = _session.asStateFlow()

    private val _fontScale = MutableStateFlow(1f)
    val fontScale: StateFlow<Float> = _fontScale.asStateFlow()
    private val _showTimer = MutableStateFlow(true)
    val showTimer: StateFlow<Boolean> = _showTimer.asStateFlow()
    private val _typingWidth = MutableStateFlow(100)
    val typingWidth: StateFlow<Int> = _typingWidth.asStateFlow()

    fun applyAppSettings(font: Float, width: Int, timer: Boolean, keyboard: Boolean) {
        _fontScale.value = font.coerceIn(0.8f, 1.5f)
        _typingWidth.value = width.coerceIn(60, 100)
        _showTimer.value = timer
        _keyboardPrefs.update { it.copy(show = keyboard) }
    }

    private val _sessionConfig = MutableStateFlow(TestConfig())
    /** The configuration of the running/last session (a lesson uses its own language and text). */
    val sessionConfig: StateFlow<TestConfig> = _sessionConfig.asStateFlow()

    private val _sessionTitle = MutableStateFlow("")
    val sessionTitle: StateFlow<String> = _sessionTitle.asStateFlow()

    private val _keyboardPrefs = MutableStateFlow(KeyboardPrefs())
    val keyboardPrefs: StateFlow<KeyboardPrefs> = _keyboardPrefs.asStateFlow()

    private val _pressed = MutableStateFlow<KeyPress?>(null)
    val pressed: StateFlow<KeyPress?> = _pressed.asStateFlow()
    private var pressSeq = 0

    private var activeLesson: Lesson? = null
    private var runConfig = TestConfig()
    private var engine = TypingEngine("")
    private var startMark = 0L
    private var pausedTotal = 0L
    private var pauseMark = 0L
    private var ticker: Job? = null

    private val samples = ArrayList<Double>()
    private var lastSampleSec = 0
    private var lastSampleCorrect = 0

    val typedText: String get() = engine.typedText

    fun setConfig(transform: (TestConfig) -> TestConfig) {
        _config.update(transform)
    }

    fun adjustFont(delta: Float) {
        _fontScale.update { (it + delta).coerceIn(0.7f, 2.0f) }
    }

    fun startTest() {
        activeLesson = null
        prepare()
    }

    fun startLesson(lesson: Lesson) {
        activeLesson = lesson
        prepare()
    }

    fun setKeyboardPrefs(transform: (KeyboardPrefs) -> KeyboardPrefs) {
        _keyboardPrefs.update(transform)
    }

    private fun prepare() {
        ticker?.cancel()
        val lesson = activeLesson
        runConfig = if (lesson != null) {
            TestConfig(language = lesson.language, mode = TestMode.CUSTOM, customText = lesson.text)
        } else {
            _config.value
        }
        _sessionConfig.value = runConfig
        _sessionTitle.value = lesson?.title ?: buildString {
            append(runConfig.language.label).append(" · ").append(runConfig.mode.label)
            if (runConfig.mode == TestMode.TIME) append(" · ").append(runConfig.durationSeconds).append("s")
        }
        _pressed.value = null
        engine = TypingEngine(ContentProvider.passage(runConfig), zen = runConfig.mode == TestMode.ZEN)
        startMark = 0L
        pausedTotal = 0L
        pauseMark = 0L
        samples.clear()
        lastSampleSec = 0
        lastSampleCorrect = 0
        _result.value = null
        _phase.value = Phase.READY
        _session.update { it + 1 }
        publishPassage()
        publishLive(0L)
    }

    fun restart() = prepare()

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { repository.deleteSession(id) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun abort() {
        ticker?.cancel()
        _phase.value = Phase.IDLE
    }

    /**
     * Called with the complete text of the input field. Returns the text the field
     * should now contain (it may differ if input was rejected or truncated).
     */
    fun onInput(raw: String): String {
        val ph = _phase.value
        if (ph != Phase.READY && ph != Phase.RUNNING) return engine.typedText
        // Paste policy: a single change that adds a large chunk is treated as a paste and ignored.
        if (raw.length - engine.typedText.length > MAX_SINGLE_INSERT) return engine.typedText

        if (ph == Phase.READY && raw.isNotEmpty()) startTimer()
        val before = engine.typed.size
        engine.update(raw)
        if (engine.typed.size > before) press(engine.typed.last())

        val c = runConfig
        if (c.mode == TestMode.TIME && engine.target.size - engine.typed.size < 150) {
            engine.appendTarget(" " + ContentProvider.words(c.language, 50))
        }
        publishPassage()
        publishLive(elapsedMs())
        if (engine.isComplete) finish()
        return engine.typedText
    }

    fun pause() {
        if (_phase.value != Phase.RUNNING) return
        ticker?.cancel()
        pauseMark = SystemClock.elapsedRealtime()
        _phase.value = Phase.PAUSED
        publishLive(elapsedMs())
    }

    fun resume() {
        if (_phase.value != Phase.PAUSED) return
        pausedTotal += SystemClock.elapsedRealtime() - pauseMark
        _phase.value = Phase.RUNNING
        startTicker()
    }

    /** Used by Zen mode's Finish button. */
    fun finishNow() = finish()

    private fun press(unit: String) {
        val seq = ++pressSeq
        _pressed.value = KeyPress(unit, seq)
        viewModelScope.launch {
            delay(150)
            if (_pressed.value?.seq == seq) _pressed.value = null
        }
    }

    private fun startTimer() {
        startMark = SystemClock.elapsedRealtime()
        pausedTotal = 0L
        _phase.value = Phase.RUNNING
        startTicker()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(100)
                tick()
            }
        }
    }

    private fun tick() {
        if (_phase.value != Phase.RUNNING) return
        val elapsed = elapsedMs()
        val c = runConfig
        if (c.mode == TestMode.TIME && elapsed >= c.durationSeconds * 1000L) {
            finish(c.durationSeconds * 1000L)
            return
        }
        recordSamples(elapsed)
        publishLive(elapsed)
    }

    private fun elapsedMs(): Long = when (_phase.value) {
        Phase.RUNNING -> SystemClock.elapsedRealtime() - startMark - pausedTotal
        Phase.PAUSED -> pauseMark - startMark - pausedTotal
        else -> 0L
    }

    private fun recordSamples(elapsed: Long) {
        val sec = (elapsed / 1000L).toInt()
        if (sec > lastSampleSec) {
            val correct = engine.correctChars()
            val span = sec - lastSampleSec
            val wpm = (correct - lastSampleCorrect) * 12.0 / span
            repeat(span) { samples.add(wpm.coerceAtLeast(0.0)) }
            lastSampleCorrect = correct
            lastSampleSec = sec
        }
    }

    private fun finish(forcedElapsed: Long? = null) {
        val ph = _phase.value
        if (ph == Phase.FINISHED || ph == Phase.IDLE) return
        ticker?.cancel()
        val elapsed = forcedElapsed ?: elapsedMs()
        recordSamples(elapsed)
        val correct = engine.correctChars()
        val total = engine.correctKeystrokes + engine.errorKeystrokes
        _result.value = TestResult(
            config = runConfig,
            wpm = Metrics.wpm(correct, elapsed),
            cpm = Metrics.cpm(correct, elapsed),
            accuracy = Metrics.accuracy(engine.correctKeystrokes, total),
            correctChars = correct,
            incorrectChars = engine.incorrectChars(),
            correctKeystrokes = engine.correctKeystrokes,
            errorKeystrokes = engine.errorKeystrokes,
            durationMs = elapsed,
            consistency = Metrics.consistency(samples),
            weakKeys = engine.weakKeys()
        )
        publishPassage()
        publishLive(elapsed)
        _phase.value = Phase.FINISHED
        val completedResult = _result.value
        if (completedResult != null) {
            val title = _sessionTitle.value
            val lesson = activeLesson
            viewModelScope.launch {
                repository.saveResult(completedResult, title, lesson)
            }
        }
    }

    private fun publishPassage() {
        val next = if (engine.zen || _phase.value == Phase.FINISHED) null else engine.target.getOrNull(engine.cursorIndex)
        _passage.value = PassageState(engine.displayUnits(), engine.displayStates(), engine.cursorIndex, next)
    }

    private fun publishLive(elapsed: Long) {
        val c = runConfig
        val correct = engine.correctChars()
        val total = engine.correctKeystrokes + engine.errorKeystrokes
        // Live speed is shown only after 2 s to avoid meaningless spikes from tiny time windows.
        val showSpeed = elapsed >= 2000L
        _live.value = LiveStats(
            elapsedMs = elapsed,
            timeLeftMs = if (c.mode == TestMode.TIME) (c.durationSeconds * 1000L - elapsed).coerceAtLeast(0L) else null,
            wpm = if (showSpeed) Metrics.wpm(correct, elapsed) else 0.0,
            cpm = if (showSpeed) Metrics.cpm(correct, elapsed) else 0.0,
            accuracy = if (total == 0) null else Metrics.accuracy(engine.correctKeystrokes, total),
            correct = correct,
            errors = engine.errorKeystrokes
        )
    }

    private companion object {
        const val MAX_SINGLE_INSERT = 25
    }
}
