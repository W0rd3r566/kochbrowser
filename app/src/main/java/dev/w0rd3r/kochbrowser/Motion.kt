package dev.w0rd3r.kochbrowser

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

enum class MotionMode(val label: String) {
    Smooth("Плавно"), Expressive("Живо"), Off("Выкл.")
}
val LocalMotionMode = staticCompositionLocalOf { MotionMode.Smooth }

@Composable
fun <T> motionTween(duration: Int): FiniteAnimationSpec<T> =
    if (LocalMotionMode.current == MotionMode.Off) snap() else tween(durationMillis = duration, easing = FastOutSlowInEasing)

@Composable
fun <T> motionSpring(): FiniteAnimationSpec<T> = when(LocalMotionMode.current) {
    MotionMode.Off -> snap()
    MotionMode.Smooth -> spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f)
    MotionMode.Expressive -> spring(dampingRatio = 0.68f, stiffness = 370f)
}

fun Modifier.animateEntry(index: Int = 0): Modifier = composed {
    val mode = LocalMotionMode.current
    val enabled = mode != MotionMode.Off
    val distance = with(LocalDensity.current) { (if (mode == MotionMode.Expressive) 22.dp else 12.dp).toPx() }
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(mode) {
        if (!enabled) progress.snapTo(1f)
        else if (progress.value < 1f) {
            kotlinx.coroutines.delay((index.coerceIn(0,10) * 18).toLong())
            progress.animateTo(1f, tween(if (mode == MotionMode.Expressive) 300 else 220, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * distance
        scaleX = 0.97f + 0.03f * p
        scaleY = scaleX
    }
}

fun Modifier.animatedClickable(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val mode = LocalMotionMode.current
    val scale by animateFloatAsState(if (pressed && mode != MotionMode.Off) if (mode == MotionMode.Expressive) 0.90f else 0.95f else 1f, animationSpec = motionSpring(), label = "press scale")
    graphicsLayer { scaleX = scale; scaleY = scale }.clickable(interactionSource = source, indication = ripple(), onClick = onClick)
}

@Composable
fun AnimatedIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val mode = LocalMotionMode.current
    val scale by animateFloatAsState(if (pressed && mode != MotionMode.Off) 0.84f else 1f, animationSpec = motionSpring(), label = "icon press")
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled, interactionSource = source) {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }, contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun MotionDemo() {
    var count by remember { mutableIntStateOf(1) }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.fillMaxWidth().animatedClickable { count++ }.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Нажми для предпросмотра")
            TabCountIcon(count)
        }
    }
}
