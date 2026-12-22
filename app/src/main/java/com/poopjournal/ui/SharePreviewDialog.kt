package com.poopjournal.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.poopjournal.data.ShareCardStore
import com.poopjournal.domain.Copy
import com.poopjournal.domain.ShareCardSpec
import com.poopjournal.domain.ShareField
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.art.SharePreviewImage
import com.poopjournal.ui.design.AppIcon
import com.poopjournal.ui.design.IconButton
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopStroke
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.PrimaryButton
import com.poopjournal.ui.design.SecondaryButton
import com.poopjournal.ui.design.ToggleRow
import java.io.File

/**
 * 分享预览页（pupu-ui-presence）：应用内**全屏浮层**（铺满 `JournalApp` 根 `Box`，不另起 Dialog 窗口，
 * 避免系统弹窗窗口在状态栏/导航栏上的偏移导致底部按钮被裁切）。
 *
 * 顶部标题「分享预览」+ 关闭；中部 9:16 竖图预览（[SharePreviewImage]，后台解码）；
 * 底部「保存图片」+「去分享」。
 * - 保存图片：API ≥ 29 经 [ShareCardStore.saveToGallery] 写入系统相册并提示「已保存到相册」；
 *   API 26–28 走系统「另存为」（`CREATE_DOCUMENT`）并提示「已保存到你选的位置」；失败提示可重试。
 * - 去分享：由宿主用同一份 PNG 拉起系统分享面板，预览页保持打开（不重复渲染）。
 */
@Composable
fun ShareCardPreviewDialog(
    file: File,
    spec: ShareCardSpec,
    onSpecChange: (ShareCardSpec) -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPoopColors.current
    val context = LocalContext.current
    val blocker = remember { MutableInteractionSource() }
    var saveMessage by remember(file.path) { mutableStateOf<String?>(null) }
    var saveFailed by remember(file.path) { mutableStateOf(false) }

    val safLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ShareCardStore.MIME_PNG),
    ) { uri: Uri? ->
        if (uri != null) {
            val ok = ShareCardStore.writeToUri(context.contentResolver, file, uri)
            saveFailed = !ok
            saveMessage = if (ok) Copy.SHARE_SAVED_AS else Copy.SHARE_SAVE_FAILED
        }
    }

    fun onSaveClick() {
        val now = System.currentTimeMillis()
        when (ShareCardStore.saveToGallery(context, file, now)) {
            ShareCardStore.SaveOutcome.SAVED_GALLERY -> {
                saveFailed = false
                saveMessage = Copy.SHARE_SAVED
            }
            ShareCardStore.SaveOutcome.NEEDS_SAF -> {
                saveMessage = null
                safLauncher.launch(ShareCardStore.fileName(now))
            }
            ShareCardStore.SaveOutcome.FAILED -> {
                saveFailed = true
                saveMessage = Copy.SHARE_SAVE_FAILED
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            // 全屏浮层吞掉点击，避免穿透到底下的时间线
            .clickable(interactionSource = blocker, indication = null, onClick = {})
            .systemBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PoopSpace.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = PoopSpace.xs2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = Copy.SHARE_PREVIEW_TITLE,
                    style = PoopType.titleM.style.copy(color = colors.ink),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    icon = AppIcon.CLOSE,
                    contentDescription = Copy.CLOSE,
                    onClick = onDismiss,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = PoopSpace.xs2),
                contentAlignment = Alignment.Center,
            ) {
                SharePreviewImage(
                    file = file,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                        .clip(PoopRadius.lgShape)
                        .border(PoopStroke.card, colors.outlineCard, PoopRadius.lgShape),
                )
            }

            // 字段选项从原「分享竖图」弹窗移到这里：默认均关，切换即重渲染预览
            ToggleRow(
                label = Copy.SHARE_CARD_NOTE,
                checked = spec.isVisible(ShareField.NOTE),
                onChange = { checked -> onSpecChange(spec.with(ShareField.NOTE, checked)) },
            )
            ToggleRow(
                label = Copy.SHARE_CARD_SCENE_CUSTOM,
                checked = spec.isVisible(ShareField.SCENE_CUSTOM),
                onChange = { checked -> onSpecChange(spec.with(ShareField.SCENE_CUSTOM, checked)) },
            )

            val message = saveMessage
            if (message != null) {
                Text(
                    text = message,
                    style = PoopType.bodyS.style.copy(
                        color = if (saveFailed) colors.amberNotice else colors.inkMuted,
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = PoopSpace.xs2),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = PoopSpace.md),
                horizontalArrangement = Arrangement.spacedBy(PoopSpace.xs2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SecondaryButton(
                    text = Copy.SHARE_SAVE_IMAGE,
                    onClick = { onSaveClick() },
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = Copy.SHARE_GO_SHARE,
                    onClick = onShare,
                    leading = { PupuUi.Pencil(22.dp) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}