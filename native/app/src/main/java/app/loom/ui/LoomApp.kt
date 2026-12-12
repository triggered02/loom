package app.loom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.loom.ui.components.DrawerOverlay
import app.loom.ui.components.LoadingDots
import app.loom.ui.components.ModelSheet
import app.loom.ui.components.ToastHost
import app.loom.ui.screens.AppearanceScreen
import app.loom.ui.screens.ChatScreen
import app.loom.ui.screens.ConnectScreen
import app.loom.ui.screens.ContextScreen
import app.loom.ui.screens.ProviderFormScreen
import app.loom.ui.screens.ProvidersScreen
import app.loom.ui.screens.SearchScreen
import app.loom.ui.screens.SettingsHubScreen
import app.loom.ui.screens.SkillsScreen
import app.loom.ui.theme.InstrumentSerif
import app.loom.R
import app.loom.ui.theme.LocalLoomPalette
import app.loom.ui.theme.LoomTheme
import kotlinx.coroutines.delay

@Composable
fun LoomApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    LoomTheme(themeId = state.settings.theme, accentHex = state.settings.accent) {
        Box(Modifier.fillMaxSize()) {
            when (state.phase) {
                Phase.LOADING -> SplashScreen()
                Phase.CONNECT -> ConnectScreen(
                    connecting = state.connecting,
                    error = state.error,
                    needsPair = state.needsPair,
                    savedServer = vm.savedServer(),
                    savedToken = vm.savedToken(),
                    onConnect = { server, token, code -> vm.connect(server, token, code) },
                )
                Phase.READY -> AppShell(vm, state)
            }
            ToastHost(
                message = state.toast,
                error = state.toastError,
                onDismiss = { vm.dismissToast() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp, start = 20.dp, end = 20.dp),
            )
        }
    }
}

@Composable
private fun SplashScreen() {
    val palette = LocalLoomPalette.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(80)
        visible = true
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.loom_logo),
                contentDescription = "Loom",
                modifier = Modifier
                    .size(92.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(26.dp)),
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "Loom",
                color = palette.text.copy(alpha = if (visible) 1f else 0.6f),
                fontFamily = InstrumentSerif,
                fontSize = 54.sp,
                letterSpacing = (-1).sp,
            )
            Spacer(Modifier.height(16.dp))
            LoadingDots(color = palette.muted, dotSize = 5)
            Spacer(Modifier.height(10.dp))
            Text(
                "Loading your workspace",
                color = palette.muted,
                fontFamily = app.loom.ui.theme.Inter,
                fontSize = 11.5.sp,
            )
        }
    }
}

@Composable
private fun AppShell(vm: AppViewModel, state: UiState) {
    val palette = LocalLoomPalette.current
    BackHandler(
        enabled = state.drawerOpen || state.modelSheetOpen || state.screen != Screen.Chat,
    ) {
        vm.back()
    }

    Box(Modifier.fillMaxSize().background(palette.bg)) {
        AnimatedContent(
            targetState = state.screen,
            transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(140))
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Chat -> ChatScreen(vm, state)
                Screen.Settings -> SettingsHubScreen(vm, state)
                Screen.Providers -> ProvidersScreen(vm, state)
                is Screen.ProviderForm -> ProviderFormScreen(vm, state, screen.providerId)
                Screen.Appearance -> AppearanceScreen(vm, state)
                Screen.Skills -> SkillsScreen(vm, state)
                Screen.Context -> ContextScreen(vm, state)
                Screen.Search -> SearchScreen(vm, state)
            }
        }

        DrawerOverlay(
            open = state.drawerOpen,
            conversations = state.conversations,
            activeId = state.conversation?.id,
            onClose = { vm.setDrawer(false) },
            onOpenConversation = { vm.openConversation(it) },
            onNewChat = { vm.newChat() },
            onNavigate = { vm.navigate(it) },
        )

        if (state.modelSheetOpen) {
            val conversation = state.conversation
            ModelSheet(
                providers = state.providers,
                currentProviderId = conversation?.providerId ?: state.selectedProviderId,
                currentModel = conversation?.model?.ifBlank { state.selectedModel } ?: state.selectedModel,
                onDismiss = { vm.closeModelSheet() },
                onSelect = { providerId, model -> vm.selectModel(providerId, model) },
                onManage = {
                    vm.closeModelSheet()
                    vm.navigate(Screen.Providers)
                },
            )
        }
    }
}
