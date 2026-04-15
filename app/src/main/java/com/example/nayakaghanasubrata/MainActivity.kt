package com.example.nayakaghanasubrata

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.nayakaghanasubrata.app.Nimons360NGSApp
import com.example.nayakaghanasubrata.app.AppViewModel
import com.example.nayakaghanasubrata.core.ui.theme.Nimons360NGSTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Nimons360NGSTheme {
                Nimons360NGSApp(viewModel = viewModel)
            }
        }
    }
}
