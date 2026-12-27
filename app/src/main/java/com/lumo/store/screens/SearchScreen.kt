package com.lumo.store.screens

import androidx.compose.runtime.Composable
import com.lumo.store.data.AppInfo
import com.lumo.store.viewmodel.AppViewModel
import com.lumo.store.viewmodel.DownloadState
import com.lumo.store.viewmodel.DownloadTaskItem

/**
 * Dedicated search entry delegating directly to the debounced Explore + Search hub.
 */
@Composable
fun SearchScreen(
    viewModel: AppViewModel,
    downloadState: DownloadState,
    downloadTasks: List<DownloadTaskItem> = emptyList(),
    onBack: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onActionClick: (AppInfo) -> Unit,
    onOpenDeveloper: (String) -> Unit = {}
) {
    ExploreScreen(
        viewModel = viewModel,
        downloadState = downloadState,
        downloadTasks = downloadTasks,
        initialSearchExpanded = true,
        showBackButton = true,
        onBack = onBack,
        onAppClick = onAppClick,
        onActionClick = onActionClick,
        onOpenDeveloper = onOpenDeveloper
    )
}
