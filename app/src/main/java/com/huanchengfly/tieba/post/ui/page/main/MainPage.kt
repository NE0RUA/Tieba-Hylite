package com.huanchengfly.tieba.post.ui.page.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import com.huanchengfly.tieba.post.ui.page.destinations.SearchPageDestination
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Community
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Messages
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedColors
import top.yukonga.miuix.kmp.blur.LayerBackdrop as MiuixLayerBackdrop
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.huanchengfly.tieba.post.ui.widgets.compose.ProvideTeakMorphBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.huanchengfly.tieba.post.LocalDevicePosture
import com.huanchengfly.tieba.post.LocalNotificationCountFlow
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.collectPartialAsState
import com.huanchengfly.tieba.post.arch.emitGlobalEvent
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.rememberPreferenceAsState
import com.huanchengfly.tieba.post.ui.common.ProgressiveBlurEdge
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowHeightSizeClass
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.common.drawBackdropBase
import com.huanchengfly.tieba.post.ui.common.rememberWallpaperBackdropSource
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.main.explore.ExplorePage
import com.huanchengfly.tieba.post.ui.page.main.home.HomePage
import com.huanchengfly.tieba.post.ui.page.main.home.HomeUiIntent
import com.huanchengfly.tieba.post.ui.page.main.home.HomeViewModel
import com.huanchengfly.tieba.post.ui.page.main.notifications.NotificationsPage
import com.huanchengfly.tieba.post.ui.page.main.user.UserPage
import com.huanchengfly.tieba.post.ui.utils.DevicePosture
import com.huanchengfly.tieba.post.ui.utils.MainNavigationContentPosition
import com.huanchengfly.tieba.post.ui.utils.MainNavigationType
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoadHorizontalPager
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.utils.appPreferences
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootNavGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount

val LocalShowBottomBar = compositionLocalOf<() -> Unit> { {} }

/** Shared scroll-driven visibility state for the floating bottom dock and in-pager top pill tabs. */
val LocalFloatingBarsVisible = compositionLocalOf<State<Boolean>> { mutableStateOf(true) }

@Composable
private fun NavigationWrapper(
    currentPosition: Int,
    onChangePosition: (position: Int) -> Unit,
    onReselected: (position: Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    navigationType: MainNavigationType,
    navigationContentPosition: MainNavigationContentPosition,
    content: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(visible = navigationType == MainNavigationType.PERMANENT_NAVIGATION_DRAWER) {
            NavigationDrawerContent(
                currentPosition = currentPosition,
                onChangePosition = onChangePosition,
                onReselected = onReselected,
                navigationItems = navigationItems,
                navigationContentPosition = navigationContentPosition
            )
        }
        AnimatedVisibility(visible = navigationType == MainNavigationType.NAVIGATION_RAIL) {
            NavigationRail(
                currentPosition = currentPosition,
                onChangePosition = onChangePosition,
                onReselected = onReselected,
                navigationItems = navigationItems,
                navigationContentPosition = navigationContentPosition
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationGraphicsApi::class)
@RootNavGraph(start = true)
@Destination
@Composable
fun MainPage(
    navigator: DestinationsNavigator,
    viewModel: MainViewModel = pageViewModel<MainUiIntent, MainViewModel>(emptyList()),
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val account = LocalAccount.current
    val windowHeightSizeClass by rememberUpdatedState(newValue = windowSizeClass.heightSizeClass)
    val windowWidthSizeClass by rememberUpdatedState(newValue = windowSizeClass.widthSizeClass)
    val foldingDevicePosture by LocalDevicePosture.current

    val messageCount by viewModel.uiState.collectPartialAsState(
        prop1 = MainUiState::messageCount,
        initial = 0
    )

    val notificationCountFlow = LocalNotificationCountFlow.current
    LaunchedEffect(null) {
        viewModel.send(
            MainUiIntent.NewMessage.Receive(
                com.huanchengfly.tieba.post.services.MessageBadgeStore.total()
            )
        )
        notificationCountFlow.collect {
            viewModel.send(MainUiIntent.NewMessage.Receive(it))
        }
    }

    val hideExplore by rememberPreferenceAsState(
        key = booleanPreferencesKey("hideExplore"),
        defaultValue = LocalContext.current.appPreferences.hideExplore
    )
    val defaultStart by rememberPreferenceAsState(
        key = intPreferencesKey("defaultStart"),
        defaultValue = LocalContext.current.appPreferences.defaultStart
    )
    val pageCount by remember {
        derivedStateOf {
            if (hideExplore) 3 else 4
        }
    }
    val pagerState = rememberPagerState(
        pageCount = { pageCount },
        initialPage = if (hideExplore && defaultStart > 0) defaultStart - 1 else defaultStart
    )

    LaunchedEffect(hideExplore) {
        if (pagerState.currentPage == 3 && hideExplore) {
            pagerState.scrollToPage(2)
        }
    }

    val homeViewModel = if (account != null) {
        pageViewModel<HomeUiIntent, HomeViewModel>(listOf(HomeUiIntent.Refresh))
    } else pageViewModel()

    val coroutineScope = rememberCoroutineScope()
    val themeColors = ExtendedTheme.colors
    val navigationItems by remember {
        derivedStateOf {
            listOfNotNull(
                NavigationItem(
                    id = "home",
                    icon = { MiuixIcons.Home },
                    title = { stringResource(id = R.string.title_main) },
                    content = {
                        HomePage(
                            viewModel = homeViewModel,
                            canOpenExplore = !LocalContext.current.appPreferences.hideExplore
                        ) {
                            coroutineScope.launch {
                                pagerState.scrollToPage(1)
                            }
                        }
                    }
                ),
                if (hideExplore) null
                else NavigationItem(
                    id = "explore",
                    icon = { MiuixIcons.Community },
                    title = { stringResource(id = R.string.title_explore) },
                    content = {
                        ExplorePage()
                    }
                ),
                NavigationItem(
                    id = "notification",
                    icon = { MiuixIcons.Messages },
                    title = { stringResource(id = R.string.title_notifications) },
                    badge = messageCount > 0,
                    // Phase 234: the badge carries the total
                    // unread count; it clears per category as
                    // each message tab is opened, not on tap.
                    badgeText = if (messageCount > 99) "99+"
                    else messageCount.toString(),
                    content = {
                        NotificationsPage()
                    }
                ),
                NavigationItem(
                    id = "user",
                    icon = { MiuixIcons.ContactsCircle },
                    title = { stringResource(id = R.string.title_user) },
                    content = {
                        UserPage()
                    }
                ),
            ).toImmutableList()
        }
    }
    val navigationType by remember {
        derivedStateOf {
            when (windowWidthSizeClass) {
                WindowWidthSizeClass.Compact -> {
                    MainNavigationType.BOTTOM_NAVIGATION
                }

                WindowWidthSizeClass.Medium -> {
                    MainNavigationType.NAVIGATION_RAIL
                }

                WindowWidthSizeClass.Expanded -> {
                    if (foldingDevicePosture is DevicePosture.BookPosture) {
                        MainNavigationType.NAVIGATION_RAIL
                    } else {
                        MainNavigationType.PERMANENT_NAVIGATION_DRAWER
                    }
                }

                else -> {
                    MainNavigationType.BOTTOM_NAVIGATION
                }
            }
        }
    }

    /**
     * Content inside Navigation Rail/Drawer can also be positioned at top, bottom or center for
     * ergonomics and reachability depending upon the height of the device.
     */
    val navigationContentPosition by remember {
        derivedStateOf {
            when (windowHeightSizeClass) {
                WindowHeightSizeClass.Compact -> {
                    MainNavigationContentPosition.TOP
                }

                WindowHeightSizeClass.Medium,
                WindowHeightSizeClass.Expanded -> {
                    MainNavigationContentPosition.CENTER
                }

                else -> {
                    MainNavigationContentPosition.TOP
                }
            }
        }
    }
    // Hold bottomBarVisible in a State object read only inside MainBottomBarOverlay
    // so scroll-triggered hide/show never recomposes MainPage or its pager.
    val bottomBarVisibleState = remember { mutableStateOf(true) }
    val showBottomBar = remember { { bottomBarVisibleState.value = true } }
    LaunchedEffect(pagerState.currentPage) {
        bottomBarVisibleState.value = true
    }
    val density = LocalDensity.current
    val hideThresholdPx = with(density) { 20.dp.toPx() }
    val showThresholdPx = with(density) { 14.dp.toPx() }
    val bottomBarScrollConnection = remember(hideThresholdPx, showThresholdPx) {
        object : NestedScrollConnection {
            private var scrollAccumulatedY = 0f

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (abs(consumed.y) > abs(consumed.x) && consumed.y != 0f) {
                    if ((scrollAccumulatedY > 0f && consumed.y < 0f) ||
                        (scrollAccumulatedY < 0f && consumed.y > 0f)
                    ) {
                        scrollAccumulatedY = 0f
                    }
                    scrollAccumulatedY += consumed.y
                    if (scrollAccumulatedY <= -hideThresholdPx && bottomBarVisibleState.value) {
                        bottomBarVisibleState.value = false
                        scrollAccumulatedY = 0f
                    } else if (scrollAccumulatedY >= showThresholdPx && !bottomBarVisibleState.value) {
                        bottomBarVisibleState.value = true
                        scrollAccumulatedY = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }
    val onReselected: (Int) -> Unit = {
        bottomBarVisibleState.value = true
        coroutineScope.emitGlobalEvent(
            GlobalEvent.Refresh(key = navigationItems[it].id)
        )
    }
    ProvideNavigator(navigator = navigator) {
        CompositionLocalProvider(
            LocalShowBottomBar provides showBottomBar,
            LocalFloatingBarsVisible provides bottomBarVisibleState,
        ) {
        NavigationWrapper(
            currentPosition = pagerState.currentPage,
            onChangePosition = { coroutineScope.launch { pagerState.animateScrollToPage(it) } },
            onReselected = onReselected,
            navigationItems = navigationItems,
            navigationType = navigationType,
            navigationContentPosition = navigationContentPosition
        ) {
            // HyperOS 4 shell (phase 3): true floating bottom bar. The bar is
            // an overlay on top of the pager instead of a scaffold slot, so
            // tab content extends to the real screen bottom and scrolls
            // under the capsule; each tab's list adds FloatingBarClearance
            // as bottom content padding so its last item can scroll clear.
            // Phase 5: the pager layer is recorded as a backdrop so the bar
            // can render real frosted glass over it (Kyant Backdrop). The
            // layer is seeded with the theme background so regions the
            // pager does not paint never sample transparent pixels.
            val pageBackground = themeColors.background
            val wallpaperSource = rememberWallpaperBackdropSource()
            // Phase 61: Miuix-pipeline twin recording for the morph
            // menu, published to the activity-root overlay.
            val miuixBackdrop = rememberMiuixLayerBackdrop {
                drawBackdropBase(pageBackground, wallpaperSource)
                drawContent()
            }
            ProvideTeakMorphBackdrop(miuixBackdrop)
            Box(modifier = Modifier.fillMaxSize()) {
                MyScaffold(
                    backgroundColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(bottomBarScrollConnection)
                        .miuixLayerBackdrop(miuixBackdrop),
                ) { paddingValues ->
                    LazyLoadHorizontalPager(
                        contentPadding = PaddingValues(top = paddingValues.calculateTopPadding()),
                        state = pagerState,
                        key = { navigationItems[it].id },
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.Top,
                        userScrollEnabled = false
                    ) {
                        navigationItems[it].content()
                    }
                }
                MainBottomBarOverlay(
                    isBottomNavigation = navigationType == MainNavigationType.BOTTOM_NAVIGATION,
                    visibleState = bottomBarVisibleState,
                    currentPosition = pagerState.currentPage,
                    onChangePosition = {
                        bottomBarVisibleState.value = true
                        coroutineScope.launch { pagerState.animateScrollToPage(it) }
                    },
                    onReselected = onReselected,
                    navigationItems = navigationItems,
                    themeColors = themeColors,
                    backdrop = miuixBackdrop,
                    onSearchClick = { navigator.navigate(SearchPageDestination) },
                )
            }
        }
        }
    }
    BackHandler(enabled = pagerState.currentPage != 0) {
        coroutineScope.launch {
            pagerState.scrollToPage(0)
        }
    }
}

@Composable
private fun BoxScope.MainBottomBarOverlay(
    isBottomNavigation: Boolean,
    visibleState: State<Boolean>,
    currentPosition: Int,
    onChangePosition: (Int) -> Unit,
    onReselected: (Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    themeColors: ExtendedColors,
    backdrop: MiuixLayerBackdrop,
    onSearchClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = isBottomNavigation && visibleState.value,
        enter = fadeIn(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        ) + slideInVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { it },
        ),
        exit = fadeOut(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        ) + slideOutVertically(
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            targetOffsetY = { it },
        ),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            ProgressiveBlurEdge(
                backdrop = backdrop,
                isTop = false,
                height = 108.dp,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                    )
                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    BottomNavigation(
                        currentPosition = currentPosition,
                        onChangePosition = onChangePosition,
                        onReselected = onReselected,
                        navigationItems = navigationItems,
                        themeColors = themeColors,
                        backdrop = backdrop,
                    )
                }
                FloatingSearchButton(
                    backdrop = backdrop,
                    onClick = onSearchClick,
                )
            }
        }
    }
}

