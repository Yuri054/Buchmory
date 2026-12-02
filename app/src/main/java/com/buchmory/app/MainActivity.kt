package com.buchmory.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.buchmory.app.ui.BuchmoryAppUi
import com.buchmory.app.ui.theme.BuchmoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BuchmoryTheme {
                BuchmoryAppUi()
            }
        }
    }
}
