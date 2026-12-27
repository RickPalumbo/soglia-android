package com.soglia.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.soglia.app.core.designsystem.ObsidianBackground
import com.soglia.app.core.designsystem.SogliaTheme
import com.soglia.app.data.local.prefs.SogliaPreferences
import com.soglia.app.feature.navigation.SogliaRootNav
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var preferences: SogliaPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SogliaTheme {
                val onboardingDone by produceState<Boolean?>(initialValue = null) {
                    value = preferences.getSnapshot().onboardingComplete
                }
                when (val done = onboardingDone) {
                    null -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBackground)
                    )
                    else -> SogliaRootNav(onboardingComplete = done)
                }
            }
        }
    }
}
