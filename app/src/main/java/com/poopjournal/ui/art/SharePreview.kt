package com.poopjournal.ui.art

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import com.poopjournal.domain.Copy
import com.poopjournal.ui.design.LocalPoopColors
import com.poopjournal.ui.design.PoopRadius
import com.poopjournal.ui.design.PupuUiPose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 分享竖图预览图（pupu-ui-presence）：从 `cacheDir/share-card/<ts>.png` 后台解码并展示。
 *
 * 位图 API（`BitmapFactory` / `Image(`）只允许出现在 `ui/art/`；解码放在 `Dispatchers.IO`，
 * 避免主线程读 1080×1920 PNG。文件缺失或损坏时回退到 `surfaceAlt` 圆角占位（不崩溃）。
 */
@Composable
fun SharePreviewImage(file: File, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = file.path) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = Copy.SHARE_PREVIEW_TITLE,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    } else {
        val colors = LocalPoopColors.current
        Box(
            modifier = modifier
                .clip(PoopRadius.lgShape)
                .background(colors.surfaceAlt),
            contentAlignment = Alignment.Center,
        ) {
            PupuUi.Pose(pose = PupuUiPose.PAT, size = 96.dp, modifier = Modifier.fillMaxSize(0.34f))
        }
    }
}