package com.lumo.store.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumo.store.BuildConfig
import com.lumo.store.R
import com.lumo.store.ui.components.LumoAmbientBackground
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onTimeout: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var visible by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.72f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "splash_logo_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(360),
        label = "splash_alpha"
    )
    val pulse = rememberInfiniteTransition(label = "splash_halo")
    val haloScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash_halo_scale"
    )

    LaunchedEffect(Unit) {
        visible = true
        delay(650)
        onTimeout()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LumoAmbientBackground()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(contentAlpha)
                .padding(horizontal = 32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(154.dp)
                        .scale(haloScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(colors.primary.copy(alpha = 0.28f), colors.secondary.copy(alpha = 0.10f), colors.background.copy(alpha = 0f))
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .size(122.dp)
                        .scale(haloScale)
                        .clip(CircleShape)
                        .border(1.dp, colors.primary.copy(alpha = 0.24f), CircleShape)
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_lumo_logo),
                    contentDescription = "Lumo Store",
                    modifier = Modifier
                        .size(98.dp)
                        .scale(logoScale)
                        .clip(RoundedCornerShape(26.dp))
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Lumo Store",
                color = colors.onBackground,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Open source. Illuminated.",
                color = colors.onSurfaceVariant,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                color = colors.primaryContainer.copy(alpha = 0.65f),
                shape = CircleShape
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    color = colors.onPrimaryContainer,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Text(
            text = "Zero trackers · Multi-forge · Pure open source",
            color = colors.onSurfaceVariant.copy(alpha = 0.65f),
            fontSize = 11.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .alpha(contentAlpha)
        )
    }
}
