package cn.hie.engine

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * App-agnostic integration hooks so Hyper-Interaction-Engine stays 100% decoupled
 * from host sound systems, haptic preferences, and crash loggers.
 */
object HieHooks {
    enum class SoundCue {
        TAP,
        TICK,
        EXPAND,
        COLLAPSE,
        CONFIRM,
    }

    var soundHook: ((cue: SoundCue, volume: Float) -> Unit)? = null
    var hapticHook: ((view: View, confirm: Boolean) -> Unit)? = { view, confirm ->
        val code = if (confirm && Build.VERSION.SDK_INT >= 30) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }
    var logger: ((tag: String, error: Throwable) -> Unit)? = null

    fun playSound(cue: SoundCue, volume: Float = 1f) {
        soundHook?.invoke(cue, volume)
    }

    fun triggerHaptic(view: View, enabled: Boolean, confirm: Boolean = false) {
        if (enabled) hapticHook?.invoke(view, confirm)
    }

    fun logError(tag: String, error: Throwable) {
        logger?.invoke(tag, error)
    }
}
