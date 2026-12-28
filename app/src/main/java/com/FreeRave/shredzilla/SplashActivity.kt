package com.FreeRave.shredzilla

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.airbnb.lottie.compose.*
import com.FreeRave.shredzilla.notifications.AppNotifications
import com.FreeRave.shredzilla.ui.glass.GlassBackground
import com.FreeRave.shredzilla.ui.theme.ShredzillaTheme

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!isTaskRoot && intent.hasCategory(Intent.CATEGORY_LAUNCHER) && intent.action == Intent.ACTION_MAIN) {
            // A tapped push starts here too: pass its screen on to the app already running underneath
            intent.getStringExtra(AppNotifications.EXTRA_OPEN_ROUTE)?.let { route ->
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        .putExtra(AppNotifications.EXTRA_OPEN_ROUTE, route)
                )
            }
            finish()
            return
        }
        setContent {
            ShredzillaTheme {
                SplashScreen {
                    val mainIntent = Intent(this@SplashActivity, MainActivity::class.java)
                    intent.extras?.let { mainIntent.putExtras(it) }
                    mainIntent.action = intent.action
                    mainIntent.data = intent.data
                    startActivity(mainIntent)
                    finish()
                }
            }
        }
    }
}

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.splash_screen)
    )

    // iterations = 1 so it plays exactly once and halts
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = true
    )

    // Transition precisely when the animation completes natively, rather than a fixed delay
    LaunchedEffect(progress) {
        if (progress == 1f) {
            onTimeout()
        }
    }

    GlassBackground(contentAlignment = Alignment.Center) {
        LottieAnimation(
            composition = composition,
            progress = { progress },
            modifier = Modifier.fillMaxSize(0.75f)
        )
    }
}
