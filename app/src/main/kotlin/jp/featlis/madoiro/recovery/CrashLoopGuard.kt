package jp.featlis.madoiro.recovery

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class CrashLoopState(
    val crashTimestampsMs: List<Long> = emptyList(),
    val activeSession: Boolean = false,
    val sessionStartMs: Long = 0L,
    val crashRecordedForSession: Boolean = false,
)

interface CrashStateStore {
    fun read(): CrashLoopState
    fun write(state: CrashLoopState)
    fun clear()
}

class CrashLoopPolicy(
    private val store: CrashStateStore,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun recordCrash(nowMs: Long = clock()): Boolean {
        val state = store.read()
        val recent = pruneWindow(state.crashTimestampsMs, nowMs) + nowMs
        store.write(
            CrashLoopState(
                crashTimestampsMs = recent,
                activeSession = false,
                sessionStartMs = state.sessionStartMs,
                crashRecordedForSession = true,
            ),
        )
        return recent.size >= CrashLoopGuard.CRASH_THRESHOLD
    }

    fun recordLaunchAndShouldEnterSafeMode(nowMs: Long = clock()): Boolean {
        val state = store.read()
        val timestamps = pruneWindow(state.crashTimestampsMs, nowMs).toMutableList()

        if (state.activeSession && !state.crashRecordedForSession) {
            val elapsed = nowMs - state.sessionStartMs
            if (elapsed in 0L..CrashLoopGuard.WINDOW_MS) {
                timestamps.add(state.sessionStartMs)
            }
        }

        val recent = pruneWindow(timestamps, nowMs)
        if (recent.size >= CrashLoopGuard.CRASH_THRESHOLD) {
            store.write(
                CrashLoopState(
                    crashTimestampsMs = recent,
                    activeSession = false,
                    sessionStartMs = 0L,
                    crashRecordedForSession = false,
                ),
            )
            return true
        }

        store.write(
            CrashLoopState(
                crashTimestampsMs = recent,
                activeSession = true,
                sessionStartMs = nowMs,
                crashRecordedForSession = false,
            ),
        )
        return false
    }

    fun markPaused() {
        val state = store.read()
        if (state.activeSession) {
            store.write(state.copy(activeSession = false))
        }
    }

    fun markStable() {
        store.write(CrashLoopState())
    }

    fun clearAll() {
        store.clear()
    }

    private fun pruneWindow(timestamps: List<Long>, nowMs: Long): List<Long> {
        return timestamps.filter { ts ->
            val age = nowMs - ts
            age in 0L..CrashLoopGuard.WINDOW_MS
        }
    }
}

private class SharedPreferencesCrashStateStore(
    private val prefs: SharedPreferences,
) : CrashStateStore {

    override fun read(): CrashLoopState {
        val rawTimestamps = prefs.getString(KEY_CRASH_TIMESTAMPS, "").orEmpty()
        val timestamps = rawTimestamps
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
        return CrashLoopState(
            crashTimestampsMs = timestamps,
            activeSession = prefs.getBoolean(KEY_ACTIVE_SESSION, false),
            sessionStartMs = prefs.getLong(KEY_SESSION_START_MS, 0L),
            crashRecordedForSession = prefs.getBoolean(KEY_CRASH_RECORDED_FOR_SESSION, false),
        )
    }

    @SuppressLint("ApplySharedPref")
    override fun write(state: CrashLoopState) {
        prefs.edit()
            .putString(KEY_CRASH_TIMESTAMPS, state.crashTimestampsMs.joinToString(","))
            .putBoolean(KEY_ACTIVE_SESSION, state.activeSession)
            .putLong(KEY_SESSION_START_MS, state.sessionStartMs)
            .putBoolean(KEY_CRASH_RECORDED_FOR_SESSION, state.crashRecordedForSession)
            .commit()
    }

    @SuppressLint("ApplySharedPref")
    override fun clear() {
        prefs.edit().clear().commit()
    }

    private companion object {
        const val KEY_CRASH_TIMESTAMPS = "crash_timestamps_ms"
        const val KEY_ACTIVE_SESSION = "active_session"
        const val KEY_SESSION_START_MS = "session_start_ms"
        const val KEY_CRASH_RECORDED_FOR_SESSION = "crash_recorded_for_session"
    }
}

object CrashLoopGuard {

    const val WINDOW_MS = 15_000L
    const val CRASH_THRESHOLD = 3
    const val STABLE_DURATION_MS = 5_000L

    private const val PREFS_NAME = "madoiro_crash_loop_guard"
    private const val CRASH_LOG_FILE = "last_crash.log"
    private const val MAX_LOG_CHARS = 16_384

    private val installed = AtomicBoolean(false)

    fun install(application: Application) {
        if (!installed.compareAndSet(false, true)) return

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val nowMs = System.currentTimeMillis()
            runCatching { writeCrashLog(application, nowMs, thread, throwable) }
            val thresholdReached = runCatching { policy(application).recordCrash(nowMs) }
                .getOrDefault(false)
            if (thresholdReached) {
                runCatching { SafeModeActivity.launch(application) }
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun recordLaunchAndShouldEnterSafeMode(context: Context): Boolean {
        return policy(context).recordLaunchAndShouldEnterSafeMode()
    }

    fun markPaused(context: Context) {
        policy(context).markPaused()
    }

    fun markStable(context: Context) {
        policy(context).markStable()
    }

    fun readLastCrashLog(context: Context): String? {
        val file = File(context.filesDir, CRASH_LOG_FILE)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    fun clearAll(context: Context) {
        policy(context).clearAll()
        runCatching {
            val file = File(context.filesDir, CRASH_LOG_FILE)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    private fun policy(context: Context): CrashLoopPolicy {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return CrashLoopPolicy(SharedPreferencesCrashStateStore(prefs))
    }

    private fun writeCrashLog(
        context: Context,
        timestampMs: Long,
        thread: Thread,
        throwable: Throwable,
    ) {
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)
        val stackTrace = StringWriter().also { sw ->
            PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
        }.toString()

        val header = buildString {
            appendLine("Time: ${formatter.format(Date(timestampMs))}")
            appendLine("Thread: ${thread.name}")
            appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message.orEmpty()}")
            appendLine()
            append(stackTrace)
        }

        val sanitized = if (header.length > MAX_LOG_CHARS) {
            header.take(MAX_LOG_CHARS)
        } else {
            header
        }
        File(context.filesDir, CRASH_LOG_FILE).writeText(sanitized, Charsets.UTF_8)
    }
}
