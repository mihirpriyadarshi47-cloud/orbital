package ai.antigem.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

object OrbitalBootController {
    val isPlaying = MutableStateFlow(false)

    @Volatile
    var osPreRollMs: Long = 0L
        private set

    fun triggerForFreshLaunch() {
        osPreRollMs = 0L
        isPlaying.value = true
    }

    fun syncOsPreRoll(elapsedMs: Long) {
        if (isPlaying.value && elapsedMs > 0L) {
            osPreRollMs = elapsedMs.coerceIn(0L, 300L)
        }
    }

    fun finish() {
        isPlaying.value = false
        osPreRollMs = 0L
    }
}

private data class GravityThread(
    val angle: Float,
    val startDist: Float,
    val delay: Float,
    val length: Float,
    val width: Float,
    val color: Color,
)

private val GRAVITY_THREADS: List<GravityThread> = List(18) { i ->
    val baseAngle = (i / 18f) * (2f * PI.toFloat()) + if (i % 2 == 0) 0.08f else -0.06f
    GravityThread(
        angle = baseAngle,
        startDist = 50f + (i % 3) * 14f,
        delay = (i % 4) * 0.055f,
        length = 10f + (i % 3) * 4f,
        width = if (i % 3 == 0) 0.85f else 0.55f,
        color = if (i % 4 == 0) Color(0xFF93C5FD) else Color(0xFFE2E8F0),
    )
}

private val ORBITAL_LETTERS = listOf("O", "R", "B", "I", "T", "A", "L")

private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
private fun easeOutCubic(t: Float): Float = 1f - (1f - clamp01(t)).pow(3)
private fun easeInCubic(t: Float): Float = clamp01(t).pow(3)
private fun easeOutExpo(t: Float): Float {
    val x = clamp01(t)
    return if (x >= 1f) 1f else 1f - 2f.pow(-10f * x)
}
private fun easeInOutCubic(t: Float): Float {
    val x = clamp01(t)
    return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).pow(3) / 2f
}
private fun easeOutBack(t: Float, s: Float = 1.15f): Float {
    val x = clamp01(t) - 1f
    return 1f + (s + 1f) * x * x * x + s * x * x
}

/**
 * Full-screen 120fps Compose cinematic boot overlay for Orbital.
 * Runs once per cold process launch on top of the exact #06080D OS splash surface:
 *   0-420 ms    18 architectural gravity threads pull into a crisp silver pinpoint spark
 *   340-1100 ms Perfect circular Obsidian Titanium planet emerges + 360-degree slingshot carves the platinum-prism blade
 *   1100-1650ms Weighted magnetic apogee lock + compact jewelry-grade optical glint + O R B I T A L sheen reveal
 *   1680-2060ms Silky fade-out straight into the running app (tap anywhere to skip immediately)
 */
@Composable
fun OrbitalBootOverlay() {
    val visible by OrbitalBootController.isPlaying.collectAsState()
    if (!visible) return

    var elapsedMs by remember { mutableLongStateOf(OrbitalBootController.osPreRollMs) }
    var skipping by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val baseOffsetMs = OrbitalBootController.osPreRollMs
        val startNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val syncedOffset = maxOf(baseOffsetMs, OrbitalBootController.osPreRollMs)
            val ms = syncedOffset + (now - startNanos) / 1_000_000L
            elapsedMs = ms
            if (ms >= 2080L || skipping) {
                OrbitalBootController.finish()
                break
            }
        }
    }

    val t = elapsedMs.toFloat()
    val overlayAlpha = if (t < 1680f) 1f else (1f - easeOutCubic((t - 1680f) / 380f)).coerceIn(0f, 1f)
    val overlayScale = if (t < 1680f) 1f else (1f + 0.03f * easeOutCubic((t - 1680f) / 380f))

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha
                scaleX = overlayScale
                scaleY = overlayScale
            }
            .clickable(interactionSource = interactionSource, indication = null) {
                skipping = true
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Strictly isotropic unit scale -> planet is guaranteed 100% geometrically circular on every device!
            // Dead-center (0.50w, 0.50h) matches Android's system splash seed so there is zero vertical jump.
            val unit = min(w, h) / 142f
            val cx = w * 0.5f
            val cy = h * 0.50f

            // Deep AMOLED obsidian cosmic backdrop
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFF101522),
                        0.5f to Color(0xFF07090F),
                        1.0f to Color(0xFF04060A),
                    ),
                    center = Offset(cx, cy),
                    radius = (maxOf(w, h) * 0.65f).coerceAtLeast(1f),
                ),
            )

            withTransform({
                translate(left = cx, top = cy)
                scale(scaleX = unit, scaleY = unit, pivot = Offset.Zero)
            }) {
                // ACT 1 (0-480 ms): 18 architectural hairline gravity threads converging into pinpoint spark
                if (t < 480f) {
                    val pCol = clamp01(t / 400f)
                    for (th in GRAVITY_THREADS) {
                        val lp = clamp01((pCol - th.delay) / (1f - th.delay))
                        if (lp <= 0f || lp >= 1f) continue
                        val e = easeInCubic(lp)
                        val rHead = th.startDist * (1f - e)
                        val rTail = min(th.startDist, rHead + th.length * (0.35f + 0.9f * e))
                        val ca = cos(th.angle)
                        val sa = sin(th.angle)
                        val p0 = Offset(ca * rTail, sa * rTail)
                        val p1 = Offset(ca * rHead, sa * rHead)
                        val a = (sin(lp * PI.toFloat()) * 0.65f).coerceIn(0f, 1f)
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color(0x0093C5FD), th.color.copy(alpha = a)),
                                start = p0,
                                end = p1,
                            ),
                            start = p0,
                            end = p1,
                            strokeWidth = th.width,
                            cap = StrokeCap.Round,
                            blendMode = BlendMode.Plus,
                        )
                    }

                    // Clean fade-in from pure #06080D backdrop (no pre-existing dot before animation starts)
                    val singGrow = sin(clamp01(t / 380f) * (PI.toFloat() * 0.5f))
                    val singFade = if (t > 360f) 1f - easeOutCubic((t - 360f) / 120f) else 1f
                    val sInt = (singGrow * singFade).coerceIn(0f, 1f)
                    if (sInt > 0.01f) {
                        val sr = (11f * sInt + 2.2f).coerceAtLeast(1f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.White.copy(alpha = sInt),
                                    0.45f to Color(0xFFBAE6FD).copy(alpha = (0.45f * sInt).coerceIn(0f, 1f)),
                                    1.0f to Color.Transparent,
                                ),
                                center = Offset.Zero,
                                radius = sr,
                            ),
                            radius = sr,
                            center = Offset.Zero,
                            blendMode = BlendMode.Plus,
                        )
                        drawOpticalGlint(Offset.Zero, (sInt * 0.85f).coerceIn(0f, 1f), 0.9f)
                    }
                }

                // Single clean hairline ignition shockwave ring (350-960 ms)
                if (t in 350f..960f) {
                    val bp = clamp01((t - 350f) / 600f)
                    val rr = 8f + 52f * easeOutExpo(bp)
                    drawCircle(
                        color = Color(0xFFBAE6FD).copy(alpha = ((1f - bp) * 0.36f).coerceIn(0f, 1f)),
                        radius = rr,
                        center = Offset.Zero,
                        style = Stroke(width = 1.15f * (1f - bp * 0.7f)),
                        blendMode = BlendMode.Plus,
                    )
                }

                // ACTS 2 & 3 (340 ms+): Planet Emergence, 360-degree Slingshot, Magnetic Apogee Lock
                if (t >= 340f) {
                    var planetScale = 1f
                    var snapScale = 1f
                    var rimAlpha = 1f
                    var rimSweep = 1f
                    var ringTiltDeg = -22f
                    var ringScale = 1f
                    var arcTrimEnd = 1f
                    var backTrim = 1f
                    var backAlpha = 1f
                    var satAngle = -0.26f
                    var satScale = 1f
                    var satGlint = 0.26f
                    var cometTrailLen = 0f
                    var shimmerPhase = 0.48f
                    var auraAlpha = 1f

                    if (t < 1100f) {
                        val pIgn = clamp01((t - 340f) / 400f)
                        planetScale = easeOutBack(pIgn, 1.15f)
                        rimAlpha = easeOutCubic(pIgn)
                        rimSweep = 0.15f + 0.85f * easeOutCubic(clamp01((t - 380f) / 460f))
                        auraAlpha = easeOutCubic(pIgn)

                        val sp = clamp01((t - 380f) / 720f)
                        val sEase = easeInOutCubic(sp)
                        val startA = -0.26f + 2f * PI.toFloat()
                        satAngle = startA + (-0.26f - startA) * sEase
                        satScale = easeOutCubic(clamp01((t - 380f) / 140f))

                        val carveP = clamp01((PI.toFloat() - satAngle) / PI.toFloat())
                        arcTrimEnd = if (satAngle <= PI.toFloat() + 0.1f) carveP else 0f
                        backTrim = easeOutCubic(clamp01((t - 420f) / 360f))
                        backAlpha = backTrim * 0.95f

                        ringTiltDeg = -34f + 12f * easeOutCubic(sp)
                        ringScale = 1.09f - 0.09f * easeOutCubic(sp)

                        val vel = sin(PI.toFloat() * sp)
                        cometTrailLen = 0.72f * vel
                        satGlint = 0.18f + 0.30f * vel
                        shimmerPhase = 0.08f + 0.46f * carveP
                    } else {
                        val p = clamp01((t - 1100f) / 560f)
                        val snapWave = sin(p * PI.toFloat() * 1.4f) * exp(-p * 4.0f)
                        snapScale = 1f + 0.045f * snapWave
                        satAngle = -0.26f
                        cometTrailLen = (0.18f * (1f - easeOutCubic(p * 2.8f))).coerceAtLeast(0f)
                        val flareWave = sin(clamp01(p * 1.3f) * PI.toFloat())
                        satGlint = 0.26f + 0.85f * flareWave.coerceAtLeast(0f).pow(0.85f)
                        shimmerPhase = 0.50f + 0.34f * easeOutCubic(p)
                    }

                    drawOrbitalCinemaCore(
                        planetScale = planetScale,
                        snapScale = snapScale,
                        rimAlpha = rimAlpha,
                        rimSweep = rimSweep,
                        ringTiltDeg = ringTiltDeg,
                        ringScale = ringScale,
                        arcTrimEnd = arcTrimEnd,
                        backTrim = backTrim,
                        backAlpha = backAlpha,
                        satAngle = satAngle,
                        satScale = satScale,
                        satGlint = satGlint,
                        cometTrailLen = cometTrailLen,
                        shimmerPhase = shimmerPhase,
                        auraAlpha = auraAlpha,
                    )
                }
            }
        }

        // Crisp wide-tracked "O R B I T A L" letter-by-letter reveal anchored neatly below the orbital mark
        if (t >= 980f) {
            val totalP = clamp01((t - 980f) / 560f)
            val wipeIndex = -1.5f + 9.5f * easeOutCubic(clamp01((t - 1120f) / 520f))
            val trackingDp = (10f - 2.4f * easeOutCubic(totalP)).dp

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ORBITAL_LETTERS.forEachIndexed { idx, ch ->
                    val lp = easeOutCubic(clamp01((t - (980f + idx * 48f)) / 260f))
                    val dist = abs(idx - wipeIndex)
                    val hi = if (t < 1720f) (1f - dist / 1.8f).coerceIn(0f, 1f) else 0f
                    val letterAlpha = (lp * (0.78f + 0.22f * hi)).coerceIn(0f, 1f)
                    val letterColor = if (hi > 0.35f) Color(0xFFF1F5F9) else Color(0xFF94A3B8)
                    Text(
                        text = ch,
                        color = letterColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(horizontal = trackingDp / 2f)
                            .graphicsLayer {
                                alpha = letterAlpha
                                translationY = (1f - lp) * 14f
                            },
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawOpticalGlint(center: Offset, intensity: Float, reachScale: Float) {
    val clamped = intensity.coerceIn(0f, 1.2f)
    if (clamped <= 0.01f) return
    val hLen = (14f + 20f * clamped) * reachScale
    val hW = 0.85f + 0.65f * clamped
    val hPath = Path().apply {
        moveTo(center.x - hLen, center.y)
        quadraticTo(center.x, center.y - hW, center.x + hLen, center.y)
        quadraticTo(center.x, center.y + hW, center.x - hLen, center.y)
        close()
    }
    drawPath(
        path = hPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0x0093C5FD),
                0.35f to Color(0xFFBAE6FD).copy(alpha = (0.45f * clamped).coerceIn(0f, 1f)),
                0.50f to Color.White.copy(alpha = (0.95f * clamped).coerceIn(0f, 1f)),
                0.65f to Color(0xFFC4B5FD).copy(alpha = (0.45f * clamped).coerceIn(0f, 1f)),
                1.00f to Color(0x00C4B5FD),
            ),
            start = Offset(center.x - hLen, center.y),
            end = Offset(center.x + hLen, center.y),
        ),
        blendMode = BlendMode.Plus,
    )

    val vLen = (8f + 11f * clamped) * reachScale
    val vW = 0.65f + 0.45f * clamped
    val vPath = Path().apply {
        moveTo(center.x, center.y - vLen)
        quadraticTo(center.x + vW, center.y, center.x, center.y + vLen)
        quadraticTo(center.x - vW, center.y, center.x, center.y - vLen)
        close()
    }
    drawPath(
        path = vPath,
        brush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color(0x00E0F2FE),
                0.5f to Color.White.copy(alpha = (0.90f * clamped).coerceIn(0f, 1f)),
                1.0f to Color(0x00E0F2FE),
            ),
            start = Offset(center.x, center.y - vLen),
            end = Offset(center.x, center.y + vLen),
        ),
        blendMode = BlendMode.Plus,
    )
}

private fun DrawScope.drawSatelliteOrbWorld(
    rx: Float,
    ry: Float,
    ringScale: Float,
    angle: Float,
    tiltDeg: Float,
    scale: Float,
    glint: Float,
    depthFactor: Float,
    cometTrailLen: Float,
) {
    val tiltRad = tiltDeg * (PI.toFloat() / 180f)
    val cosT = cos(tiltRad)
    val sinT = sin(tiltRad)
    fun ringToWorld(a: Float): Offset {
        val lx = rx * cos(a) * ringScale
        val ly = ry * sin(a) * ringScale
        return Offset(lx * cosT - ly * sinT, lx * sinT + ly * cosT)
    }

    val center = ringToWorld(angle)
    val sr = (2.85f * scale * depthFactor * ringScale).coerceAtLeast(0.5f)

    if (cometTrailLen > 0.02f) {
        val steps = 20
        for (i in 0 until steps) {
            val u = i / steps.toFloat()
            val a0 = angle + cometTrailLen * u
            val a1 = angle + cometTrailLen * ((i + 1) / steps.toFloat())
            val alpha = ((1f - u).pow(2.1f) * 0.72f * scale).coerceIn(0f, 1f)
            val c = when {
                u < 0.35f -> Color.White.copy(alpha = alpha)
                u < 0.70f -> Color(0xFF7DD3FC).copy(alpha = (alpha * 0.85f).coerceIn(0f, 1f))
                else -> Color(0xFFC4B5FD).copy(alpha = (alpha * 0.65f).coerceIn(0f, 1f))
            }
            drawLine(
                color = c,
                start = ringToWorld(a0),
                end = ringToWorld(a1),
                strokeWidth = 3.0f * (1f - u * 0.8f) * depthFactor * ringScale,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
        }
    }

    val haloR = (sr * 2.4f).coerceAtLeast(1f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFD2EEFF).copy(alpha = (0.58f * clamp01(scale)).coerceIn(0f, 1f)),
                0.5f to Color(0xFF94C5FF).copy(alpha = (0.14f * clamp01(scale)).coerceIn(0f, 1f)),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = haloR,
        ),
        radius = haloR,
        center = center,
    )

    // Draw horizon-level 4-point optical star directly at the exact same world-space center as the dot
    if (glint > 0.02f) {
        drawOpticalGlint(center, glint, 0.78f * scale * depthFactor * ringScale)
    }

    // Precision satellite dot centered identically on `center`
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White,
                0.6f to Color(0xFFE4F3FF),
                1.0f to Color(0xFF8DB6DE),
            ),
            center = Offset(center.x - sr * 0.25f, center.y - sr * 0.25f),
            radius = (sr * 1.15f).coerceAtLeast(1f),
        ),
        radius = sr,
        center = center,
    )
}

private fun buildTaperedFrontBladePath(
    rx: Float,
    ry: Float,
    trimEnd: Float,
    minHalfW: Float,
    maxHalfW: Float,
): Path? {
    val t1 = clamp01(trimEnd)
    if (t1 < 0.015f) return null
    val steps = 56
    val aStart = PI.toFloat()
    val aEnd = PI.toFloat() * (1f - t1)
    val outer = ArrayList<Offset>(steps + 1)
    val inner = ArrayList<Offset>(steps + 1)

    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val a = aStart + (aEnd - aStart) * u
        val cx = rx * cos(a)
        val cy = ry * sin(a)
        var nx = cos(a) / rx
        var ny = sin(a) / ry
        val nlen = hypot(nx, ny).coerceAtLeast(1e-5f)
        nx /= nlen
        ny /= nlen

        val fullPos = clamp01((PI.toFloat() - a) / PI.toFloat())
        val swell = sin(PI.toFloat() * fullPos).coerceAtLeast(0f)
        val headFade = if (t1 < 0.99f && u > 0.86f) {
            cos(((u - 0.86f) / 0.14f) * PI.toFloat() * 0.46f)
        } else {
            1f
        }
        val hw = (minHalfW + (maxHalfW - minHalfW) * swell.pow(0.78f)) * headFade.coerceAtLeast(0.22f)
        outer.add(Offset(cx + nx * hw, cy + ny * hw))
        inner.add(Offset(cx - nx * hw, cy - ny * hw))
    }

    return Path().apply {
        moveTo(outer[0].x, outer[0].y)
        for (i in 1 until outer.size) lineTo(outer[i].x, outer[i].y)
        for (i in inner.size - 1 downTo 0) lineTo(inner[i].x, inner[i].y)
        close()
    }
}

private fun buildTaperedCrescentPath(
    radius: Float,
    startA: Float,
    endA: Float,
    maxThick: Float,
): Path {
    val steps = 40
    val outer = ArrayList<Offset>(steps + 1)
    val inner = ArrayList<Offset>(steps + 1)
    for (i in 0..steps) {
        val u = i / steps.toFloat()
        val a = startA + (endA - startA) * u
        val w = maxThick * sin(PI.toFloat() * u).coerceAtLeast(0f).pow(1.35f)
        val ca = cos(a)
        val sa = sin(a)
        outer.add(Offset(ca * radius, sa * radius))
        inner.add(Offset(ca * (radius - w), sa * (radius - w)))
    }
    return Path().apply {
        moveTo(outer[0].x, outer[0].y)
        for (i in 1 until outer.size) lineTo(outer[i].x, outer[i].y)
        for (i in inner.size - 1 downTo 0) lineTo(inner[i].x, inner[i].y)
        close()
    }
}

private fun DrawScope.drawOrbitalCinemaCore(
    planetScale: Float,
    snapScale: Float,
    rimAlpha: Float,
    rimSweep: Float,
    ringTiltDeg: Float,
    ringScale: Float,
    arcTrimEnd: Float,
    backTrim: Float,
    backAlpha: Float,
    satAngle: Float,
    satScale: Float,
    satGlint: Float,
    cometTrailLen: Float,
    shimmerPhase: Float,
    auraAlpha: Float,
) {
    val twoPi = 2f * PI.toFloat()
    val normA = ((satAngle % twoPi) + twoPi) % twoPi
    val satBehindPlanet = sin(normA) < -0.18f && abs(cos(normA) * 30.2f) < 23.5f
    val depthFactor = 0.96f + 0.14f * sin(normA)

    // Lunar upper-left backlight
    if (auraAlpha > 0.01f && planetScale > 0.05f) {
        val auraR = (34f * planetScale).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFFAFDCFF).copy(alpha = (0.20f * auraAlpha).coerceIn(0f, 1f)),
                    0.5f to Color(0xFF7891D2).copy(alpha = (0.05f * auraAlpha).coerceIn(0f, 1f)),
                    1.0f to Color.Transparent,
                ),
                center = Offset(-9f, -10f),
                radius = auraR,
            ),
            radius = auraR,
            center = Offset(-4f, -4f),
        )
    }

    withTransform({
        scale(scaleX = snapScale, scaleY = snapScale, pivot = Offset.Zero)
    }) {
        val rPlanet = (21.0f * planetScale).coerceAtLeast(0.5f)
        val rx = 30.2f
        val ry = 9.2f

        // 1. Back half of tight brushed-titanium orbital ring
        if (backAlpha > 0.01f && backTrim > 0.01f) {
            withTransform({
                rotate(degrees = ringTiltDeg, pivot = Offset.Zero)
                scale(scaleX = ringScale, scaleY = ringScale, pivot = Offset.Zero)
            }) {
                val sweepDeg = -179f * backTrim
                drawArc(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFFA8B8D0).copy(alpha = (0.68f * backAlpha).coerceIn(0f, 1f)),
                            0.35f to Color(0xFF64748B).copy(alpha = (0.24f * backAlpha).coerceIn(0f, 1f)),
                            0.65f to Color(0xFF64748B).copy(alpha = (0.24f * backAlpha).coerceIn(0f, 1f)),
                            1.00f to Color(0xFFCDE0F5).copy(alpha = (0.78f * backAlpha).coerceIn(0f, 1f)),
                        ),
                        start = Offset(-rx, -ry),
                        end = Offset(rx, -ry),
                    ),
                    startAngle = 359.5f,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(-rx, -ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                )
            }
            if (satScale > 0.02f && satBehindPlanet) {
                drawSatelliteOrbWorld(rx, ry, ringScale, satAngle, ringTiltDeg, satScale, satGlint * 0.3f, depthFactor, cometTrailLen * 0.7f)
            }
        }

        // 2. Perfect Circular Obsidian-Ceramic Titanium Planet Sphere
        if (planetScale > 0.02f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF4E5D76),
                        0.22f to Color(0xFF2B3548),
                        0.52f to Color(0xFF141925),
                        0.84f to Color(0xFF090C12),
                        1.00f to Color(0xFF141B28),
                    ),
                    center = Offset(-8.5f * planetScale, -9.5f * planetScale),
                    radius = (rPlanet * 1.32f).coerceAtLeast(1f),
                ),
                radius = rPlanet,
                center = Offset.Zero,
            )

            val sphereClip = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(-rPlanet, -rPlanet, rPlanet, rPlanet))
            }
            clipPath(sphereClip) {
                // Satin hardware dome sheen
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x47E8F4FF),
                            0.45f to Color(0x14A5C0E4),
                            1.0f to Color.Transparent,
                        ),
                        center = Offset(-9.5f * planetScale, -10.5f * planetScale),
                        radius = (rPlanet * 0.95f).coerceAtLeast(1f),
                    ),
                    radius = rPlanet,
                    center = Offset.Zero,
                )

                // Tapered lunar horizon crescent
                if (rimAlpha > 0.01f && rimSweep > 0.02f) {
                    val startA = PI.toFloat() * 0.88f
                    val span = PI.toFloat() * 0.84f * rimSweep
                    val crescent = buildTaperedCrescentPath(rPlanet - 0.15f, startA, startA + span, 2.4f * planetScale)
                    drawPath(
                        path = crescent,
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0xFFA5D8FF).copy(alpha = rimAlpha.coerceIn(0f, 1f)),
                                0.42f to Color.White.copy(alpha = rimAlpha.coerceIn(0f, 1f)),
                                0.78f to Color(0xFFDCEBFF).copy(alpha = rimAlpha.coerceIn(0f, 1f)),
                                1.00f to Color(0xFFA5C8F0).copy(alpha = (0.3f * rimAlpha).coerceIn(0f, 1f)),
                            ),
                            start = Offset(-rPlanet, -rPlanet * 0.4f),
                            end = Offset(rPlanet * 0.3f, -rPlanet),
                        ),
                    )
                }

                // Live surface light bounce tracking the satellite across the dark planet
                val frontFactor = sin(normA).coerceAtLeast(0f)
                if (satScale > 0.1f && frontFactor > 0.02f) {
                    val tiltRad = ringTiltDeg * (PI.toFloat() / 180f)
                    val lx = rx * cos(satAngle)
                    val ly = ry * sin(satAngle)
                    val wx = lx * cos(tiltRad) - ly * sin(tiltRad)
                    val wy = lx * sin(tiltRad) + ly * cos(tiltRad)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xFF7DE1FF).copy(alpha = (0.30f * frontFactor * satScale).coerceIn(0f, 1f)),
                                0.5f to Color(0xFFC4B5FD).copy(alpha = (0.14f * frontFactor * satScale).coerceIn(0f, 1f)),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(wx * 0.68f, wy * 0.72f),
                            radius = 19f,
                        ),
                        radius = 19f,
                        center = Offset(wx * 0.65f, wy * 0.68f),
                    )
                }

                // Cast shadow directly beneath front orbital blade
                if (arcTrimEnd > 0.05f) {
                    withTransform({
                        rotate(degrees = ringTiltDeg, pivot = Offset.Zero)
                        scale(scaleX = ringScale, scaleY = ringScale, pivot = Offset.Zero)
                    }) {
                        drawArc(
                            color = Color(0xD9020408),
                            startAngle = 180f,
                            sweepAngle = -180f * arcTrimEnd,
                            useCenter = false,
                            topLeft = Offset(-rx, -ry + 1.8f),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 5.4f, cap = StrokeCap.Round),
                        )
                    }
                }
            }

            // Precision hairline outer sphere bezel
            drawCircle(
                color = Color(0x26C8DAF2),
                radius = rPlanet,
                center = Offset.Zero,
                style = Stroke(width = 0.6f),
            )
        }

        // 3. Front Sculpted Platinum-Prism Orbital Blade + Foreground Satellite
        withTransform({
            rotate(degrees = ringTiltDeg, pivot = Offset.Zero)
            scale(scaleX = ringScale, scaleY = ringScale, pivot = Offset.Zero)
        }) {
            val bladePath = buildTaperedFrontBladePath(rx, ry, arcTrimEnd, 0.82f, 2.25f)
            if (bladePath != null) {
                drawArc(
                    color = Color(0x389FD8FF),
                    startAngle = 180f,
                    sweepAngle = -180f * arcTrimEnd,
                    useCenter = false,
                    topLeft = Offset(-rx, -ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 4.2f, cap = StrokeCap.Round),
                )

                drawPath(
                    path = bladePath,
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF8A9AB4),
                            0.20f to Color(0xFFD7E2F0),
                            0.50f to Color.White,
                            0.80f to Color(0xFFCFDCEF),
                            1.00f to Color(0xFF8A9AB4),
                        ),
                        start = Offset(-rx, 0f),
                        end = Offset(rx, 0f),
                    ),
                )

                clipPath(bladePath) {
                    val shift = (shimmerPhase - 0.5f) * (rx * 2.5f)
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to Color(0x005EE7FF),
                                0.22f to Color(0xEB5EE7FF),
                                0.46f to Color.White,
                                0.68f to Color(0xE6C4A5FF),
                                0.86f to Color(0xDBFFC880),
                                1.00f to Color(0x00FFC880),
                            ),
                            start = Offset(-rx + shift, 0f),
                            end = Offset(rx + shift, 0f),
                        ),
                        topLeft = Offset(-rx - 4f, -ry - 4f),
                        size = Size((rx + 4f) * 2f, (ry + 4f) * 2f),
                    )
                    drawArc(
                        color = Color(0xEBFFFFFF),
                        startAngle = 180f,
                        sweepAngle = -180f * arcTrimEnd,
                        useCenter = false,
                        topLeft = Offset(-rx, -ry - 0.75f),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 0.85f, cap = StrokeCap.Round),
                    )
                }
            }
        }

        if (satScale > 0.02f && !satBehindPlanet) {
            drawSatelliteOrbWorld(rx, ry, ringScale, satAngle, ringTiltDeg, satScale, satGlint, depthFactor, cometTrailLen)
        }
    }
}
