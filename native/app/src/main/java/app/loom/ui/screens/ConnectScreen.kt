package app.loom.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhoneAndroid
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.loom.data.Prefs
import app.loom.R
import app.loom.ui.theme.InstrumentSerif
import app.loom.ui.theme.Inter
import app.loom.ui.theme.LocalLoomPalette
import app.loom.ui.components.LoomButton
import app.loom.ui.components.LoomTextField
import kotlinx.coroutines.delay

@Composable
fun ConnectScreen(
    connecting: Boolean,
    error: String?,
    needsPair: Boolean,
    savedServer: String,
    savedToken: String,
    onConnect: (server: String, token: String, code: String?) -> Unit,
) {
    val palette = LocalLoomPalette.current
    var server by remember { mutableStateOf(savedServer.ifBlank { Prefs.DEFAULT_SERVER }) }
    var token by remember { mutableStateOf(savedToken) }
    var code by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(30)
        shown = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        palette.bg,
                        palette.bg,
                        palette.bgDeep,
                    ),
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.10f), Color.Transparent),
                        radius = 900f,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(420)) + slideInVertically(tween(480)) { it / 6 },
            ) {
                Column {
                    Image(
                        painter = painterResource(R.drawable.loom_logo),
                        contentDescription = "Loom",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Loom",
                            color = palette.text,
                            fontFamily = InstrumentSerif,
                            fontSize = 56.sp,
                            letterSpacing = (-1.2).sp,
                        )
                        Box(
                            Modifier
                                .padding(top = 12.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                    }
                    Text(
                        "NATIVE · ANY MODEL",
                        color = palette.muted2,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 2.2.sp,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.height(34.dp))
                    Text(
                        "Connect to your\nLoom server",
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        letterSpacing = (-0.7).sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Your models, keys, context and skills stay on your own machine. Start the Rust server, then pair this phone once.",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                    )
                    Spacer(Modifier.height(26.dp))
                }
            }

            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(420, delayMillis = 120)) + slideInVertically(tween(480, delayMillis = 120)) { it / 8 },
            ) {
                Column {
                    if (error != null || localError != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.danger.copy(alpha = 0.10f))
                                .border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = palette.danger, modifier = Modifier.size(17.dp))
                            Text(
                                localError ?: error.orEmpty(),
                                color = palette.textSoft,
                                fontFamily = Inter,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    FieldLabel("Server URL", Icons.Rounded.Link)
                    LoomTextField(
                        value = server,
                        onValueChange = { server = it },
                        placeholder = Prefs.DEFAULT_SERVER,
                        keyboardType = KeyboardType.Uri,
                    )
                    Text(
                        "Android over USB: run adb reverse tcp:8787 tcp:8787, then use 127.0.0.1. On Wi-Fi use the LAN address printed by the server.",
                        color = palette.muted2,
                        fontFamily = Inter,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                    )
                    Spacer(Modifier.height(16.dp))

                    FieldLabel("Access token (optional on loopback)", Icons.Rounded.Key)
                    LoomTextField(
                        value = token,
                        onValueChange = { token = it },
                        placeholder = "Paste token if the server is on Wi-Fi",
                        keyboardType = KeyboardType.Text,
                    )
                    Spacer(Modifier.height(18.dp))

                    LoomButton(
                        label = if (connecting) "Connecting…" else "Connect",
                        onClick = {
                            localError = null
                            if (server.isBlank()) {
                                localError = "Enter the URL of your Loom server."
                            } else {
                                onConnect(server.trim(), token.trim(), null)
                            }
                        },
                        enabled = !connecting,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.ArrowForward,
                    )

                    Spacer(Modifier.height(24.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f).height(1.dp).background(palette.borderSoft))
                        Text("OR PAIR THIS DEVICE", color = palette.muted2, fontFamily = Inter, fontSize = 9.5.sp, letterSpacing = 1.3.sp)
                        Box(Modifier.weight(1f).height(1.dp).background(palette.borderSoft))
                    }
                    Spacer(Modifier.height(20.dp))

                    FieldLabel("Pair code", Icons.Rounded.PhoneAndroid)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            LoomTextField(
                                value = code,
                                onValueChange = { code = it.filter(Char::isDigit).take(6) },
                                placeholder = "6-digit code",
                                keyboardType = KeyboardType.Number,
                            )
                        }
                        LoomButton(
                            label = "Pair",
                            onClick = {
                                localError = null
                                when {
                                    server.isBlank() -> localError = "Enter the server URL first."
                                    code.length < 4 -> localError = "Enter the pairing code printed in the server terminal."
                                    else -> onConnect(server.trim(), token.trim(), code.trim())
                                }
                            },
                            enabled = !connecting,
                            primary = false,
                        )
                    }
                    Text(
                        "Printed in the terminal when the Rust server starts. Loopback requests are trusted automatically.",
                        color = palette.muted2,
                        fontFamily = Inter,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(top = 6.dp, start = 2.dp),
                    )

                    if (connecting) {
                        Row(
                            modifier = Modifier.padding(top = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = palette.accent,
                            )
                            Text("Reaching your server…", color = palette.muted, fontFamily = Inter, fontSize = 12.sp)
                        }
                    }

                    Spacer(Modifier.height(34.dp))
                    Text(
                        "Provider keys are encrypted at rest by the server and never exposed to this app. This client speaks HTTP directly to the Rust core — no WebView.",
                        color = palette.muted2,
                        fontFamily = Inter,
                        fontSize = 10.5.sp,
                        lineHeight = 16.sp,
                    )
                    if (needsPair) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "This server is on Wi-Fi and needs a token. Use the pair code above.",
                            color = palette.accent,
                            fontFamily = Inter,
                            fontSize = 10.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FieldLabel(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val palette = LocalLoomPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(bottom = 7.dp, start = 2.dp),
    ) {
        Icon(icon, null, tint = palette.muted, modifier = Modifier.size(12.dp))
        Text(
            text,
            color = palette.muted,
            fontFamily = Inter,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
        )
    }
}
