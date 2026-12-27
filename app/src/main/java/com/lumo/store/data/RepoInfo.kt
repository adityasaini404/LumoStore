package com.lumo.store.data

data class RepoInfo(
    val owner: String = "",
    val repoName: String = "",
    val githubRepo: String = "",
    val description: String = "",
    val suggestedTagline: String = "",
    val authorName: String = "",
    val packageName: String = "",
    val suggestedIconUrl: String = "",
    val developerAvatarUrl: String = "",
    val suggestedCategory: String = "Utility",
    val stars: Int = 0,
    val license: String = "",
    val websiteUrl: String = "",
    val donateUrl: String = "",
    val topics: List<String> = emptyList(),
    val latestVersion: String = "",
    val latestDownloadUrl: String = "",
    val latestSize: String = "",
    val latestReleaseNotes: String = "",
    val suggestedScreenshots: List<String> = emptyList(),
    val suggestedBannerUrl: String = ""
)
