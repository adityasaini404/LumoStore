package com.lumo.store.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lumo.store.data.LumoSupportConfig
import com.lumo.store.platform.LumoHaptics

/**
 * Material 3 Expressive creator support card featuring one-tap UPI checkout (adityasaini404@ptaxis),
 * clipboard copy, and Cashfree gateway support.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LumoSupportCreatorCard(
    modifier: Modifier = Modifier,
    onCloseClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    var selectedPreset by remember { mutableStateOf<Int?>(49) }
    var useCustom by remember { mutableStateOf(false) }
    var customAmountText by remember { mutableStateOf("") }
    var copiedUpi by remember { mutableStateOf(false) }

    val effectiveAmount: Int? = if (useCustom) {
        customAmountText.trim().toIntOrNull()?.takeIf { it > 0 }
    } else {
        selectedPreset
    }

    val pulse = rememberInfiniteTransition(label = "support_heart")
    val heartScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "heart_scale"
    )

    LumoSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
        cornerRadius = 24.dp,
        accentGlow = colors.primary
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .scale(heartScale)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Support ${LumoSupportConfig.CREATOR_NAME}",
                        color = colors.onSurface,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Keep Lumo Store 100% free & tracker-free",
                        color = colors.onSurfaceVariant,
                        fontSize = 11.5.sp
                    )
                }
                if (onCloseClick != null) {
                    IconButton(onClick = onCloseClick, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Quick INR amount selector pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LumoSupportConfig.presetAmountsInr.forEach { amt ->
                    val selected = !useCustom && selectedPreset == amt
                    val emoji = when (amt) {
                        29 -> "Chai"
                        49 -> "Coffee"
                        99 -> "Boost"
                        else -> "Pro"
                    }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            LumoHaptics.buttonTap(context)
                            useCustom = false
                            selectedPreset = amt
                        },
                        label = {
                            Text(
                                text = "₹$amt · $emoji",
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        shape = CircleShape
                    )
                }
                FilterChip(
                    selected = useCustom,
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        useCustom = !useCustom
                    },
                    label = {
                        Text("Custom ₹", fontSize = 11.5.sp, fontWeight = if (useCustom) FontWeight.Bold else FontWeight.Medium)
                    },
                    shape = CircleShape
                )
            }

            AnimatedVisibility(
                visible = useCustom,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = customAmountText,
                    onValueChange = { raw -> customAmountText = raw.filter { it.isDigit() }.take(6) },
                    label = { Text("Enter amount (INR)", fontSize = 12.sp) },
                    placeholder = { Text("e.g. 150", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.CurrencyRupee, null, tint = colors.primary, modifier = Modifier.size(18.dp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Copyable UPI ID strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        LumoHaptics.buttonTap(context)
                        LumoSupportConfig.copyUpiId(context)
                        copiedUpi = true
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "UPI ID (0% Fee Direct)",
                            color = colors.onSurfaceVariant,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = LumoSupportConfig.CREATOR_UPI_ID,
                            color = colors.onSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = if (copiedUpi) Color(0xFF10B981).copy(alpha = 0.16f) else colors.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (copiedUpi) Icons.Filled.Check else Icons.Outlined.ContentCopy,
                                contentDescription = "Copy UPI ID",
                                tint = if (copiedUpi) Color(0xFF10B981) else colors.onPrimaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (copiedUpi) "Copied" else "Copy",
                                color = if (copiedUpi) Color(0xFF10B981) else colors.onPrimaryContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Dual checkout actions: Instant UPI Intent + Cashfree Option
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        LumoSupportConfig.launchUpiPayment(context, effectiveAmount)
                    },
                    shape = RoundedCornerShape(15.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Default.QrCode2, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (effectiveAmount != null) "Pay ₹$effectiveAmount UPI" else "Pay via UPI",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = {
                        LumoHaptics.buttonTap(context)
                        LumoSupportConfig.launchCashfreeSupport(context, effectiveAmount)
                    },
                    shape = RoundedCornerShape(15.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Outlined.CreditCard, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cashfree Pay",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun LumoSupportDialog(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LumoSupportCreatorCard(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp),
            onCloseClick = onDismiss
        )
    }
}
