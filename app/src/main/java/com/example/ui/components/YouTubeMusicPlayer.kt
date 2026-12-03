package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.AshGrey
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.viewmodel.AuraMusicViewModel

class YouTubeBridge(
    private val onTrackChanged: (title: String, artist: String, isPlaying: Boolean) -> Unit
) {
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    @JavascriptInterface
    fun notifyTrack(title: String, artist: String, isPlaying: Boolean) {
        mainHandler.post {
            onTrackChanged(title, artist, isPlaying)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicPlayer(
    viewModel: AuraMusicViewModel,
    modifier: Modifier = Modifier
) {
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var searchInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isAccountSignedIn by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        // Top Toolbar: Google Sign-in status, URL, navigation buttons
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceCardElevated,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF0000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SmartDisplay,
                                contentDescription = "YouTube",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "YOUTUBE MUSIC",
                                color = PlatinumWhite,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = if (isAccountSignedIn) "Signed in • YouTube Premium Ad-Free" else "Standard YouTube • Background Enabled",
                                color = if (isAccountSignedIn) EmeraldMint else AshGrey,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Google Sign-In / Account Action Button
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isAccountSignedIn) EmeraldMint.copy(alpha = 0.15f) else CyanGlow.copy(alpha = 0.15f))
                            .border(1.dp, if (isAccountSignedIn) EmeraldMint else CyanGlow, RoundedCornerShape(16.dp))
                            .clickable {
                                if (!isAccountSignedIn) {
                                    webViewInstance?.loadUrl("https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com")
                                } else {
                                    webViewInstance?.loadUrl("https://music.youtube.com")
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("google_signin_button")
                        ) {
                            Icon(
                                imageVector = if (isAccountSignedIn) Icons.Default.CheckCircle else Icons.Default.AccountCircle,
                                contentDescription = "Google Account",
                                tint = if (isAccountSignedIn) EmeraldMint else CyanGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isAccountSignedIn) "PREMIUM ACTIVE" else "SIGN IN (PREMIUM)",
                                color = if (isAccountSignedIn) EmeraldMint else CyanGlow,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Navigation & Mode Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                            .clickable { webViewInstance?.loadUrl("https://music.youtube.com") }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("YT Music", color = PlatinumWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                            .clickable { webViewInstance?.loadUrl("https://m.youtube.com") }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("YT Mobile", color = PlatinumWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(EmeraldMint.copy(alpha = 0.12f))
                            .border(1.dp, EmeraldMint.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("🛡️ Ad-Blocker ON", color = EmeraldMint, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(CyanGlow.copy(alpha = 0.12f))
                            .border(1.dp, CyanGlow.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("⚡ Background ON", color = CyanGlow, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search & Navigation Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            webViewInstance?.let { if (it.canGoBack()) it.goBack() }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = PlatinumWhite, modifier = Modifier.size(18.dp))
                    }

                    IconButton(
                        onClick = {
                            webViewInstance?.let { if (it.canGoForward()) it.goForward() }
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.ArrowForward, contentDescription = "Forward", tint = PlatinumWhite, modifier = Modifier.size(18.dp))
                    }

                    OutlinedTextField(
                        value = searchInput,
                        onValueChange = { searchInput = it },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("yt_search_field"),
                        placeholder = { Text("Search songs, artists, mixes...", color = AshGrey, fontSize = 12.sp) },
                        trailingIcon = {
                            IconButton(onClick = {
                                if (searchInput.isNotBlank()) {
                                    val query = java.net.URLEncoder.encode(searchInput, "UTF-8")
                                    val currentUrl = webViewInstance?.url ?: ""
                                    val searchUrl = if (currentUrl.contains("music.youtube")) {
                                        "https://music.youtube.com/search?q=$query"
                                    } else {
                                        "https://m.youtube.com/results?search_query=$query"
                                    }
                                    webViewInstance?.loadUrl(searchUrl)
                                }
                            }) {
                                Icon(Icons.Default.Search, contentDescription = "Search", tint = CyanGlow, modifier = Modifier.size(18.dp))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanGlow,
                            unfocusedBorderColor = SurfaceBorder,
                            focusedContainerColor = SurfaceCard,
                            unfocusedContainerColor = SurfaceCard,
                            focusedTextColor = PlatinumWhite,
                            unfocusedTextColor = PlatinumWhite
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { webViewInstance?.reload() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = AshGrey, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Loading bar
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = CyanGlow,
                trackColor = SurfaceBorder
            )
        }

        // Embedded YouTube Player WebView
        var webViewKey by remember { mutableStateOf(0) }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            androidx.compose.runtime.key(webViewKey) {
                AndroidView(
                    factory = { context ->
                        val wv = viewModel.getOrCreateYouTubeWebView(context)
                        (wv.parent as? ViewGroup)?.removeView(wv)
                        webViewInstance = wv

                        wv.webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                isLoading = true
                                super.onPageStarted(view, url, favicon)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                                val hasAuthCookie = cookies != null && (cookies.contains("SAPISID") || cookies.contains("SID") || cookies.contains("HSID"))
                                isAccountSignedIn = hasAuthCookie
                                injectMetadataObserver(view)
                                super.onPageFinished(view, url)
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return false
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: android.webkit.RenderProcessGoneDetail?
                            ): Boolean {
                                // Recover gracefully from GPU/rendernode renderer crashes without crashing the app
                                viewModel.resetYouTubeWebView()
                                webViewInstance = null
                                webViewKey += 1
                                return true
                            }
                        }

                        wv.webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                isLoading = newProgress < 100
                                if (newProgress > 50) {
                                    injectMetadataObserver(view)
                                }
                            }
                        }

                        val cookies = runCatching { CookieManager.getInstance().getCookie(wv.url) }.getOrNull()
                        val hasAuthCookie = cookies != null && (cookies.contains("SAPISID") || cookies.contains("SID") || cookies.contains("HSID"))
                        isAccountSignedIn = hasAuthCookie

                        injectMetadataObserver(wv)
                        wv
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Chetak Sync Banner below YouTube player
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = SurfaceCardElevated
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "CHETAK SYNC: Tracks playing here reflect on scooter dashboard",
                        color = AshGrey,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

fun injectMetadataObserver(webView: WebView?) {
    val js = """
        (function() {
            // 0. Auto ad skipper & blocker
            function autoSkipAds() {
                try {
                    var skipButtons = document.querySelectorAll('.ytp-ad-skip-button, .ytp-ad-skip-button-modern, .videoAdUiSkipButton, .ytp-ad-overlay-close-button');
                    for (var i = 0; i < skipButtons.length; i++) {
                        skipButtons[i].click();
                    }
                    var ad = document.querySelector('.ad-showing video, .ad-interrupting video');
                    if (ad) {
                        ad.muted = true;
                        ad.playbackRate = 16.0;
                        if (!isNaN(ad.duration)) {
                            ad.currentTime = ad.duration - 0.1;
                        }
                    }
                    var dismissBtn = document.querySelector('ytmusic-you-there-renderer paper-button, ytd-popup-container #dismiss-button');
                    if (dismissBtn) dismissBtn.click();
                } catch(e) {}
            }
            if (!window.__auraAdInterval) {
                window.__auraAdInterval = setInterval(autoSkipAds, 400);
            }
            autoSkipAds();

            // 1. Prevent YouTube from pausing when page is hidden or window blurs
            try {
                Object.defineProperty(document, 'hidden', { get: function() { return false; }, configurable: true });
                Object.defineProperty(document, 'visibilityState', { get: function() { return 'visible'; }, configurable: true });
                Object.defineProperty(document, 'webkitHidden', { get: function() { return false; }, configurable: true });
                ['visibilitychange', 'webkitvisibilitychange', 'blur', 'pagehide'].forEach(function(evt) {
                    window.addEventListener(evt, function(e) { e.stopImmediatePropagation(); }, true);
                });
            } catch(e) {}

            // 2. Intercept video pause calls so background switching doesn't halt playback
            if (!window.__auraPauseHooked) {
                window.__auraPauseHooked = true;
                window.__auraUserPaused = false;
                var origPause = HTMLMediaElement.prototype.pause;
                HTMLMediaElement.prototype.pause = function() {
                    if (window.__auraUserPaused) {
                        return origPause.apply(this, arguments);
                    }
                    return; // Ignore YouTube background auto-pause
                };
            }

            // 3. Monitor track metadata & playback state
            function checkTrack() {
                try {
                    var v = document.querySelector('video');
                    var isPlaying = v ? (!v.paused && !v.ended && v.currentTime > 0) : false;

                    var title = '';
                    var artist = 'YouTube Music';

                    // YouTube Music selectors
                    var titleEl = document.querySelector('ytmusic-player-bar .title') || 
                                  document.querySelector('.title.style-scope.ytmusic-player-bar') ||
                                  document.querySelector('#layout ytmusic-player-bar .title') ||
                                  document.querySelector('.slim-video-information-title') ||
                                  document.querySelector('h1.title') ||
                                  document.querySelector('h2.title');
                                  
                    var artistEl = document.querySelector('ytmusic-player-bar .byline') ||
                                   document.querySelector('.byline.style-scope.ytmusic-player-bar') ||
                                   document.querySelector('#layout ytmusic-player-bar .byline') ||
                                   document.querySelector('.channel-name') ||
                                   document.querySelector('#owner-name') ||
                                   document.querySelector('.ytm-slim-owner-renderer-title');

                    if (titleEl && titleEl.textContent && titleEl.textContent.trim().length > 0) {
                        title = titleEl.textContent.trim();
                    }
                    if (artistEl && artistEl.textContent && artistEl.textContent.trim().length > 0) {
                        artist = artistEl.textContent.trim();
                    }

                    // Fallback to MediaSession metadata
                    if (!title && navigator.mediaSession && navigator.mediaSession.metadata) {
                        title = navigator.mediaSession.metadata.title || '';
                        artist = navigator.mediaSession.metadata.artist || artist;
                    }

                    // Fallback to document title
                    if (!title && document.title) {
                        var cleanTitle = document.title
                            .replace(/\s*-\s*YouTube\s*Music/i, '')
                            .replace(/\s*-\s*YouTube/i, '')
                            .trim();
                        if (cleanTitle && cleanTitle !== 'YouTube' && cleanTitle !== 'YouTube Music') {
                            title = cleanTitle;
                        }
                    }

                    if (!title && isPlaying) {
                        title = "YouTube Audio Stream";
                    }

                    if (title && window.AuraBridge) {
                        window.AuraBridge.notifyTrack(title, artist, isPlaying);
                    }
                } catch(e) {}
            }

            if (!window.__auraTrackInterval) {
                window.__auraTrackInterval = setInterval(checkTrack, 600);
            }
            checkTrack();
        })();
    """.trimIndent()
    webView?.evaluateJavascript(js, null)
}
