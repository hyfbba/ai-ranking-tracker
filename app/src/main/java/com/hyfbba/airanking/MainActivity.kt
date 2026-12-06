package com.hyfbba.airanking

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.hyfbba.airanking.ui.AppViewModel
import com.hyfbba.airanking.ui.AppViewModelFactory
import com.hyfbba.airanking.ui.navigation.AppRoot
import com.hyfbba.airanking.ui.theme.AiRankingTheme

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* 用户拒绝也不影响主功能；通知只在设置开启时才发 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val app = applicationContext as AiRankingApp
        val viewModel: AppViewModel by viewModels { AppViewModelFactory(app) }
        setContent {
            AiRankingTheme(viewModel = viewModel) {
                AppRoot(viewModel = viewModel)
            }
        }
    }
}
