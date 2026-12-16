package com.zendoc.studio.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

data class PrivacyAuditReport(
    val requestedPermissions: List<String>,
    val hasInternetPermission: Boolean,
    val hasStoragePermission: Boolean
)

/**
 * Inspects this APK's own manifest at runtime via PackageManager
 * so users can verify offline zero-permission guarantees live.
 */
object PermissionAuditor {

    fun inspectSelf(context: Context): PrivacyAuditReport {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        }

        val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
        val hasInternet = perms.any { it.contains("INTERNET", ignoreCase = true) }
        val hasStorage = perms.any {
            it.contains("STORAGE", ignoreCase = true) ||
                it.contains("READ_MEDIA", ignoreCase = true)
        }

        return PrivacyAuditReport(
            requestedPermissions = perms,
            hasInternetPermission = hasInternet,
            hasStoragePermission = hasStorage
        )
    }

    fun openAppSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
