package com.mika.ai.os

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.ContextCompat
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class PermissionAuditRow(
    val name: String,
    val granted: Boolean,
    val purpose: String
)

object SecurityManager {
    private const val KEY_ALIAS = "mika_ai_v10_master_aes_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(KEY_ALIAS)) {
            (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        } else {
            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            kg.init(spec)
            kg.generateKey()
        }
    }.getOrNull()

    fun encryptSecret(plainText: String): String {
        if (plainText.isBlank()) return ""
        return runCatching {
            val key = getOrCreateKey() ?: return@runCatching plainText
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            "ENCv1:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(encrypted, Base64.NO_WRAP)
        }.getOrElse { plainText }
    }

    fun decryptSecret(stored: String): String {
        if (stored.isBlank()) return ""
        if (!stored.startsWith("ENCv1:")) return stored
        return runCatching {
            val parts = stored.split(":")
            if (parts.size != 3) return@runCatching ""
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val data = Base64.decode(parts[2], Base64.NO_WRAP)
            val key = getOrCreateKey() ?: return@runCatching ""
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun redactSensitive(text: String): String {
        return text
            .replace(Regex("""AIza[0-9A-Za-z_\-]{20,}"""), "[REDACTED_GEMINI_KEY]")
            .replace(Regex("""sk-[0-9A-Za-z_\-]{16,}"""), "[REDACTED_API_KEY]")
            .replace(Regex("""gsk_[0-9A-Za-z_\-]{16,}"""), "[REDACTED_GROQ_KEY]")
            .replace(Regex("""Bearer\s+[0-9A-Za-z_\-.]{12,}"""), "Bearer [REDACTED]")
    }

    fun auditPermissions(ctx: Context): List<PermissionAuditRow> {
        val overlay = Settings.canDrawOverlays(ctx)
        val mic = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val cam = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        val dnd = runCatching {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted
        }.getOrDefault(false)
        val writeSettings = Settings.System.canWrite(ctx)
        return listOf(
            PermissionAuditRow("Overlay (Floating 3D Mika & Sidebar)", overlay, "Draws floating 3D Mika and Game HUD over games"),
            PermissionAuditRow("Microphone (Voice Assistant)", mic, "Voice commands & Gemini Native Audio"),
            PermissionAuditRow("Camera (Companion Vision)", cam, "Explicitly triggered visual Q&A & OCR"),
            PermissionAuditRow("Notifications (Foreground Service)", notif, "Keeps HUD & Vision status visible"),
            PermissionAuditRow("Do Not Disturb Policy", dnd, "Silences popups during Gaming Mode"),
            PermissionAuditRow("Modify System Settings", writeSettings, "Optional brightness/screen-timeout profiles")
        )
    }
}
