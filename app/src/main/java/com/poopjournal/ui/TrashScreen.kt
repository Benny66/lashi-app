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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.poopjournal.domain.Copy
import com.poopjournal.domain.PoopRecord
import com.poopjournal.ui.art.PupuUi
import com.poopjournal.ui.design.AppCard
import com.poopjournal.ui.design.AppDialog
import com.poopjournal.ui.design.AppTopBar
import com.poopjournal.ui.design.EmptyState
import com.poopjournal.ui.design.ListRow
import com.poopjournal.ui.design.PupuUiPose
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopSpace
import com.poopjournal.ui.design.PoopType
import com.poopjournal.ui.design.QuietButton
import com.poopjournal.ui.design.SecondaryButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TRASH_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/**
 * 回收站（二级页，design.md D7 第 7 项）：`AppTopBar.Sub` → 空态 `EmptyState(TRASH_EMPTY)`
 * → 条目 `AppCard`（`ListRow`：形状缩略 + 时间 + 摘要）→ 底部「恢复」「彻底删除」
 * → 彻底删除 `AppDialog` 二次确认（确认按钮 `danger`）。
 */
@Composable
fun TrashScreen(
    items: List<PoopRecord>,
    onRestore: (String) -> Unit,
    onPurge: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalPoopColors.current
    var pendingPurge by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg),
    ) {
        AppTopBar.Sub(title = Copy.SCREEN_TRASH, onBack = onBack)

        if (items.isEmpty()) {
            EmptyState(
                title = Copy.TRASH_EMPTY,
                body = Copy.IP_EMPTY_TRASH_BODY,
                pose = PupuUiPose.SLEEP,
                artSize = 96.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PoopSpace.md),
            ) {
                items.forEach { record ->
                    AppCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = PoopSpace.xs1),
                        contentPadding = 0.dp,
                    ) {
                        ListRow(
                            icon = null,
                            leading = {
                                ShapeThumb(shape = record.shape, tone = record.color, size = 32.dp)
                            },
                            title = TRASH_TIME_FORMAT.format(
                                Instant.ofEpochMilli(record.occurredAt).atZone(ZoneId.systemDefault()),
                            ),
                            subtitle = "${record.shape.label} · ${record.color.label} · ${record.ease.label}",
                            onClick = null,
                            showChevron = false,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PoopSpace.xs2, vertical = PoopSpace.xs1),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SecondaryButton(
                                text = Copy.RESTORE,
                                onClick = { onRestore(record.id) },
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(PoopSpace.xs2))
                            QuietButton(
                                text = Copy.PURGE,
                                onClick = { pendingPurge = record.id },
                                textStyle = PoopType.label.style,
                                contentColor = colors.danger,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(PoopSpace.sm))
            }
        }
    }

    pendingPurge?.let { id ->
        AppDialog(
            title = Copy.DELETE_TITLE,
            body = Copy.DELETE_BODY,
            onDismiss = { pendingPurge = null },
            confirmLabel = Copy.PURGE,
            onConfirm = {
                pendingPurge = null
                onPurge(id)
            },
            dismissLabel = Copy.CANCEL,
            onDismissClick = { pendingPurge = null },
            danger = true,
        )
    }
}
