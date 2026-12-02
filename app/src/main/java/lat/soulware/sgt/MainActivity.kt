package lat.soulware.sgt

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import lat.soulware.sgt.shared.presentation.theme.SgtTheme
import lat.soulware.sgt.shell.presentation.SgtNavHost

/**
 * The app's one activity. Besides drawing the screens, it receives the deep links staff sends the
 * person back on after signing in or out, and hands them to the sign-in.
 */
class MainActivity : ComponentActivity() {

    private val container get() = (application as SgtApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) deliver(intent)
        setContent {
            SgtTheme {
                SgtNavHost()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        deliver(intent)
    }

    private fun deliver(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            container.authRedirects.deliver(intent.dataString)
        }
    }
}
