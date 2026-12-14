package pe.net.libre.minigames

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import pe.net.libre.minigames.core.data.GameStorage
import pe.net.libre.minigames.core.data.SharedPrefsGameStorage
import pe.net.libre.minigames.core.ui.GameHost
import pe.net.libre.minigames.core.ui.MiniGame
import pe.net.libre.minigames.core.ui.theme.MinigamesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            MinigamesTheme {
                MinigamesApp(Catalog)
            }
        }
    }
}

/** The picker, or the one game that is open. The open game survives rotation and process death. */
@Composable
fun MinigamesApp(games: List<MiniGame>) {
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    val open = games.firstOrNull { it.id == openId }

    if (open == null) {
        PickerScreen(games, onOpen = { openId = it.id })
        return
    }

    // Registered before the game's content, so any BackHandler inside the game wins.
    BackHandler { openId = null }
    val context = LocalContext.current
    val host = remember(open.id) {
        object : GameHost {
            override val storage: GameStorage = SharedPrefsGameStorage(context, open.id)
            override fun exit() {
                openId = null
            }
        }
    }
    key(open.id) { open.Content(host) }
}
