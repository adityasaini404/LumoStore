package com.lumo.store.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lumo.store.data.DeveloperProfileData
import com.lumo.store.data.GitHubRepoSummary
import com.lumo.store.platform.LumoHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeveloperProfileSheet(
    username: String,
    profileData: DeveloperProfileData?,
    isLoading: Boolean,
    onTrackRepo: (GitHubRepoSummary) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var repoFilter by remember(username) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 660.dp)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            val stateKey = when {
                isLoading -> "loading"
                profileData == null -> "error"
                else -> "ready"
            }

            AnimatedContent(
                targetState = stateKey,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "dev_profile_anim"
            ) { state ->
                when (state) {
                    "loading" -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(12.dp))
                            Text("Loading @$username on GitHub…", color = colors.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }

                    "error" -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CloudOff, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(32.dp))
                            Text("Could not load developer profile for @$username", color = colors.onSurfaceVariant, fontSize = 13.sp)
                            FilledTonalButton(onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$username")))
                                }
                            }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open GitHub Profile")
                            }
                        }
                    }

                    else -> profileData?.let { data ->
                        val user = data.user
                        val visibleRepos = remember(data.repos, repoFilter) {
                            val q = repoFilter.trim().lowercase()
                            if (q.isBlank()) data.repos
                            else data.repos.filter {
                                it.name.lowercase().contains(q) ||
                                    it.description.orEmpty().lowercase().contains(q) ||
                                    it.language.orEmpty().lowercase().contains(q)
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AsyncImage(
                                    model = user.avatarUrl,
                                    contentDescription = user.login,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceContainerHigh)
                                        .border(1.5.dp, colors.primary.copy(alpha = 0.4f), CircleShape)
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = user.name?.takeIf { it.isNotBlank() } ?: user.login,
                                        fontSize = 18.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${user.login}",
                                        color = colors.primary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (!user.bio.isNullOrBlank()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = user.bio,
                                            color = colors.onSurfaceVariant,
                                            fontSize = 12.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                FilledTonalIconButton(onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(user.htmlUrl)))
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open GitHub")
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DevStatPill("${user.publicRepos}", "Repositories", Modifier.weight(1f))
                                DevStatPill("${user.followers}", "Followers", Modifier.weight(1f))
                                DevStatPill(user.location?.takeIf { it.isNotBlank() } ?: "Global", "Location", Modifier.weight(1f))
                            }

                            if (data.repos.size >= 4) {
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = repoFilter,
                                    onValueChange = { repoFilter = it },
                                    placeholder = { Text("Filter ${data.repos.size} repositories…", fontSize = 12.5.sp) },
                                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = {
                                        if (repoFilter.isNotBlank()) {
                                            IconButton(onClick = { repoFilter = "" }) {
                                                Icon(Icons.Default.Close, "Clear", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Public Repositories (${visibleRepos.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))

                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                items(visibleRepos, key = { it.id }) { repo ->
                                    LumoSurfaceCard(
                                        cornerRadius = 18.dp,
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo.htmlUrl)))
                                            }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    repo.name,
                                                    color = colors.onSurface,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!repo.description.isNullOrBlank()) {
                                                    Spacer(Modifier.height(2.dp))
                                                    Text(
                                                        repo.description,
                                                        color = colors.onSurfaceVariant,
                                                        fontSize = 12.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Text("★ ${repo.stargazersCount}", color = Color(0xFFF59E0B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    if (!repo.language.isNullOrBlank()) {
                                                        Surface(color = colors.primaryContainer, shape = CircleShape) {
                                                            Text(
                                                                repo.language,
                                                                color = colors.onPrimaryContainer,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            FilledTonalButton(
                                                onClick = {
                                                    LumoHaptics.buttonTap(context)
                                                    onTrackRepo(repo)
                                                    Toast.makeText(context, "Tracking ${repo.name}", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = CircleShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier.height(34.dp)
                                            ) {
                                                Icon(Icons.Default.Add, null, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Track", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevStatPill(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh,
        border = BorderStroke(0.6.dp, colors.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = colors.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, color = colors.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}
