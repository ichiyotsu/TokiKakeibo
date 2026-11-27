package com.tokikakeibo.app.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeFeatureFlags
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * 强档磨砂玻璃（TokiMusicUI 标准配方）：32dp 模糊 + 45% veil，
 * 只用于顶部标题栏与悬浮底栏两处 chrome，内容区不使用。
 */
@OptIn(ExperimentalHazeApi::class)
object TokiBlurCapability {
    init {
        HazeFeatureFlags.isPlatformBackdropEnabled = true
    }

    val canSampleInWindow: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}

object TokiGlassParams {
    const val strongVeilAlpha: Float = 0.45f

    /** 选中 pill 的中性灰紫（TokiMusic 固定结构色，不随种子色变）。 */
    val pillDark = Color(0xFF54545F)
    val pillLight = Color(0xFFD9D6E2)

    fun strongTints(dark: Boolean): List<HazeColorEffect> = if (dark) {
        listOf(HazeColorEffect.tint(Color.White.copy(alpha = 0.30f)))
    } else {
        listOf(
            HazeColorEffect.tint(Color(0xFF2A2622).copy(alpha = 0.16f)),
            HazeColorEffect.tint(Color.White.copy(alpha = 0.46f)),
        )
    }
}

@Composable
fun Modifier.tokiContentGlassStrong(state: HazeState): Modifier {
    val dark = LocalDarkTheme.current
    return hazeBlur(
        input = HazeInput.Sources(state),
        style = HazeBlurStyle {
            blurEnabled(true)
            blurRadius(32.dp)
            noiseFactor(0.02f)
            backgroundColor(Color.Transparent)
            colorEffects(TokiGlassParams.strongTints(dark))
            fallbackColorEffect(HazeColorEffect.tint(Color.Black.copy(alpha = if (dark) 0.45f else 0.30f)))
        },
        performanceMode = HazePerformanceMode.Quality,
    )
}

/** 玻璃容器修饰：强档磨砂 + veil + 细描边；不支持采样时回退半透明实色。 */
@Composable
fun Modifier.tokiGlassSurface(state: HazeState, shape: RoundedCornerShape): Modifier {
    val scheme = MaterialTheme.colorScheme
    val frosted = TokiBlurCapability.canSampleInWindow
    return this
        .clip(shape)
        .then(
            if (frosted) {
                Modifier.tokiContentGlassStrong(state)
                    .background(scheme.surfaceContainer.copy(alpha = TokiGlassParams.strongVeilAlpha))
            } else {
                Modifier.background(scheme.surfaceContainer.copy(alpha = 0.92f))
            },
        )
        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.45f), shape)
}

data class BottomTab(val label: String, val icon: ImageVector)

/**
 * TokiMusic 式悬浮底栏：纯图标固定尺寸项（64×56dp，24dp 图标），
 * 选中项是中性灰紫 pill；中间是突出的「记一笔」圆形按钮。
 * [tabs] 必须正好 4 个：首页 / 流水 /（记一笔）/ 预算 / 我的。
 */
@Composable
fun GlassBottomBar(
    hazeState: HazeState,
    tabs: List<BottomTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    require(tabs.size == 4)
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .tokiGlassSurface(hazeState, shape),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            @Composable
            fun tabItem(index: Int) {
                val tab = tabs[index]
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(56.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) (if (dark) TokiGlassParams.pillDark else TokiGlassParams.pillLight) else Color.Transparent)
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        modifier = Modifier.size(24.dp),
                        tint = scheme.onSurface,
                    )
                }
            }
            tabItem(0)
            tabItem(1)
            // 中央「记一笔」
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(scheme.primary)
                    .clickable { onAdd() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "记一笔",
                    modifier = Modifier.size(28.dp),
                    tint = scheme.onPrimary,
                )
            }
            tabItem(2)
            tabItem(3)
        }
    }
}
