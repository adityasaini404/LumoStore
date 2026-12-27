package com.lumo.store.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

data class LumoAppIconSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val aliasClassName: String,
    val startColorArgb: Long,
    val midColorArgb: Long,
    val endColorArgb: Long,
    val accentArgb: Long
)

/**
 * Manages switching between multiple adaptive launcher icons using manifest activity-aliases.
 */
object LauncherIconManager {
    private const val PREF = "lumo_launcher_icon"
    private const val KEY_ACTIVE_ICON = "active_icon_id"

    val allIcons: List<LumoAppIconSpec> = listOf(
        LumoAppIconSpec(
            id = "classic",
            title = "Lumo Indigo",
            subtitle = "Material 3 Expressive geometric mark",
            aliasClassName = "com.lumo.store.MainActivityAliasClassic",
            startColorArgb = 0xFF7476FC,
            midColorArgb = 0xFF6360F4,
            endColorArgb = 0xFF524CE2,
            accentArgb = 0xFF6360F4
        ),
        LumoAppIconSpec(
            id = "midnight",
            title = "Midnight Obsidian",
            subtitle = "Deep AMOLED night glow",
            aliasClassName = "com.lumo.store.MainActivityAliasMidnight",
            startColorArgb = 0xFF090B14,
            midColorArgb = 0xFF1E1B4B,
            endColorArgb = 0xFF312E81,
            accentArgb = 0xFFA855F7
        ),
        LumoAppIconSpec(
            id = "emerald",
            title = "Cyber Mint",
            subtitle = "Open-source neon green",
            aliasClassName = "com.lumo.store.MainActivityAliasEmerald",
            startColorArgb = 0xFF064E3B,
            midColorArgb = 0xFF059669,
            endColorArgb = 0xFF10B981,
            accentArgb = 0xFF059669
        ),
        LumoAppIconSpec(
            id = "sunset",
            title = "Solar Coral",
            subtitle = "Crimson-amber expressive flair",
            aliasClassName = "com.lumo.store.MainActivityAliasSunset",
            startColorArgb = 0xFF7C2D12,
            midColorArgb = 0xFFE11D48,
            endColorArgb = 0xFFF59E0B,
            accentArgb = 0xFFE11D48
        ),
        LumoAppIconSpec(
            id = "cyan",
            title = "Arctic Cyan",
            subtitle = "Electric sapphire shimmer",
            aliasClassName = "com.lumo.store.MainActivityAliasCyan",
            startColorArgb = 0xFF0C4A6E,
            midColorArgb = 0xFF0284C7,
            endColorArgb = 0xFF06B6D4,
            accentArgb = 0xFF0284C7
        )
    )

    fun getSelectedIconId(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        for (spec in allIcons) {
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, spec.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return spec.id
            }
        }
        val classicState = runCatching {
            pm.getComponentEnabledSetting(ComponentName(pkg, allIcons.first().aliasClassName))
        }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        if (classicState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
            return allIcons.first().id
        }
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_ICON, "classic")
            ?.takeIf { id -> allIcons.any { it.id == id } }
            ?: "classic"
    }

    fun getSelectedSpec(context: Context): LumoAppIconSpec {
        val id = getSelectedIconId(context)
        return allIcons.firstOrNull { it.id == id } ?: allIcons.first()
    }

    fun applyIcon(context: Context, iconId: String): Result<LumoAppIconSpec> = runCatching {
        val chosen = allIcons.firstOrNull { it.id == iconId }
            ?: throw IllegalArgumentException("Unknown icon id: $iconId")
        val appCtx = context.applicationContext
        val pm = appCtx.packageManager
        val pkg = appCtx.packageName

        // Persist user choice immediately
        appCtx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_ICON, chosen.id)
            .apply()

        // Enable chosen alias first so launcher always retains a valid LAUNCHER entry point
        val chosenComp = ComponentName(pkg, chosen.aliasClassName)
        if (pm.getComponentEnabledSetting(chosenComp) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            pm.setComponentEnabledSetting(
                chosenComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        // Disable other active/default aliases cleanly without redundant PackageManager writes
        allIcons.filterNot { it.id == chosen.id }.forEach { other ->
            val otherComp = ComponentName(pkg, other.aliasClassName)
            val cur = pm.getComponentEnabledSetting(otherComp)
            if (cur != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    otherComp,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }

        chosen
    }
}
