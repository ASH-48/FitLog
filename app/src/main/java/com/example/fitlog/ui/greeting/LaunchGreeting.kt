package com.example.fitlog.ui.greeting

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.domain.model.ThemeChoice
import com.example.fitlog.ui.theme.DarkPurpleScheme
import java.time.LocalTime
import kotlinx.coroutines.delay

private const val AUTO_DISMISS_MILLIS = 1_250L
private const val EXIT_DURATION_MILLIS = 250
private const val REVEAL_DURATION_MILLIS = 250
// Размер совпадает с системным Splash Screen: item 108×54dp × 1.7778 = 192×96dp,
// поэтому логотип на обоих экранах одинакового размера и в одной позиции.
private val LogoWidth = 192.dp
private val LogoHeight = 96.dp
private val ContentGap = 24.dp

/**
 * Фирменный экран-приветствие при запуске: прозрачный логотип остаётся
 * неподвижным по центру, текст и плашка плавно проявляются под ним.
 * Закрывается автоматически через ~1.5 с или по тапу.
 */
@Composable
fun LaunchGreetingOverlay(
    userName: String,
    daySummary: String?,
    theme: ThemeChoice,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(true) }
    var dismissed by remember { mutableStateOf(false) }
    var contentVisible by remember { mutableStateOf(false) }
    val hour = remember { LocalTime.now().hour }
    val greeting = remember(userName, hour) { greetingWithName(hour, userName) }
    // Внешняя тема приложения до возможного локального переопределения палитры.
    val systemScheme = MaterialTheme.colorScheme
    val gradientColors = remember(
        theme,
        systemScheme.background,
        systemScheme.primaryContainer
    ) {
        welcomeGradientColors(
            theme = theme,
            systemBackground = systemScheme.background,
            systemPrimaryContainer = systemScheme.primaryContainer
        )
    }
    val useSystemColors = theme == ThemeChoice.SYSTEM

    fun close() {
        if (!dismissed) {
            dismissed = true
            visible = false
        }
    }

    LaunchedEffect(Unit) {
        contentVisible = true
        delay(AUTO_DISMISS_MILLIS)
        close()
    }
    LaunchedEffect(visible) {
        if (!visible) {
            delay(EXIT_DURATION_MILLIS.toLong())
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = EnterTransition.None,
        exit = fadeOut(tween(EXIT_DURATION_MILLIS)),
        modifier = modifier
    ) {
        MaterialTheme(colorScheme = if (useSystemColors) systemScheme else DarkPurpleScheme) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(gradientColors))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = ::close
                    )
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val contentTop = maxHeight / 2 + LogoHeight / 2 + ContentGap
                    Image(
                        painter = painterResource(R.drawable.logo_fl_transparent),
                        contentDescription = "FitLog",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(LogoWidth)
                            .height(LogoHeight),
                        contentScale = ContentScale.Fit
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = contentTop)
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = contentVisible,
                            enter = fadeIn(tween(REVEAL_DURATION_MILLIS)) + slideInVertically(
                                animationSpec = tween(
                                    durationMillis = REVEAL_DURATION_MILLIS,
                                    easing = FastOutSlowInEasing
                                ),
                                initialOffsetY = { it / 4 }
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = greeting,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (useSystemColors) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        Color.White
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                                AnimatedVisibility(
                                    visible = daySummary != null,
                                    enter = fadeIn(tween(REVEAL_DURATION_MILLIS)) + slideInVertically(
                                        animationSpec = tween(
                                            durationMillis = REVEAL_DURATION_MILLIS,
                                            easing = FastOutSlowInEasing
                                        ),
                                        initialOffsetY = { it / 4 }
                                    )
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Spacer(Modifier.height(14.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(
                                                    if (useSystemColors) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        Color(0x22BB86FC)
                                                    }
                                                )
                                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = daySummary.orEmpty(),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (useSystemColors) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    Color(0xFFE7D9FF)
                                                },
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(40.dp))
                                Text(
                                    text = "Нажмите, чтобы продолжить",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (useSystemColors) {
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                                    } else {
                                        Color(0x88FFFFFF)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
