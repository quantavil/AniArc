package com.quantavil.aniarc.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.feature.auth.AuthScreen
import com.quantavil.aniarc.feature.detail.DetailScreen
import com.quantavil.aniarc.feature.explore.ExploreScreen
import com.quantavil.aniarc.feature.explore.RankingsScreen
import com.quantavil.aniarc.feature.explore.SeasonalChartScreen
import com.quantavil.aniarc.feature.home.HomeScreen
import com.quantavil.aniarc.feature.library.LibraryScreen
import com.quantavil.aniarc.feature.news.NewsArticleScreen
import com.quantavil.aniarc.feature.settings.HomeFeedSettingsScreen
import com.quantavil.aniarc.feature.settings.SettingsScreen
import com.quantavil.aniarc.feature.stats.StatsScreen

private val TopLevelTabs = listOf(
    DockTabItem(
        route = AppRoute.Home,
        labelRes = R.string.nav_home,
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    DockTabItem(
        route = AppRoute.Library,
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Rounded.CollectionsBookmark,
        unselectedIcon = Icons.Outlined.CollectionsBookmark,
    ),
    DockTabItem(
        route = AppRoute.Explore,
        labelRes = R.string.nav_explore,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
    ),
    DockTabItem(
        route = AppRoute.Stats,
        labelRes = R.string.nav_stats,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
    ),
)

@Composable
fun AppNavDisplay(
    startSignedIn: Boolean,
    modifier: Modifier = Modifier,
) {
    val startRoute: AppRoute = if (startSignedIn) AppRoute.Home else AppRoute.Auth
    val backStack = rememberNavBackStack(startRoute)
    val currentRoute = backStack.lastOrNull() as? AppRoute
    val showNavChrome = currentRoute != null && TopLevelTabs.any { it.route == currentRoute }
    val dockState = rememberDockState()

    LaunchedEffect(currentRoute) { dockState.unfold() }

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val useRail = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

    fun switchTab(target: AppRoute) {
        if (backStack.lastOrNull() == target) return
        while (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
        if (backStack.lastOrNull() != target) {
            backStack.add(target)
        }
    }

    fun openDetail(malId: Int, mediaType: MediaType) {
        backStack.add(AppRoute.Detail(malId = malId, mediaType = mediaType))
    }

    fun navigateUp() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun resetTo(target: AppRoute) {
        backStack.clear()
        backStack.add(target)
    }

    val navContent: @Composable (Modifier) -> Unit = { innerModifier ->
        val spatialSpring = spring<IntOffset>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
        val floatSpring = spring<Float>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )

        NavDisplay(
            backStack = backStack,
            onBack = { navigateUp() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            transitionSpec = {
                (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 0.96f)) togetherWith
                    (fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 1.02f))
            },
            popTransitionSpec = {
                (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 1.02f)) togetherWith
                    (fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 0.94f))
            },
            predictivePopTransitionSpec = {
                (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 0.96f)) togetherWith
                    (fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 0.92f) +
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = spatialSpring,
                        ))
            },
            entryProvider = entryProvider {
                entry<AppRoute.Auth> {
                    AuthScreen(
                        onNavigateToHome = { resetTo(AppRoute.Home) },
                    )
                }
                entry<AppRoute.Home> {
                    HomeScreen(
                        onOpenDetail = ::openDetail,
                        onOpenSettings = { backStack.add(AppRoute.Settings) },
                        onCustomizeHome = { backStack.add(AppRoute.HomeFeedSettings) },
                        onOpenExplore = { switchTab(AppRoute.Explore) },
                        onOpenSeasonalChart = { year, season ->
                            backStack.add(AppRoute.SeasonalChart(year = year, season = season))
                        },
                        onOpenRankings = { mediaType, initialRanking ->
                            backStack.add(AppRoute.Rankings(mediaType = mediaType, initialRanking = initialRanking))
                        },
                        onOpenNews = { article ->
                            backStack.add(
                                AppRoute.NewsArticle(
                                    url = article.url,
                                    title = article.title,
                                    summary = article.summary,
                                    imageUrl = article.imageUrl,
                                    publishedAt = article.publishedAt,
                                    category = article.category,
                                    source = article.source,
                                ),
                            )
                        },
                    )
                }
                entry<AppRoute.Library> {
                    LibraryScreen(
                        onOpenDetail = ::openDetail,
                        onOpenSettings = { backStack.add(AppRoute.Settings) },
                    )
                }
                entry<AppRoute.Explore> {
                    ExploreScreen(
                        onOpenDetail = ::openDetail,
                        onOpenSeasonalChart = { year, season ->
                            backStack.add(AppRoute.SeasonalChart(year = year, season = season))
                        },
                        onOpenSettings = { backStack.add(AppRoute.Settings) },
                    )
                }
                entry<AppRoute.Stats> {
                    StatsScreen(
                        onOpenSettings = { backStack.add(AppRoute.Settings) },
                    )
                }
                entry<AppRoute.Settings> {
                    SettingsScreen(
                        onBack = ::navigateUp,
                        onSignedOut = { resetTo(AppRoute.Auth) },
                        onOpenHomeFeedSettings = { backStack.add(AppRoute.HomeFeedSettings) },
                    )
                }
                entry<AppRoute.HomeFeedSettings> {
                    HomeFeedSettingsScreen(
                        onBack = ::navigateUp,
                    )
                }
                entry<AppRoute.Detail> { key ->
                    DetailScreen(
                        malId = key.malId,
                        mediaType = key.mediaType,
                        onBack = ::navigateUp,
                        onOpenDetail = ::openDetail,
                    )
                }
                entry<AppRoute.SeasonalChart> { key ->
                    SeasonalChartScreen(
                        year = key.year,
                        season = key.season,
                        onBack = ::navigateUp,
                        onOpenDetail = ::openDetail,
                    )
                }
                entry<AppRoute.Rankings> { key ->
                    RankingsScreen(
                        mediaType = key.mediaType,
                        initialRanking = key.initialRanking,
                        onBack = ::navigateUp,
                        onOpenDetail = ::openDetail,
                    )
                }
                entry<AppRoute.NewsArticle> { key ->
                    NewsArticleScreen(
                        url = key.url,
                        title = key.title,
                        summary = key.summary,
                        imageUrl = key.imageUrl,
                        publishedAt = key.publishedAt,
                        category = key.category,
                        source = key.source,
                        onBack = ::navigateUp,
                        onOpenDetail = ::openDetail,
                    )
                }
            },
            modifier = innerModifier,
        )
    }

    if (useRail) {
        Row(modifier = modifier.fillMaxSize()) {
            AnimatedVisibility(visible = showNavChrome) {
                NavigationRail {
                    TopLevelTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        val label = stringResource(tab.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { switchTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = label,
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                navContent(Modifier.fillMaxSize())
            }
        }
    } else {
        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(dockState.connection),
        ) {
            navContent(Modifier.fillMaxSize())
            AnimatedVisibility(
                visible = showNavChrome,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottomInset + 14.dp),
            ) {
                AppFloatingDock(
                    tabs = TopLevelTabs,
                    selectedRoute = currentRoute,
                    state = dockState,
                    onSelect = ::switchTab,
                )
            }
        }
    }
}
