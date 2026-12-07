package com.bassma.attendance

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import java.time.LocalDate

enum class Act { IN, LEAVE, BACK, OUT }

class MainActivity : AppCompatActivity() {
    private lateinit var state: AppState
    private lateinit var sound: SoundManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = AppState(applicationContext)
        sound = SoundManager(applicationContext)
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AppRoot(this, state, sound)
                }
            }
        }
    }

    override fun onDestroy() {
        sound.release()
        super.onDestroy()
    }
}

@Composable
fun AppRoot(activity: FragmentActivity, state: AppState, sound: SoundManager) {
    var screen by remember { mutableStateOf("home") }
    var editDate by remember { mutableStateOf<LocalDate?>(null) }
    var showJobs by remember { mutableStateOf(false) }
    var banner by remember { mutableStateOf<String?>(null) }
    var bannerKey by remember { mutableStateOf(0) }
    var lastBanner by remember { mutableStateOf("") }

    LaunchedEffect(bannerKey) {
        if (banner != null) {
            delay(3500)
            banner = null
        }
    }
    BackHandler(enabled = screen == "report") { screen = "home" }

    fun perform(act: Act) {
        val title = when (act) {
            Act.IN -> "تسجيل الدخول"
            Act.LEAVE -> "تسجيل المغادرة"
            Act.BACK -> "تسجيل العودة"
            Act.OUT -> "تسجيل الخروج"
        }
        val label = when (act) {
            Act.IN -> "تم تسجيل الدخول"
            Act.LEAVE -> "تم تسجيل المغادرة"
            Act.BACK -> "تم تسجيل العودة"
            Act.OUT -> "تم تسجيل الخروج"
        }
        authenticate(activity, title, "ضع إصبعك على المستشعر") {
            when (act) {
                Act.IN -> { state.checkIn(); sound.thankYou() }
                Act.LEAVE -> { state.leave(); sound.thankYou() }
                Act.BACK -> { state.comeBack(); sound.thankYou() }
                Act.OUT -> { state.checkOut(); sound.thankYou() }
            }
            val text = label + "\n" + fmtLT(java.time.LocalTime.now())
            lastBanner = text
            banner = text
            bannerKey++
        }
    }

    Box(Modifier.fillMaxSize().background(C.Bg)) {
        if (screen == "home") {
            HomeScreen(
                state = state,
                sound = sound,
                onAct = { perform(it) },
                onReport = { screen = "report" },
                onEditToday = { editDate = LocalDate.now() },
                onJobs = { showJobs = true }
            )
        } else {
            ReportScreen(
                state = state,
                onBack = { screen = "home" },
                onEdit = { editDate = it }
            )
        }

        AnimatedVisibility(
            visible = banner != null,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = C.Stone,
                border = BorderStroke(2.dp, C.Gold),
                shadowElevation = 24.dp,
                modifier = Modifier.padding(28.dp)
            ) {
                Text(
                    lastBanner,
                    color = C.Gold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp)
                )
            }
        }

        if (sound.playing) {
            Surface(
                shape = RoundedCornerShape(50),
                color = C.Red,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 90.dp)
                    .clickable { sound.stop() }
            ) {
                Text(
                    "⏹  إيقاف الصوت",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                )
            }
        }

        editDate?.let { d ->
            EditorDialog(state = state, initialDate = d, onClose = { editDate = null })
        }
        if (showJobs) {
            JobsDialog(state = state, onClose = { showJobs = false })
        }
    }
}
