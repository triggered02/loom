package app.pocketclaude.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.Attachment
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette
import coil.compose.AsyncImage
import coil.request.ImageRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Composer(
    streaming: Boolean,
    modelLabel: String,
    showModelChip: Boolean,
    uploading: Int,
    sendOnEnter: Boolean,
    assetUrl: (String) -> String,
    onOpenModel: () -> Unit,
    onSend: (String, List<Attachment>) -> Unit,
    onStop: () -> Unit,
    onUpload: (Uri, (Attachment?) -> Unit) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPocketPalette.current
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var attachments by remember { mutableStateOf<List<Attachment>>(emptyList()) }
    var pickerOpen by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onUpload(uri) { attachment ->
                if (attachment != null) attachments = (attachments + attachment).take(4)
            }
        }
    }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onUpload(uri) { attachment ->
                if (attachment != null) attachments = (attachments + attachment).take(4)
            }
        }
    }

    val borderColor by animateColorAsState(
        if (focused) palette.text.copy(alpha = 0.24f) else palette.border,
        tween(160),
        label = "composerBorder",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        if (showModelChip) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(palette.panel.copy(alpha = 0.55f))
                        .border(1.dp, palette.borderSoft, RoundedCornerShape(999.dp))
                        .clickable { onOpenModel() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                    )
                    Text(
                        modelLabel,
                        color = palette.muted,
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 240.dp),
                    )
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        null,
                        tint = palette.muted2,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.composer,
            shape = RoundedCornerShape(29.dp),
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 10.dp,
        ) {
            Column {
                if (attachments.isNotEmpty() || uploading > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, top = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attachments.forEach { attachment ->
                            AttachmentPreview(
                                attachment = attachment,
                                assetUrl = assetUrl,
                                onRemove = { attachments = attachments.filterNot { it.id == attachment.id } },
                            )
                        }
                        if (uploading > 0) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.panel2)
                                    .border(1.dp, palette.borderSoft, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.accent,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(7.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(39.dp)
                            .clip(CircleShape)
                            .background(palette.panel2)
                            .clickable(enabled = uploading == 0 && attachments.size < 4) { pickerOpen = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (uploading > 0) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 1.8.dp,
                                color = palette.muted,
                            )
                        } else {
                            Icon(Icons.Rounded.Add, "Add attachment", tint = palette.textSoft, modifier = Modifier.size(21.dp))
                        }
                    }

                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp, max = 132.dp)
                            .onFocusChanged { focused = it.isFocused }
                            .padding(horizontal = 5.dp, vertical = 9.dp),
                        textStyle = TextStyle(
                            color = palette.text,
                            fontFamily = Inter,
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(imeAction = if (sendOnEnter) ImeAction.Send else ImeAction.Default),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (!streaming && (text.isNotBlank() || attachments.isNotEmpty())) {
                                    onSend(text.trim(), attachments)
                                    text = ""
                                    attachments = emptyList()
                                }
                            },
                        ),
                        decorationBox = { inner ->
                            Box {
                                if (text.isEmpty()) {
                                    Text(
                                        "Ask Claude",
                                        color = palette.muted,
                                        fontFamily = Inter,
                                        fontSize = 16.sp,
                                        modifier = Modifier.padding(top = 1.dp),
                                    )
                                }
                                inner()
                            }
                        },
                    )

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable { onToast("Voice input is a placeholder in this build. Use the keyboard mic.") },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Mic, "Voice input", tint = palette.textSoft, modifier = Modifier.size(19.dp))
                    }

                    val canSend = (text.isNotBlank() || attachments.isNotEmpty()) && !streaming && uploading == 0
                    if (streaming) {
                        Box(
                            modifier = Modifier
                                .size(43.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                                .clickable { onStop() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Stop, "Stop generating", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(17.dp))
                        }
                    } else if (canSend) {
                        Box(
                            modifier = Modifier
                                .size(43.dp)
                                .clip(CircleShape)
                                .background(palette.text)
                                .clickable {
                                    onSend(text.trim(), attachments)
                                    text = ""
                                    attachments = emptyList()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, "Send", tint = palette.bg, modifier = Modifier.size(21.dp))
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(47.dp)
                                .clip(CircleShape)
                                .background(palette.text)
                                .clickable { onToast("Voice mode is a placeholder in this build.") },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.GraphicEq, "Voice mode", tint = palette.bg, modifier = Modifier.size(21.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(7.dp))
        Text(
            text = when {
                uploading > 0 -> "Uploading attachment…"
                attachments.any { it.isImage } -> "Images are sent to the selected vision-capable model."
                else -> "Claude can make mistakes. Check important info."
            },
            color = palette.muted2,
            fontFamily = Inter,
            fontSize = 10.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    if (pickerOpen) {
        ModalBottomSheet(
            onDismissRequest = { pickerOpen = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = palette.panel,
            contentColor = palette.text,
            dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(34.dp, 4.dp).clip(RoundedCornerShape(999.dp)).background(palette.border)) },
        ) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 30.dp)) {
                Text(
                    "Add to this chat",
                    color = palette.text,
                    fontFamily = Inter,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                PickerRow(
                    icon = Icons.Rounded.Image,
                    title = "Photo",
                    subtitle = "PNG, JPEG, WebP or GIF · up to 12 MB",
                ) {
                    pickerOpen = false
                    imagePicker.launch("image/*")
                }
                PickerRow(
                    icon = Icons.Rounded.Description,
                    title = "Text file",
                    subtitle = "Markdown, JSON, CSV or plain text · up to 12 MB",
                ) {
                    pickerOpen = false
                    filePicker.launch(arrayOf("text/*", "application/json", "text/markdown", "text/csv"))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Attachments are uploaded to your own Pocket server. Up to four per message.",
                    color = palette.muted2,
                    fontFamily = Inter,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
private fun PickerRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalPocketPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(palette.panel2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            Text(subtitle, color = palette.muted, fontFamily = Inter, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun AttachmentPreview(
    attachment: Attachment,
    assetUrl: (String) -> String,
    onRemove: () -> Unit,
) {
    val palette = LocalPocketPalette.current
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .height(58.dp)
            .width(if (attachment.isImage) 58.dp else 164.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panel2)
            .border(1.dp, palette.borderSoft, RoundedCornerShape(12.dp)),
    ) {
        if (attachment.isImage) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(assetUrl(attachment.url)).crossfade(true).build(),
                contentDescription = attachment.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Row(
                modifier = Modifier
                    .widthIn(min = 120.dp, max = 190.dp)
                    .padding(horizontal = 9.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(Icons.Rounded.Description, null, tint = palette.muted, modifier = Modifier.size(16.dp))
                Text(
                    attachment.name,
                    color = palette.muted,
                    fontFamily = Inter,
                    fontSize = 10.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(2.dp)
                .size(19.dp)
                .clip(CircleShape)
                .background(palette.text)
                .clickable { onRemove() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, "Remove attachment", tint = palette.bg, modifier = Modifier.size(12.dp))
        }
    }
}
