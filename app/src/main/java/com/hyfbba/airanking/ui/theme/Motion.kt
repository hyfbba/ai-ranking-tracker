package com.hyfbba.airanking.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.layerBackdrop
import com.kyant.backdrop.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * TG 式动效：弹簧物理（带轻微 overshoot）、200–350ms、错峰入场、数字滚动。
 * 流畅模式下降低幅度但不砍掉动画。
 */
object Motion {
    /** 弹性弹簧（按压/收藏/点赞，带回弹）。 */
    fun <T> bounce() = spring<T>(dampingRatio = 0.75f, stiffness = 350f)

    /** 平滑弹簧（布局/位移）。 */
    fun <T> smooth() = spring<T>(dampingRatio = 0.9f, stiffness = 300f)

    /** 快速淡入淡出（200–350ms）。 */
    fun <T> fast() = tween<T>(durationMillis = 250)
}

/** 列表错峰弹出：按 index 延迟 25ms 逐项入场（缩放 + 淡入）。 */
@Composable
fun Modifier.staggerEntrance(index: Int, enabled: Boolean = true): Modifier {
    val smooth = LocalSmoothMode.current
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(if (smooth) 0.98f else 0.94f) }
    LaunchedEffect(enabled) {
        if (!enabled) {
            alpha.snapTo(1f)
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        delay((index * 25).coerceAtMost(400).toLong())
        launch { alpha.animateTo(1f, tween(300)) }
        launch { scale.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 380f)) }
    }
    return graphicsLayer {
        this.alpha = alpha.value
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * TG 分级触觉反馈：
 * 轻点 ContextClick / 长按 LongPress / 确认 Confirm / 错误 Reject /
 * 分段 tick SegmentTick / 手势起止 GestureThresholdActivate + GestureEnd。
 * 遵循系统设置（系统关了就不震），设置里也可手动关。
 */
object Haptics {
    fun tap(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
    }

    fun longPress(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun confirm(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    fun error(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.Reject)
    }

    fun tick(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    fun gestureStart(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
    }

    fun gestureEnd(haptic: HapticFeedback, enabled: Boolean) {
        if (enabled) haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
    }

    fun toggle(haptic: HapticFeedback, enabled: Boolean, on: Boolean) {
        if (enabled) {
            haptic.performHapticFeedback(
                if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
            )
        }
    }
}

fun systemHapticsEnabled(context: Context): Boolean {
    return runCatching {
        Settings.System.getInt(context.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) == 1
    }.getOrDefault(true)
}

@Composable
fun hapticsEnabled(): Boolean {
    val enabled = LocalHapticsEnabled.current
    val context = androidx.compose.ui.platform.LocalContext.current
    return enabled && systemHapticsEnabled(context)
}

@Composable
fun rememberHaptics(): Pair<HapticFeedback, Boolean> {
    return LocalHapticFeedback.current to hapticsEnabled()
}

/**
 * 液态玻璃面板：只用在功能层（顶栏、Tab 栏、底部弹出卡片）。
 * FULL：vibrancy + blur + lens；REDUCED：轻度 blur；FALLBACK：半透明填充无模糊。
 */
@Composable
fun Modifier.glassPanel(
    shape: androidx.compose.ui.graphics.Shape,
    surfaceAlpha: Float = 0.55f,
): Modifier {
    val tier = LocalGlassTier.current
    val backdrop = LocalBackdrop.current
    val bgColor = androidx.compose.material3.MaterialTheme.colorScheme.surface
    return when {
        tier == GlassTier.FALLBACK || backdrop == null -> {
            this.then(Modifier.background(bgColor.copy(alpha = 0.72f), shape))
        }
        tier == GlassTier.REDUCED -> {
            this.then(
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = { blur(5.dp.toPx()) },
                    onDrawSurface = { drawRect(bgColor.copy(alpha = surfaceAlpha)) },
                ),
            )
        }
        else -> {
            this.then(
                Modifier.drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(10.dp.toPx())
                        lens(12.dp.toPx(), 24.dp.toPx())
                    },
                    onDrawSurface = { drawRect(bgColor.copy(alpha = surfaceAlpha)) },
                ),
            )
        }
    }
}

/** 液态玻璃根容器：包住全部内容，玻璃面板从它取样。 */
@Composable
fun GlassRoot(content: @Composable () -> Unit) {
    val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
    val backdrop: Backdrop = rememberLayerBackdrop {
        drawRect(bg)
        drawContent()
    }
    CompositionLocalProvider(LocalBackdrop provides backdrop) {
        Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
            content()
        }
    }
}
