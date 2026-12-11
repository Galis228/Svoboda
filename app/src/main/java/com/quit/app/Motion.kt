package com.quit.app

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

/** M3 "expressive" spring used across the app. */
val Bouncy = spring<Float>(dampingRatio = 0.55f, stiffness = 380f)

/** Text whose characters roll vertically when they change, like Pixel clock / counters. */
@Composable
fun RollingText(text: String, style: TextStyle = LocalTextStyle.current, fontWeight: FontWeight? = null) {
    Row {
        text.forEachIndexed { i, ch ->
            AnimatedContent(ch, transitionSpec = {
                val up = targetState > initialState || !targetState.isDigit()
                (slideInVertically(spring(0.75f, 400f)) { if (up) it else -it } + fadeIn(tween(160))) togetherWith
                    (slideOutVertically(spring(0.75f, 400f)) { if (up) -it else it } + fadeOut(tween(120))) using SizeTransform(clip = true)
            }, label = "roll$i") { c ->
                Text(c.toString(), style = style.copy(fontFeatureSettings = "tnum"), fontWeight = fontWeight, color = LocalContentColor.current)
            }
        }
    }
}

/** Card squish on press. Returns interaction source + modifier to apply. */
@Composable
fun rememberPress(): Pair<MutableInteractionSource, Modifier> {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.96f else 1f, Bouncy, label = "press")
    return src to Modifier.graphicsLayer { scaleX = sc; scaleY = sc }
}

/** Staggered fade + rise on first appearance. */
fun Modifier.appear(index: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(40L * index.coerceAtMost(8)); a.animateTo(1f, spring(0.8f, 300f)) }
    graphicsLayer { alpha = a.value.coerceIn(0f, 1f); translationY = (1f - a.value) * 60f; val s = 0.94f + 0.06f * a.value; scaleX = s; scaleY = s }
}

/** Animated 0 → value progress for bars that should "fill" on open. */
@Composable
fun animatedProgress(target: Float): Float {
    val a = remember { Animatable(0f) }
    LaunchedEffect(target) { a.animateTo(target.coerceIn(0f, 1f), spring(0.9f, 120f)) }
    return a.value
}

object Haptics {
    fun confirm(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    fun reject(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    fun tick(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
    fun key(v: View) = v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    fun toggle(v: View, on: Boolean) = v.performHapticFeedback(
        if (Build.VERSION.SDK_INT >= 34) (if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF) else HapticFeedbackConstants.VIRTUAL_KEY)
}

@Composable
fun haptic(): View = LocalView.current

val SCREEN_DEPTH = mapOf("main" to 0, "habit" to 1, "add" to 1, "settings" to 1, "profile_edit" to 1, "edit" to 2, "craving" to 2, "wstyle" to 2)
