package de.penne.foldlauncher

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {
    private lateinit var apps: Apps
    private lateinit var widgets: Widgets

    /** Fires when Home is pressed while the launcher is already in front. */
    private val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Pending widget configuration: the system reports back through onActivityResult. */
    private var configuring: Pair<Int, (Boolean) -> Unit>? = null
    private var privateReceiver: android.content.BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        apps = Apps(this).also { it.start() }
        widgets = Widgets(this)
        val prefs = Prefs(this)
        widgets.cleanUp(prefs.canvas.filter { it.isWidget }.map { it.id }.toSet())
        val state = LauncherState(apps, widgets, prefs)
        privateReceiver = apps.privateSpace.register { apps.reload(); state.refreshPrivate() }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LauncherScreen(state, homePressed, ::configureWidget)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun configureWidget(id: Int, done: (Boolean) -> Unit) {
        configuring = id to done
        runCatching { widgets.host.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE, null) }
            .onFailure { configuring = null; done(true) }
    }

    @Deprecated("AppWidgetHost only reports configuration results here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE) {
            configuring?.second?.invoke(resultCode == Activity.RESULT_OK)
            configuring = null
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { widgets.host.startListening() }
    }

    override fun onStop() {
        runCatching { widgets.host.stopListening() }
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) homePressed.tryEmit(Unit)
    }

    override fun onDestroy() {
        apps.stop()
        privateReceiver?.let { runCatching { unregisterReceiver(it) } }
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_CONFIGURE = 17
    }
}
