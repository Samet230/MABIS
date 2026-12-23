package com.zooid.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.ui.navigation.ZooIdNavHost
import com.zooid.app.ui.theme.ZooIdTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Harici sistem aktiviteleri (Galeri seçici, Harita navigasyon yönlendirmesi) sırasında
 * uygulamanın arka plana geçmesini "uygulamadan çıkış" olarak yorumlamamak için takipçi.
 */
object ExternalActivityTracker {
    @Volatile
    var isExpectingExternalResult: Boolean = false
}

class MainActivity : ComponentActivity() {

    private fun getPrefsRepository(): UserPreferencesRepository {
        return (application as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(userPreferencesDataStore)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kullanıcı ayarlardan "çıkışta oturumu kapat" seçtiyse yeni açılışta arka planda temizle
        if (savedInstanceState == null && !ZooIdApplication.hasCheckedColdStartSession) {
            ZooIdApplication.hasCheckedColdStartSession = true
            val prefs = getPrefsRepository()
            lifecycleScope.launch(Dispatchers.IO) {
                val keepSession = prefs.keepSessionOnExitFlow.first()
                if (!keepSession) {
                    prefs.clearUserSession()
                }
            }
        }

        setContent {
            ZooIdTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ZooIdNavHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ExternalActivityTracker.isExpectingExternalResult = false
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !ExternalActivityTracker.isExpectingExternalResult) {
            val prefs = getPrefsRepository()
            lifecycleScope.launch {
                val keepSession = prefs.keepSessionOnExitFlow.first()
                if (!keepSession) {
                    prefs.clearUserSession()
                }
            }
        }
    }
}
