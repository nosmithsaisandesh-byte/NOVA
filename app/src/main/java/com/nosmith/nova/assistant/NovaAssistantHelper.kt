package com.nosmith.nova.assistant

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Checks Android default digital assistant eligibility/status and builds
 * platform-supported intents + honest OEM power-button limitation notes.
 */
object NovaAssistantHelper {

    fun isNovaDefaultAssistant(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                return true
            }
        }
        val current = runCatching {
            Settings.Secure.getString(context.contentResolver, "assistant")
        }.getOrNull().orEmpty()
        return current.contains(context.packageName, ignoreCase = true)
    }

    fun isRoleRequestSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val rm = context.getSystemService(RoleManager::class.java) ?: return false
        return rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT)
    }

    fun createAssistantSetupIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                return rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }

    fun getOemLimitationNote(): String {
        val mfg = Build.MANUFACTURER.orEmpty()
        return if (mfg.equals("Xiaomi", ignoreCase = true) || mfg.equals("Redmi", ignoreCase = true)) {
            "On Redmi / HyperOS, the hardware power-button long-press is system-controlled. Enable 'Launch Digital Assistant' in System Gesture Shortcuts and select NOVA, or use the Quick Settings tile, app shortcut, or Hold Orb fallback."
        } else {
            "Android restricts hardware power-key interception to the system-selected Digital Assistant. Set NOVA as Default Assistant if supported, or use the Quick Settings tile, launcher shortcut, or Hold Orb fallback."
        }
    }
}
