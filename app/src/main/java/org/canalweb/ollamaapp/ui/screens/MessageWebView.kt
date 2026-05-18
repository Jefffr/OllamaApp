package org.canalweb.ollamaapp.ui.screens

import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewTreeObserver
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlin.math.abs
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.canalweb.ollamaapp.utils.HtmlRenderer

private const val MIN_HEIGHT_PX = 120

val LocalMessageHeightCache = staticCompositionLocalOf<MutableMap<String, Int>?> { null }

@Composable
fun MessageWebView(
    markdownContent: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    cacheKey: String? = null,
) {
    val cache = LocalMessageHeightCache.current
    val initialHeight = cacheKey?.let { cache?.get(it) } ?: MIN_HEIGHT_PX

    val density = LocalDensity.current
    var webViewHeightPx by remember(cacheKey) { mutableIntStateOf(initialHeight) }
    var isPageReady by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val html = remember(markdownContent) {
        HtmlRenderer.markdownToHtml(markdownContent)
    }
    val escapedHtml = remember(html) {
        HtmlRenderer.escapeForJs(html)
    }
    val themeJson = remember(isDarkTheme) {
        if (isDarkTheme) {
            """{"text-color":"#E6E1E5","code-bg":"#2B2930","code-text":"#D0BCFF","border-color":"#49454F","link-color":"#D0BCFF","quote-border":"#49454F","quote-text":"#938F99"}"""
        } else {
            """{"text-color":"#1C1B1F","code-bg":"#E8DEF8","code-text":"#1D192B","border-color":"#CAC4D0","link-color":"#6750A4","quote-border":"#CAC4D0","quote-text":"#79747E"}"""
        }
    }

    // Pause/resume WebView on lifecycle events to avoid RenderThread SIGSEGV when screen sleeps
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val heightDp = with(density) { webViewHeightPx.toDp() }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                isNestedScrollingEnabled = false

                val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
                var startX = 0f
                var startY = 0f
                var directionLocked = false
                setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.x
                            startY = event.y
                            directionLocked = false
                            v.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!directionLocked) {
                                val dx = abs(event.x - startX)
                                val dy = abs(event.y - startY)
                                if (dx > touchSlop || dy > touchSlop) {
                                    directionLocked = true
                                    val isHorizontal = dx > dy
                                    v.parent?.requestDisallowInterceptTouchEvent(isHorizontal)
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }

                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = true
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                    loadsImagesAutomatically = true
                }

                addJavascriptInterface(object {
                    @android.webkit.JavascriptInterface
                    fun onHeight(px: Int) {
                        Handler(Looper.getMainLooper()).post {
                            if (px > webViewHeightPx) {
                                webViewHeightPx = px
                            }
                        }
                    }
                    @android.webkit.JavascriptInterface
                    fun onFinalHeight(px: Int) {
                        Handler(Looper.getMainLooper()).post {
                            if (px > 0) {
                                webViewHeightPx = px
                                if (cacheKey != null && cache != null) {
                                    cache[cacheKey] = px
                                }
                            }
                        }
                    }
                }, "MessageHeightBridge")

                // Backup: measure content height after layout changes
                viewTreeObserver.addOnGlobalLayoutListener(
                    object : ViewTreeObserver.OnGlobalLayoutListener {
                        override fun onGlobalLayout() {
                            val h = measuredHeight
                            if (h > MIN_HEIGHT_PX && h > webViewHeightPx) {
                                webViewHeightPx = h
                            }
                        }
                    }
                )

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        isPageReady = true
                        webViewRef = view
                        view?.evaluateJavascript("setContent('$escapedHtml')", null)
                        view?.evaluateJavascript("setTheme($themeJson)", null)
                    }
                }

                webViewRef = this
                loadUrl("file:///android_asset/message_template.html")
            }
        },
        update = { webView ->
            if (isPageReady) {
                webView.evaluateJavascript("setContent('$escapedHtml')", null)
                webView.evaluateJavascript("setTheme($themeJson)", null)
            }
        },
        onRelease = { webView ->
            webViewRef = null
            webView.destroy()
        },
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp)
    )
}
