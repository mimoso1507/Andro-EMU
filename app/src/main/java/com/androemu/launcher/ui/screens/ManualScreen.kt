package com.androemu.launcher.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavHostController
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.ui.OnInputAction
import com.androemu.launcher.ui.theme.LocalLook

/**
 * Manual completo de Andro-EMU, incluido dentro de la APK (funciona sin internet).
 * Cruceta: moverse por enlaces y desplazar · A: abrir enlace · L1/R1: página arriba/abajo ·
 * Y: volver al índice · B: atrás (o salir del manual).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ManualScreen(nav: NavHostController) {
    val dark = LocalLook.current.palette.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    var web by remember { mutableStateOf<WebView?>(null) }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else nav.popBackStack()
    }
    OnInputAction { a ->
        val w = web ?: return@OnInputAction
        when (a) {
            InputAction.PAGE_DOWN -> w.pageDown(false)
            InputAction.PAGE_UP -> w.pageUp(false)
            InputAction.LETTER_DOWN -> w.pageDown(true)
            InputAction.LETTER_UP -> w.pageUp(true)
            InputAction.FAVORITE, InputAction.MENU -> w.evaluateJavascript("location.hash='inicio';scrollTo(0,0)", null)
            else -> Unit
        }
    }

    Box(Modifier.fillMaxSize().background(LocalLook.current.palette.background)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.textZoom = 115
                    isFocusable = true
                    isFocusableInTouchMode = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url
                            if (url.scheme == "file") return false
                            // Enlaces de internet (descargas, DAT, claves): se abren en el navegador.
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            return true
                        }
                        override fun onPageFinished(view: WebView, url: String?) {
                            view.evaluateJavascript(
                                "try{document.documentElement.setAttribute('data-theme','${if (dark) "dark" else "light"}')}catch(e){}", null,
                            )
                        }
                    }
                    loadUrl("file:///android_asset/manual.html")
                    web = this
                }
            },
        )
    }
    LaunchedEffect(web) { web?.requestFocus() }
}
