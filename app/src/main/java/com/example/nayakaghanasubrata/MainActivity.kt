package com.example.nayakaghanasubrata

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.nayakaghanasubrata.app.AppViewModel
import com.example.nayakaghanasubrata.app.Nimons360NGSApp
import com.example.nayakaghanasubrata.core.notification.AppNotificationHelper
import com.example.nayakaghanasubrata.core.ui.theme.Nimons360NGSTheme
// import com.example.nayakaghanasubrata.feature.family.data.local.FamilyLocalDatabase
import com.example.nayakaghanasubrata.feature.family.presentation.FamilyViewModel
import com.example.nayakaghanasubrata.feature.map.background.PresenceSyncCoordinator
import com.example.nayakaghanasubrata.feature.map.presentation.MapToolsViewModel
import com.example.nayakaghanasubrata.feature.notification.data.NotificationSubscriptionCoordinator
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val appViewModel: AppViewModel by viewModels()
    private val familyViewModel: FamilyViewModel by viewModels()
    private val mapToolsViewModel: MapToolsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppNotificationHelper.ensureChannels(this)
        lifecycleScope.launch {
            PresenceSyncCoordinator.sync(this@MainActivity)
        }
        NotificationSubscriptionCoordinator.sync(this)
        setContent {
            Nimons360NGSTheme {
                Nimons360NGSApp(
                    appViewModel = appViewModel,
                    familyViewModel = familyViewModel,
                    mapToolsViewModel = mapToolsViewModel,
                )
            }
        }
        handleDeepLink(intent)
        // if (intent?.getBooleanExtra("dump_db", false) == true) {
        //     FamilyLocalDatabase.dumpTables(this)
        // }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "nimons360" || uri.host != "family") return
        val familyId = uri.lastPathSegment?.toIntOrNull()?.takeIf { it > 0 } ?: return
        val code = uri.getQueryParameter("code")
            ?.uppercase()
            ?.filter { it.isLetterOrDigit() }
            ?.take(6)
            ?: ""
        appViewModel.handleDeepLink(familyId, code)
    }
}
