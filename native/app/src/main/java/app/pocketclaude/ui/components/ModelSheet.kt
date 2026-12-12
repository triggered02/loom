package app.pocketclaude.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.pocketclaude.data.Provider
import app.pocketclaude.ui.theme.Inter
import app.pocketclaude.ui.theme.LocalPocketPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSheet(
    providers: List<Provider>,
    currentProviderId: String,
    currentModel: String,
    onDismiss: () -> Unit,
    onSelect: (String, String) -> Unit,
    onManage: () -> Unit,
) {
    val palette = LocalPocketPalette.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.panel,
        contentColor = palette.text,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(34.dp, 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(palette.border),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Choose a model",
                        color = palette.text,
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.3).sp,
                    )
                    Text(
                        "This chat will use the model you pick.",
                        color = palette.muted,
                        fontFamily = Inter,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.panel2)
                        .clickable { onManage() }
                        .padding(10.dp),
                ) {
                    Icon(Icons.Rounded.Settings, "Manage providers", tint = palette.textSoft, modifier = Modifier.size(18.dp))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .navigationBarsPadding(),
            ) {
                providers.forEach { provider ->
                    item(key = "provider-${provider.id}") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 15.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (provider.id == currentProviderId) palette.accent else palette.muted2),
                            )
                            Text(
                                provider.name,
                                color = palette.textSoft,
                                fontFamily = Inter,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                            )
                            Text(
                                provider.kind.label,
                                color = palette.muted2,
                                fontFamily = Inter,
                                fontSize = 10.5.sp,
                            )
                            Spacer(Modifier.weight(1f))
                            if (provider.hasKey) {
                                Icon(Icons.Rounded.Key, null, tint = palette.muted2, modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                    val models = provider.models.ifEmpty {
                        listOfNotNull(provider.defaultModel.takeIf { it.isNotBlank() })
                    }
                    if (models.isEmpty()) {
                        item(key = "empty-${provider.id}") {
                            Text(
                                "No models yet · add one in Providers",
                                color = palette.muted2,
                                fontFamily = Inter,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(start = 36.dp, end = 20.dp, top = 2.dp, bottom = 10.dp),
                            )
                        }
                    }
                    models.forEach { model ->
                        item(key = "model-${provider.id}-$model") {
                            val selected = provider.id == currentProviderId && model == currentModel
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 1.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.panel2 else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { onSelect(provider.id, model) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    model,
                                    color = if (selected) palette.text else palette.textSoft,
                                    fontFamily = Inter,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, "Selected", tint = palette.accent, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(18.dp)) }
            }
        }
    }
}
