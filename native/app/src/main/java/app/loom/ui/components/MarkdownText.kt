package app.loom.ui.components

import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import app.loom.R
import app.loom.ui.theme.LocalLoomPalette
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.core.MarkwonTheme
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.linkify.LinkifyPlugin
import kotlinx.coroutines.delay

private val MATH = Regex("""(?<!\\)\$\$?[^$]+\$\$?""")

private fun containsMath(markdown: String): Boolean = MATH.containsMatchIn(markdown)

/**
 * Assistant Markdown rendered by Markwon inside an AndroidView. Parsing is coalesced while a
 * response streams so a fast token stream does not thrash the layout.
 */
@Composable
fun MarkdownText(
    markdown: String,
    fontSize: Float,
    modifier: Modifier = Modifier,
    streaming: Boolean = false,
) {
    val context = LocalContext.current
    val palette = LocalLoomPalette.current
    var rendered by remember { mutableStateOf(markdown) }

    if (!streaming && containsMath(markdown)) {
        MathWebView(markdown = markdown, fontSize = fontSize, modifier = modifier)
        return
    }

    LaunchedEffect(markdown, streaming) {
        if (streaming) delay(48)
        rendered = markdown
    }

    val markwon = remember(palette.isDark) {
        Markwon.builder(context)
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(TablePlugin.create(context))
            .usePlugin(LinkifyPlugin.create())
            .usePlugin(object : AbstractMarkwonPlugin() {
                override fun configureTheme(builder: MarkwonTheme.Builder) {
                    builder
                        .linkColor(palette.accent.toArgb())
                        .codeTextColor(palette.text.toArgb())
                        .codeBackgroundColor(palette.panel2.toArgb())
                        .codeBlockTextColor(palette.textSoft.toArgb())
                        .codeBlockBackgroundColor(palette.panel2.toArgb())
                        .blockQuoteColor(palette.accent.toArgb())
                        .thematicBreakColor(palette.border.toArgb())
                        .headingBreakHeight(0)
                }
            })
            .build()
    }

    val typeface = remember { ResourcesCompat.getFont(context, R.font.inter_regular) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextView(ctx).apply {
                setTextIsSelectable(true)
                includeFontPadding = false
                setPadding(0, 0, 0, 0)
                background = null
                movementMethod = LinkMovementMethod.getInstance()
                typeface?.let { setTypeface(it) }
            }
        },
        update = { view ->
            view.setTextColor(palette.text.toArgb())
            view.setLinkTextColor(palette.accent.toArgb())
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize)
            view.setLineSpacing(0f, 1.17f)
            view.typeface = typeface
            val text = rendered.ifBlank { " " }
            if (view.tag != text) {
                markwon.setMarkdown(view, text)
                view.tag = text
            }
        },
    )
}
