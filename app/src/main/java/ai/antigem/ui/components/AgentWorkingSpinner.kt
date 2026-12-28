package ai.antigem.ui.components

import ai.antigem.domain.model.ChatMessage
import ai.antigem.domain.model.MessageRole
import ai.antigem.domain.model.ToolCall
import ai.antigem.domain.model.ToolType
import ai.antigem.i18n.L
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Derives a clean, factual, Antigravity-style live activity label solely from what the agent
 * is actually doing right now (never random/predefined filler verbs).
 */
fun deriveLiveWorkingStatus(lastMsg: ChatMessage?, compacting: Boolean): String {
    if (compacting) return "${L.components.agentWorkingSpinner.compacting2}..."

    if (lastMsg != null && lastMsg.role == MessageRole.ASSISTANT) {
        val activeTool = lastMsg.toolCalls.lastOrNull {
            it.status.equals("RUNNING", ignoreCase = true)
        }
        if (activeTool != null) {
            return formatRunningToolStatus(activeTool)
        }
        if (lastMsg.isStreaming && lastMsg.content.isNotBlank()) {
            return "Responding..."
        }
    }

    return "${L.common.thinking}..."
}

private fun formatRunningToolStatus(tool: ToolCall): String {
    val fileName = tool.filePath
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.substringAfterLast('/')
        ?.substringAfterLast('\\')
        ?.takeIf { it.isNotEmpty() }

    return when (tool.toolType) {
        ToolType.BASH -> "Run command..."
        ToolType.VIEW_FILE -> if (fileName != null) "Reading $fileName..." else "Reading file..."
        ToolType.EDIT_FILE -> {
            val verb = if (tool.createdFile) "Creating" else "Editing"
            if (fileName != null) "$verb $fileName..." else "$verb file..."
        }
        ToolType.LIST_DIR -> if (fileName != null) "Listing $fileName..." else "Listing files..."
        ToolType.GREP_SEARCH -> "Searching codebase..."
        ToolType.FIND -> "Finding files..."
        ToolType.SEARCH_WEB -> "Searching web..."
        ToolType.READ_URL -> "Reading page..."
        ToolType.GENERATE_IMAGE -> "Generating image..."
        ToolType.ASK_CHOICE -> "Waiting for input..."
        ToolType.MATH -> "Calculating..."
        ToolType.MCP, ToolType.SYSTEM_NOTIFICATION, ToolType.UNKNOWN -> {
            val pretty = humanizeToolName(tool.name)
            if (pretty.isNotEmpty()) "$pretty..." else "${L.common.thinking}..."
        }
    }
}

private fun humanizeToolName(rawName: String): String {
    val cleaned = rawName.trim()
        .removePrefix("default_api:")
        .removePrefix("mcp_")
        .substringAfterLast(':')
        .substringAfterLast('.')
        .replace('_', ' ')
        .replace('-', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()
    if (cleaned.isEmpty()) return ""
    return cleaned.replaceFirstChar { it.uppercaseChar() }
}

/**
 * Clean Antigravity-style live working indicator: a subtle pulsing 2x2 dot grid next to
 * the factual activity the agent is actually performing (e.g. "Thinking...", "Run command...",
 * "Reading ChatScreen.kt..."). Never cycles through predefined playful verbs.
 */
@Composable
fun AgentWorkingSpinner(
    color: Color,
    modifier: Modifier = Modifier,
    compacting: Boolean = false,
    @Suppress("UNUSED_PARAMETER") claude: Boolean = false,
    statusLabel: String? = null
) {
    val label = statusLabel?.takeIf { it.isNotBlank() }
        ?: if (compacting) "${L.components.agentWorkingSpinner.compacting2}..." else "${L.common.thinking}..."

    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
    val dotTint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f)

    val transition = rememberInfiniteTransition(label = "orbital_working_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbital_working_phase"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minimal 2x2 pulsing dot-grid matching Antigravity's calm live-activity mark
        Canvas(
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer()
        ) {
            val r = size.minDimension * 0.145f
            val inset = size.minDimension * 0.28f
            val far = size.minDimension - inset
            val centers = arrayOf(
                Offset(inset, inset),
                Offset(far, inset),
                Offset(far, far),
                Offset(inset, far)
            )
            for (i in 0 until 4) {
                val wave = (sin(phase - i * (PI.toFloat() * 0.5f)) + 1f) * 0.5f
                val alpha = 0.25f + 0.70f * wave
                val dotColor = if (wave > 0.72f) color.copy(alpha = alpha) else dotTint.copy(alpha = alpha)
                drawCircle(
                    color = dotColor,
                    radius = r * (0.88f + 0.18f * wave),
                    center = centers[i]
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        AnimatedContent(
            targetState = label,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            label = "orbital_working_status_text"
        ) { text ->
            Text(
                text = text,
                color = mutedText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
