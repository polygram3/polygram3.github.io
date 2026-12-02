package com.safarsaathi.rides

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.safarsaathi.rides.m01.LanguageStore
import com.safarsaathi.rides.m01.M01App
import com.safarsaathi.rides.m01.M01ViewModel
import com.safarsaathi.rides.ui.theme.SafarSaathiTheme

class MainActivity : ComponentActivity() {
    private val model: M01ViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleExternalIntent(intent)
        setContent {
            SafarSaathiTheme {
                M01App(model)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    fun handleExternalIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val target = intent.dataString ?: return
        model.acceptProtectedLink(target)
        intent.data = null
    }
}
