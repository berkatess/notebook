package com.ba.notebook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ba.domain.settings.model.ThemeMode
import com.ba.notebook.note.navigation.NoteNavGraph
import com.ba.notebook.ui.theme.Theme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Application entry point.
 *
 * Language is resolved by Android automatically from the device locale
 * using string resources (values/, values-tr/, ...). No in-app language override.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val vm: AppViewModel = hiltViewModel()
            val themeMode by vm.themeMode.collectAsStateWithLifecycle()

            val isDark = themeMode == ThemeMode.DARK

            WindowInsetsControllerCompat(window, window.decorView).apply {
                isAppearanceLightNavigationBars = !isDark
            }

            Theme(themeMode = themeMode) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    NoteNavGraph()
                }
            }
        }
    }
}