package com.hyfbba.airanking.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyfbba.airanking.ui.AppViewModel
import com.kyant.backdrop.Backdrop

/**
 * 主题规范（按 Apple HIG 修正版）：
 * - 玻璃只用在功能层（顶栏、Tab 栏、底部弹出卡片），内容卡片一律扁平填充
 * - 深色底 #121212（不用纯黑），文字 #F5F5F7（不用纯白）；层级靠亮度区分，不用阴影
 * - 圆角同心嵌套，间距 4px 节奏（4/8/16/32），标题行高 1.1–1.25
 * - 深色下字重略降、字间距略放；分段选择器是扁平填充 + 选中 pill，不是玻璃
 */
object AppColors {
    // 深色
    val DarkBg = Color(0xFF121212)
    val DarkCard = Color(0xFF1E1E1E)
    val DarkElevated = Color(0xFF2C2C2E)
    val DarkText = Color(0xFFF5F5F7)
    val DarkSecondary = Color(0xFFAEAEB2)
    val DarkHairline = Color(0x1FFFFFFF)
    // 浅色
    val LightBg = Color(0xFFF2F2F7)
    val LightCard = Color(0xFFFFFFFF)
    val LightElevated = Color(0xFFFFFFFF)
    val LightText = Color(0xFF000000)
    val LightSecondary = Color(0xFF6C6C70)
    val LightHairline = Color(0x1A000000)
    // 强调色（iOS 系统色）
    val AccentBlueDark = Color(0xFF0A84FF)
    val AccentBlueLight = Color(0xFF007AFF)
    val AccentGreen = Color(0xFF30D158)
    val AccentPurple = Color(0xFFBF5AF2)
    val AccentOrange = Color(0xFFFF9F0A)
    // 排名色 / 涨跌色
    val Gold = Color(0xFFFFD60A)
    val Silver = Color(0xFFC7C7CC)
    val Bronze = Color(0xFFCD7F32)
    val Up = Color(0xFF30D158)
    val Down = Color(0xFFFF453A)
    val New = Color(0xFFFF9F0A)

    fun accent(key: String, dark: Boolean): Color = when (key) {
        "green" -> AccentGreen
        "purple" -> AccentPurple
        "orange" -> AccentOrange
        else -> if (dark) AccentBlueDark else AccentBlueLight
    }

    fun rankColor(rank: Int): Color = when (rank) {
        1 -> Gold
        2 -> Silver
        3 -> Bronze
        else -> Color(0xFF8E8E93)
    }
}

enum class GlassTier { FULL, REDUCED, FALLBACK }

/** 液态玻璃分级：Android 12 以下或低内存设备自动降级为半透明磨砂。 */
fun resolveGlassTier(context: Context, smoothMode: String): GlassTier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return GlassTier.FALLBACK
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    if (am.isLowRamDevice) return GlassTier.FALLBACK
    return if (smoothMode == "on") GlassTier.REDUCED else GlassTier.FULL
}

val LocalGlassTier = staticCompositionLocalOf { GlassTier.FULL }
val LocalSmoothMode = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private fun appTypography(dark: Boolean): Typography {
    val largeTitleWeight = if (dark) FontWeight.SemiBold else FontWeight.Bold
    return Typography(
        displayLarge = TextStyle(
            fontSize = 34.sp, lineHeight = 40.sp, fontWeight = largeTitleWeight,
            letterSpacing = if (dark) 0.4.sp else 0.sp,
        ),
        titleLarge = TextStyle(
            fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = if (dark) 0.2.sp else 0.sp,
        ),
        bodyLarge = TextStyle(
            fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal,
        ),
        bodyMedium = TextStyle(
            fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal,
        ),
        labelMedium = TextStyle(
            fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium,
        ),
    )
}

val ScoreFontFamily = FontFamily.Monospace

@Composable
fun AiRankingTheme(viewModel: AppViewModel, content: @Composable () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val accent = AppColors.accent(settings.accent, dark)
    val colorScheme = if (dark) {
        darkColorScheme(
            primary = accent,
            background = AppColors.DarkBg,
            surface = AppColors.DarkCard,
            surfaceVariant = AppColors.DarkElevated,
            onBackground = AppColors.DarkText,
            onSurface = AppColors.DarkText,
            onSurfaceVariant = AppColors.DarkSecondary,
            outlineVariant = AppColors.DarkHairline,
        )
    } else {
        lightColorScheme(
            primary = accent,
            background = AppColors.LightBg,
            surface = AppColors.LightCard,
            surfaceVariant = AppColors.LightElevated,
            onBackground = AppColors.LightText,
            onSurface = AppColors.LightText,
            onSurfaceVariant = AppColors.LightSecondary,
            outlineVariant = AppColors.LightHairline,
        )
    }
    val context = LocalContext.current
    val tier = resolveGlassTier(context, settings.smoothMode)
    val smooth = settings.smoothMode == "on" || tier != GlassTier.FULL
    CompositionLocalProvider(
        LocalGlassTier provides tier,
        LocalSmoothMode provides smooth,
        LocalHapticsEnabled provides settings.hapticsEnabled,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = appTypography(dark),
            content = content,
        )
    }
}

/** 4px 节奏间距。 */
object Spacing {
    val s4 = 4.dp
    val s8 = 8.dp
    val s16 = 16.dp
    val s32 = 32.dp
}
