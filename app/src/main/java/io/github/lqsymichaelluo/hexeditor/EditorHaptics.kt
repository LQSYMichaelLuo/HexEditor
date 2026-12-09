package io.github.lqsymichaelluo.hexeditor

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

@Composable
internal fun rememberEditorHaptics(): EditorHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { EditorHaptics(feedback) }
}

internal class EditorHaptics(private val feedback: HapticFeedback) {
    private var lastTickAt: Long? = null

    fun tick() {
        val now = SystemClock.uptimeMillis()
        if (lastTickAt?.let { now - it < 45L } == true) return
        lastTickAt = now
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun threshold() = feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    fun confirm() = feedback.performHapticFeedback(HapticFeedbackType.Confirm)
    fun reject() = feedback.performHapticFeedback(HapticFeedbackType.Reject)
}
