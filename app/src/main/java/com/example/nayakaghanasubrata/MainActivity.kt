package com.example.nayakaghanasubrata

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.nayakaghanasubrata.app.AppViewModel
import com.example.nayakaghanasubrata.app.Nimons360NGSApp
import com.example.nayakaghanasubrata.core.ui.theme.Nimons360NGSTheme
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyViewModel

class MainActivity : AppCompatActivity() {

    private val appViewModel: AppViewModel by viewModels()
    private val familyViewModel: FamilyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Nimons360NGSTheme {
                Nimons360NGSApp(
                    appViewModel = appViewModel,
                    familyViewModel = familyViewModel,
                )
            }
        }
        handleDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "nimons360" || uri.host != "family") return
        val familyId = uri.lastPathSegment?.toIntOrNull() ?: return
        val code = uri.getQueryParameter("code") ?: ""
        appViewModel.handleDeepLink(familyId, code)
    }
}
