package com.mika.ai.os

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import java.util.concurrent.ConcurrentHashMap

object GameScanner {

    private val iconCache = ConcurrentHashMap<String, Bitmap>()

    private val knownProfiles = mapOf(
        "com.pubg.imobile" to ("BATTLE ROYALE" to "Smooth + Ultra/Extreme • Gyro + Footstep Boost + Mika Zone Coach"),
        "com.tencent.ig" to ("BATTLE ROYALE" to "Smooth + Extreme • Anti-Aliasing OFF + Footstep Boost"),
        "com.pubg.krmobile" to ("BATTLE ROYALE" to "Smooth + Ultra • Mika Cover & Zone Alerts"),
        "com.dts.freefireth" to ("BATTLE ROYALE" to "Standard + High FPS • High-Precision Headshot Aim"),
        "com.dts.freefiremax" to ("BATTLE ROYALE" to "Standard + High FPS • Shadow OFF for 90Hz"),
        "com.nekki.shadowfightarena" to ("ARENA FIGHTER" to "Medium Graphics + 60FPS • Play Auth Whitelisted"),
        "com.nekki.shadowfight3" to ("ACTION RPG" to "Medium + High FPS • Stable Frame Pacing"),
        "com.activision.callofduty.shooter" to ("FPS SHOOTER" to "Low Graphics + Max FPS • Sniper X Crosshair Ready"),
        "com.mobile.legends" to ("MOBA 5V5" to "Medium + High Refresh • Low Ping Focus"),
        "com.miHoYo.GenshinImpact" to ("OPEN WORLD" to "Lowest + 30/45FPS • Eco Cool Thermal Guard"),
        "com.mojang.minecraftpe" to ("SANDBOX" to "8 Chunks + Fancy Leaves OFF • Smooth 90Hz"),
        "com.innersloth.spacemafia" to ("PARTY" to "Eco Cool • Ultra Low Battery Drain")
    )

    fun scanGames(context: Context): List<GameAppInfo> {
        val pm = context.packageManager
        val customSet = PrefsStore.getCustomGames(context)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcherIntent, 0)

        val games = mutableListOf<GameAppInfo>()
        val seen = HashSet<String>()

        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue

            val appInfo = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: continue
            val isGameCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appInfo.category == ApplicationInfo.CATEGORY_GAME
            } else false
            @Suppress("DEPRECATION")
            val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            val isKnown = knownProfiles.containsKey(pkg) ||
                pkg.contains("pubg", true) ||
                pkg.contains("freefire", true) ||
                pkg.contains("shadowfight", true) ||
                pkg.contains("tycoon", true) ||
                pkg.contains("game", true)

            if (isGameCategory || isLegacyGame || isKnown || customSet.contains(pkg)) {
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val profile = knownProfiles[pkg]
                games.add(
                    GameAppInfo(
                        packageName = pkg,
                        name = label,
                        genreTag = profile?.first ?: if (customSet.contains(pkg)) "GT BOOSTED" else "MOBILE GAME",
                        aiPreset = profile?.second ?: "Balanced 4GB RAM Profile • Mika AI Ready",
                        isManuallyAdded = customSet.contains(pkg)
                    )
                )
            }
        }
        return games.sortedBy { it.name.lowercase() }
    }

    fun scanAllLaunchableApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val seen = HashSet<String>()
        return pm.queryIntentActivities(intent, 0)
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
                val name = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                pkg to name
            }
            .sortedBy { it.second.lowercase() }
    }

    fun getAppIconBitmap(context: Context, packageName: String): Bitmap? {
        iconCache[packageName]?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = drawableToSmallBitmap(drawable, 112)
            iconCache[packageName] = bmp
            bmp
        }.getOrNull()
    }

    private fun drawableToSmallBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
