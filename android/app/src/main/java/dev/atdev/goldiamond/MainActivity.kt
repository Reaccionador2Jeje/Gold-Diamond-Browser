package dev.atdev.goldiamond

import android.app.DownloadManager
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private data class BrowserTab(
    val webView: WebView,
    var title: String = "New tab",
    var url: String = "about:blank"
)

class MainActivity : android.app.Activity() {
    private val background = Color.rgb(12, 14, 19)
    private val surface = Color.rgb(25, 30, 42)
    private val gold = Color.rgb(229, 184, 92)
    private val cyan = Color.rgb(117, 216, 232)
    private val foreground = Color.rgb(243, 245, 248)
    private val tabs = mutableListOf<BrowserTab>()
    private var activeIndex = -1
    private lateinit var address: EditText
    private lateinit var webContainer: FrameLayout
    private lateinit var tabCounter: Button
    private lateinit var progressText: TextView

    private val prefs by lazy { getSharedPreferences("gold_diamond_android", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = background
        window.navigationBarColor = surface
        buildInterface()
        if (tabs.isEmpty()) newTab()
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(this@MainActivity.background)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 8, 8, 4)
            setBackgroundColor(surface)
        }
        header.addView(action("‹") { currentWebView()?.goBack() })
        header.addView(action("›") { currentWebView()?.goForward() })
        header.addView(action("↻") { currentWebView()?.reload() })
        tabCounter = action("1") { showTabs() }
        header.addView(tabCounter)
        root.addView(header, LinearLayout.LayoutParams.MATCH_PARENT, dp(48))

        val addressRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 5, 8, 5)
            setBackgroundColor(surface)
        }
        address = EditText(this).apply {
            setSingleLine(true)
            hint = "Search or enter website"
            setTextColor(this@MainActivity.foreground)
            setHintTextColor(Color.LTGRAY)
            setBackgroundColor(Color.rgb(8, 10, 14))
            setPadding(14, 8, 14, 8)
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                    navigateFromAddress()
                    true
                } else false
            }
        }
        addressRow.addView(address, LinearLayout.LayoutParams(0, dp(46), 1f))
        addressRow.addView(action("GO") { navigateFromAddress() })
        addressRow.addView(action("★") { bookmarkCurrentPage() })
        root.addView(addressRow)

        progressText = TextView(this).apply {
            setTextColor(cyan)
            textSize = 10f
            setPadding(10, 1, 10, 1)
        }
        root.addView(progressText, LinearLayout.LayoutParams.MATCH_PARENT, dp(3))

        webContainer = FrameLayout(this)
        root.addView(webContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(4, 4, 4, 4)
            setBackgroundColor(surface)
        }
        footer.addView(action("Home") { currentWebView()?.loadUrl(HOME_URL) }, weightParams())
        footer.addView(action("Bookmarks") { showBookmarks() }, weightParams())
        footer.addView(action("History") { showHistory() }, weightParams())
        footer.addView(action("Downloads") { openDownloads() }, weightParams())
        root.addView(footer, LinearLayout.LayoutParams.MATCH_PARENT, dp(52))

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, windowInsets ->
            val bars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            windowInsets
        }
        ViewCompat.requestApplyInsets(root)
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContentView(root)
    }

    private fun action(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12f
            setTextColor(if (label == "GO" || label == "★") gold else this@MainActivity.foreground)
            setBackgroundColor(Color.TRANSPARENT)
            minWidth = dp(42)
            setPadding(5, 0, 5, 0)
            setOnClickListener { onClick() }
        }

    private fun weightParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun createWebView(): WebView = WebView(this).apply {
        setBackgroundColor(Color.WHITE)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadsImagesAutomatically = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.setSupportMultipleWindows(false)
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                return request.url.scheme !in listOf("http", "https", "about")
            }

            override fun onPageFinished(view: WebView, url: String) {
                val tab = tabs.firstOrNull { it.webView === view } ?: return
                tab.url = url
                tab.title = view.title?.takeIf { it.isNotBlank() } ?: url
                if (tabs.indexOf(tab) == activeIndex) address.setText(url)
                if (url.startsWith("http")) addHistory(tab.title, url)
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (tabs.getOrNull(activeIndex)?.webView === view) {
                    progressText.text = if (newProgress in 1..99) "━━━━━━━━━━━━━━━━" else ""
                }
            }
            override fun onReceivedTitle(view: WebView, title: String?) {
                tabs.firstOrNull { it.webView === view }?.title = title ?: "New tab"
            }
        }
        setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(url))
                    .setMimeType(mimeType)
                    .addRequestHeader("User-Agent", userAgent)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeFilename(contentDisposition, url))
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                Toast.makeText(this@MainActivity, "Download started", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this@MainActivity, "Could not start download", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun newTab(url: String = HOME_URL) {
        val web = createWebView()
        val tab = BrowserTab(web)
        tabs.add(tab)
        switchTab(tabs.lastIndex)
        web.loadUrl(url)
    }

    private fun switchTab(index: Int) {
        if (index !in tabs.indices) return
        currentWebView()?.let { webContainer.removeView(it) }
        activeIndex = index
        val web = tabs[index].webView
        if (web.parent is ViewGroup) (web.parent as ViewGroup).removeView(web)
        webContainer.addView(web, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        address.setText(if (tabs[index].url == "about:blank") "" else tabs[index].url)
        tabCounter.text = tabs.size.toString()
    }

    private fun closeTab(index: Int) {
        if (index !in tabs.indices) return
        val closing = tabs.removeAt(index)
        webContainer.removeView(closing.webView)
        closing.webView.stopLoading()
        closing.webView.destroy()
        if (tabs.isEmpty()) {
            activeIndex = -1
            newTab()
        } else switchTab((index - 1).coerceAtLeast(0).coerceAtMost(tabs.lastIndex))
        tabCounter.text = tabs.size.toString()
    }

    private fun showTabs() {
        val labels = tabs.mapIndexed { i, tab -> "${i + 1}. ${tab.title}" }.toMutableList()
        labels.add("＋  New tab")
        android.app.AlertDialog.Builder(this)
            .setTitle("Your tabs")
            .setItems(labels.toTypedArray()) { _, which ->
                if (which == tabs.size) newTab() else switchTab(which)
            }
            .setNegativeButton("Close current") { _, _ -> closeTab(activeIndex) }
            .show()
    }

    private fun currentWebView(): WebView? = tabs.getOrNull(activeIndex)?.webView

    private fun navigateFromAddress() {
        val input = address.text.toString().trim()
        if (input.isEmpty()) return
        val url = when {
            input.startsWith("https://") || input.startsWith("http://") -> input
            input.contains('.') && !input.contains(' ') -> "https://$input"
            else -> SEARCH_URL + URLEncoder.encode(input, "UTF-8")
        }
        currentWebView()?.loadUrl(url)
    }

    private fun bookmarkCurrentPage() {
        val web = currentWebView() ?: return
        val url = web.url ?: return
        if (!url.startsWith("http")) return
        val items = JSONArray(prefs.getString("bookmarks", "[]"))
        val item = JSONObject().put("title", web.title ?: url).put("url", url)
        val updated = JSONArray()
        for (i in 0 until items.length()) {
            val old = items.optJSONObject(i) ?: continue
            if (old.optString("url") != url) updated.put(old)
        }
        updated.put(item)
        prefs.edit().putString("bookmarks", updated.toString()).apply()
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    private fun addHistory(title: String, url: String) {
        val items = JSONArray(prefs.getString("history", "[]"))
        if (items.length() > 0 && items.optJSONObject(items.length() - 1)?.optString("url") == url) return
        val updated = JSONArray()
        updated.put(JSONObject().put("title", title).put("url", url).put("visitedAt", System.currentTimeMillis()))
        for (i in 0 until items.length()) if (i >= items.length() - 99) updated.put(items.getJSONObject(i))
        prefs.edit().putString("history", updated.toString()).apply()
    }

    private fun showBookmarks() = showSavedItems("bookmarks", "Bookmarks")
    private fun showHistory() = showSavedItems("history", "History")

    private fun showSavedItems(key: String, title: String) {
        val items = JSONArray(prefs.getString(key, "[]"))
        val labels = (0 until items.length()).map { i ->
            val item = items.optJSONObject(i) ?: JSONObject()
            "${item.optString("title", item.optString("url"))}\n${item.optString("url")}"
        }.toTypedArray()
        if (labels.isEmpty()) {
            Toast.makeText(this, "Nothing saved yet", Toast.LENGTH_SHORT).show()
            return
        }
        android.app.AlertDialog.Builder(this).setTitle(title).setItems(labels) { _, which ->
            currentWebView()?.loadUrl(items.getJSONObject(which).getString("url"))
        }.setNeutralButton("Clear") { _, _ -> prefs.edit().putString(key, "[]").apply() }.show()
    }

    private fun openDownloads() {
        val intent = android.content.Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
        try { startActivity(intent) } catch (_: Exception) {
            Toast.makeText(this, "Downloads are managed by Android", Toast.LENGTH_SHORT).show()
        }
    }

    private fun safeFilename(contentDisposition: String?, url: String): String {
        val fromHeader = contentDisposition?.substringAfter("filename=", "")?.trim('"', ' ', ';')
        val fallback = Uri.parse(url).lastPathSegment?.takeIf { it.isNotBlank() } ?: "download"
        return (fromHeader?.takeIf { it.isNotBlank() } ?: fallback).replace(Regex("[^A-Za-z0-9._-]"), "_")
    }

    override fun onBackPressed() {
        val web = currentWebView()
        if (web?.canGoBack() == true) web.goBack() else if (tabs.size > 1) closeTab(activeIndex) else super.onBackPressed()
    }

    override fun onDestroy() {
        tabs.forEach { it.webView.stopLoading(); it.webView.destroy() }
        tabs.clear()
        super.onDestroy()
    }

    companion object {
        private const val HOME_URL = "https://reaccionador2jeje.github.io/Gold-Diamond-Browser/"
        private const val SEARCH_URL = "https://www.google.com/search?q="
    }
}
