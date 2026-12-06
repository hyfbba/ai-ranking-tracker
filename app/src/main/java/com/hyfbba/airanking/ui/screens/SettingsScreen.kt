package com.hyfbba.airanking.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.hyfbba.airanking.BuildConfig
import com.hyfbba.airanking.R
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.components.GroupedSection
import com.hyfbba.airanking.ui.components.IosSwitch
import com.hyfbba.airanking.ui.components.SegmentedControl
import com.hyfbba.airanking.ui.components.SettingRow
import com.hyfbba.airanking.ui.navigation.Routes
import com.hyfbba.airanking.ui.theme.AppColors

/**
 * 设置页：分组列表（iOS 圆角分组）。
 * 外观 / 提醒 / 数据与缓存 / 更新 / 关于。
 */
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val updateInfo = viewModel.updateInfo

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 0.dp, end = 0.dp, top = 8.dp, bottom = 120.dp,
        ),
    ) {
        item {
            Text(
                text = stringResource(R.string.tab_settings),
                style = MaterialTheme.typography.displayLarge,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }

        // 新版本提示
        if (updateInfo != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.update_available)} v${updateInfo.version}",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (updateInfo.notes.isNotBlank()) {
                        Text(
                            text = updateInfo.notes.take(200),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.update_download),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, updateInfo.url.toUri()))
                        },
                    )
                }
            }
        }

        // 外观
        item {
            GroupedSection(title = stringResource(R.string.settings_appearance)) {
                SettingRow(
                    label = stringResource(R.string.settings_theme),
                    trailing = {
                        SegmentedControl(
                            options = listOf(
                                stringResource(R.string.theme_system_short),
                                stringResource(R.string.theme_dark),
                                stringResource(R.string.theme_light),
                            ),
                            selectedIndex = when (settings.themeMode) {
                                "dark" -> 1
                                "light" -> 2
                                else -> 0
                            },
                            onSelect = {
                                viewModel.setThemeMode(listOf("system", "dark", "light")[it])
                            },
                            modifier = Modifier.width(220.dp),
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_accent),
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(
                                "blue" to AppColors.AccentBlueDark,
                                "green" to AppColors.AccentGreen,
                                "purple" to AppColors.AccentPurple,
                                "orange" to AppColors.AccentOrange,
                            ).forEach { (key, color) ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .then(
                                            if (settings.accent == key) {
                                                Modifier.border(2.dp, Color.White, CircleShape)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable { viewModel.setAccent(key) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (settings.accent == key) {
                                        Text(text = "✓", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_language),
                    trailing = {
                        SegmentedControl(
                            options = listOf(
                                stringResource(R.string.lang_system_short),
                                stringResource(R.string.lang_zh),
                                stringResource(R.string.lang_en),
                            ),
                            selectedIndex = when (settings.language) {
                                "zh" -> 1
                                "en" -> 2
                                else -> 0
                            },
                            onSelect = {
                                viewModel.setLanguage(listOf("system", "zh", "en")[it])
                            },
                            modifier = Modifier.width(240.dp),
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_smooth),
                    subLabel = stringResource(R.string.smooth_auto),
                    trailing = {
                        SegmentedControl(
                            options = listOf(
                                stringResource(R.string.smooth_auto_short),
                                stringResource(R.string.smooth_on),
                                stringResource(R.string.smooth_off),
                            ),
                            selectedIndex = when (settings.smoothMode) {
                                "on" -> 1
                                "off" -> 2
                                else -> 0
                            },
                            onSelect = {
                                viewModel.setSmoothMode(listOf("auto", "on", "off")[it])
                            },
                            modifier = Modifier.width(220.dp),
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_haptics),
                    trailing = {
                        IosSwitch(
                            checked = settings.hapticsEnabled,
                            onCheckedChange = { viewModel.setHapticsEnabled(it) },
                        )
                    },
                )
            }
        }

        // 提醒
        item {
            GroupedSection(title = stringResource(R.string.settings_alerts)) {
                SettingRow(
                    label = stringResource(R.string.settings_notify),
                    subLabel = stringResource(R.string.settings_notify_sub),
                    trailing = {
                        IosSwitch(
                            checked = settings.notifyEnabled,
                            onCheckedChange = { viewModel.setNotifyEnabled(it) },
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_threshold),
                    trailing = {
                        SegmentedControl(
                            options = listOf("3", "5", "10"),
                            selectedIndex = when (settings.alertThreshold) {
                                3 -> 0
                                5 -> 1
                                else -> 2
                            },
                            onSelect = {
                                viewModel.setAlertThreshold(listOf(3, 5, 10)[it])
                            },
                            modifier = Modifier.width(160.dp),
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_auto_refresh),
                    subLabel = stringResource(R.string.settings_auto_refresh_sub),
                    trailing = {
                        IosSwitch(
                            checked = settings.autoRefresh,
                            onCheckedChange = { viewModel.setAutoRefresh(it) },
                        )
                    },
                )
            }
        }

        // 数据与缓存
        item {
            GroupedSection(title = stringResource(R.string.settings_data)) {
                SettingRow(
                    label = stringResource(R.string.settings_retention),
                    trailing = {
                        SegmentedControl(
                            options = listOf("30", "90", "180"),
                            selectedIndex = when (settings.retentionDays) {
                                30 -> 0
                                180 -> 2
                                else -> 1
                            },
                            onSelect = {
                                viewModel.setRetentionDays(listOf(30, 90, 180)[it])
                            },
                            modifier = Modifier.width(180.dp),
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_clear_cache),
                    subLabel = "${stringResource(R.string.cache_size)} ${viewModel.cacheSizeText}" +
                        (viewModel.lastFreedText?.let { " · $it" } ?: ""),
                    onClick = { viewModel.clearCache() },
                    trailing = {
                        Text(
                            text = stringResource(R.string.clear),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
            }
        }

        // 更新
        item {
            GroupedSection(title = stringResource(R.string.settings_update)) {
                SettingRow(
                    label = stringResource(R.string.settings_check_update),
                    onClick = { viewModel.checkUpdate() },
                    trailing = {
                        Text(
                            text = updateInfo?.let { "v${it.version}" } ?: stringResource(R.string.refresh),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
                SettingRow(
                    label = stringResource(R.string.settings_update_auto),
                    trailing = {
                        IosSwitch(
                            checked = settings.updateCheckAuto,
                            onCheckedChange = { viewModel.setUpdateCheckAuto(it) },
                        )
                    },
                )
            }
        }

        // 关于
        item {
            GroupedSection(title = stringResource(R.string.settings_about)) {
                SettingRow(
                    label = stringResource(R.string.version),
                    trailing = {
                        Text(text = "v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
                    },
                )
                SettingRow(
                    label = stringResource(R.string.repo),
                    onClick = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                "https://github.com/hyfbba/ai-ranking-tracker".toUri(),
                            ),
                        )
                    },
                    trailing = {
                        Text(text = "›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
                SettingRow(
                    label = stringResource(R.string.about_body),
                    trailing = {},
                )
                SettingRow(
                    label = stringResource(R.string.vendors),
                    onClick = { onNavigate(Routes.VENDORS) },
                    trailing = {
                        Text(text = "›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                )
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
