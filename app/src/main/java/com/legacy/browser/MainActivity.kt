package com.legacy.browser

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.SafeBrowsingResponse
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.graphics.Color
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var addressBar: EditText
    private lateinit var report: TextView
    private lateinit var redirectPath: EditText
    private lateinit var runAppletButton: Button
    private var appletFound = false
    private var cheerpJStarted = false

    companion object {
        private const val CHEERPJ_LOADER =
            "https://cjrtnc.leaningtech.com/5.1/loader.js"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        addressBar = EditText(this).apply {
            hint = "https://example.com"
            singleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setText("https://example.com")
        }

        val openButton = Button(this).apply { text = "Go" }
        val backButton = Button(this).apply { text = "Back" }
        val reloadButton = Button(this).apply { text = "Reload" }

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(addressBar, LinearLayout.LayoutParams(0, dp(48), 1f))
            addView(openButton)
        }

        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(backButton)
            addView(reloadButton)
            runAppletButton = Button(this@MainActivity).apply {
                text = "Run Java Applet"
                isEnabled = false
            }
            addView(runAppletButton)
        }

        report = TextView(this).apply {
            text = "Ready. Open a page, then scan for legacy applets."
            setPadding(dp(10), dp(8), dp(10), dp(8))
            textSize = 12f
        }

        redirectPath = EditText(this).apply {
            hint = "Optional same-site redirect path, e.g. /en/"
            singleLine = true
            textSize = 14f
        }
        val fallbackButton = Button(this).apply {
            text = "Apply JS redirect fallback"
        }

        webView = WebView(this)
        configureWebView()

        openButton.setOnClickListener { navigate(addressBar.text.toString()) }
        addressBar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                navigate(addressBar.text.toString())
                true
            } else false
        }
        backButton.setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }
        reloadButton.setOnClickListener { webView.reload() }
        runAppletButton.setOnClickListener { startCheerpJ() }
        fallbackButton.setOnClickListener { applySameOriginFallback() }

        root.addView(navRow)
        root.addView(actionRow)
        root.addView(report)
        root.addView(redirectPath)
        root.addView(fallbackButton)
        root.addView(
            webView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        setContentView(root)
        navigate("https://example.com")
    }

    private fun configureWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = false
            allowFileAccess = false
            allowContentAccess = false
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
        }

        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        webView.webChromeClient = WebChromeClient()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?, request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                val scheme = uri.scheme?.lowercase()
                return scheme != "https" && scheme != "http"
            }

            override fun onPageStarted(
                view: WebView?, url: String?, favicon: android.graphics.Bitmap?
            ) {
                appletFound = false
                cheerpJStarted = false
                runAppletButton.isEnabled = false
                report.text = "Loading: ${url.orEmpty()}"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                report.text = "Loaded: ${url.orEmpty()}\nScanning legacy elements..."
                inspectLegacyElements()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    report.text = "Page error: ${error?.description ?: "unknown"}"
                }
            }

            override fun onSafeBrowsingHit(
                view: WebView?,
                request: WebResourceRequest?,
                threatType: Int,
                callback: SafeBrowsingResponse
            ) {
                callback.backToSafety(true)
                report.text = "Blocked by Android Safe Browsing."
            }
        }
    }

    private fun inspectLegacyElements() {
        val js = """
            (() => {
              const nodes = [...document.querySelectorAll('applet, object, embed')];
              return JSON.stringify(nodes.map((n) => {
                const params = {};
                n.querySelectorAll('param').forEach(p => {
                  const k = p.getAttribute('name');
                  if (k) params[k] = p.getAttribute('value') || '';
                });
                const archive = n.getAttribute('archive') || '';
                const codebase = n.getAttribute('codebase') || '';
                return {
                  tag: n.tagName.toLowerCase(),
                  code: n.getAttribute('code') || '',
                  archive: archive,
                  archiveUrl: archive ? new URL(archive, document.baseURI).href : '',
                  codebase: codebase,
                  codebaseUrl: codebase ? new URL(codebase, document.baseURI).href : '',
                  width: n.getAttribute('width') || '',
                  height: n.getAttribute('height') || '',
                  params: params
                };
              }));
            })();
        """.trimIndent()

        webView.evaluateJavascript(js) { raw ->
            try {
                // WebView wraps a JavaScript string result in JSON quotes.
                // Decode that outer value first, then parse the inner JSON array.
                val outer = JSONTokener(raw).nextValue()
                val payload = outer as? String ?: raw
                val array = JSONArray(payload)
                appletFound = array.length() > 0
                runAppletButton.isEnabled = appletFound

                val details = buildString {
                    append("Legacy elements found: ${array.length()}")
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: JSONObject()
                        append("\n\nApplet #${i + 1}")
                        append("\nTag: ${item.optString("tag")}")
                        append("\nClass: ${item.optString("code")}")
                        append("\nArchive: ${item.optString("archiveUrl")}")
                        append("\nCodebase: ${item.optString("codebaseUrl")}")
                        append("\nSize: ${item.optString("width")} x ${item.optString("height")}")
                        append("\nParams: ${item.optJSONObject("params") ?: "{}"}")
                    }
                    append("\n\nRuntime: ")
                    append(if (appletFound) "Detected; not started" else "No applet detected")
                }
                report.text = details
            } catch (_: Exception) {
                appletFound = false
                runAppletButton.isEnabled = false
                report.text = "Page loaded, but legacy scan could not be parsed."
            }
        }
    }

    private fun startCheerpJ() {
        if (!appletFound) {
            report.text = "No applet element detected on this page."
            return
        }
        if (cheerpJStarted) {
            report.text = "CheerpJ startup was already requested for this page."
            return
        }

        // Explicit user action only. The page and its JARs remain remote.
        val js = """
            (() => {
              if (window.__legacyBrowserCheerpJLoading) return "already-loading";
              window.__legacyBrowserCheerpJLoading = true;
              const start = () => {
                if (typeof window.cheerpjInit !== "function") {
                  throw new Error("cheerpjInit is unavailable");
                }
                // Applets use Java 8; intentionally do not pass a newer version.
                return Promise.resolve(window.cheerpjInit());
              };
              if (typeof window.cheerpjInit === "function") {
                return start().then(() => "started").catch(e => "error: " + e.message);
              }
              const script = document.createElement("script");
              script.src = "$CHEERPJ_LOADER";
              script.onload = () => start().then(
                () => { window.__legacyBrowserCheerpJResult = "started"; },
                e => { window.__legacyBrowserCheerpJResult = "error: " + e.message; }
              );
              script.onerror = () => {
                window.__legacyBrowserCheerpJResult = "Could not load CheerpJ loader";
              };
              document.head.appendChild(script);
              return "loader-requested";
            })();
        """.trimIndent()

        cheerpJStarted = true
        report.text = report.text.toString() + "\n\nStarting CheerpJ 5.1..."
        webView.evaluateJavascript(js) { result ->
            report.text = report.text.toString() + "\nCheerpJ: $result"
        }
    }

    private fun applySameOriginFallback() {
        val path = redirectPath.text.toString().trim()
        if (path.isEmpty()) {
            report.text = report.text.toString() +
                "\nEnter a destination path first, for example /en/."
            return
        }

        val quotedPath = JSONObject.quote(path)
        val js = """
            (() => {
              try {
                const target = new URL($quotedPath, location.href);
                if (target.origin !== location.origin) {
                  return "Rejected: destination must stay on the same origin.";
                }
                if (target.href === location.href) {
                  return "Already at destination.";
                }
                location.assign(target.href);
                return "Navigating to same-origin destination.";
              } catch (e) {
                return "Invalid destination: " + e.message;
              }
            })();
        """.trimIndent()

        webView.evaluateJavascript(js) { result ->
            report.text = report.text.toString() + "\nFallback: $result"
        }
    }

    private fun navigate(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val url = when {
            input.startsWith("https://", true) ||
                input.startsWith("http://", true) -> input
            else -> "https://$input"
        }

        val parsed = Uri.parse(url)
        if (parsed.scheme != "https" && parsed.scheme != "http") {
            report.text = "Only HTTP and HTTPS URLs are allowed."
            return
        }

        addressBar.setText(url)
        webView.loadUrl(url)
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
