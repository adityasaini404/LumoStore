package com.lumo.store.platform

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import com.lumo.store.data.StorePreferences

/**
 * Centralized, preference-aware haptic feedback engine for Lumo Store.
 * Safely respects master/granular preferences and device hardware capabilities.
 */
object LumoHaptics {

    enum class Event {
        NAVIGATION,
        BUTTON_TAP,
        APP_OPEN,
        DOWNLOAD_START,
        DOWNLOAD_COMPLETE,
        ERROR,
        TAB_SWITCH,
        SETTING_TOGGLE,
        LONG_PRESS
    }

    fun perform(context: Context, event: Event) {
        if (!isEventAllowed(context, event)) return
        val vibrator = resolveVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return
        if (!isSystemHapticsEnabled(context)) return

        val intensity = StorePreferences.getHapticsIntensity(context)
        val ampScale = when (intensity) {
            "Light" -> 0.55f
            "Crisp" -> 1.0f
            else -> 0.78f
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = buildEffect(event, ampScale)
                vibrator.vibrate(effect)
            } else {
                val ms = when (event) {
                    Event.NAVIGATION, Event.TAB_SWITCH -> 10L
                    Event.BUTTON_TAP, Event.SETTING_TOGGLE -> 12L
                    Event.APP_OPEN -> 15L
                    Event.DOWNLOAD_START -> 20L
                    Event.DOWNLOAD_COMPLETE -> 28L
                    Event.ERROR -> 35L
                    Event.LONG_PRESS -> 24L
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        }
    }

    private fun isEventAllowed(context: Context, event: Event): Boolean {
        if (!StorePreferences.isHapticsEnabled(context)) return false
        return when (event) {
            Event.NAVIGATION, Event.TAB_SWITCH -> StorePreferences.isHapticsNav(context)
            Event.BUTTON_TAP, Event.APP_OPEN, Event.SETTING_TOGGLE, Event.LONG_PRESS ->
                StorePreferences.isHapticsButtons(context)
            Event.DOWNLOAD_START -> StorePreferences.isHapticsDownloadStart(context)
            Event.DOWNLOAD_COMPLETE -> StorePreferences.isHapticsDownloadComplete(context)
            Event.ERROR -> StorePreferences.isHapticsErrors(context)
        }
    }

    @Suppress("DEPRECATION")
    private fun isSystemHapticsEnabled(context: Context): Boolean {
        return runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1
        }.getOrDefault(true)
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    private fun buildEffect(event: Event, ampScale: Float): VibrationEffect {
        val amp: (Int) -> Int = { base -> (base * ampScale).toInt().coerceIn(1, 255) }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            when (event) {
                Event.NAVIGATION, Event.TAB_SWITCH, Event.SETTING_TOGGLE ->
                    VibrationEffect.createOneShot(10L, amp(75))
                Event.BUTTON_TAP, Event.APP_OPEN ->
                    VibrationEffect.createOneShot(14L, amp(105))
                Event.DOWNLOAD_START ->
                    VibrationEffect.createWaveform(longArrayOf(0, 14, 32, 18), intArrayOf(0, amp(90), 0, amp(140)), -1)
                Event.DOWNLOAD_COMPLETE ->
                    VibrationEffect.createWaveform(longArrayOf(0, 16, 42, 24), intArrayOf(0, amp(120), 0, amp(200)), -1)
                Event.ERROR ->
                    VibrationEffect.createWaveform(longArrayOf(0, 22, 36, 22, 36, 28), intArrayOf(0, amp(160), 0, amp(160), 0, amp(200)), -1)
                Event.LONG_PRESS ->
                    VibrationEffect.createOneShot(22L, amp(165))
            }
        } else {
            val ms = when (event) {
                Event.NAVIGATION, Event.TAB_SWITCH, Event.SETTING_TOGGLE -> 10L
                Event.BUTTON_TAP, Event.APP_OPEN -> 14L
                Event.DOWNLOAD_START -> 20L
                Event.DOWNLOAD_COMPLETE -> 26L
                Event.ERROR -> 35L
                Event.LONG_PRESS -> 22L
            }
            VibrationEffect.createOneShot(ms, amp(120))
        }
    }

    fun navSwitch(context: Context) = perform(context, Event.NAVIGATION)
    fun tabSwitch(context: Context) = perform(context, Event.TAB_SWITCH)
    fun buttonTap(context: Context) = perform(context, Event.BUTTON_TAP)
    fun appOpen(context: Context) = perform(context, Event.APP_OPEN)
    fun settingToggle(context: Context) = perform(context, Event.SETTING_TOGGLE)
    fun downloadStart(context: Context) = perform(context, Event.DOWNLOAD_START)
    fun downloadComplete(context: Context) = perform(context, Event.DOWNLOAD_COMPLETE)
    fun error(context: Context) = perform(context, Event.ERROR)
    fun longPress(context: Context) = perform(context, Event.LONG_PRESS)
}
