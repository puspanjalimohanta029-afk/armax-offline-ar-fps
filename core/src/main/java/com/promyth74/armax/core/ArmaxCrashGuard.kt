package com.promyth74.armax.core

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Built-in on-phone crash guard & diagnostic logger for Armax (Made by promyth 74).
 *
 * Installs a global UncaughtExceptionHandler in ArmaxApplication.onCreate() that
 * persists full device metadata and stack trace to `filesDir/last_crash.txt` (plus
 * an unread alert marker `filesDir/last_crash_unread.flag`) before delegating cleanly
 * to the platform default handler.
 */
object ArmaxCrashGuard {

    private const val TAG = "ArmaxCrashGuard"
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val UNREAD_FLAG_NAME = "last_crash_unread.flag"
    private const val MAX_LOG_CHARS = 32_768

    @Volatile
    private var installed = false

    fun install(context: Context, versionName: String, versionCode: Int) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val report = formatReport(
                    threadName = thread.name,
                    throwable = throwable,
                    versionName = versionName,
                    versionCode = versionCode,
                )
                val crashFile = File(appContext.filesDir, CRASH_FILE_NAME)
                crashFile.writeText(report)
                File(appContext.filesDir, UNREAD_FLAG_NAME).writeText(System.currentTimeMillis().toString())
                Log.e(TAG, "Saved crash report to ${crashFile.absolutePath}")
            }.onFailure { err ->
                Log.e(TAG, "Failed writing crash report: ${err.message}")
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun hasUnreadCrash(context: Context): Boolean = runCatching {
        val flag = File(context.applicationContext.filesDir, UNREAD_FLAG_NAME)
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        flag.isFile && file.isFile && file.length() > 0L
    }.getOrDefault(false)

    fun readLastCrash(context: Context): String? = runCatching {
        val file = File(context.applicationContext.filesDir, CRASH_FILE_NAME)
        if (!file.isFile || file.length() == 0L) null else file.readText().take(MAX_LOG_CHARS)
    }.getOrNull()

    fun markCrashDismissed(context: Context) {
        runCatching {
            val flag = File(context.applicationContext.filesDir, UNREAD_FLAG_NAME)
            if (flag.exists()) flag.delete()
        }
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val dir = context.applicationContext.filesDir
            File(dir, UNREAD_FLAG_NAME).takeIf { it.exists() }?.delete()
            File(dir, CRASH_FILE_NAME).takeIf { it.exists() }?.delete()
        }
    }

    fun formatReport(
        threadName: String,
        throwable: Throwable,
        versionName: String,
        versionCode: Int,
        timestampMs: Long = System.currentTimeMillis(),
    ): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US).format(Date(timestampMs))
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stackTrace = sw.toString()
        val abis = runCatching { Build.SUPPORTED_ABIS.joinToString(", ") }.getOrDefault("unknown")
        val model = runCatching { "${Build.MANUFACTURER} ${Build.MODEL}" }.getOrDefault("unknown")
        val release = runCatching { Build.VERSION.RELEASE }.getOrDefault("unknown")
        val sdkInt = runCatching { Build.VERSION.SDK_INT }.getOrDefault(0)
        return buildString {
            appendLine("=== ARMAX CRASH REPORT ===")
            appendLine("Time: $dateStr")
            appendLine("App: Armax v$versionName (versionCode=$versionCode)")
            appendLine("Device: $model")
            appendLine("Android: $release (API $sdkInt)")
            appendLine("ABIs: $abis")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable.javaClass.name}: ${throwable.message ?: "(no message)"}")
            appendLine("--- STACK TRACE ---")
            append(stackTrace)
        }.take(MAX_LOG_CHARS)
    }
}
