package com.lumo.store.platform

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SessionInstall.onResult(context, intent)
    }
}

/**
 * Native Android PackageInstaller session handler supporting both single APKs
 * and split APK bundles (.apks, .xapk, .apkm).
 */
object SessionInstall {
    private val sessions = ConcurrentHashMap<Int, CompletableDeferred<Pair<Int, String?>>>()

    suspend fun commit(
        ctx: Context,
        files: List<File>,
        packageName: String? = null
    ): Pair<Int, String?> = withContext(Dispatchers.IO) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            if (!packageName.isNullOrBlank()) setAppPackageName(packageName)
            setSize(files.sumOf { it.length() })
            setInstallReason(PackageManager.INSTALL_REASON_USER)
        }
        val sessionId = pi.createSession(params)
        val deferred = CompletableDeferred<Pair<Int, String?>>()
        sessions[sessionId] = deferred

        try {
            pi.openSession(sessionId).use { session ->
                files.forEachIndexed { idx, file ->
                    val name = if (idx == 0) "base.apk" else "split$idx.apk"
                    session.openWrite(name, 0, file.length()).use { out ->
                        file.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                }
                val intent = Intent(ctx, InstallReceiver::class.java).setPackage(ctx.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                val sender = PendingIntent.getBroadcast(ctx, sessionId, intent, flags).intentSender
                session.commit(sender)
            }
            withTimeoutOrNull(4 * 60_000L) { deferred.await() }
                ?: (PackageInstaller.STATUS_FAILURE to "Installer timed out")
        } catch (e: Exception) {
            runCatching { pi.abandonSession(sessionId) }
            PackageInstaller.STATUS_FAILURE to (e.message ?: "Session install failed")
        } finally {
            sessions.remove(sessionId)
        }
    }

    fun onResult(ctx: Context, intent: Intent): Boolean {
        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val deferred = sessions[sessionId] ?: return false
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            @Suppress("DEPRECATION")
            val confirmIntent = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            if (confirmIntent != null) {
                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { ctx.startActivity(confirmIntent) }.onFailure {
                    deferred.complete(PackageInstaller.STATUS_FAILURE to "Could not open install prompt")
                }
                return true
            }
        }

        deferred.complete(status to intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        return true
    }
}
