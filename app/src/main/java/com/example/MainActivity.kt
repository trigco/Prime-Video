package com.example

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Ensure immersive mode
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            MyApplicationTheme {
                MainScreen()
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MainScreen() {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val urlToLoad = "https://www.primevideo.com"

    val prefs = context.getSharedPreferences("CookiePrefs", Context.MODE_PRIVATE)

    // WebView initialization
    val webView = remember(context) {
        CustomWebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            
            // Hardcode fixed Desktop User Agent
            settings.userAgentString = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/114.0.0.0 Safari/537.36"

            webViewClient = object : WebViewClient() {
                // Keep same container
                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                    view.loadUrl(url)
                    return true
                }
            }
            webChromeClient = WebChromeClient()
        }
    }

    // Auto Server Fetch Configuration on Startup
    LaunchedEffect(Unit) {
        val autoFetchUrl = prefs.getString("auto_fetch_url", "")
        if (!autoFetchUrl.isNullOrEmpty()) {
            scope.launch(Dispatchers.IO) {
                try {
                    val client = OkHttpClient()
                    val request = Request.Builder().url(autoFetchUrl).build()
                    val response = client.newCall(request).execute()
                    val cookieData = response.body?.string()
                    
                    withContext(Dispatchers.Main) {
                        if (response.isSuccessful && !cookieData.isNullOrBlank()) {
                            CookieManager.getInstance().setCookie("https://www.primevideo.com", cookieData)
                            CookieManager.getInstance().flush()
                            webView.loadUrl(urlToLoad)
                        } else {
                            // Fallback to local profile
                            val fallback = prefs.getString("slot_1", "")
                            if (!fallback.isNullOrBlank()) {
                                CookieManager.getInstance().setCookie("https://www.primevideo.com", fallback)
                                CookieManager.getInstance().flush()
                            }
                            webView.loadUrl(urlToLoad)
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        val fallback = prefs.getString("slot_1", "")
                        if (!fallback.isNullOrBlank()) {
                            CookieManager.getInstance().setCookie("https://www.primevideo.com", fallback)
                            CookieManager.getInstance().flush()
                        }
                        webView.loadUrl(urlToLoad)
                    }
                }
            }
        } else {
            // Load immediately if no fetch URL
            webView.loadUrl(urlToLoad)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )
        
        // Settings Button floating at bottom right (opacity 50%)
        IconButton(
            onClick = { showDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            )
        }
    }

    if (showDialog) {
        CookieSettingsDialog(
            onDismiss = { showDialog = false },
            prefs = prefs,
            onReload = {
                webView.loadUrl(urlToLoad)
            }
        )
    }
}

@Composable
fun CookieSettingsDialog(onDismiss: () -> Unit, prefs: android.content.SharedPreferences, onReload: () -> Unit) {
    var manualCookie by remember { mutableStateOf(prefs.getString("slot_1", "") ?: "") }
    var fetchUrl by remember { mutableStateOf(prefs.getString("auto_fetch_url", "") ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Session Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fetchUrl,
                    onValueChange = { fetchUrl = it },
                    label = { Text("Auto Fetch URL (GitHub Raw)") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                Button(onClick = {
                    prefs.edit().putString("auto_fetch_url", fetchUrl).apply()
                }) {
                    Text("Save Fetch URL")
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                
                OutlinedTextField(
                    value = manualCookie,
                    onValueChange = { manualCookie = it },
                    label = { Text("Manual Session Cookie") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { 
                        prefs.edit().putString("slot_1", manualCookie).apply() 
                        CookieManager.getInstance().setCookie("https://www.primevideo.com", manualCookie)
                        CookieManager.getInstance().flush()
                    }) {
                        Text("Save Slot 1")
                    }
                    Button(onClick = { 
                        prefs.edit().putString("slot_2", manualCookie).apply() 
                        CookieManager.getInstance().setCookie("https://www.primevideo.com", manualCookie)
                        CookieManager.getInstance().flush()
                    }) {
                        Text("Save Slot 2")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onReload()
                onDismiss()
            }) {
                Text("Reload WebView")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

class CustomWebView(context: Context) : WebView(context) {
    private var volumeAccumulator = 0f
    
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onScroll(
            e1: MotionEvent?, e2: MotionEvent,
            distanceX: Float, distanceY: Float
        ): Boolean {
            if (e1 == null) return false
            val webViewWidth = width.toFloat()
            val webViewHeight = height.toFloat()
            val startX = e1.x
            
            val percentDelta = distanceY / webViewHeight
            
            if (startX < webViewWidth / 2) {
                adjustBrightness(context, percentDelta)
            } else {
                adjustVolume(context, percentDelta)
            }
            return true
        }
    })
    
    private fun adjustVolume(context: Context, percentDelta: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val step = maxVol * percentDelta * 2.0f
        volumeAccumulator += step
        if (Math.abs(volumeAccumulator) >= 1f) {
            val stepsToApply = volumeAccumulator.toInt()
            val currentVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val newVol = (currentVol + stepsToApply).coerceIn(0, maxVol)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
            volumeAccumulator -= stepsToApply
        }
    }

    private fun adjustBrightness(context: Context, percentDelta: Float) {
        if (context is Activity) {
            val appWindow = context.window
            val lp = appWindow.attributes
            var current = lp.screenBrightness
            if (current < 0f) current = 0.5f // Assume middle if unknown
            current += (percentDelta * 2.0f)
            lp.screenBrightness = current.coerceIn(0.01f, 1.0f)
            appWindow.attributes = lp
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return super.onTouchEvent(event)
    }
}
