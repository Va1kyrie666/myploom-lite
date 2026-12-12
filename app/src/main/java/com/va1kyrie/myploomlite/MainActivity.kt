package com.va1kyrie.myploomlite

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.va1kyrie.myploomlite.core.AppCore
import com.va1kyrie.myploomlite.notify.PloomNotifier
import com.va1kyrie.myploomlite.ui.PloomApp
import com.va1kyrie.myploomlite.ui.theme.PloomTheme
import com.va1kyrie.myploomlite.widget.PloomWidget

class MainActivity : ComponentActivity() {

    private val notifPerm = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* 拒绝也不影响主流程 */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        AppCore.init(this)
        PloomNotifier.ensureChannels(this)
        PloomWidget.refreshAll(this)

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            PloomTheme {
                PloomApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppCore.persist()
        AppCore.reconnectIfNeeded { PloomWidget.refreshAll(this) }
        PloomWidget.refreshAll(this)
    }
}
