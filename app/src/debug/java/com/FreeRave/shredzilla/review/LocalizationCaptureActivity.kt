package com.FreeRave.shredzilla.review

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import com.FreeRave.shredzilla.auth.LoginScreen
import com.FreeRave.shredzilla.localization.AppText
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

/** Test host declared only by the isolated, network-disabled screenshot manifest. */
class LocalizationCaptureActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppText.initialize(this)
        setContent {
            ShredzillaTheme(dynamicColor = false) {
                GlassBackground {
                    LoginScreen(onLoginClick = { _, _ -> }, onGoogleSignInClick = {},
                        onNavigateToRegister = {}, onNavigateToForgotPassword = {})
                }
            }
        }
    }
}
