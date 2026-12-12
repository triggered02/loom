package app.pocketclaude.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.Attachment
import app.pocketclaude.data.ChatMessage
import app.pocketclaude.data.MessageStep
import app.pocketclaude.ui.LiveState
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay

@Composable
private fun Appear(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(16)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 8 },
    ) {
        content()
    }
}

@Composable
fun UserMessage(
    message: ChatMessage,
    bubbleStyle: String,
    assetUrl: (String) -> String,
    fontSize: Float = 17f,
    compact: Boolean = false,
) {
    val palette = LocalPocketPalette.current
    Appear {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    top = if (compact) 9.dp else 16.dp,
                    bottom = if (compact) 11.dp else 20.dp,
                ),
            horizontalAlignment = Alignment.End,
        ) {
            if (message.attachments.isNotEmpty()) {
                AttachmentRow(message.attachments, assetUrl)
                Spacer(Modifier.height(7.dp))
            }
            if (message.content.isNotBlank()) {
                val shape = when (bubbleStyle) {
                    "minimal" -> RoundedCornerShape(6.dp)
                    "soft" -> RoundedCornerShape(24.dp)
                    else -> RoundedCornerShape(20.dp)
                }
                Box(
                    modifier = Modifier
                        .widthIn(max = 330.dp)
                        .clip(shape)
                        .background(if (bubbleStyle == "minimal") Color.Transparent else palette.userBubble)
                        .padding(
                            horizontal = if (bubbleStyle == "minimal") 0.dp else if (compact) 13.dp else 16.dp,
                            vertical = if (bubbleStyle == "minimal") 0.dp else if (compact) 8.dp else 10.dp,
                        ),
                ) {
                    Text(
                        text = message.content,
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = (fontSize * 0.92f).sp,
                        lineHeight = (fontSize * 1.3f).sp,
                        letterSpacing = (-0.1).sp,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachmentRow(attachments: List<Attachment>, assetUrl: (String) -> String) {
    val palette = LocalPocketPalette.current
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        attachments.forEach { attachment ->
            if (attachment.isImage) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(assetUrl(attachment.url))
                        .crossfade(true)
                        .build(),
                    contentDescription = attachment.name,
                    modifier = Modifier
                        .size(124.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.panel)
                        .border(1.dp, palette.border, RoundedCornerShape(16.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            } else {
                Row(
                    modifier = Modifier
                        .widthIn(max = 250.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(palette.panel)
                        .border(1.dp, palette.borderSoft, RoundedCornerShape(13.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(Icons.Rounded.InsertDriveFile, null, tint = palette.muted, modifier = Modifier.size(15.dp))
                    Text(
                        attachment.name,
                        color = palette.textSoft,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun AssistantMessage(
    message: ChatMessage,
    fontSize: Float,
    showThinking: Boolean,
    streaming: Boolean = false,
    live: LiveState? = null,
    onRegenerate: (() -> Unit)? = null,
    onToast: (String) -> Unit = {},
    compact: Boolean = false,
) {
    val palette = LocalPocketPalette.current
    val thinking = live?.thinking?.ifBlank { message.thinking } ?: message.thinking
    val steps = if (streaming && live != null) live.steps else message.steps
    val content = if (streaming && live != null) live.content else message.content
    val error = live?.error ?: message.error
    val showEmptyLive = streaming && content.isBlank() && thinking.isNullOrBlank() && steps.isEmpty()

    Appear {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = if (compact) 12.dp else 18.dp),
        ) {
            if (showThinking && !thinking.isNullOrBlank()) {
                ThinkingRow(thinking = thinking, live = streaming && live?.thinking?.isNotBlank() == true)
                Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
            }

            if (steps.isNotEmpty()) {
                StepChips(steps)
                Spacer(Modifier.height(if (compact) 7.dp else 11.dp))
            }

            if (live?.compacting == true) {
                Text(
                    "Compacting context…",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            if (showEmptyLive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 6.dp),
                ) {
                    LoadingDots(color = palette.accent)
                    Text(
                        "Working through it",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 13.sp,
                    )
                }
            } else if (content.isNotBlank()) {
                MarkdownText(
                    markdown = content,
                    fontSize = fontSize,
                    streaming = streaming,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (streaming) {
                    StreamingCaret()
                }
            }

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                ErrorCard(error = error, onRetry = onRegenerate)
            }

            if (message.stopped) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icon(Icons.Rounded.StopCircle, null, tint = palette.muted2, modifier = Modifier.size(14.dp))
                    Text("Stopped", color = palette.muted2, fontFamily = Inter, fontSize = 11.5.sp)
                }
            }

            if (!streaming && content.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                MessageActions(message = message, onRegenerate = onRegenerate, onToast = onToast)
            }
        }
    }
}

@Composable
private fun StreamingCaret() {
    val palette = LocalPocketPalette.current
    val transition = rememberInfiniteTransition(label = "caret")
    val alpha by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "caretAlpha",
    )
    Box(
        Modifier
            .padding(top = 4.dp)
            .width(2.dp)
            .height(15.dp)
            .background(palette.accent.copy(alpha = alpha), RoundedCornerShape(1.dp)),
    )
}

@Composable
private fun ThinkingRow(thinking: String, live: Boolean) {
    val palette = LocalPocketPalette.current
    var expanded by remember { mutableStateOf(false) }
    val chevronRotation by androidx.compose.animation.core.animateFloatAsState(
        if (expanded) 180f else 0f,
        tween(180),
        label = "chevron",
    )
    Column {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                Icons.Rounded.Schedule,
                null,
                tint = palette.muted,
                modifier = Modifier.size(15.dp),
            )
            if (live) {
                ShimmerText("Thinking…")
            } else {
                Text(
                    "Thought for a moment",
                    color = palette.muted,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Rounded.ExpandMore,
                null,
                tint = palette.muted2,
                modifier = Modifier
                    .size(15.dp)
                    .rotate(chevronRotation),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(150)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
        ) {
            Text(
                text = thinking,
                color = palette.muted,
                fontFamily = Inter,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .padding(start = 9.dp, top = 4.dp, bottom = 6.dp)
                    .border(
                        width = 0.dp,
                        color = Color.Transparent,
                        shape = RoundedCornerShape(0.dp),
                    ),
            )
        }
    }
}

@Composable
private fun ShimmerText(text: String) {
    val palette = LocalPocketPalette.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = -260f,
        targetValue = 520f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerOffset",
    )
    Text(
        text = text,
        style = TextStyle(
            fontFamily = Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            brush = Brush.linearGradient(
                colors = listOf(palette.muted2, palette.textSoft, palette.muted2),
                start = Offset(offset, 0f),
                end = Offset(offset + 220f, 0f),
            ),
        ),
        maxLines = 1,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepChips(steps: List<MessageStep>) {
    val palette = LocalPocketPalette.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        steps.forEach { step ->
            val running = step.status == "running"
            val failed = step.status == "error"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.chip)
                    .border(
                        1.dp,
                        if (running) palette.accent.copy(alpha = 0.35f) else Color.Transparent,
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (running) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.5.dp,
                        color = palette.accent,
                    )
                } else {
                    Icon(
                        imageVector = if (step.isSkill) Icons.Rounded.AutoAwesome else Icons.Rounded.Build,
                        contentDescription = null,
                        tint = if (failed) palette.danger else palette.accent,
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = if (step.isSkill && !step.label.startsWith("Used")) "Used ${step.label} skill" else step.label,
                    color = palette.textSoft,
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ErrorCard(error: String, onRetry: (() -> Unit)?) {
    val palette = LocalPocketPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.danger.copy(alpha = 0.09f))
            .border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = palette.danger, modifier = Modifier.size(17.dp))
            Text(
                "The response failed",
                color = palette.text,
                fontFamily = Inter,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(error, color = palette.muted, fontFamily = Inter, fontSize = 12.5.sp, lineHeight = 18.sp)
        if (onRetry != null) {
            Spacer(Modifier.height(9.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.danger.copy(alpha = 0.14f))
                    .clickable { onRetry() }
                    .padding(horizontal = 11.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Refresh, null, tint = palette.danger, modifier = Modifier.size(14.dp))
                Text("Try again", color = palette.danger, fontFamily = Inter, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun MessageActions(message: ChatMessage, onRegenerate: (() -> Unit)?, onToast: (String) -> Unit) {
    val palette = LocalPocketPalette.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1300)
            copied = false
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.alpha(0.85f),
    ) {
        ActionIcon(
            icon = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
            description = "Copy",
            tint = if (copied) palette.success else palette.muted2,
        ) {
            clipboard.setText(androidx.compose.ui.text.AnnotatedString(message.content))
            copied = true
            onToast("Copied to clipboard")
        }
        if (onRegenerate != null) {
            ActionIcon(Icons.Rounded.Refresh, "Regenerate", palette.muted2, onRegenerate)
        }
        if (message.inputTokens != null || message.outputTokens != null) {
            val tokens = (message.inputTokens ?: 0) + (message.outputTokens ?: 0)
            if (tokens > 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    formatTokens(tokens),
                    color = palette.muted2,
                    fontFamily = Inter,
                    fontSize = 10.5.sp,
                )
            }
        }
    }
}

@Composable
private fun ActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(29.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(15.dp))
    }
}

private fun formatTokens(tokens: Int): String =
    if (tokens >= 1000) String.format(java.util.Locale.US, "%.1fk tokens", tokens / 1000f) else "$tokens tokens"
