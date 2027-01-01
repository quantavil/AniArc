package com.quantavil.aniarc.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.quantavil.aniarc.R
import com.quantavil.aniarc.core.designsystem.components.ExpressiveMotion
import com.quantavil.aniarc.core.designsystem.theme.LocalTabActive
import com.quantavil.aniarc.core.domain.model.MainTab
import com.quantavil.aniarc.core.domain.model.MediaType
import com.quantavil.aniarc.feature.auth.AuthScreen
import com.quantavil.aniarc.feature.detail.DetailScreen
import com.quantavil.aniarc.feature.explore.ExploreScreen
import com.quantavil.aniarc.feature.explore.GenresScreen
import com.quantavil.aniarc.feature.explore.RankingsScreen
import com.quantavil.aniarc.feature.explore.SeasonalChartScreen
import com.quantavil.aniarc.feature.home.HomeScreen
import com.quantavil.aniarc.feature.library.LibraryScreen
import com.quantavil.aniarc.feature.news.MalEntityScreen
import com.quantavil.aniarc.feature.news.NewsArticleScreen
import com.quantavil.aniarc.feature.settings.AboutScreen
import com.quantavil.aniarc.feature.settings.HomeFeedSettingsScreen
import com.quantavil.aniarc.feature.settings.LibraryCardsSettingsScreen
import com.quantavil.aniarc.feature.settings.SettingsScreen
import com.quantavil.aniarc.feature.stats.StatsScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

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
    initialTab: MainTab = MainTab.HOME,
    onTabChanged: (MainTab) -> Unit = {},
    sessionExpired: Flow<Unit> = emptyFlow(),
    deepLinkRoute: AppRoute? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    val startRoute: AppRoute = if (startSignedIn) AppRoute.MainTabs else AppRoute.Auth
    val backStack = rememberNavBackStack(startRoute)
    val currentRoute = backStack.lastOrNull() as? AppRoute
    var activeTabName by rememberSaveable { mutableStateOf(initialTab.name) }
    var visitedTabNames by remember { mutableStateOf(setOf(activeTabName)) }
    val activeTab: AppRoute = when (activeTabName) {
        MainTab.LIBRARY.name -> AppRoute.Library
        MainTab.EXPLORE.name -> AppRoute.Explore
        MainTab.STATS.name -> AppRoute.Stats
        else -> AppRoute.Home
    }
    val showNavChrome = currentRoute == AppRoute.MainTabs
    val dockState = rememberDockState()

    LaunchedEffect(currentRoute) {
        if (currentRoute == AppRoute.MainTabs && dockState.folded) {
            dockState.unfold()
        }
    }

    val windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass
    val useRail = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

    fun switchTab(target: AppRoute) {
        val nextTab = when (target) {
            AppRoute.Library -> MainTab.LIBRARY
            AppRoute.Explore -> MainTab.EXPLORE
            AppRoute.Stats -> MainTab.STATS
            else -> MainTab.HOME
        }
        val nextName = nextTab.name
        val changingTab = nextName != activeTabName
        activeTabName = nextName
        if (nextName !in visitedTabNames) {
            visitedTabNames = visitedTabNames + nextName
        }
        if (changingTab) {
            onTabChanged(nextTab)
        }
        if (changingTab && dockState.folded) {
            dockState.unfold()
        }
        if (backStack.lastOrNull() != AppRoute.MainTabs) {
            while (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
            if (backStack.lastOrNull() != AppRoute.MainTabs) {
                backStack.add(AppRoute.MainTabs)
            }
        }
    }

    fun openDetail(malId: Int, mediaType: MediaType, mediaKey: String? = null, anilistId: Int? = null) {
        backStack.add(
            AppRoute.Detail(
                malId = malId,
                mediaType = mediaType,
                mediaKey = mediaKey,
                anilistId = anilistId,
            ),
        )
    }

    fun navigateUp() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun resetTo(target: AppRoute) {
        activeTabName = MainTab.HOME.name
        visitedTabNames = setOf(MainTab.HOME.name)
        backStack.clear()
        backStack.add(target)
    }

    LaunchedEffect(sessionExpired) {
        sessionExpired.collect {
            if (backStack.lastOrNull() != AppRoute.Auth) {
                resetTo(AppRoute.Auth)
            }
        }
    }

    LaunchedEffect(deepLinkRoute, backStack.firstOrNull()) {
        val route = deepLinkRoute ?: return@LaunchedEffect
        if (backStack.firstOrNull() == AppRoute.Auth) return@LaunchedEffect
        if (backStack.lastOrNull() != route) {
            backStack.add(route)
        }
        onConsumeDeepLink()
    }

    val reducedMotion = ExpressiveMotion.reducedMotion()

    val navContent = remember {
        movableContentOf { innerModifier: Modifier, reduceMotion: Boolean ->
            val spatialSpring = remember {
                spring<IntOffset>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 500f,
                )
            }
            val floatSpring = remember {
                spring<Float>(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 550f,
                )
            }

            NavDisplay(
                backStack = backStack,
                onBack = { navigateUp() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 0.97f)) togetherWith
                            (fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 1.02f))
                    }
                },
                popTransitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 1.015f)) togetherWith
                            (fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 0.955f))
                    }
                },
                predictivePopTransitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(floatSpring) + scaleIn(floatSpring, initialScale = 0.97f)) togetherWith
                            (
                                fadeOut(floatSpring) + scaleOut(floatSpring, targetScale = 0.94f) +
                                    slideOutOfContainer(
                                        towards = AnimatedContentTransitionScope.SlideDirection.End,
                                        animationSpec = spatialSpring,
                                    )
                                )
                    }
                },
                entryProvider = entryProvider {
                    entry<AppRoute.Auth> {
                        AuthScreen(
                            onNavigateToHome = { resetTo(AppRoute.MainTabs) },
                        )
                    }
                    // Keep all visited top-level tabs alive inside one root entry so switching tabs
                    // never tears down their compositions, ViewModels, scroll positions, or filters.
                    entry<AppRoute.MainTabs> {
                        val tabStateHolder = rememberSaveableStateHolder()
                        BackHandler(enabled = activeTab != AppRoute.Home) {
                            activeTabName = MainTab.HOME.name
                            if (MainTab.HOME.name !in visitedTabNames) {
                                visitedTabNames = visitedTabNames + MainTab.HOME.name
                            }
                            onTabChanged(MainTab.HOME)
                        }
                        val tabAlpha = remember { Animatable(1f) }
                        var lastAnimatedTab by remember { mutableStateOf(activeTabName) }
                        LaunchedEffect(activeTabName, reduceMotion) {
                            if (lastAnimatedTab == activeTabName) {
                                tabAlpha.snapTo(1f)
                                return@LaunchedEffect
                            }
                            lastAnimatedTab = activeTabName
                            if (reduceMotion) {
                                tabAlpha.snapTo(1f)
                            } else {
                                tabAlpha.snapTo(0.84f)
                                tabAlpha.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(durationMillis = 120),
                                )
                            }
                        }
                        val tabsToMount = remember(visitedTabNames, activeTabName) {
                            if (activeTabName in visitedTabNames) {
                                visitedTabNames
                            } else {
                                visitedTabNames + activeTabName
                            }
                        }
                        KeepAliveTabHost(
                            activeTabKey = activeTabName,
                            tabKeys = tabsToMount,
                            tabAlpha = { tabAlpha.value },
                            modifier = Modifier.fillMaxSize(),
                        ) { tabKey ->
                            tabStateHolder.SaveableStateProvider(tabKey) {
                                when (tabKey) {
                                    "LIBRARY" -> {
                                        LibraryScreen(
                                            onOpenDetail = ::openDetail,
                                            onOpenSettings = { backStack.add(AppRoute.Settings) },
                                            isActive = tabKey == activeTabName,
                                        )
                                    }

                                    "EXPLORE" -> {
                                        ExploreScreen(
                                            onOpenDetail = ::openDetail,
                                            onOpenSeasonalChart = { year, season ->
                                                backStack.add(AppRoute.SeasonalChart(year = year, season = season))
                                            },
                                            onOpenRankings = { mediaType, initialRanking ->
                                                backStack.add(AppRoute.Rankings(mediaType = mediaType, initialRanking = initialRanking))
                                            },
                                            onOpenGenreBrowse = { mediaType, genreId, genreName ->
                                                backStack.add(
                                                    AppRoute.GenreBrowse(
                                                        mediaType = mediaType,
                                                        initialGenreId = genreId,
                                                        initialGenreName = genreName,
                                                    ),
                                                )
                                            },
                                            onOpenSettings = { backStack.add(AppRoute.Settings) },
                                            isActive = tabKey == activeTabName,
                                        )
                                    }

                                    "STATS" -> {
                                        StatsScreen(
                                            onOpenSettings = { backStack.add(AppRoute.Settings) },
                                            onOpenDetail = ::openDetail,
                                            isActive = tabKey == activeTabName,
                                        )
                                    }

                                    else -> {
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
                                            isActive = tabKey == activeTabName,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    entry<AppRoute.Settings> {
                        SettingsScreen(
                            onBack = ::navigateUp,
                            onSignedOut = { resetTo(AppRoute.Auth) },
                            onOpenHomeFeedSettings = { backStack.add(AppRoute.HomeFeedSettings) },
                            onOpenLibraryCardsSettings = { backStack.add(AppRoute.LibraryCardsSettings) },
                            onOpenAbout = { backStack.add(AppRoute.About) },
                        )
                    }
                    entry<AppRoute.HomeFeedSettings> {
                        HomeFeedSettingsScreen(
                            onBack = ::navigateUp,
                        )
                    }
                    entry<AppRoute.LibraryCardsSettings> {
                        LibraryCardsSettingsScreen(
                            onBack = ::navigateUp,
                        )
                    }
                    entry<AppRoute.About> {
                        AboutScreen(
                            onBack = ::navigateUp,
                        )
                    }
                    entry<AppRoute.Detail> { key ->
                        DetailScreen(
                            malId = key.malId,
                            mediaType = key.mediaType,
                            mediaKey = key.mediaKey,
                            anilistId = key.anilistId,
                            onBack = ::navigateUp,
                            onOpenDetail = ::openDetail,
                            onOpenEntity = { kind, malId, name, entityUrl ->
                                backStack.add(
                                    AppRoute.MalEntity(
                                        kind = kind,
                                        malId = malId,
                                        name = name,
                                        url = entityUrl,
                                    ),
                                )
                            },
                            onOpenGenre = { mediaType, genreName ->
                                backStack.add(
                                    AppRoute.GenreBrowse(
                                        mediaType = mediaType,
                                        initialGenreId = null,
                                        initialGenreName = genreName,
                                    ),
                                )
                            },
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
                    entry<AppRoute.GenreBrowse> { key ->
                        GenresScreen(
                            mediaType = key.mediaType,
                            initialGenreId = key.initialGenreId,
                            initialGenreName = key.initialGenreName,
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
                            onOpenNews = { newsUrl, newsTitle ->
                                backStack.add(
                                    AppRoute.NewsArticle(
                                        url = newsUrl,
                                        title = newsTitle,
                                        summary = "",
                                    ),
                                )
                            },
                            onOpenEntity = { kind, malId, name, entityUrl ->
                                backStack.add(
                                    AppRoute.MalEntity(
                                        kind = kind,
                                        malId = malId,
                                        name = name,
                                        url = entityUrl,
                                    ),
                                )
                            },
                        )
                    }
                    entry<AppRoute.MalEntity> { key ->
                        MalEntityScreen(
                            kind = key.kind,
                            malId = key.malId,
                            name = key.name,
                            url = key.url,
                            onBack = ::navigateUp,
                            onOpenDetail = ::openDetail,
                        )
                    }
                },
                modifier = innerModifier,
            )
        }
    }

    if (useRail) {
        Row(modifier = modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = showNavChrome,
                enter = fadeIn(ExpressiveMotion.finiteEffectsSpec()),
                exit = fadeOut(ExpressiveMotion.finiteEffectsSpec()),
            ) {
                NavigationRail {
                    TopLevelTabs.forEach { tab ->
                        val selected = activeTab == tab.route
                        val label = stringResource(tab.labelRes)
                        NavigationRailItem(
                            selected = selected,
                            onClick = { switchTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                navContent(Modifier.fillMaxSize(), reducedMotion)
            }
        }
    } else {
        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(dockState.connection),
        ) {
            navContent(Modifier.fillMaxSize(), reducedMotion)
            AnimatedVisibility(
                visible = showNavChrome,
                enter = slideInVertically(animationSpec = ExpressiveMotion.finiteSpatialSpec()) { it } +
                    fadeIn(ExpressiveMotion.finiteEffectsSpec()),
                exit = slideOutVertically(animationSpec = ExpressiveMotion.finiteSpatialSpec()) { it } +
                    fadeOut(ExpressiveMotion.finiteEffectsSpec()),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = navBottomInset + 14.dp),
            ) {
                AppFloatingDock(
                    tabs = TopLevelTabs,
                    selectedRoute = activeTab,
                    state = dockState,
                    onSelect = ::switchTab,
                )
            }
        }
    }
}

@Composable
private fun KeepAliveTabHost(
    activeTabKey: String,
    tabKeys: Set<String>,
    tabAlpha: () -> Float,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    Layout(
        content = {
            tabKeys.forEach { tabKey ->
                key(tabKey) {
                    val isActive = tabKey == activeTabKey
                    Box(
                        modifier = Modifier
                            .layoutId(tabKey)
                            .graphicsLayer {
                                alpha = if (isActive) tabAlpha() else 0f
                            }
                            .then(
                                if (isActive) Modifier else Modifier.clearAndSetSemantics {},
                            ),
                    ) {
                        CompositionLocalProvider(LocalTabActive provides isActive) {
                            content(tabKey)
                        }
                    }
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val activeMeasurable = measurables.firstOrNull { it.layoutId == activeTabKey }
        val placeable = activeMeasurable?.measure(constraints)
        layout(
            width = placeable?.width ?: constraints.minWidth,
            height = placeable?.height ?: constraints.minHeight,
        ) {
            placeable?.placeRelative(0, 0)
        }
    }
}
