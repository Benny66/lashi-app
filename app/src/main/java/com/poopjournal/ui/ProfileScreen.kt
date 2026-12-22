package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.ClearPolicy
import com.poopjournal.domain.Copy
import com.poopjournal.domain.MotionOverride
import com.poopjournal.domain.PoopRecord
import com.poopjournal.domain.Settings
import com.poopjournal.domain.ShareCardDefaults
import com.poopjournal.domain.ShareCardSpec
import com.poopjournal.domain.ShareField
import com.poopjournal.ui.design.AppCard
import com.poopjournal.ui.design.AppDialog
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.AppIconView
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.CheckRow
import com.poopjournal.ui.design.Illustrations
import com.poopjournal.ui.design.ListRow
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.SectionHeader
import com.poopjournal.ui.design.ToggleRow
import java.time.LocalDate

/** 分组标题（无对应固定文案时用界面常量，不进 `Copy` 的 11 条清单）。 */
private const val GROUP_RECORDS = "记录与回顾"
private const val GROUP_PREFERENCES = "偏好"
private const val GROUP_SHORTCUT = "桌面快捷方式"
private const val GROUP_MOTION = "动效与反馈"
private const val LOCAL_ONLY_HINT = "本地存储，不联网"
private const val VERSION_PREFIX = "版本 "

/**
 * 「我的」（Tab 根页，design.md D7 第 8 项）：`AppTopBar.Root`（**无返回箭头**）→ 顶部数据卡
 * → 4 个分组（`SectionHeader` + `AppCard` + `ListRow`）+ 关于；危险项（清空 / 撤回）文字用 `danger`。
 */
@Composable
fun ProfileScreen(
    settings: Settings,
    versionName: String,
    onSettings: () -> Unit,
    onStats: () -> Unit,
    onCalendar: () -> Unit,
    onTrash: () -> Unit,
    onAbout: () -> Unit,
    onPolicy: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onAddShortcut: () -> Unit,
    onRevoke: () -> Unit,
    onClearAll: () -> Unit,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Root(title = Copy.SCREEN_PROFILE)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            Spacer(Modifier.height(PoopSpace.xs2))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconView(
                        icon = AppIcon.RECORD,
                        size = 32.dp,
                        tint = colors.primaryText,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(PoopSpace.sm))
                    Column {
                        Text(
                            text = Copy.APP_NAME,
                            style = PoopType.titleM.style.copy(color = colors.ink),
                        )
                        Text(
                            text = VERSION_PREFIX + versionName,
                            style = PoopType.labelS.style.copy(color = colors.inkMuted),
                        )
                        Text(
                            text = LOCAL_ONLY_HINT,
                            style = PoopType.bodyS.style.copy(color = colors.inkMuted),
                        )
                    }
                }
            }

            SectionHeader(title = GROUP_RECORDS)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.CHART,
                    title = Copy.SCREEN_STATS,
                    onClick = onStats,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.CALENDAR,
                    title = Copy.SCREEN_TIMELINE_CALENDAR,
                    onClick = onCalendar,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.TRASH,
                    title = Copy.SCREEN_TRASH,
                    onClick = onTrash,
                )
            }

            SectionHeader(title = Copy.SCREEN_PREFERENCES)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.DOC,
                    title = Copy.SCREEN_POLICY,
                    onClick = onPolicy,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.EXPORT,
                    title = Copy.EXPORT_JSON,
                    onClick = onExportJson,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.EXPORT,
                    title = Copy.EXPORT_CSV,
                    onClick = onExportCsv,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.TRASH,
                    title = Copy.CLEAR_ALL,
                    onClick = onClearAll,
                    titleColor = colors.danger,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.SHIELD,
                    title = Copy.REVOKE_TITLE,
                    onClick = onRevoke,
                    titleColor = colors.danger,
                )
            }

            SectionHeader(title = GROUP_PREFERENCES)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.SETTINGS,
                    title = Copy.SCREEN_SETTINGS,
                    onClick = onSettings,
                    showDivider = true,
                )
                ListRow(
                    icon = null,
                    title = Copy.SETTINGS_RECORD_MODE,
                    subtitle = if (settings.listMode) Copy.MODE_LIST else Copy.MODE_VISUAL,
                    onClick = onSettings,
                    showChevron = true,
                )
            }

            SectionHeader(title = GROUP_SHORTCUT)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.PLUS,
                    title = Copy.ADD_SHORTCUT,
                    onClick = onAddShortcut,
                    showChevron = false,
                )
            }

            SectionHeader(title = Copy.SCREEN_ABOUT)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.INFO,
                    title = Copy.SCREEN_ABOUT,
                    subtitle = VERSION_PREFIX + versionName,
                    onClick = onAbout,
                )
            }

            Spacer(Modifier.height(PoopSpace.md))
        }
    }
}

/**
 * 设置（二级页，design.md D7 第 9 项）：`AppTopBar.Sub` → 三组 `ToggleRow`
 * （记录方式带当前值副标题 / 减弱动态 + 轻震动 / 匿名统计 → 开启走 `STATS_CONFIRM_*` 弹层）。
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    onToggleListMode: (Boolean) -> Unit,
    onToggleVibrate: (Boolean) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit,
    onToggleStats: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalPoopColors.current
    var pendingStatsEnable by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Sub(title = Copy.SCREEN_SETTINGS, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            SectionHeader(title = Copy.SETTINGS_RECORD_MODE)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ToggleRow(
                    label = Copy.SETTINGS_RECORD_MODE,
                    summary = if (settings.listMode) Copy.MODE_LIST else Copy.MODE_VISUAL,
                    checked = settings.listMode,
                    onChange = { onToggleListMode(it) },
                )
            }

            SectionHeader(title = GROUP_MOTION)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ToggleRow(
                    label = Copy.SETTINGS_REDUCE_MOTION,
                    checked = settings.motionOverride == MotionOverride.REDUCED,
                    onChange = { onToggleReduceMotion(it) },
                    showDivider = true,
                )
                ToggleRow(
                    label = Copy.SETTINGS_VIBRATE,
                    checked = settings.vibrateEnabled,
                    onChange = onToggleVibrate,
                )
            }

            SectionHeader(title = Copy.SCREEN_PRIVACY)
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ToggleRow(
                    label = Copy.SETTINGS_STATS,
                    checked = settings.statsEnabled,
                    onChange = { checked ->
                        if (checked && !settings.statsEnabled) {
                            pendingStatsEnable = true
                        } else {
                            onToggleStats(false)
                        }
                    },
                )
            }

            Spacer(Modifier.height(PoopSpace.md))
        }
    }

    if (pendingStatsEnable) {
        AppDialog(
            title = Copy.STATS_CONFIRM_TITLE,
            body = Copy.STATS_CONFIRM_BODY,
            onDismiss = { pendingStatsEnable = false },
            confirmLabel = Copy.STATS_CONFIRM_OK,
            onConfirm = {
                pendingStatsEnable = false
                onToggleStats(true)
            },
            dismissLabel = Copy.CANCEL,
            onDismissClick = { pendingStatsEnable = false },
        )
    }
}

/** 关于（二级页，design.md D7 第 10 项）：插画 + `DISCLAIMER` 原文（逐字）+ 版本 / 联系方式 `ListRow`。 */
@Composable
fun AboutScreen(versionName: String, onBack: () -> Unit) {
    val colors = LocalPoopColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Sub(title = Copy.SCREEN_ABOUT, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md),
        ) {
            Spacer(Modifier.height(PoopSpace.xs2))
            Illustrations.Empty(size = 120.dp)
            Spacer(Modifier.height(PoopSpace.xs2))
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = Copy.DISCLAIMER,
                    style = PoopType.bodyL.style.copy(color = colors.ink),
                )
            }
            Spacer(Modifier.height(PoopSpace.xs2))
            AppCard(modifier = Modifier.fillMaxWidth(), contentPadding = 0.dp) {
                ListRow(
                    icon = AppIcon.INFO,
                    title = Copy.ABOUT_VERSION,
                    subtitle = versionName,
                    onClick = null,
                    showChevron = false,
                    showDivider = true,
                )
                ListRow(
                    icon = AppIcon.DOC,
                    title = Copy.ABOUT_CONTACT,
                    subtitle = Copy.ABOUT_CONTACT_VALUE,
                    onClick = null,
                    showChevron = false,
                )
            }
            Spacer(Modifier.height(PoopSpace.md))
        }
    }
}

/** 分享竖图字段勾选 + 预览（`AppDialog`）。 */
@Composable
fun ShareCardDialog(
    record: PoopRecord,
    onGenerate: (ShareCardSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPoopColors.current
    var spec by remember { mutableStateOf(ShareCardDefaults.default()) }

    AppDialog(
        title = Copy.SHARE_CARD_TITLE,
        body = Copy.SHARE_CARD_HINT,
        onDismiss = onDismiss,
        confirmLabel = Copy.SHARE_CARD_GENERATE,
        onConfirm = { onGenerate(spec) },
        dismissLabel = Copy.CANCEL,
        onDismissClick = onDismiss,
        extraContent = {
            val map = ShareCardDefaults.textsFor(record, spec)
            map.forEach { (_, value) ->
                Text(
                    text = value,
                    style = PoopType.labelS.style.copy(color = colors.inkMuted),
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
            Spacer(Modifier.height(PoopSpace.xs1))
            ToggleRow(
                label = Copy.SHARE_CARD_NOTE,
                checked = spec.isVisible(ShareField.NOTE),
                onChange = { checked -> spec = spec.with(ShareField.NOTE, checked) },
            )
            ToggleRow(
                label = Copy.SHARE_CARD_SCENE_CUSTOM,
                checked = spec.isVisible(ShareField.SCENE_CUSTOM),
                onChange = { checked -> spec = spec.with(ShareField.SCENE_CUSTOM, checked) },
            )
        },
    )
}

/** 清空 / 撤回的二次确认（`AppDialog` + `danger` 主按钮；必须勾选确认框才可执行）。 */
@Composable
fun ClearConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var checked by remember { mutableStateOf(false) }
    AppDialog(
        title = title,
        body = body,
        onDismiss = onDismiss,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        confirmEnabled = ClearPolicy.canExecute(checked),
        dismissLabel = Copy.CANCEL,
        onDismissClick = onDismiss,
        danger = true,
        extraContent = {
            CheckRow(
                text = Copy.CLEAR_CHECK,
                checked = checked,
                onChange = { checked = it },
            )
        },
    )
}

/** 选择性提示：时间线筛选状态用（避免未使用告警）。 */
internal fun LocalDate.asFilterLabel(): String = toString()
