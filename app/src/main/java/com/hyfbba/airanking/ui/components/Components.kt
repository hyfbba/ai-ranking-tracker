package com.hyfbba.airanking.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyfbba.airanking.data.BoardEntry
import com.hyfbba.airanking.data.EntryDelta
import com.hyfbba.airanking.ui.theme.AppColors
import com.hyfbba.airanking.ui.theme.Haptics
import com.hyfbba.airanking.ui.theme.Motion
import com.hyfbba.airanking.ui.theme.ScoreFontFamily
import com.hyfbba.airanking.ui.theme.rememberHaptics
import kotlin.math.roundToInt

/** iOS 式分组列表：标题 + 圆角分组卡片（inset grouped），细分割线。 */
@Composable
fun GroupedSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp, top = 16.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            content()
        }
    }
}

/** 分组内的一行：标签 + 右侧内容，行间 0.5pt 细线。 */
@Composable
fun SettingRow(
    label: String,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val rowModifier = if (onClick != null) {
        modifier.clickable(onClick = onClick)
    } else {
        modifier
    }
    Column(modifier = rowModifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.bodyLarge)
                if (subLabel != null) {
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            trailing()
        }
    }
}

/** iOS 风格开关。 */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val (haptic, enabled) = rememberHaptics()
    Switch(
        checked = checked,
        onCheckedChange = {
            Haptics.toggle(haptic, enabled, it)
            onCheckedChange(it)
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = MaterialTheme.colorScheme.primary,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFF767680),
        ),
    )
}

/**
 * 扁平填充分段选择器 + 选中 pill（不是玻璃）。
 * pill 滑动用弹簧，切换时 tick 轻震。
 */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val (haptic, enabled) = rememberHaptics()
    val density = LocalDensity.current
    var tabRects by remember { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }
    val targetRect = tabRects.getOrNull(selectedIndex)
    val pillX by animateIntAsState(
        targetValue = targetRect?.first ?: 0,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "segmented-pill-x",
    )
    val pillW by animateIntAsState(
        targetValue = targetRect?.second ?: 0,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "segmented-pill-w",
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(2.dp),
    ) {
        if (pillW > 0) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillX, 0) }
                    .size(width = with(density) { pillW.toDp() }, height = 32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .onGloballyPositioned { coords ->
                            val rect = coords.positionInParent().x.roundToInt() to coords.size.width
                            val updated = tabRects.toMutableList()
                            while (updated.size <= index) updated.add(0 to 0)
                            updated[index] = rect
                            if (updated != tabRects) tabRects = updated
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            Haptics.tick(haptic, enabled)
                            onSelect(index)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (index == selectedIndex) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (index == selectedIndex) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

/** 排名徽章：第 1/2/3 名金银铜，其余灰色数字。 */
@Composable
fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    val color = AppColors.rankColor(rank)
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (rank <= 3) color.copy(alpha = 0.18f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = ScoreFontFamily, fontWeight = FontWeight.Bold,
            ),
            color = if (rank <= 3) color else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 涨跌 chip：▲/▼ + 名次变化；NEW 为橙色。 */
@Composable
fun DeltaChip(delta: EntryDelta?, modifier: Modifier = Modifier) {
    if (delta == null) return
    val (text, color) = when {
        delta.isNew -> "NEW" to AppColors.New
        (delta.rankDelta ?: 0) > 0 -> "▲${delta.rankDelta}" to AppColors.Up
        (delta.rankDelta ?: 0) < 0 -> "▼${-(delta.rankDelta ?: 0)}" to AppColors.Down
        else -> "–" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = ScoreFontFamily),
        color = color,
        modifier = modifier,
    )
}

/** 数字滚动动画：分数/排名变化时滚动递增/递减，不直接跳变。 */
@Composable
fun AnimatedScore(
    score: Double,
    modifier: Modifier = Modifier,
    format: String = "%.1f",
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val animated by animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f),
        label = "animated-score",
    )
    Text(
        text = String.format(format, animated),
        style = MaterialTheme.typography.bodyLarge.copy(
            fontFamily = ScoreFontFamily, fontWeight = FontWeight.SemiBold,
        ),
        color = color,
        modifier = modifier,
    )
}

/** 迷你趋势线：近 7 天分数走势小曲线，放在分数旁边。 */
@Composable
fun Sparkline(
    points: List<Float>,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    width: Dp = 64.dp,
    height: Dp = 24.dp,
) {
    Canvas(modifier = modifier.size(width, height)) {
        if (points.size < 2) return@Canvas
        val min = points.minOrNull() ?: 0f
        val max = points.maxOrNull() ?: 0f
        val range = (max - min).takeIf { it > 0.001f } ?: 1f
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - ((v - min) / range) * size.height * 0.85f - size.height * 0.075f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = color, style = Stroke(width = 2.dp.toPx()))
        // 最后一个点
        val lastX = (points.size - 1) * stepX
        val lastY = size.height - ((points.last() - min) / range) * size.height * 0.85f - size.height * 0.075f
        drawCircle(color, radius = 3.dp.toPx(), center = Offset(lastX, lastY))
    }
}

/** 搜索框。 */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** 骨架屏：加载时平滑占位，不用生硬转圈。 */
@Composable
fun SkeletonList(modifier: Modifier = Modifier, rows: Int = 8) {
    Column(modifier = modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(rows) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
            )
        }
    }
}

/** 空状态（带入场动画）。 */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(16.dp))
            action()
        }
    }
}

/** 错误状态（带重试按钮）。 */
@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "加载失败", style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("重试") }
    }
}

/** 榜单行：排名 + 模型名/厂商 + 分数（滚动动画）+ 涨跌 + 迷你趋势线。 */
@Composable
fun ModelRow(
    entry: BoardEntry,
    delta: EntryDelta?,
    sparkPoints: List<Float>,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    index: Int = 0,
    titleModifier: Modifier = Modifier,
) {
    val (haptic, hapticsOn) = rememberHaptics()
    val pressScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = Motion.bounce(),
        label = "row-press",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable {
                Haptics.tap(haptic, hapticsOn)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RankBadge(rank = entry.rank)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .then(titleModifier),
                )
                if (delta?.isNew == true) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "NEW",
                        style = MaterialTheme.typography.labelMedium,
                        color = AppColors.New,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = entry.vendor,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (sparkPoints.size >= 2) {
            Sparkline(points = sparkPoints, modifier = Modifier.padding(end = 8.dp))
        }
        Column(horizontalAlignment = Alignment.End) {
            AnimatedScore(score = entry.score)
            DeltaChip(delta = delta)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isFavorite) "★" else "☆",
            fontSize = 20.sp,
            color = if (isFavorite) AppColors.Gold else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.clickable {
                Haptics.confirm(haptic, hapticsOn)
                onToggleFavorite()
            },
        )
    }
}
