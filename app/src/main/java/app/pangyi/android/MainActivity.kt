package app.pangyi.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.pangyi.android.core.AppPreferences
import app.pangyi.android.core.AppPreferencesRepository
import app.pangyi.android.core.OfflineDataRepository
import app.pangyi.android.core.RussianTtsManager
import app.pangyi.android.core.SQLiteLexiconStore
import app.pangyi.android.ui.navigation.PangyiAppRoot
import app.pangyi.android.ui.theme.PangyiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var prefsRepo: AppPreferencesRepository
    private lateinit var offlineRepo: OfflineDataRepository
    private lateinit var lexiconStore: SQLiteLexiconStore
    private lateinit var ttsManager: RussianTtsManager
    private var pendingRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefsRepo = AppPreferencesRepository(applicationContext)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { prefsRepo.migratePlaintextTokenIfNeeded() }
        }
        offlineRepo = OfflineDataRepository(applicationContext)
        lexiconStore = SQLiteLexiconStore(applicationContext) {
            offlineRepo.coreLexicon.entries
        }
        ttsManager = RussianTtsManager(applicationContext)
        pendingRoute = intent?.getStringExtra("pangyi_route")

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsState(initial = AppPreferences())
            PangyiTheme(prefs = prefs) {
                PangyiAppRoot(
                    prefs = prefs,
                    prefsRepo = prefsRepo,
                    offlineRepo = offlineRepo,
                    lexiconStore = lexiconStore,
                    tts = ttsManager,
                    shortcutRoute = pendingRoute,
                    onShortcutHandled = { pendingRoute = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingRoute = intent.getStringExtra("pangyi_route")
    }

    override fun onDestroy() {
        ttsManager.shutdown()
        lexiconStore.close()
        super.onDestroy()
    }
}
