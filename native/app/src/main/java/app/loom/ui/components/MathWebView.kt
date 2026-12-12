package app.loom.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.loom.ui.theme.LocalLoomPalette
import org.json.JSONObject

/**
 * KaTeX + marked renderer for assistant messages that contain math.
 *
 * The rest of Loom is native Compose. Math is the one place where a real TeX layout engine is
 * worth a contained WebView: it gives correct fractions, radicals, subscripts and chemistry
 * arrows instead of raw `$...$` text.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MathWebView(
    markdown: String,
    fontSize: Float,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLoomPalette.current
    var height by remember { mutableIntStateOf(0) }
    val main = remember { Handler(Looper.getMainLooper()) }

    val html = remember(palette.isDark, palette.text, palette.panel2, palette.border, fontSize) {
        buildHtml(
            dark = palette.isDark,
            text = palette.text.toArgb(),
            codeBg = palette.panel2.toArgb(),
            border = palette.border.toArgb(),
            fontSize = fontSize,
        )
    }

    AndroidView(
        modifier = modifier.height(if (height <= 0) 1.dp else height.dp),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowFileAccessFromFileURLs = true
                settings.allowUniversalAccessFromFileURLs = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.blockNetworkImage = false
                setBackgroundColor(Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                setLayerType(WebView.LAYER_TYPE_SOFTWARE, null)
                addJavascriptInterface(object {
                    @JavascriptInterface
                    fun setHeight(value: Int) {
                        main.post {
                            if (value > 0 && value != height) height = value + 2
                        }
                    }
                }, "LoomMath")
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        view.tag = markdown
                        view.evaluateJavascript(
                            "render(${JSONObject.quote(markdown)}, ${fontSize})",
                            null,
                        )
                    }
                }
                loadDataWithBaseURL(
                    "file:///android_asset/",
                    html,
                    "text/html",
                    "utf-8",
                    null,
                )
            }
        },
        update = { view ->
            if (view.tag != markdown) {
                view.tag = markdown
                view.evaluateJavascript(
                    "render(${JSONObject.quote(markdown)}, ${fontSize})",
                    null,
                )
            }
        },
    )
}

private fun buildHtml(
    dark: Boolean,
    text: Int,
    codeBg: Int,
    border: Int,
    fontSize: Float,
): String {
    val color = String.format("#%06X", 0xFFFFFF and text)
    val code = String.format("#%06X", 0xFFFFFF and codeBg)
    val line = String.format("#%06X", 0xFFFFFF and border)
    return """
<!doctype html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<link rel="stylesheet" href="katex/katex.min.css">
<style>
  :root { color-scheme: ${if (dark) "dark" else "light"}; }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0; background: transparent; overflow: hidden;
    color: $color;
    font-family: -apple-system, BlinkMacSystemFont, 'Inter', 'Segoe UI', sans-serif;
    font-size: ${fontSize}px;
    line-height: 1.58;
    -webkit-text-size-adjust: 100%;
  }
  body { overflow-wrap: anywhere; }
  #content > :first-child { margin-top: 0; }
  #content > :last-child { margin-bottom: 0; }
  p { margin: 0 0 0.9em; }
  h1, h2, h3, h4 { margin: 1.1em 0 0.45em; line-height: 1.25; font-weight: 650; letter-spacing: -0.02em; }
  h1 { font-size: 1.45em; } h2 { font-size: 1.24em; } h3 { font-size: 1.08em; }
  ul, ol { margin: 0 0 0.95em; padding-left: 1.3em; }
  li { margin: 0.28em 0; }
  strong { font-weight: 680; }
  a { color: inherit; text-decoration: underline; text-underline-offset: 2px; }
  blockquote { margin: 0.9em 0; padding-left: 0.95em; border-left: 2px solid $line; color: $color; opacity: 0.85; }
  code { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.84em; background: $code; border: 1px solid $line; border-radius: 5px; padding: 0.1em 0.32em; }
  pre { margin: 0.9em 0 1.1em; padding: 13px 15px; background: $code; border: 1px solid $line; border-radius: 12px; overflow-x: auto; line-height: 1.55; }
  pre code { background: none; border: 0; padding: 0; white-space: pre; }
  table { width: 100%; border-collapse: collapse; margin: 0.9em 0 1.1em; font-size: 0.88em; }
  th, td { border: 1px solid $line; padding: 6px 9px; text-align: left; }
  th { background: $code; font-weight: 640; }
  hr { border: 0; border-top: 1px solid $line; margin: 1.3em 0; }
  .katex-display { margin: 0.85em 0; overflow-x: auto; overflow-y: hidden; padding: 1px 0; }
  .katex { font-size: 1.03em; }
</style>
</head>
<body>
<div id="content"></div>
<script src="marked.min.js"></script>
<script src="purify.min.js"></script>
<script src="katex/katex.min.js"></script>
<script src="katex/contrib/auto-render.min.js"></script>
<script src="katex/contrib/mhchem.min.js"></script>
<script>
  function render(markdown, fs) {
    document.body.style.fontSize = fs + 'px';
    var raw = marked.parse(markdown, { gfm: true, breaks: false });
    var content = document.getElementById('content');
    content.innerHTML = DOMPurify.sanitize(raw);
    renderMathInElement(content, {
      delimiters: [
        { left: '$$', right: '$$', display: true },
        { left: '$', right: '$', display: false },
        { left: '\\\\(', right: '\\\\)', display: false },
        { left: '\\\\[', right: '\\\\]', display: true }
      ],
      throwOnError: false,
      ignoredTags: ['script', 'noscript', 'style', 'textarea', 'pre', 'code']
    });
    requestAnimationFrame(function () {
      LoomMath.setHeight(Math.ceil(document.body.scrollHeight));
    });
  }
</script>
</body>
</html>
""".trimIndent()
}
