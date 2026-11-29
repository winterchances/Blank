package com.blank.gallery.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.blank.gallery.data.MediaAsset
import com.blank.gallery.ui.theme.MainText
import com.blank.gallery.ui.theme.MutedText
import com.blank.gallery.ui.theme.ThemeMint
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
internal fun SmartAnalysisScreen(
    page: OrganizeSubPage,
    groups: List<List<MediaAsset>>,
    hasAnalyzed: Boolean,
    hasScanned: Boolean,
    isRunning: Boolean,
    progressText: String?,
    errorText: String?,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onKeep: (MediaAsset) -> Unit,
    onPendingDelete: (MediaAsset) -> Unit
) {
    val description = when (page) {
        OrganizeSubPage.DUPLICATES -> "通过文件内容校验，找出完全相同的照片"
        OrganizeSubPage.SIMILAR -> "分析画面特征，整理内容相近的照片"
        OrganizeSubPage.BURSTS -> "结合拍摄时间与画面相似度识别连拍"
        OrganizeSubPage.SCREENSHOTS -> "根据文件名和所在文件夹识别截图"
        OrganizeSubPage.LARGE_FILES -> "找出占用空间较大的照片和视频"
        else -> ""
    }
    val itemCount = groups.sumOf { it.size }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(description, color = MutedText, fontSize = 12.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    if (isRunning) "正在分析" else if (hasAnalyzed) "找到 ${groups.size} 组 · ${itemCount} 项" else "尚未分析",
                    color = MainText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                progressText?.let { Text(it, color = MutedText, fontSize = 11.sp) }
            }
            Button(
                onClick = if (isRunning) onCancel else onStart,
                enabled = isRunning || hasScanned,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ThemeMint,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text(if (isRunning) "取消" else if (hasAnalyzed) "重新分析" else "开始分析")
            }
        }
        if (!hasScanned) Text("请先回到首页完成照片扫描", color = MutedText, fontSize = 12.sp)
        errorText?.let { Text(it, color = MutedText, fontSize = 12.sp) }

        when {
            isRunning && groups.isEmpty() -> Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("正在分析本机照片，请稍候", color = MutedText, fontSize = 13.sp)
            }
            hasAnalyzed && groups.isEmpty() -> Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text("没有发现符合条件的内容", color = MutedText, fontSize = 13.sp)
            }
            groups.isNotEmpty() -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                itemsIndexed(
                    items = groups,
                    key = { index, group -> "analysis-group-${index}-${group.firstOrNull()?.id ?: 0L}" }
                ) { index, group ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (group.size > 1) "第 ${index + 1} 组 · ${group.size} 项" else "待处理项目",
                                color = MainText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (page == OrganizeSubPage.DUPLICATES) {
                                Text("内容完全相同", color = MutedText, fontSize = 10.sp)
                            }
                        }

                        if (group.size == 1) {
                            SmartAnalysisAssetTile(
                                asset = group.first(),
                                modifier = Modifier.fillMaxWidth(),
                                imageAspectRatio = 1.35f,
                                onKeep = onKeep,
                                onPendingDelete = onPendingDelete
                            )
                        } else {
                            group.chunked(2).forEach { rowAssets ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowAssets.forEach { asset ->
                                        SmartAnalysisAssetTile(
                                            asset = asset,
                                            modifier = Modifier.weight(1f),
                                            imageAspectRatio = 1f,
                                            onKeep = onKeep,
                                            onPendingDelete = onPendingDelete
                                        )
                                    }
                                    if (rowAssets.size == 1) {
                                        Box(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                        Text(
                            "每张照片独立操作：上滑删除 · 下滑保留",
                            color = MutedText,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartAnalysisAssetTile(
    asset: MediaAsset,
    modifier: Modifier,
    imageAspectRatio: Float,
    onKeep: (MediaAsset) -> Unit,
    onPendingDelete: (MediaAsset) -> Unit
) {
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val animatedOffset = remember(asset.id) { Animatable(0f) }
    var dragOffset by remember(asset.id) { mutableFloatStateOf(0f) }
    var lastDragDirection by remember(asset.id) { mutableFloatStateOf(0f) }
    var thresholdHapticTriggered by remember(asset.id) { mutableStateOf(false) }
    var isAnimating by remember(asset.id) { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(imageAspectRatio)
                .graphicsLayer {
                    translationY = if (isAnimating) animatedOffset.value else dragOffset
                }
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.045f))
                .pointerInput(asset.id) {
                    val velocityTracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = {
                            if (!isAnimating) {
                                velocityTracker.resetTracking()
                                lastDragDirection = 0f
                                thresholdHapticTriggered = false
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            if (!isAnimating) {
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                dragOffset += dragAmount
                                if (dragAmount != 0f) {
                                    lastDragDirection = if (dragAmount < 0f) -1f else 1f
                                }
                                if (!thresholdHapticTriggered && abs(dragOffset) >= size.height * 0.22f) {
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    thresholdHapticTriggered = true
                                }
                                change.consume()
                            }
                        },
                        onDragEnd = {
                            if (!isAnimating) {
                                val velocityY = velocityTracker.calculateVelocity().y
                                val distanceY = dragOffset
                                val distanceThreshold = size.height * 0.22f
                                val direction = when {
                                    abs(distanceY) >= distanceThreshold -> if (distanceY < 0f) -1f else 1f
                                    abs(velocityY) >= 1000f -> lastDragDirection
                                    else -> 0f
                                }
                                val tileHeight = size.height.toFloat()
                                scope.launch {
                                    animatedOffset.snapTo(distanceY)
                                    isAnimating = true
                                    if (direction != 0f) {
                                        if (!thresholdHapticTriggered) {
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                        }
                                        animatedOffset.animateTo(
                                            targetValue = direction * tileHeight * 0.38f,
                                            animationSpec = tween(
                                                durationMillis = 120,
                                                easing = FastOutLinearInEasing
                                            )
                                        )
                                        if (direction < 0f) onPendingDelete(asset) else onKeep(asset)
                                    }
                                    animatedOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                        initialVelocity = velocityY.coerceIn(-5000f, 5000f)
                                    )
                                    dragOffset = 0f
                                    isAnimating = false
                                }
                            }
                        },
                        onDragCancel = {
                            if (!isAnimating) {
                                scope.launch {
                                    animatedOffset.snapTo(dragOffset)
                                    isAnimating = true
                                    animatedOffset.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
                                    )
                                    dragOffset = 0f
                                    isAnimating = false
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = asset.contentUri,
                contentDescription = asset.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            asset.displayName,
            color = MainText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            if (asset.mediaType == 2) "视频" else "照片",
            color = MutedText,
            fontSize = 10.sp
        )
    }
}
