package com.cookbookanything.app.feature.recipedetail

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cookbookanything.app.R
import com.cookbookanything.app.ui.components.AppIconButton
import com.cookbookanything.core.domain.video.VideoPlayer
import com.cookbookanything.core.domain.video.playsUpright
import com.cookbookanything.core.domain.video.videoPlayer

/**
 * The recipe's video over the whole screen: the embed player of YouTube, Vimeo, Instagram, TikTok or
 * Facebook, a video file in the browser engine's own player, or any other web page as it is.
 * [link] is a saved video link, so it is already an http(s) address. An Instagram post plays as its
 * video file alone when [videoFile] finds a fresh address for it, and in Instagram's player otherwise.
 * The player's own full-screen button hides everything but the video and turns the screen on its side,
 * unless the video is an upright one; the button again, or back, returns to how it was.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun VideoPlayerDialog(link: String, videoFile: suspend (String) -> String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var file by remember(link) { mutableStateOf<String?>(null) }
    var ready by remember(link) { mutableStateOf(false) }
    val activity = LocalActivity.current
    val orientation = remember { activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    // What the page shows full screen, and how to tell the page that it was closed.
    var fullScreen by remember(link) { mutableStateOf<Pair<View, WebChromeClient.CustomViewCallback>?>(null) }
    LaunchedEffect(link) {
        file = videoFile(link)
        ready = true
    }
    // Back leaves full screen first, and closes the video only after that.
    val back = {
        val shown = fullScreen
        if (shown == null) onDismiss() else {
            shown.second.onCustomViewHidden()
            fullScreen = null
        }
    }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color.Black, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.safeDrawingPadding()) {
                Row(modifier = Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIconButton(R.drawable.ic_close, stringResource(R.string.close), onClick = onDismiss, label = stringResource(R.string.close))
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        // The site's own app (YouTube, Instagram) when it is installed.
                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) } },
                        colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                    ) {
                        Text(stringResource(R.string.video_open))
                    }
                }
                if (!ready) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                } else AndroidView(
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            // Without this the view gets wrap-content params, and the browser engine then lays pages out
                            // in a window zero pixels tall: the player (height: 100%) shrinks to nothing and never shows.
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            setBackgroundColor(android.graphics.Color.BLACK)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.allowFileAccess = false
                            // The engine only lets pages go full screen when both of these are overridden.
                            webChromeClient = object : WebChromeClient() {
                                override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                                    fullScreen = view to callback
                                    // A video on the page itself (a file) says its own shape; a player inside a frame cannot be asked, so its link decides.
                                    evaluateJavascript("(function(){var v=document.querySelector('video');return v&&v.videoWidth?v.videoHeight>v.videoWidth:null})()") { tall ->
                                        val upright = if (tall == "null") playsUpright(link) else tall == "true"
                                        if (!upright && fullScreen != null) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    }
                                }

                                override fun onHideCustomView() {
                                    fullScreen = null
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                // Players try to jump into their apps (intent:, instagram://); only web pages load here.
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                    request.url.scheme != "http" && request.url.scheme != "https"
                            }
                            val embed = videoPlayer(link)
                            val player = file?.let { VideoPlayer(it, file = true) } ?: embed
                            // YouTube refuses embeds without a referrer, and asks apps to name themselves with their package as the address.
                            if (player != null) {
                                loadDataWithBaseURL("https://${viewContext.packageName}/", playerPage(player, fallback = embed?.url?.takeIf { file != null }), "text/html", "UTF-8", null)
                            } else {
                                loadUrl(link)
                            }
                        }
                    },
                    onRelease = WebView::destroy,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            fullScreen?.first?.let { video ->
                key(video) {
                    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
                    DisposableEffect(Unit) {
                        val bars = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
                        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        bars?.hide(WindowInsetsCompat.Type.systemBars())
                        onDispose {
                            bars?.show(WindowInsetsCompat.Type.systemBars())
                            activity?.requestedOrientation = orientation
                        }
                    }
                    AndroidView(factory = { video }, modifier = Modifier.fillMaxSize().background(Color.Black))
                }
            }
        }
    }
}

/** The page that shows [player]. A file that will not play (its signed address was refused) hands over to the page at [fallback]. */
private fun playerPage(player: VideoPlayer, fallback: String? = null): String {
    fun attribute(text: String) = text.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
    val src = attribute(player.url)
    val element = if (player.file) {
        val onError = fallback?.let { " onerror=\"location.replace('${attribute(it).replace("'", "%27")}')\"" }.orEmpty()
        """<video src="$src" controls autoplay playsinline$onError></video>"""
    } else {
        """<iframe src="$src" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen referrerpolicy="strict-origin-when-cross-origin"></iframe>"""
    }
    // Instagram's file server refuses a request that names another site as where it came from (seen: with a referrer
    // the file is a "format error", without one it plays). Embeds keep the referrer, YouTube asks for it.
    val referrer = if (player.file) """<meta name="referrer" content="no-referrer">""" else ""
    return """<!doctype html><html><head>$referrer<meta name="viewport" content="width=device-width, initial-scale=1">""" +
        """<style>html,body{height:100%;margin:0;background:#000}iframe,video{display:block;width:100%;height:100%;border:0}</style>""" +
        """</head><body>$element</body></html>"""
}
