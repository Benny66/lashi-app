package com.poopjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.Copy
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.AppIconView
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.CheckRow
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PrimaryButton
import com.poopjournal.ui.design.QuietButton
import com.poopjournal.ui.design.SecondaryButton

/**
 * 首启同意页（design.md D7 第 1 项）：插画 → 应用名 → 摘要 → 三行卖点 → 两个勾选框（**默认未勾选**）
 * → 「同意并开始」主按钮（双勾才可用）→ 拒绝 / 查看隐私政策。
 *
 * 行为不变：`onAgree` 只在双勾后触发；`onDecline` 不建库、不写文件、不写门控。
 */
@Composable
fun ConsentScreen(
    onAgree: () -> Unit,
    onDecline: () -> Unit,
    onViewPolicy: () -> Unit,
    declined: Boolean,
) {
    val colors = LocalPoopColors.current
    var policyChecked by remember { mutableStateOf(false) }
    var ageChecked by remember { mutableStateOf(false) }
    val canAgree = policyChecked && ageChecked

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = PoopSpace.md, vertical = PoopSpace.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PupuUi.BrandArt()
        Spacer(Modifier.height(PoopSpace.md))
        Text(
            text = Copy.APP_NAME,
            style = PoopType.titleL.style.copy(color = colors.ink),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(PoopSpace.xs2))
        Text(
            text = Copy.CONSENT_SUMMARY,
            style = PoopType.bodyS.style.copy(color = colors.inkMuted),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(PoopSpace.lg))
        ConsentPoint(AppIcon.DEVICE, Copy.CONSENT_POINT_LOCAL)
        ConsentPoint(AppIcon.OFFLINE, Copy.CONSENT_POINT_OFFLINE)
        ConsentPoint(AppIcon.EXPORT, Copy.CONSENT_POINT_EXPORT)

        Spacer(Modifier.height(PoopSpace.lg))
        CheckRow(
            text = Copy.CONSENT_CHECK_POLICY,
            checked = policyChecked,
            onChange = { policyChecked = it },
        )
        CheckRow(
            text = Copy.CONSENT_CHECK_AGE,
            checked = ageChecked,
            onChange = { ageChecked = it },
        )

        Spacer(Modifier.height(PoopSpace.md))
        PrimaryButton(
            text = Copy.CONSENT_AGREE,
            onClick = onAgree,
            enabled = canAgree,
            leading = { PupuUi.Pencil(22.dp) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(PoopSpace.xs2))
        QuietButton(
            text = Copy.CONSENT_DECLINE,
            onClick = onDecline,
            modifier = Modifier.fillMaxWidth(),
            contentColor = colors.inkMuted,
        )
        QuietButton(
            text = Copy.CONSENT_VIEW_POLICY,
            onClick = onViewPolicy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (declined) {
            Spacer(Modifier.height(PoopSpace.xs2))
            Text(
                text = Copy.CONSENT_SUMMARY,
                style = PoopType.labelS.style.copy(color = colors.inkMuted),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 卖点一行：图标 20dp + `label` 文案。 */
@Composable
private fun ConsentPoint(icon: AppIcon, text: String) {
    val colors = LocalPoopColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = PoopSpace.xs1),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        AppIconView(icon = icon, size = 20.dp, tint = colors.primaryText, contentDescription = null)
        Spacer(Modifier.width(PoopSpace.xs2))
        Text(
            text = text,
            style = PoopType.label.style.copy(color = colors.ink),
        )
    }
}

/**
 * 隐私政策页（全文 + 联系方式）。
 *
 * 从「我的」进入：`onBack != null` → `AppTopBar.Sub`（返回箭头，语义 `Copy.BACK`）；
 * 从同意页进入：`onBack == null` → `AppTopBar.Root`（**无返回箭头**）+ 底部 `SecondaryButton(Copy.CLOSE)`。
 */
@Composable
fun PolicyScreen(onExit: () -> Unit, onBack: (() -> Unit)? = null) {
    val colors = LocalPoopColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        if (onBack != null) {
            AppTopBar.Sub(title = Copy.SCREEN_POLICY, onBack = onBack)
        } else {
            AppTopBar.Root(title = Copy.SCREEN_POLICY)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
        ) {
            Text(
                text = Copy.POLICY_TEXT,
                style = PoopType.bodyS.style.copy(color = colors.ink),
            )
            Spacer(Modifier.height(PoopSpace.md))
            Text(
                text = Copy.ABOUT_CONTACT_VALUE,
                style = PoopType.bodyS.style.copy(color = colors.inkMuted),
            )
            Spacer(Modifier.height(PoopSpace.md))
        }
        if (onBack == null) {
            SecondaryButton(
                text = Copy.CLOSE,
                onClick = onExit,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = PoopSpace.md, vertical = PoopSpace.xs2),
            )
        }
    }
}
