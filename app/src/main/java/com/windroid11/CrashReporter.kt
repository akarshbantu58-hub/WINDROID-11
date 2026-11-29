package com.windroid11

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Persists the latest fatal or explicitly recorded error for copying from the app. */
object CrashReporter {
    private const val TAG = "WinDroidCrash"
    private const val REPORT_FILE = "windroid-crash-report.txt"
    @Volatile private var installed = false

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                record(appContext, "UNCAUGHT EXCEPTION on thread ${thread.name}", error)
            } catch (writeError: Throwable) {
                Log.e(TAG, "Could not save crash report", writeError)
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
        installed = true
    }

    fun record(context: Context, source: String, error: Throwable) {
        val report = buildString {
            appendLine("WINDROID 11 — CRASH REPORT")
            appendLine("Time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date()))
            appendLine("Source: " + source)
            appendLine("App: " + appVersion(context))
            appendLine("Package: " + context.packageName)
            appendLine("Android: " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")")
            appendLine("Device: " + Build.MANUFACTURER + " " + Build.MODEL)
            appendLine()
            appendLine("ERROR")
            appendLine(error.javaClass.name + ": " + (error.message ?: "(no message)"))
            appendLine()
            appendLine("STACK TRACE")
            val writer = StringWriter()
            error.printStackTrace(PrintWriter(writer))
            append(writer.toString())
            var cause = error.cause
            var depth = 0
            while (cause != null && depth < 8) {
                appendLine()
                appendLine("CAUSE ${depth + 1}: ${cause.javaClass.name}: ${cause.message}")
                val causeWriter = StringWriter()
                cause.printStackTrace(PrintWriter(causeWriter))
                append(causeWriter.toString())
                cause = cause.cause
                depth++
            }
        }
        File(context.filesDir, REPORT_FILE).writeText(report)
        Log.e(TAG, report)
    }

    fun read(context: Context): String? {
        val file = File(context.filesDir, REPORT_FILE)
        return if (file.isFile) runCatching { file.readText() }.getOrNull() else null
    }

    fun copyLatest(context: Context): Boolean {
        val report = read(context) ?: return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WinDroid crash report", report))
        return true
    }

    fun clear(context: Context) {
        File(context.filesDir, REPORT_FILE).delete()
    }

    private fun appVersion(context: Context): String = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.versionName ?: "unknown"} (${info.longVersionCode})"
    }.getOrDefault("unknown")
}
