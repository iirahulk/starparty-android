package com.starparty.app

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.starparty.app.core.ui.StarPartyTheme
import com.starparty.app.domain.model.AppThemeMode
import com.starparty.app.service.WatchPartySession
import com.starparty.app.ui.MainViewModel
import com.starparty.app.ui.StarPartyNavGraph
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val isInPipMode = MutableStateFlow(false)

    private val viewModel: MainViewModel by viewModels {
        val app = application as StarPartyApp
        MainViewModel.Factory(app.repository, app.authRepository, app.voiceRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val pip by isInPipMode.collectAsState()
            StarPartyTheme(darkTheme = themeMode == AppThemeMode.DARK) {
                StarPartyNavGraph(
                    viewModel = viewModel,
                    isInPipMode = pip,
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            WatchPartySession.isActive &&
            WatchPartySession.isPlaying &&
            !isInPictureInPictureMode
        ) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode.value = isInPictureInPictureMode
    }
}
