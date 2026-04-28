package com.forge.bridge.ui.webview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.forge.bridge.ui.theme.ForgeBridgeTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * WebAuthActivity - Embeds ChatGPT/Claude web app to capture session tokens.
 *
 * Flow:
 * 1. Opens provider login page in WebView
 * 2. User logs in normally
 * 3. On successful login (URL change to /c/ or /chat), extracts cookies
 * 4. Returns session token to caller
 *
 * Based on reverse engineering research [^180^] [^187^]:
 * - ChatGPT uses __Secure-next-auth.session-token cookie
 * - Session endpoint /api/auth/session returns JWT access token
 */
@AndroidEntryPoint
class WebAuthActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PROVIDER = "provider"
        const val EXTRA_URL = "url"
        const val RESULT_TOKEN = "token"
        const val RESULT_COOKIE = "cookie"
        const val RESULT_PROVIDER = "provider"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val provider = intent.getStringExtra(EXTRA_PROVIDER) ?: "chatgpt"
        val url = intent.getStringExtra(EXTRA_URL) ?: getDefaultUrl(provider)

        setContent {
            ForgeBridgeTheme(darkTheme = true) {
                var isLoading by remember { mutableStateOf(true) }
                var currentUrl by remember { mutableStateOf(url) }
                var statusText by remember { mutableStateOf("Loading $provider...") }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text("Connect $provider") },
                            navigationIcon = {
                                IconButton(onClick = { 
                                    setResult(Activity.RESULT_CANCELED)
                                    finish() 
                                }) {
                                    Icon(Icons.Default.ArrowBack, "Back")
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        )
                    }
                ) { padding ->
                    Column(modifier = Modifier.padding(padding)) {
                        if (isLoading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AndroidView(
                            factory = { context ->
                                WebView(context).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.databaseEnabled = true
                                    settings.userAgentString = "Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

                                    webChromeClient = WebChromeClient()

                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                            isLoading = true
                                            currentUrl = url ?: ""
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            isLoading = false
                                            currentUrl = url ?: ""
                                            statusText = "URL: ${url?.take(50) ?: "unknown"}"
                                            checkForSession(provider, url, view)
                                        }

                                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                            statusText = "Error loading page"
                                        }
                                    }

                                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    loadUrl(url)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    private fun getDefaultUrl(provider: String): String = when (provider) {
        "chatgpt" -> "https://chat.openai.com/auth/login"
        "claude" -> "https://claude.ai/login"
        "gemini" -> "https://accounts.google.com/signin"
        else -> "https://chat.openai.com"
    }

    private fun checkForSession(provider: String, url: String?, webView: WebView?) {
        webView ?: return

        // ChatGPT: look for conversation URLs (/c/...) or main chat page
        if (provider == "chatgpt" && (url?.contains("/c/") == true || url == "https://chat.openai.com/")) {
            extractAndReturn(provider)
        }

        // Claude: look for main app page
        if (provider == "claude" && url?.contains("claude.ai/chat") == true) {
            extractAndReturn(provider)
        }
    }

    private fun extractAndReturn(provider: String) {
        val cookieManager = CookieManager.getInstance()
        val cookies = cookieManager.getCookie("https://chat.openai.com") 
            ?: cookieManager.getCookie("https://claude.ai")
            ?: ""

        val token = when (provider) {
            "chatgpt" -> {
                cookies.split(";")
                    .map { it.trim() }
                    .find { it.startsWith("__Secure-next-auth.session-token=") }
                    ?.substringAfter("=")
            }
            "claude" -> {
                cookies.split(";")
                    .map { it.trim() }
                    .find { it.startsWith("sessionKey=") }
                    ?.substringAfter("=")
            }
            else -> null
        }

        if (!token.isNullOrBlank()) {
            val resultIntent = Intent().apply {
                putExtra(RESULT_PROVIDER, provider)
                putExtra(RESULT_TOKEN, token)
                putExtra(RESULT_COOKIE, cookies)
            }
            setResult(Activity.RESULT_OK, resultIntent)
            finish()
        }
    }
}
