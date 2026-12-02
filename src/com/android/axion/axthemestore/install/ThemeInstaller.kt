/*
 * Copyright (C) 2025-2026 AxionOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.axion.axthemestore.install

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicInteger

class ThemeInstaller(private val context: Context) {

    companion object {
        private const val TAG = "ThemeInstaller"
        private const val INSTALL_ACTION = "com.android.axion.axthemestore.INSTALL_COMPLETE"
        private const val UNINSTALL_ACTION = "com.android.axion.axthemestore.UNINSTALL_COMPLETE"
        private const val EXTRA_REQUEST_PACKAGE = "com.android.axion.axthemestore.EXTRA_REQUEST_PACKAGE"
        private val requestCodeCounter = AtomicInteger(1000)
    }

    sealed class InstallResult {
        data object Success : InstallResult()
        data class Failure(val errorCode: Int, val errorMessage: String?) : InstallResult()
    }

    private fun extractConfirmIntent(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
    }

    fun installTheme(apkFile: File, packageName: String): Flow<InstallResult> = callbackFlow {
        val packageInstaller = context.packageManager.packageInstaller

        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(packageName)

        val sessionId = try {
            packageInstaller.createSession(params)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create install session for $packageName", e)
            trySend(InstallResult.Failure(-1, e.message))
            close()
            return@callbackFlow
        }

        var committed = false

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val receivedSessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                if (receivedSessionId != sessionId) {
                    return
                }

                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                Log.d(TAG, "Install status for session=$sessionId ($packageName): $status, message=$message")

                when (status) {
                    PackageInstaller.STATUS_SUCCESS -> {
                        trySend(InstallResult.Success)
                        close()
                    }
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = extractConfirmIntent(intent)
                        if (confirmIntent != null) {
                            try {
                                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(confirmIntent)
                                // Keep callbackFlow and receiver alive until final install status arrives.
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to launch install confirmation for $packageName", e)
                                trySend(InstallResult.Failure(status, e.message))
                                close()
                            }
                        } else {
                            Log.e(TAG, "STATUS_PENDING_USER_ACTION without EXTRA_INTENT for $packageName")
                            trySend(InstallResult.Failure(status, message))
                            close()
                        }
                    }
                    else -> {
                        trySend(InstallResult.Failure(status, message))
                        close()
                    }
                }
            }
        }

        context.registerReceiver(
            receiver,
            IntentFilter(INSTALL_ACTION),
            Context.RECEIVER_NOT_EXPORTED
        )

        try {
            packageInstaller.openSession(sessionId).use { session ->
                try {
                    session.openWrite("theme.apk", 0, apkFile.length()).use { outputStream ->
                        FileInputStream(apkFile).use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                        session.fsync(outputStream)
                    }

                    val statusIntent = Intent(INSTALL_ACTION)
                        .setPackage(context.packageName)
                        .putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                    val pendingIntent = PendingIntent.getBroadcast(
                        context,
                        sessionId,
                        statusIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    )

                    session.commit(pendingIntent.intentSender)
                    committed = true
                    Log.d(TAG, "Install session $sessionId committed for: ${apkFile.name}")
                } catch (e: Exception) {
                    runCatching { session.abandon() }
                        .onFailure { Log.w(TAG, "Failed to abandon install session $sessionId", it) }
                    throw e
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to install APK for $packageName", e)
            if (!committed) {
                runCatching { packageInstaller.abandonSession(sessionId) }
                    .onFailure { Log.w(TAG, "Failed to abandon session $sessionId after error", it) }
            }
            trySend(InstallResult.Failure(-1, e.message))
            close()
        }

        awaitClose {
            if (!committed) {
                runCatching { packageInstaller.abandonSession(sessionId) }
                    .onFailure { Log.w(TAG, "Failed to abandon uncommitted session $sessionId", it) }
            }
            try {
                context.unregisterReceiver(receiver)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to unregister install receiver for session $sessionId", e)
            }
        }
    }

    fun uninstallTheme(packageName: String): Flow<InstallResult> = callbackFlow {
        val requestCode = requestCodeCounter.incrementAndGet()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val targetPackage = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
                    ?: intent.getStringExtra(EXTRA_REQUEST_PACKAGE)
                if (targetPackage != packageName) {
                    return
                }

                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                Log.d(TAG, "Uninstall status for $packageName: $status, message=$message")

                when (status) {
                    PackageInstaller.STATUS_SUCCESS -> {
                        trySend(InstallResult.Success)
                        close()
                    }
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        val confirmIntent = extractConfirmIntent(intent)
                        if (confirmIntent != null) {
                            try {
                                confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(confirmIntent)
                                // Keep callbackFlow and receiver alive until final uninstall status arrives.
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to launch uninstall confirmation for $packageName", e)
                                trySend(InstallResult.Failure(status, e.message))
                                close()
                            }
                        } else {
                            Log.e(TAG, "Uninstall STATUS_PENDING_USER_ACTION without EXTRA_INTENT for $packageName")
                            trySend(InstallResult.Failure(status, message))
                            close()
                        }
                    }
                    else -> {
                        trySend(InstallResult.Failure(status, message))
                        close()
                    }
                }
            }
        }

        context.registerReceiver(
            receiver,
            IntentFilter(UNINSTALL_ACTION),
            Context.RECEIVER_NOT_EXPORTED
        )

        try {
            val statusIntent = Intent(UNINSTALL_ACTION)
                .setPackage(context.packageName)
                .putExtra(EXTRA_REQUEST_PACKAGE, packageName)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                statusIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )

            context.packageManager.packageInstaller.uninstall(packageName, pendingIntent.intentSender)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to uninstall package $packageName", e)
            trySend(InstallResult.Failure(-1, e.message))
            close()
        }

        awaitClose {
            try {
                context.unregisterReceiver(receiver)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to unregister uninstall receiver for $packageName", e)
            }
        }
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
