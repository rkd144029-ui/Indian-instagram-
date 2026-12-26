package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.util.Locale

data class StoryEffectPreset(
    val id: String,
    val label: String,
    val colorMatrix: ColorMatrix? = null,
    val tintOverlay: Color = Color.Transparent
)

val StoryEffectPresets = listOf(
    StoryEffectPreset(id = "none", label = "Normal"),
    StoryEffectPreset(
        id = "warm",
        label = "Warm",
        tintOverlay = Color(0x33FF8C42)
    ),
    StoryEffectPreset(
        id = "cool",
        label = "Cool",
        tintOverlay = Color(0x3338BDF8)
    ),
    StoryEffectPreset(
        id = "mono",
        label = "B&W",
        colorMatrix = ColorMatrix().apply { setToSaturation(0f) }
    ),
    StoryEffectPreset(
        id = "vintage",
        label = "Vintage",
        colorMatrix = ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    ),
    StoryEffectPreset(
        id = "vivid",
        label = "Vivid",
        colorMatrix = ColorMatrix().apply { setToSaturation(1.45f) }
    )
)

fun findStoryEffect(effectId: String): StoryEffectPreset =
    StoryEffectPresets.firstOrNull { it.id.equals(effectId, ignoreCase = true) } ?: StoryEffectPresets.first()

fun storyColorFilter(effectId: String): ColorFilter? =
    findStoryEffect(effectId).colorMatrix?.let { ColorFilter.colorMatrix(it) }

data class StoryDrawStroke(
    val colorHex: String,
    val points: List<Pair<Float, Float>>
)

/**
 * Compact normalized stroke serializer: "#FFFFFF:0.123,0.456;0.130,0.460|#FF3366:..."
 * Strictly bounded under 7200 chars so Firestore `drawData <= 8000` always passes.
 */
fun serializeDrawStrokes(strokes: List<StoryDrawStroke>): String {
    if (strokes.isEmpty()) return ""
    val sb = StringBuilder()
    for (stroke in strokes) {
        if (stroke.points.size < 2) continue
        val step = (stroke.points.size / 45).coerceAtLeast(1)
        val sampled = stroke.points.filterIndexed { index, _ -> index % step == 0 || index == stroke.points.lastIndex }
        val encodedPoints = sampled.joinToString(";") { (x, y) ->
            String.format(
                Locale.US,
                "%.3f,%.3f",
                x.coerceIn(0f, 1f),
                y.coerceIn(0f, 1f)
            )
        }
        val chunk = "${stroke.colorHex}:$encodedPoints"
        if (sb.length + chunk.length + 1 > 7200) break
        if (sb.isNotEmpty()) sb.append('|')
        sb.append(chunk)
    }
    return sb.toString()
}

fun deserializeDrawStrokes(raw: String): List<StoryDrawStroke> {
    if (raw.isBlank()) return emptyList()
    return raw.split('|').mapNotNull { chunk ->
        val sep = chunk.indexOf(':')
        if (sep <= 0) return@mapNotNull null
        val colorHex = chunk.substring(0, sep)
        val pts = chunk.substring(sep + 1).split(';').mapNotNull { pair ->
            val parts = pair.split(',')
            if (parts.size != 2) return@mapNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
            x.coerceIn(0f, 1f) to y.coerceIn(0f, 1f)
        }
        if (pts.size < 2) null else StoryDrawStroke(colorHex = colorHex, points = pts)
    }
}

fun parseSafeColor(hex: String, fallback: Color = Color.White): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun StoryDrawOverlay(
    strokes: List<StoryDrawStroke>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        strokes.forEach { stroke ->
            if (stroke.points.size < 2) return@forEach
            val path = Path().apply {
                val first = stroke.points.first()
                moveTo(first.first * size.width, first.second * size.height)
                for (i in 1 until stroke.points.size) {
                    val pt = stroke.points[i]
                    lineTo(pt.first * size.width, pt.second * size.height)
                }
            }
            drawPath(
                path = path,
                color = parseSafeColor(stroke.colorHex),
                style = Stroke(
                    width = 9f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
fun StoryDrawOverlay(
    drawData: String,
    modifier: Modifier = Modifier
) {
    val strokes = remember(drawData) { deserializeDrawStrokes(drawData) }
    if (strokes.isNotEmpty()) {
        StoryDrawOverlay(strokes = strokes, modifier = modifier)
    }
}

enum class StoryRingState {
    NONE,
    UNSEEN,
    SEEN
}

/**
 * Circular avatar supporting true Instagram Story ring semantics:
 * - NONE: no active story -> clean avatar with NO ring
 * - UNSEEN: active story not yet viewed -> vibrant colorful gradient ring
 * - SEEN: active story already viewed -> muted gray ring
 */
@Composable
fun StoryCircleAvatar(
    imageUrl: String,
    displayName: String,
    size: Dp,
    ringState: StoryRingState,
    ringGapColor: Color = MaterialTheme.colorScheme.background,
    seenRingColor: Color = Color(0xFFBDBDBD),
    onClick: (() -> Unit)? = null
) {
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "I"
    val ringModifier = when (ringState) {
        StoryRingState.UNSEEN -> Modifier
            .border(width = 2.6.dp, brush = storyRingBrush(), shape = CircleShape)
            .padding(3.dp)
            .border(width = 1.6.dp, color = ringGapColor, shape = CircleShape)
            .padding(1.2.dp)
        StoryRingState.SEEN -> Modifier
            .border(width = 2.dp, color = seenRingColor, shape = CircleShape)
            .padding(3.dp)
            .border(width = 1.2.dp, color = ringGapColor, shape = CircleShape)
            .padding(1.2.dp)
        StoryRingState.NONE -> Modifier
    }

    Box(
        modifier = Modifier
            .then(ringModifier)
            .size(size)
            .clip(CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (imageUrl.startsWith("https://") || imageUrl.startsWith("content://") || imageUrl.startsWith("file://")) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "$displayName avatar",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
