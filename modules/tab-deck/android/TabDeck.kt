package exact.local.tab_deck

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import exact.android.ExactModule
import exact.android.ExactModuleContext
import exact.android.ExactNativeEvents
import exact.android.ExactNativeFactory
import exact.android.ExactNativeInstance
import org.json.JSONArray

fun exactModule(context: ExactModuleContext): ExactModule = object : ExactModule(context) {
    override val views = mapOf(
        "tab-deck" to ExactNativeFactory { module, props, events -> TabDeck(module, props, events) },
    )
}

private class DeckEntry(val webView: WebView, var loadedUrl: String = "")

private class TabDeck(
    private val module: ExactModule,
    props: Map<String, String>,
    events: ExactNativeEvents,
) : ExactNativeInstance(events) {

    private val entries = LinkedHashMap<String, DeckEntry>()
    private var lastNavSerial: String? = null
    private var currentActiveId: String = ""

    override val view = FrameLayout(module.androidContext).apply {
        setBackgroundColor(Color.WHITE)
    }

    init {
        CookieManager.getInstance().setAcceptCookie(true)
        setProps(props)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val wv = WebView(module.androidContext).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.setSupportMultipleWindows(false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val scheme = request?.url?.scheme?.lowercase() ?: return true
                    return scheme != "https" && scheme != "http"
                }
            }
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        return wv
    }

    override fun setProps(props: Map<String, String>) {
        val covered = props["covered"] == "1"
        view.visibility = if (covered) View.INVISIBLE else View.VISIBLE

        val rawJson = props["sitesJson"] ?: "[]"
        val activeId = props["activeId"] ?: ""
        val navSerial = props["navSerial"] ?: "0"
        val navAction = props["navAction"] ?: "none"

        val parsed = mutableListOf<Triple<String, String, String>>()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val name = obj.optString("name", "")
                val url = obj.optString("url", "")
                if (id.isNotEmpty() && url.isNotEmpty()) {
                    parsed.add(Triple(id, name, url))
                }
            }
        } catch (_: Exception) {
            // Keep current entries on transient invalid JSON
        }

        val validIds = parsed.map { it.first }.toSet()
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val item = iterator.next()
            if (item.key !in validIds) {
                teardownEntry(item.value)
                iterator.remove()
            }
        }

        for ((id, _, url) in parsed) {
            val entry = entries.getOrPut(id) {
                val wv = createWebView()
                view.addView(wv)
                DeckEntry(wv)
            }
            if (entry.loadedUrl != url) {
                entry.loadedUrl = url
                entry.webView.loadUrl(url)
            }
            val isActive = !covered && (id == activeId)
            entry.webView.visibility = if (isActive) View.VISIBLE else View.INVISIBLE
            if (id == activeId) {
                entry.webView.bringToFront()
            }
        }

        currentActiveId = activeId

        val previousSerial = lastNavSerial
        if (previousSerial != null) {
            if (previousSerial != navSerial) {
                lastNavSerial = navSerial
                val activeEntry = entries[currentActiveId]
                if (activeEntry != null) {
                    if (navAction == "back" && activeEntry.webView.canGoBack()) {
                        activeEntry.webView.goBack()
                    } else if (navAction == "reload") {
                        activeEntry.webView.reload()
                    }
                }
            }
        } else {
            lastNavSerial = navSerial
        }
    }

    private fun teardownEntry(entry: DeckEntry) {
        entry.webView.stopLoading()
        entry.webView.webViewClient = WebViewClient()
        (entry.webView.parent as? ViewGroup)?.removeView(entry.webView)
        entry.webView.destroy()
    }

    override fun destroy() {
        for (entry in entries.values) {
            teardownEntry(entry)
        }
        entries.clear()
        CookieManager.getInstance().flush()
    }
}
