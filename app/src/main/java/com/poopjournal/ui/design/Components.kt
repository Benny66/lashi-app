package com.poopjournal.ui.design

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.Copy
import com.poopjournal.domain.Motion
import com.poopjournal.domain.MotionTier
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.bubbleSemantics

/**
 * 共享组件库（design.md D4）。
 *
 * 颜色 / 字号 / 圆角 / 间距 / 描边 / 浮层一律取自 [LocalPoopColors] 与 `Poop*` token；
 * 热区一律 ≥ 48dp；选中态同时具备填充、描边与字重 / 放大差异（不单靠颜色）。
 */

// ----------------------------------------------------------------- 底栏 Tab 模型

/** 底栏三项（图标与文案取 [AppIcon] 与 `Copy`）。 */
data class PoopTab(val key: String, val icon: AppIcon, val label: String)

/** 底栏三项的顺序与文案（时间线 / 统计 / 我的）。 */
object PoopTabs {
    val TIMELINE = PoopTab("timeline", AppIcon.TIMELINE, Copy.SCREEN_TIMELINE)
    val STATS = PoopTab("stats", AppIcon.CHART, Copy.SCREEN_STATS)
    val PROFILE = PoopTab("profile", AppIcon.USER, Copy.SCREEN_PROFILE)
    val ALL: List<PoopTab> = listOf(TIMELINE, STATS, PROFILE)
}

// ----------------------------------------------------------------- 1. AppTopBar

/** 顶栏三变体（高 56dp + `statusBarsPadding()`）。 */
object AppTopBar {

    /** Tab 根页顶栏：左标题 + 右 0–2 个图标按钮，无返回箭头。 */
    @Composable
    fun Root(
        title: String,
        modifier: Modifier = Modifier,
        showDivider: Boolean = false,
        actions: @Composable RowScope.() -> Unit = {},
    ) {
        val colors = LocalPoopColors.current
        TopBarFrame(modifier = modifier, showDivider = showDivider) {
            Text(
                text = title,
                style = PoopType.titleS.style.copy(color = colors.ink),
                modifier = Modifier.padding(start = PoopSpace.md),
            )
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }

    /** 二级页顶栏：返回箭头 + 左对齐标题 + 可选右侧动作。 */
    @Composable
    fun Sub(
        title: String,
        onBack: () -> Unit,
        modifier: Modifier = Modifier,
        showDivider: Boolean = false,
        actions: @Composable RowScope.() -> Unit = {},
    ) {
        val colors = LocalPoopColors.current
        TopBarFrame(modifier = modifier, showDivider = showDivider) {
            IconButton(
                icon = AppIcon.BACK,
                contentDescription = Copy.BACK,
                onClick = onBack,
            )
            Text(
                text = title,
                style = PoopType.titleS.style.copy(color = colors.ink),
                modifier = Modifier.padding(start = PoopSpace.xs1),
            )
            Spacer(Modifier.weight(1f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }

    /** 记录器顶栏：✕ + 标题 + 时间胶囊（可选）+ 模式切换文字按钮。 */
    @Composable
    fun Recorder(
        title: String,
        onClose: () -> Unit,
        modeLabel: String,
        onModeToggle: () -> Unit,
        modifier: Modifier = Modifier,
        timeText: String? = null,
        onTimeClick: (() -> Unit)? = null,
    ) {
        val colors = LocalPoopColors.current
        TopBarFrame(modifier = modifier, showDivider = false) {
            IconButton(
                icon = AppIcon.CLOSE,
                contentDescription = Copy.CANCEL,
                onClick = onClose,
            )
            Text(
                text = title,
                style = PoopType.titleS.style.copy(color = colors.ink),
                modifier = Modifier.padding(start = PoopSpace.xs1),
            )
            if (timeText != null) {
                Spacer(Modifier.width(PoopSpace.xs2))
                StickerChip(
                    text = timeText,
                    state = ChipState.Rest,
                    tonal = true,
                    onClick = onTimeClick ?: {},
                    fieldName = null,
                    icon = AppIcon.CLOCK,
                    iconSize = 16.dp,
                    enabled = onTimeClick != null,
                )
            }
            Spacer(Modifier.weight(1f))
            QuietButton(
                text = modeLabel,
                onClick = onModeToggle,
                textStyle = PoopType.label.style,
            )
        }
    }
}

@Composable
private fun TopBarFrame(
    modifier: Modifier,
    showDivider: Boolean,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bg)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ComponentMetrics.TOP_BAR_HEIGHT_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(PoopStroke.hairline)
                    .background(colors.outlineCard),
            )
        }
    }
}

// ----------------------------------------------------------------- 2. BottomTabBar

/**
 * 三 Tab 底栏（高 64dp + `navigationBarsPadding()`）。
 *
 * 选中态三重变化：胶囊底 + 文字/图标色 + 字重；语义 `Role.Tab`。
 * 记录器全屏与二级页压栈时不渲染（由调用方决定是否组合）。
 */
@Composable
fun BottomTabBar(
    selected: PoopTab,
    onSelect: (PoopTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = PoopElevation.e1, shape = PoopRadius.xsShape, clip = false)
            .background(colors.surface)
            .navigationBarsPadding(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(PoopStroke.hairline)
                .background(colors.outlineCard),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ComponentMetrics.TAB_BAR_HEIGHT_DP.dp),
        ) {
            PoopTabs.ALL.forEach { tab ->
                val isSelected = tab.key == selected.key
                val tint = if (isSelected) colors.primaryText else colors.inkMuted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) },
                        )
                        .semantics { contentDescription = tab.label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 32.dp)
                            .background(
                                color = if (isSelected) colors.primaryContainer else Color.Transparent,
                                shape = PoopRadius.fullShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIconView(icon = tab.icon, size = 24.dp, tint = tint, contentDescription = null)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = (if (isSelected) PoopType.labelS.mediumStyle else PoopType.labelS.style)
                            .copy(color = tint),
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------------------- 3. AppButton 家族

/** 主按钮：52dp、`full` 圆角、`primary` 底 + `onPrimary` 文字；按下变亮并下沉 1dp。 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    danger: Boolean = false,
    icon: AppIcon? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val colors = LocalPoopColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val active = enabled && !loading
    val scale by animateFloatAsState(
        targetValue = if (pressed && active) 0.96f else 1f,
        animationSpec = tween(PoopMotion.press),
        label = "primaryPressScale",
    )
    val container = when {
        !enabled -> colors.surfaceAlt
        danger -> colors.danger
        pressed -> colors.primaryPressed
        else -> colors.primary
    }
    val labelColor = when {
        !enabled -> colors.inkMuted
        danger -> colors.surface
        else -> colors.onPrimary
    }
    Box(
        modifier = modifier
            .height(ComponentMetrics.BUTTON_HEIGHT_DP.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .offset(y = if (pressed && active) 1.dp else 0.dp)
            .shadow(elevation = PoopElevation.e1, shape = PoopRadius.fullShape, clip = false)
            .clip(PoopRadius.fullShape)
            .background(container)
            .then(
                if (enabled) Modifier else Modifier.border(
                    width = PoopStroke.card,
                    color = colors.outlineCard,
                    shape = PoopRadius.fullShape,
                ),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PoopSpace.lg),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                // IP 前导图：loading / disabled 时仍占位（仅降透明度），避免按钮宽度与文字跳动
                Box(modifier = Modifier.alpha(if (active) 1f else 0.5f)) { leading() }
                Spacer(Modifier.width(PoopSpace.xs2))
            } else if (icon != null) {
                AppIconView(icon = icon, size = 20.dp, tint = labelColor, contentDescription = null)
                Spacer(Modifier.width(PoopSpace.xs2))
            }
            Text(
                text = text,
                style = PoopType.bodyL.style.copy(color = labelColor),
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** 次按钮：52dp、`surface` 底 + `emphasis` 描边（`outlineStrong`）+ `ink` 文字。 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalPoopColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = tween(PoopMotion.press),
        label = "secondaryPressScale",
    )
    Box(
        modifier = modifier
            .height(ComponentMetrics.BUTTON_HEIGHT_DP.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(PoopRadius.fullShape)
            .background(if (enabled) colors.surface else colors.surfaceAlt)
            .border(
                width = PoopStroke.emphasis,
                color = if (enabled) colors.outlineStrong else colors.outlineCard,
                shape = PoopRadius.fullShape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PoopSpace.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = PoopType.bodyL.style.copy(color = if (enabled) colors.ink else colors.inkMuted),
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** 文字按钮：无底无框、热区 48dp；禁用转 `inkMuted`。 */
@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textStyle: androidx.compose.ui.text.TextStyle? = null,
    contentColor: Color? = null,
    icon: AppIcon? = null,
) {
    val colors = LocalPoopColors.current
    val tint = when {
        !enabled -> colors.inkMuted
        contentColor != null -> contentColor
        else -> colors.primaryText
    }
    Row(
        modifier = modifier
            .sizeIn(
                minWidth = ComponentMetrics.MIN_TOUCH_DP.dp,
                minHeight = ComponentMetrics.MIN_TOUCH_DP.dp,
            )
            .clip(PoopRadius.mdShape)
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PoopSpace.xs2, vertical = PoopSpace.xs2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            AppIconView(icon = icon, size = 16.dp, tint = tint, contentDescription = null)
            Spacer(Modifier.width(PoopSpace.xs1))
        }
        Text(
            text = text,
            style = (textStyle ?: PoopType.bodyL.style).copy(color = tint),
            maxLines = 2,
        )
    }
}

/** 图标按钮：48×48dp 热区、24dp 图标；`contentDescription` 必传。 */
@Composable
fun IconButton(
    icon: AppIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    enabled: Boolean = true,
    iconSize: Dp = 24.dp,
    rotationDeg: Float = 0f,
) {
    val colors = LocalPoopColors.current
    Box(
        modifier = modifier
            .size(ComponentMetrics.ICON_BUTTON_DP.dp)
            .clip(PoopRadius.fullShape)
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = if (rotationDeg == 0f) {
                Modifier
            } else {
                Modifier.graphicsLayer { rotationZ = rotationDeg }
            },
        ) {
            AppIconView(
                icon = icon,
                size = iconSize,
                tint = tint ?: if (enabled) colors.ink else colors.inkMuted,
                contentDescription = contentDescription,
            )
        }
    }
}

// ----------------------------------------------------------------- 4. StickerChip

/** 贴纸气泡 / 胶囊的 5 态。 */
enum class ChipState {
    /** 未选：`bubbleRestFill` + `outline`（1.5dp `outlineStrong`）+ `ink`。 */
    Rest,

    /** 选中：`bubbleSelectedFill` + `emphasis`（2dp `primary`）+ `onBubbleSelected` Medium + 放大。 */
    Selected,

    /** 按下：同当前态 + scale 0.96。 */
    Pressed,

    /** 禁用：`surfaceAlt` + `card` 描边 + `inkMuted`。 */
    Disabled,

    /** 被拦截：`amberContainer` + `emphasis` `amberNotice` + `amberNotice` 文字。 */
    Blocked,
}

/**
 * 贴纸气泡 / 选项胶囊（气泡与选项共用）。
 *
 * 视觉高约 30–36dp，外层 `sizeIn(minWidth = 48.dp, minHeight = 48.dp)` 提供热区；
 * 文字 `label`（12sp，附录 B.3），内边距 6×10dp；选中放大取 `Motion.params(tier).selectScale`。
 */
@Composable
fun StickerChip(
    text: String,
    state: ChipState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fieldName: String? = null,
    tier: MotionTier = MotionTier.FULL,
    icon: AppIcon? = null,
    iconSize: Dp = 16.dp,
    textStyle: androidx.compose.ui.text.TextStyle? = null,
    tonal: Boolean = false,
    enabled: Boolean = true,
    maxLines: Int = 1,
    horizontalPadding: Dp = 10.dp,
    verticalPadding: Dp = 6.dp,
) {
    val colors = LocalPoopColors.current
    val params = remember(tier) { Motion.params(tier) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val interactive = enabled && state != ChipState.Disabled
    val selected = state == ChipState.Selected
    val targetScale = when {
        pressed && interactive -> 0.96f
        selected -> params.selectScale
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(if (pressed) PoopMotion.press else params.selectFeedbackMs),
        label = "chipScale",
    )

    val fill = when (state) {
        ChipState.Selected -> colors.bubbleSelectedFill
        ChipState.Disabled -> colors.surfaceAlt
        ChipState.Blocked -> colors.amberContainer
        ChipState.Pressed -> colors.bubbleRestFill
        ChipState.Rest -> if (tonal) colors.surfaceAlt else colors.bubbleRestFill
    }
    val strokeColor = when (state) {
        ChipState.Selected -> colors.primary
        ChipState.Disabled -> colors.outlineCard
        ChipState.Blocked -> colors.amberNotice
        ChipState.Pressed -> colors.outlineStrong
        ChipState.Rest -> colors.outlineStrong
    }
    val strokeWidth = when (state) {
        ChipState.Selected -> PoopStroke.emphasis
        ChipState.Disabled -> PoopStroke.card
        ChipState.Blocked -> PoopStroke.emphasis
        ChipState.Pressed -> PoopStroke.outline
        ChipState.Rest -> PoopStroke.outline
    }
    val contentColor = when (state) {
        ChipState.Selected -> colors.onBubbleSelected
        ChipState.Disabled -> colors.inkMuted
        ChipState.Blocked -> colors.amberNotice
        ChipState.Pressed -> colors.ink
        ChipState.Rest -> colors.ink
    }
    val style = (textStyle ?: PoopType.label.style).let { base ->
        if (selected) {
            // 基础字重已 ≥ Medium 时保留（如加大加粗的气泡文字），否则按选中态升到 Medium
            val selectedWeight = if ((base.fontWeight?.weight ?: 400) >= FontWeight.Medium.weight) {
                base.fontWeight
            } else {
                FontWeight.Medium
            }
            base.copy(color = contentColor, fontWeight = selectedWeight)
        } else {
            base.copy(color = contentColor)
        }
    }
    val semanticsModifier = if (fieldName != null) {
        Modifier.bubbleSemantics(fieldName, text, selected)
    } else {
        Modifier
            .sizeIn(
                minWidth = ComponentMetrics.MIN_TOUCH_DP.dp,
                minHeight = ComponentMetrics.MIN_TOUCH_DP.dp,
            )
            .semantics {
                if (text.isNotEmpty()) contentDescription = text
            }
    }

    Box(
        modifier = modifier
            .then(semanticsModifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(PoopRadius.fullShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = interactive,
                role = Role.RadioButton,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = if (state == ChipState.Disabled) PoopElevation.e0 else PoopElevation.e1,
                    shape = PoopRadius.fullShape,
                    clip = false,
                )
                .clip(PoopRadius.fullShape)
                .background(fill)
                .border(width = strokeWidth, color = strokeColor, shape = PoopRadius.fullShape)
                .padding(horizontal = horizontalPadding, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                AppIconView(icon = icon, size = iconSize, tint = contentColor, contentDescription = null)
                if (text.isNotEmpty()) Spacer(Modifier.width(PoopSpace.xs1))
            }
            if (text.isNotEmpty()) {
                Text(text = text, style = style, maxLines = maxLines)
            }
        }
    }
}

// ----------------------------------------------------------------- 5. AppCard

/** 卡片：`surface` 底、`lg` 圆角、`card` 描边、`e1`、内边距 16dp；`highlighted` 走 `primaryContainer`。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = PoopSpace.md,
    /** 右上角 IP 角标（如概览卡探头、示例卡圆徽）；不参与 Column 测量、不拦截点击、不改变卡片内边距。 */
    mascot: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPoopColors.current
    val clickableModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    }
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation = PoopElevation.e1, shape = PoopRadius.lgShape, clip = false)
                .clip(PoopRadius.lgShape)
                .background(if (highlighted) colors.primaryContainer else colors.surface)
                .border(
                    width = if (highlighted) PoopStroke.emphasis else PoopStroke.card,
                    color = if (highlighted) colors.primary else colors.outlineCard,
                    shape = PoopRadius.lgShape,
                )
                .then(clickableModifier)
                .padding(contentPadding),
            content = content,
        )
        if (mascot != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(PoopSpace.xs2)
                    .clearAndSetSemantics {},
            ) {
                mascot()
            }
        }
    }
}

// ----------------------------------------------------------------- 6. SectionHeader

/** 分区标题：`titleM` + 可选右侧 `labelS`/`inkMuted`；上 24dp / 下 8dp。 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    /** 标题左侧 20dp IP 圆徽（不改变行高与对齐）。 */
    mascot: (@Composable () -> Unit)? = null,
) {
    val colors = LocalPoopColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = PoopSpace.xl, bottom = PoopSpace.xs2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mascot != null) {
            Box(modifier = Modifier.clearAndSetSemantics {}) { mascot() }
            Spacer(Modifier.width(PoopSpace.xs1))
        }
        Text(text = title, style = PoopType.titleM.style.copy(color = colors.ink))
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(text = trailing, style = PoopType.labelS.style.copy(color = colors.inkMuted))
        }
    }
}

// ----------------------------------------------------------------- 7. FilledCountLabel

/** 「已填 N 条」标注（文案由 `Copy.filledCount(n)` 生成，页面不自行拼串）。 */
@Composable
fun FilledCountLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPoopColors.current
    Text(
        text = text,
        style = PoopType.labelS.style.copy(color = colors.inkMuted),
        modifier = modifier,
    )
}

// ----------------------------------------------------------------- 7. ListRow

/**
 * 列表行：最小高 56dp（含 48dp 热区）；左 24dp 图标 + 标题 `bodyM` + 可选副标题 `bodyS`；
 * 尾部 `CHEVRON`（16dp，`inkMuted`）或自定义 `trailing`（如 `Switch`）；行间 `hairline` 左缩进 52dp。
 */
@Composable
fun ListRow(
    icon: AppIcon?,
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showChevron: Boolean = true,
    showDivider: Boolean = false,
    iconTint: Color? = null,
    titleColor: Color? = null,
    enabled: Boolean = true,
) {
    val colors = LocalPoopColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentMetrics.LIST_ROW_MIN_HEIGHT_DP.dp)
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            enabled = enabled,
                            role = Role.Button,
                            onClick = onClick,
                        )
                    },
                )
                .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(PoopSpace.sm))
            } else if (icon != null) {
                AppIconView(
                    icon = icon,
                    size = 24.dp,
                    tint = iconTint ?: colors.inkMuted,
                    contentDescription = null,
                )
                Spacer(Modifier.width(PoopSpace.sm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = PoopType.bodyM.style.copy(color = titleColor ?: colors.ink),
                    maxLines = Int.MAX_VALUE,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = PoopType.bodyS.style.copy(color = colors.inkMuted),
                        maxLines = Int.MAX_VALUE,
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(PoopSpace.xs2))
                trailing()
            } else if (showChevron) {
                Spacer(Modifier.width(PoopSpace.xs2))
                AppIconView(icon = AppIcon.CHEVRON, size = 16.dp, tint = colors.inkMuted, contentDescription = null)
            }
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp)
                    .height(PoopStroke.hairline)
                    .background(colors.outlineCard),
            )
        }
    }
}

// ----------------------------------------------------------------- 8. ToggleRow

/** 开关行：`ListRow` + Material `Switch`（轨道 / 描边 / thumb 全部 token 覆盖），整行可点。 */
@Composable
fun ToggleRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = false,
) {
    val colors = LocalPoopColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentMetrics.LIST_ROW_MIN_HEIGHT_DP.dp)
                .toggleable(
                    value = checked,
                    interactionSource = null,
                    indication = null,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = onChange,
                )
                .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = PoopType.bodyM.style.copy(color = colors.ink),
                    maxLines = Int.MAX_VALUE,
                )
                if (summary != null) {
                    Text(
                        text = summary,
                        style = PoopType.bodyS.style.copy(color = colors.inkMuted),
                        maxLines = Int.MAX_VALUE,
                    )
                }
            }
            Spacer(Modifier.width(PoopSpace.xs2))
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.surface,
                    checkedTrackColor = colors.primary,
                    checkedBorderColor = colors.primary,
                    uncheckedThumbColor = colors.surface,
                    uncheckedTrackColor = colors.surfaceAlt,
                    uncheckedBorderColor = colors.outlineStrong,
                ),
            )
        }
        if (showDivider) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp)
                    .height(PoopStroke.hairline)
                    .background(colors.outlineCard),
            )
        }
    }
}

// ----------------------------------------------------------------- 9. CheckRow

/** 勾选行：自绘 24dp 方框（勾选 = `primary` 填充 + `onPrimary` 的 `CHECK`）+ 文字 `bodyM`；`Role.Checkbox`。 */
@Composable
fun CheckRow(
    text: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalPoopColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ComponentMetrics.MIN_TOUCH_DP.dp)
            .toggleable(
                value = checked,
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onChange,
            )
            .padding(vertical = PoopSpace.xs2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(PoopRadius.xsShape)
                .background(if (checked) colors.primary else Color.Transparent)
                .border(
                    width = PoopStroke.emphasis,
                    color = if (checked) colors.primary else colors.outlineStrong,
                    shape = PoopRadius.xsShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                AppIconView(icon = AppIcon.CHECK, size = 16.dp, tint = colors.onPrimary, contentDescription = null)
            }
        }
        Spacer(Modifier.width(PoopSpace.sm))
        Text(
            text = text,
            style = PoopType.bodyM.style.copy(color = colors.ink),
            maxLines = Int.MAX_VALUE,
            modifier = Modifier.weight(1f),
        )
    }
}

// ----------------------------------------------------------------- 10. AppDialog

/**
 * 统一二次确认弹层：`xl` 32dp 圆角、`surface` 面板、`e3` 浮层、`scrim` 遮罩、左右 24dp 外边距、最大宽 320dp。
 *
 * 确认按钮用 [PrimaryButton]（`danger = true` 时底色取 `danger`，仅用于彻底删除 / 清空 / 撤回确认层），
 * 取消用 [QuietButton]；`stacked = true` 时按钮纵向排列（防重三选一）。
 *
 * 注：Material3 `AlertDialog` 不暴露 `scrimColor` 参数，因此这里用 `Dialog` + 自绘遮罩实现，
 * 其余规格（圆角 / 面板色 / 高度 / 按钮层级）与 `AlertDialog` 包装一致。
 */
@Composable
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    dismissLabel: String? = null,
    onDismissClick: (() -> Unit)? = null,
    danger: Boolean = false,
    confirmEnabled: Boolean = true,
    stacked: Boolean = false,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = LocalPoopColors.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = modifier
                    .padding(horizontal = ComponentMetrics.DIALOG_HORIZONTAL_MARGIN_DP.dp)
                    .widthIn(max = ComponentMetrics.DIALOG_MAX_WIDTH_DP.dp)
                    .shadow(elevation = PoopElevation.e3, shape = PoopRadius.xlShape, clip = false)
                    .clip(PoopRadius.xlShape)
                    .background(colors.surface)
                    .clickable(interactionSource = null, indication = null, onClick = {})
                    .padding(PoopSpace.xl),
            ) {
                Text(text = title, style = PoopType.titleM.style.copy(color = colors.ink))
                if (body != null) {
                    Spacer(Modifier.height(PoopSpace.xs2))
                    Text(text = body, style = PoopType.bodyM.style.copy(color = colors.inkMuted))
                }
                if (extraContent != null) {
                    Spacer(Modifier.height(PoopSpace.sm))
                    extraContent()
                }
                Spacer(Modifier.height(PoopSpace.lg))
                if (stacked) {
                    PrimaryButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = confirmEnabled,
                        danger = danger,
                    )
                    if (dismissLabel != null) {
                        Spacer(Modifier.height(PoopSpace.xs2))
                        QuietButton(
                            text = dismissLabel,
                            onClick = onDismissClick ?: onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissLabel != null) {
                            QuietButton(text = dismissLabel, onClick = onDismissClick ?: onDismiss)
                            Spacer(Modifier.width(PoopSpace.xs2))
                        }
                        PrimaryButton(
                            text = confirmLabel,
                            onClick = onConfirm,
                            enabled = confirmEnabled,
                            danger = danger,
                        )
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- 10b. AppTextField

/** 文本输入：`sm` 12dp 圆角、`surfaceAlt` 底、聚焦 `primary` / 未聚焦 `outlineStrong` 描边、`bodyM` 文字。 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
) {
    val colors = LocalPoopColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = ComponentMetrics.MIN_TOUCH_DP.dp),
        enabled = enabled,
        singleLine = singleLine,
        isError = isError,
        textStyle = PoopType.bodyM.style.copy(color = colors.ink),
        label = { Text(text = label, style = PoopType.label.style.copy(color = colors.inkMuted)) },
        supportingText = if (supportingText == null) {
            null
        } else {
            { Text(text = supportingText, style = PoopType.labelS.style.copy(color = colors.amberNotice)) }
        },
        shape = PoopRadius.smShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.ink,
            unfocusedTextColor = colors.ink,
            focusedContainerColor = colors.surfaceAlt,
            unfocusedContainerColor = colors.surfaceAlt,
            disabledContainerColor = colors.surfaceAlt,
            cursorColor = colors.primary,
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outlineStrong,
            disabledBorderColor = colors.outlineCard,
            focusedLabelColor = colors.primaryText,
            unfocusedLabelColor = colors.inkMuted,
            errorBorderColor = colors.amberNotice,
            errorLabelColor = colors.amberNotice,
            errorContainerColor = colors.surfaceAlt,
        ),
    )
}

// ----------------------------------------------------------------- 11. AppSheet

/**
 * 底部面板：顶部 `xl` 32dp 圆角、`surface` 底、自绘 dragHandle（40×4dp `full`，`outlineStrong` @60%）、
 * 内容 `verticalScroll` + `navigationBarsPadding()`、最大高度 = 屏高 50%（附录 B.5「不超过半屏」）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalPoopColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * ComponentMetrics.SHEET_MAX_HEIGHT_FRACTION).dp
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = PoopRadius.xl, topEnd = PoopRadius.xl),
        containerColor = colors.surface,
        contentColor = colors.ink,
        tonalElevation = PoopElevation.e0,
        scrimColor = colors.scrim,
        dragHandle = {
            Box(
                modifier = Modifier.padding(vertical = PoopSpace.sm),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .background(colors.outlineStrong.copy(alpha = 0.6f), PoopRadius.fullShape),
                )
            }
        },
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = PoopSpace.md),
            content = content,
        )
    }
}

// ----------------------------------------------------------------- 12. UndoBar

/**
 * 撤销浮层（Snackbar 风格）：高 56dp、`md` 16dp 圆角、`surface` 底 + `emphasis` 2dp `primary` 描边 + `e2`；
 * 进入 200ms 淡入 + 上移 8dp；`liveRegion = Polite`。
 *
 * 位置与存活时长由调用方控制：贴在底栏之上 16dp，`PoopMotion.undo`（5 秒）后置 `visible = false`。
 */
@Composable
fun UndoBar(
    text: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val colors = LocalPoopColors.current
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(PoopMotion.tab),
        label = "undoBarEnter",
    )
    if (progress <= 0.001f) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * 8.dp.toPx()
            }
            .padding(horizontal = PoopSpace.md)
            .height(ComponentMetrics.UNDO_BAR_HEIGHT_DP.dp)
            .shadow(elevation = PoopElevation.e2, shape = PoopRadius.mdShape, clip = false)
            .clip(PoopRadius.mdShape)
            .background(colors.surface)
            .border(width = PoopStroke.emphasis, color = colors.primary, shape = PoopRadius.mdShape)
            .padding(start = PoopSpace.md, end = PoopSpace.xs2)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = PoopType.bodyM.style.copy(color = colors.ink),
            maxLines = Int.MAX_VALUE,
            modifier = Modifier.weight(1f),
        )
        QuietButton(
            text = actionLabel,
            onClick = onAction,
            textStyle = PoopType.label.style,
        )
    }
}

// ----------------------------------------------------------------- 13. EmptyState

/** 空态：插画 160dp + `titleL` 主文案 + 可选 `bodyS` 副文案 + 可选主按钮。 */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    artSize: Dp = ComponentMetrics.ART_EMPTY_DP.dp,
    art: (@Composable () -> Unit)? = null,
    /** 空态插画：默认用 IP 动作贴图（时间线 write / 统计 pat·sleep·water / 回收站 sleep）；传了 [art] 时优先。 */
    pose: PupuUiPose = PupuUiPose.PAT,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PoopSpace.md, vertical = PoopSpace.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (art != null) art() else PupuUi.Pose(pose = pose, size = artSize)
        Spacer(Modifier.height(PoopSpace.md))
        Text(
            text = title,
            style = PoopType.titleL.style.copy(color = colors.ink),
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Spacer(Modifier.height(PoopSpace.xs2))
            Text(
                text = body,
                style = PoopType.bodyS.style.copy(color = colors.inkMuted),
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(PoopSpace.xl))
            PrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

// ----------------------------------------------------------------- 14. ErrorState

/** 错误态：`Illustrations.Error` 160dp + `DATA_UNREADABLE_TITLE` + `DATA_UNREADABLE` + 两个按钮。 */
@Composable
fun ErrorState(
    onClear: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = Copy.DATA_UNREADABLE_TITLE,
    body: String = Copy.DATA_UNREADABLE,
    clearLabel: String = Copy.DATA_UNREADABLE_CLEAR,
    keepLabel: String = Copy.DATA_UNREADABLE_KEEP,
) {
    val colors = LocalPoopColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PoopSpace.md, vertical = PoopSpace.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Illustrations.Error()
            PupuUi.Peek(size = 56.dp)
        }
        Spacer(Modifier.height(PoopSpace.md))
        Text(
            text = title,
            style = PoopType.titleM.style.copy(color = colors.ink),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(PoopSpace.xs2))
        Text(
            text = body,
            style = PoopType.bodyM.style.copy(color = colors.inkMuted),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(PoopSpace.xl))
        PrimaryButton(text = clearLabel, onClick = onClear, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(PoopSpace.xs2))
        SecondaryButton(text = keepLabel, onClick = onKeep, modifier = Modifier.fillMaxWidth())
    }
}

// ----------------------------------------------------------------- 15. LoadingState

/**
 * 加载态：三颗 `decorDot` 圆点（直径 8dp、相位差 120ms、上下 4dp）；不阻断交互。
 * 由调用方在 BOOT 阶段延迟 300ms 后再组合，避免闪屏。
 */
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val colors = LocalPoopColors.current
    val transition = rememberInfiniteTransition(label = "loadingDots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = -4f,
                animationSpec = infiniteRepeatable(
                    animation = tween(PoopMotion.tab),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 120),
                ),
                label = "loadingDot$index",
            )
            Box(
                Modifier
                    .offset(y = offsetY.dp)
                    .size(8.dp)
                    .background(colors.decorDot, PoopRadius.fullShape),
            )
            if (index < 2) Spacer(Modifier.width(PoopSpace.xs1))
        }
    }
}

// ----------------------------------------------------------------- 16. 统计图形

/**
 * 横向条形：行高 32dp；左标签 `bodyS`/`ink` 固定宽 92dp（超出省略）；中 Track（`surfaceAlt` 底、高 12dp、
 * `full`）内嵌 Fill（宽 = `percent / 100`，最小可见宽 4dp，色取该形状 tint 或 `primary`），整条 Track 带
 * 1.5dp `outlineStrong` 外框；右文字 `label`/`ink`「N · P%」。
 *
 * `count` 与 `percent` 必须直接取自 `Stats` 的返回值，组件不重算。
 */
@Composable
fun StatBar(
    label: String,
    count: Int,
    percent: Int,
    modifier: Modifier = Modifier,
    fillColor: Color? = null,
    leadingIcon: AppIcon? = null,
) {
    val colors = LocalPoopColors.current
    val fraction = percent.coerceIn(0, 100) / 100f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(ComponentMetrics.STAT_BAR_ROW_HEIGHT_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            AppIconView(icon = leadingIcon, size = 16.dp, tint = colors.inkMuted, contentDescription = null)
            Spacer(Modifier.width(PoopSpace.xs1))
        }
        Text(
            text = label,
            style = PoopType.bodyS.style.copy(color = colors.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(ComponentMetrics.STAT_BAR_LABEL_WIDTH_DP.dp),
        )
        Spacer(Modifier.width(PoopSpace.xs2))
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(ComponentMetrics.STAT_BAR_TRACK_HEIGHT_DP.dp)
                .clip(PoopRadius.fullShape)
                .background(colors.surfaceAlt)
                .border(width = PoopStroke.outline, color = colors.outlineStrong, shape = PoopRadius.fullShape),
        ) {
            Box(
                Modifier
                    .width(maxOf(maxWidth * fraction, 4.dp))
                    .fillMaxHeight()
                    .background(fillColor ?: colors.primary, PoopRadius.fullShape),
            )
        }
        Spacer(Modifier.width(PoopSpace.xs2))
        Text(
            text = "$count · $percent%",
            style = PoopType.label.style.copy(color = colors.ink),
            maxLines = 1,
        )
    }
}

/** 环形图的一段（`value` 为计数，颜色取 `series1..5`）。 */
data class DonutSegment(val value: Int, val color: Color)

/**
 * 环形图：直径 132dp、环宽 18dp、段间 2dp 间隙、段色取 `series1..5`；
 * 中心 `display` 总数 + `labelS` 说明；无数据时不渲染环形。
 */
@Composable
fun DonutRing(
    total: Int,
    caption: String,
    segments: List<DonutSegment>,
    modifier: Modifier = Modifier,
) {
    if (total <= 0 || segments.isEmpty()) return
    val colors = LocalPoopColors.current
    Box(
        modifier = modifier.size(ComponentMetrics.DONUT_DIAMETER_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = ComponentMetrics.DONUT_RING_WIDTH_DP.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val radius = (size.width - strokeWidth) / 2f
            val gapDeg = if (radius > 0f) (2f * 180f) / (Math.PI.toFloat() * radius) else 0f
            var start = -90f
            segments.forEach { segment ->
                val sweep = 360f * segment.value.toFloat() / total.toFloat()
                drawArc(
                    color = segment.color,
                    startAngle = start + gapDeg / 2f,
                    sweepAngle = maxOf(sweep - gapDeg, 0f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth),
                )
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = total.toString(),
                style = PoopType.display.style.copy(color = colors.ink),
            )
            Text(
                text = caption,
                style = PoopType.labelS.style.copy(color = colors.inkMuted),
            )
        }
    }
}

/**
 * 矩阵格：格高 ≥44dp、`sm` 12dp 圆角、填充 `heat[档]`（**档位只由 `count` 决定**，见 [HeatLevels]）、
 * 每格带 `outline` 1.5dp `outlineStrong` 描边、格内 `labelS`/`onHeat` 显示 `count`；
 * `smallSample` 为真时在格下加 `labelS`/`amberNotice` 的 `SAMPLE_TOO_SMALL` 标注。
 */
@Composable
fun HeatCell(
    count: Int,
    modifier: Modifier = Modifier,
    smallSample: Boolean = false,
) {
    val colors = LocalPoopColors.current
    val level = HeatLevels.of(count)
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ComponentMetrics.HEAT_CELL_MIN_HEIGHT_DP.dp)
                .clip(PoopRadius.smShape)
                .background(colors.heat(level))
                .border(width = PoopStroke.outline, color = colors.outlineStrong, shape = PoopRadius.smShape)
                .padding(PoopSpace.xs2),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                style = PoopType.labelS.style.copy(color = colors.onHeat),
            )
        }
        if (smallSample) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = Copy.SAMPLE_TOO_SMALL,
                style = PoopType.labelS.style.copy(color = colors.amberNotice),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 矩阵图例：五档色块 + 「格子深浅 = 样本数」。
 *
 * 图例文字是数值说明（不属于 `Copy` 的固定文案清单，见 design.md D9 的 11 条新增范围），
 * 因此不走 `strings.xml` 双写；如需本地化可由调用方传入 `label`。
 */
const val HEAT_LEGEND_TEXT: String = "格子深浅 = 样本数"

/** 矩阵图例（五档色块 + 说明）。 */
@Composable
fun HeatLegend(
    modifier: Modifier = Modifier,
    label: String = HEAT_LEGEND_TEXT,
) {
    val colors = LocalPoopColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(HeatLevels.LEVELS) { level ->
            Box(
                Modifier
                    .size(14.dp)
                    .clip(PoopRadius.xsShape)
                    .background(colors.heat(level))
                    .border(width = PoopStroke.hairline, color = colors.outlineStrong, shape = PoopRadius.xsShape),
            )
            if (level < HeatLevels.LEVELS - 1) Spacer(Modifier.width(2.dp))
        }
        Spacer(Modifier.width(PoopSpace.xs2))
        Text(
            text = label,
            style = PoopType.labelS.style.copy(color = colors.inkMuted),
            maxLines = Int.MAX_VALUE,
            modifier = Modifier.weight(1f),
        )
    }
}
