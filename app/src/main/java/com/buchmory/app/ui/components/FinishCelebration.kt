package com.buchmory.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.buchmory.app.data.Book
import com.buchmory.app.data.ProgressUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val confettiColours = listOf(
    Color(0xFFFFC94A), Color(0xFFFF6B6B), Color(0xFF4ECDC4), Color(0xFF7C83FD),
    Color(0xFFFF9F43), Color(0xFF6BCB77), Color(0xFFF78FB3), Color(0xFFFFFFFF),
)

/** One scrap of confetti: where it starts, how it flies, and how it spins and flutters. */
private class Scrap(
    val x: Float, val y: Float, val vx: Float, val vy: Float,
    val spin: Float, val turn: Float, val flutter: Float,
    val colour: Color, val w: Float, val h: Float, val round: Boolean,
)

/**
 * The party when a book is finished: the screen dims, confetti bursts from behind the book and
 * rains from the top, the cover springs up spinning over turning rays of light, and "Finished!"
 * hops in letter by letter with how long it took. Tap anywhere (or wait) to carry on.
 */
@Composable
fun FinishCelebration(book: Book, onDone: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val scrim = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    val spinIn = remember { Animatable(-540f) }
    val words = remember { Animatable(0f) }
    var seconds by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        launch { scrim.animateTo(1f, tween(300)) }
        launch { spinIn.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 120f)) }
        launch { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 180f)) }
        launch { delay(450); words.animateTo(1f, tween(900, easing = LinearEasing)) }
        launch {
            val start = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                seconds = (now - start) / 1e9f
            }
        }
        delay(450); haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        delay(6_500)
        onDone()
    }

    // Two waves of confetti: a burst from the book, then a shower from the top.
    val scraps = remember {
        val r = Random(book.id.toInt() * 31 + 7)
        fun scrap(fromTop: Boolean): Scrap {
            val angle = if (fromTop) PI / 2 else r.nextDouble(-PI * 0.95, -PI * 0.05)
            val speed = if (fromTop) r.nextFloat() * 0.15f + 0.05f else r.nextFloat() * 1.3f + 0.6f
            return Scrap(
                x = if (fromTop) r.nextFloat() else 0.5f + (r.nextFloat() - 0.5f) * 0.1f,
                y = if (fromTop) -r.nextFloat() * 0.6f - 0.05f else 0.42f,
                vx = (cos(angle) * speed).toFloat() * (if (fromTop) 0f else 0.55f),
                vy = (sin(angle) * speed).toFloat(),
                spin = r.nextFloat() * 360f,
                turn = (r.nextFloat() - 0.5f) * 720f,
                flutter = r.nextFloat() * 6f + 2f,
                colour = confettiColours[r.nextInt(confettiColours.size)],
                w = r.nextFloat() * 8f + 6f,
                h = r.nextFloat() * 6f + 4f,
                round = r.nextInt(4) == 0,
            )
        }
        List(90) { scrap(false) } + List(70) { scrap(true) }
    }

    val rays = rememberInfiniteTransition(label = "rays")
    val rayTurn by rays.animateFloat(0f, 360f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "turn")
    val bob by rays.animateFloat(-6f, 6f, infiniteRepeatable(tween(1_400), RepeatMode.Reverse), label = "bob")
    val glow = MaterialTheme.colorScheme.primary

    fun leave() { if (leaving == 0f) { leaving = 1f; onDone() } }

    Dialog(onDismissRequest = ::leave, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f * scrim.value))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = ::leave),
            contentAlignment = Alignment.Center,
        ) {
            // Turning rays of light behind the book.
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = pop.value.coerceIn(0f, 1f) }) {
                val c = Offset(size.width / 2, size.height * 0.42f)
                val reach = size.maxDimension
                rotate(rayTurn, c) {
                    for (i in 0 until 16) {
                        val a1 = (i * 2 * PI / 16).toFloat()
                        val a2 = a1 + (PI / 16).toFloat()
                        val p = Path().apply {
                            moveTo(c.x, c.y)
                            lineTo(c.x + cos(a1) * reach, c.y + sin(a1) * reach)
                            lineTo(c.x + cos(a2) * reach, c.y + sin(a2) * reach)
                            close()
                        }
                        drawPath(p, glow.copy(alpha = 0.13f))
                    }
                }
                drawCircle(
                    androidx.compose.ui.graphics.Brush.radialGradient(listOf(glow.copy(alpha = 0.45f), Color.Transparent), c, size.minDimension * 0.45f),
                    radius = size.minDimension * 0.45f,
                    center = c,
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
                Box(
                    Modifier.graphicsLayer {
                        val s = pop.value
                        scaleX = s; scaleY = s
                        rotationZ = spinIn.value
                        translationY = bob * density
                        cameraDistance = 12f * density
                    },
                ) {
                    BookCover(book.title, book.coverPath, width = 150.dp)
                }
                Spacer(Modifier.height(36.dp))
                HoppingWord("Finished!", words.value)
                Spacer(Modifier.height(10.dp))
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = ((words.value - 0.4f) / 0.3f).coerceIn(0f, 1f) },
                )
                val facts = listOfNotNull(
                    book.totalPages.takeIf { it > 0 && book.progressUnit == ProgressUnit.PAGE }?.let { "$it pages" },
                    book.startDate?.let { start ->
                        val days = ChronoUnit.DAYS.between(start, book.finishDate ?: java.time.LocalDate.now()) + 1
                        if (days == 1L) "in a single day" else "in $days days"
                    },
                )
                if (facts.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        facts.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.graphicsLayer { alpha = ((words.value - 0.6f) / 0.3f).coerceIn(0f, 1f) },
                    )
                }
                Spacer(Modifier.height(28.dp))
                Text(
                    "Tap anywhere to carry on",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.graphicsLayer { alpha = ((seconds - 2f) / 0.6f).coerceIn(0f, 1f) },
                )
            }

            // Confetti, on top of everything.
            Canvas(Modifier.fillMaxSize()) {
                val t = seconds
                val g = 0.9f // gravity, in screen heights per second squared
                scraps.forEachIndexed { i, s ->
                    val delayed = if (i >= 90) t - 0.35f else t
                    if (delayed < 0f) return@forEachIndexed
                    val drag = 1f / (1f + delayed * 1.6f)
                    val x = (s.x + s.vx * delayed * drag + sin(delayed * s.flutter) * 0.015f) * size.width
                    // The burst flies up and falls back; the shower drifts down at its own steady pace.
                    val y = if (i >= 90) (s.y + (s.vy + 0.16f) * delayed) * size.height
                    else (s.y + s.vy * delayed * drag + 0.5f * g * delayed * delayed * 0.35f) * size.height
                    if (y > size.height + 20f) return@forEachIndexed
                    val angle = s.spin + s.turn * delayed
                    // Flipping over as it falls: its width shrinks and grows.
                    val flip = kotlin.math.abs(cos(delayed * s.flutter * 0.8f))
                    val w = s.w * density * 0.6f * (0.25f + 0.75f * flip)
                    val h = s.h * density * 0.6f
                    val fade = (1f - (t - 5.2f) / 1.2f).coerceIn(0f, 1f)
                    rotate(angle, Offset(x, y)) {
                        if (s.round) drawCircle(s.colour.copy(alpha = fade), radius = h / 1.6f, center = Offset(x, y))
                        else drawRect(s.colour.copy(alpha = fade), topLeft = Offset(x - w / 2, y - h / 2), size = Size(w, h))
                    }
                }
            }
        }
    }
}

/** A word whose letters hop up one after another as [progress] goes from 0 to 1. */
@Composable
private fun HoppingWord(word: String, progress: Float) {
    Row(horizontalArrangement = Arrangement.Center) {
        word.forEachIndexed { i, ch ->
            // Each letter gets its own slice of the time, overlapping the next.
            val start = i / (word.length + 2f)
            val local = ((progress - start) * 3.5f).coerceIn(0f, 1f)
            val hop = sin(local * PI).toFloat()
            Text(
                ch.toString(),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    alpha = (local * 3f).coerceIn(0f, 1f)
                    translationY = -hop * 22.dp.toPx() + (1f - local).coerceAtLeast(0f) * 0f
                    val s = 0.6f + 0.4f * local.coerceIn(0f, 1f) + 0.15f * hop
                    scaleX = s; scaleY = s
                },
            )
        }
    }
}
