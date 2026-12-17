package com.example.contactwidget.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.contactwidget.widget.WidgetRefresher
import kotlinx.coroutines.launch

class RefreshActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            WidgetRefresher.refreshAll(this@RefreshActivity)
            finish()
        }
    }
}
