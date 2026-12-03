package com.example.ui.screens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil.Coil
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.R
import com.example.data.model.CategoryType
import com.example.data.remote.CatalogRepository
import com.example.data.remote.StreamService
import com.example.data.repository.UserRepository
import com.example.data.repository.WatchHistoryRepository
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.components.CinePlusLogo
import com.example.ui.components.CrimsonGlowBackground
import com.example.ui.components.GlassContainer
import com.example.ui.components.GlassPillButton
import com.example.ui.components.formatSeconds
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderHighlight
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CategoryViewModel
import com.example.ui.viewmodel.DetailsViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.SearchViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object CineRoutes {
    const val HOME = "home"
    const val CATEGORY = "category/{categoryId}"
    const val SEARCH = "search"
    const val DETAILS = "details/{type}/{id}?season={season}&episode={episode}"

    fun category(cat: CategoryType) = "category/${cat.routeId}"
    fun details(id: Int, type: String, season: Int? = null, episode: Int? = null): String {
        val base = "details/$type/$id"
        return if (season != null && episode != null) {
            "$base?season=$season&episode=$episode"
        } else {
            base
        }
    }
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val category: CategoryType? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainShell(
    currentUserId: String,
    catalogRepository: CatalogRepository,
    streamService: StreamService,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    remember(appContext) {
        val loader = ImageLoader.Builder(appContext)
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(appContext.cacheDir.resolve("cineplus_img_cache"))
                    .maxSizePercent(0.03)
                    .build()
            }
            .crossfade(220)
            .build()
        Coil.setImageLoader(loader)
        true
    }
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentCategoryArg = backStackEntry?.arguments?.getString("categoryId")

    val databaseId = remember(appContext) {
        appContext.getString(R.string.firestore_database_id)
    }
    val firestore = remember(databaseId) {
        FirebaseFirestore.getInstance(databaseId)
    }
    val userRepository = remember(firestore) { UserRepository(firestore) }
    val watchHistoryRepository = remember(firestore) { WatchHistoryRepository(firestore) }

    val homeViewModel: HomeViewModel = viewModel(
        key = "home_$currentUserId",
        factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    catalogRepository = catalogRepository,
                    watchHistoryRepository = watchHistoryRepository,
                    userRepository = userRepository,
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val userProfile by homeViewModel.userProfile.collectAsStateWithLifecycle()
    val allHistory by homeViewModel.allHistory.collectAsStateWithLifecycle()
    val firebaseUser = remember(currentUserId) { Firebase.auth.currentUser }

    var showAccountSheet by remember { mutableStateOf(false) }

    val tabs = remember {
        listOf(
            NavTab(CineRoutes.HOME, "Início", Icons.Filled.Home, Icons.Outlined.Home),
            NavTab(CineRoutes.category(CategoryType.MOVIES), "Filmes", Icons.Filled.Movie, Icons.Outlined.Movie, CategoryType.MOVIES),
            NavTab(CineRoutes.category(CategoryType.SERIES), "Séries", Icons.Filled.Tv, Icons.Outlined.Tv, CategoryType.SERIES),
            NavTab(CineRoutes.category(CategoryType.ANIMES), "Animes", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, CategoryType.ANIMES),
            NavTab(CineRoutes.category(CategoryType.CARTOONS), "Desenhos", Icons.Filled.Palette, Icons.Outlined.Palette, CategoryType.CARTOONS),
        )
    }

    val isTopLevelRoute = currentRoute == CineRoutes.HOME || currentRoute?.startsWith("category/") == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        CrimsonGlowBackground {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && isTopLevelRoute) {
                    NavigationRail(
                        containerColor = ObsidianBg.copy(alpha = 0.92f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .fillMaxHeight()
                            .border(1.dp, GlassBorder),
                    ) {
                        Spacer(Modifier.height(16.dp))
                        tabs.forEach { tab ->
                            val selected = isTabSelected(tab, currentRoute, currentCategoryArg)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(CineRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = CrimsonPrimary,
                                    indicatorColor = CrimsonPrimary.copy(alpha = 0.25f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                ),
                            )
                        }
                    }
                }

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        if (isTopLevelRoute) {
                            GlassTopNavbar(
                                photoUrl = userProfile?.photoUrl ?: firebaseUser?.photoUrl?.toString(),
                                onLogoClick = {
                                    navController.navigate(CineRoutes.HOME) {
                                        popUpTo(CineRoutes.HOME) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onSearchClick = {
                                    navController.navigate(CineRoutes.SEARCH) {
                                        launchSingleTop = true
                                    }
                                },
                                onAccountClick = { showAccountSheet = true },
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail && isTopLevelRoute) {
                            Surface(
                                color = Color(0xEA09090D),
                                border = BorderStroke(1.dp, GlassBorder),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                NavigationBar(
                                    containerColor = Color.Transparent,
                                    modifier = Modifier.navigationBarsPadding(),
                                ) {
                                    tabs.forEach { tab ->
                                        val selected = isTabSelected(tab, currentRoute, currentCategoryArg)
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                navController.navigate(tab.route) {
                                                    popUpTo(CineRoutes.HOME) { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = Color.White,
                                                selectedTextColor = CrimsonPrimary,
                                                indicatorColor = CrimsonPrimary.copy(alpha = 0.28f),
                                                unselectedIconColor = TextMuted,
                                                unselectedTextColor = TextMuted,
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.label.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    val pageEasing = CubicBezierEasing(0.2f, 0.72f, 0.2f, 1f)
                    NavHost(
                        navController = navController,
                        startDestination = CineRoutes.HOME,
                        enterTransition = {
                            fadeIn(tween(340, easing = pageEasing)) +
                                scaleIn(initialScale = 0.97f, animationSpec = tween(360, easing = pageEasing))
                        },
                        exitTransition = {
                            fadeOut(tween(240, easing = pageEasing))
                        },
                        popEnterTransition = {
                            fadeIn(tween(320, easing = pageEasing))
                        },
                        popExitTransition = {
                            fadeOut(tween(240, easing = pageEasing)) +
                                scaleOut(targetScale = 0.97f, animationSpec = tween(260, easing = pageEasing))
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        composable(CineRoutes.HOME) {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onOpenDetails = { id, type, season, episode ->
                                    navController.navigate(CineRoutes.details(id, type, season, episode))
                                },
                                onSelectCategory = { cat ->
                                    navController.navigate(CineRoutes.category(cat)) {
                                        popUpTo(CineRoutes.HOME) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }

                        composable(
                            route = CineRoutes.CATEGORY,
                            arguments = listOf(navArgument("categoryId") { type = NavType.StringType }),
                        ) { entry ->
                            val catId = entry.arguments?.getString("categoryId") ?: CategoryType.MOVIES.routeId
                            val categoryType = CategoryType.fromRouteId(catId)
                            val catVm: CategoryViewModel = viewModel(
                                key = "cat_${currentUserId}_$catId",
                                factory = viewModelFactory {
                                    initializer {
                                        CategoryViewModel(
                                            catalogRepository = catalogRepository,
                                            initialCategory = categoryType,
                                        )
                                    }
                                },
                            )
                            CategoryScreen(
                                viewModel = catVm,
                                onOpenDetails = { id, type ->
                                    navController.navigate(CineRoutes.details(id, type))
                                },
                            )
                        }

                        composable(CineRoutes.SEARCH) {
                            val searchVm: SearchViewModel = viewModel(
                                key = "search_$currentUserId",
                                factory = viewModelFactory {
                                    initializer { SearchViewModel(catalogRepository) }
                                },
                            )
                            SearchScreen(
                                viewModel = searchVm,
                                onBack = { navController.popBackStack() },
                                onOpenDetails = { id, type ->
                                    navController.navigate(CineRoutes.details(id, type))
                                },
                                modifier = Modifier.statusBarsPadding(),
                            )
                        }

                        composable(
                            route = CineRoutes.DETAILS,
                            arguments = listOf(
                                navArgument("type") { type = NavType.StringType },
                                navArgument("id") { type = NavType.IntType },
                                navArgument("season") {
                                    type = NavType.IntType
                                    defaultValue = -1
                                },
                                navArgument("episode") {
                                    type = NavType.IntType
                                    defaultValue = -1
                                },
                            ),
                        ) { entry ->
                            val type = entry.arguments?.getString("type") ?: "movie"
                            val id = entry.arguments?.getInt("id") ?: 0
                            val seasonArg = entry.arguments?.getInt("season")?.takeIf { it >= 0 }
                            val episodeArg = entry.arguments?.getInt("episode")?.takeIf { it > 0 }
                            val detailsVm: DetailsViewModel = viewModel(
                                key = "details_${currentUserId}_${type}_${id}_${seasonArg}_${episodeArg}",
                                factory = viewModelFactory {
                                    initializer {
                                        DetailsViewModel(
                                            catalogRepository = catalogRepository,
                                            streamService = streamService,
                                            watchHistoryRepository = watchHistoryRepository,
                                            currentUserId = currentUserId,
                                            tmdbId = id,
                                            mediaType = type,
                                            initialSeason = seasonArg,
                                            initialEpisode = episodeArg,
                                        )
                                    }
                                },
                            )
                            DetailsScreen(
                                viewModel = detailsVm,
                                onBack = { navController.popBackStack() },
                                onOpenDetails = { nextId, nextType ->
                                    navController.navigate(CineRoutes.details(nextId, nextType))
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountSheet) {
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val scope = rememberCoroutineScope()
        ModalBottomSheet(
            onDismissRequest = { showAccountSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF101016),
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AccountAvatar(
                        photoUrl = userProfile?.photoUrl ?: firebaseUser?.photoUrl?.toString(),
                        sizeDp = 52,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile?.displayName ?: firebaseUser?.displayName ?: "Cinéfilo Google",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        val email = userProfile?.email ?: firebaseUser?.email
                        if (!email.isNullOrBlank()) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = "Histórico sincronizado na nuvem",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonPrimary,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Histórico Recente (${allHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                    if (allHistory.isNotEmpty()) {
                        GlassPillButton(
                            onClick = { homeViewModel.clearAllHistory() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = CrimsonPrimary, modifier = Modifier.size(15.dp))
                                Text("Limpar", style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }
                }

                if (allHistory.isEmpty()) {
                    GlassContainer(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Você ainda não assistiu nada. Quando iniciar um filme ou série, o ponto exato será salvo automaticamente aqui.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(allHistory.take(15), key = { it.id }) { hist ->
                            GlassContainer(
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAccountSheet = false
                                        navController.navigate(
                                            CineRoutes.details(hist.tmdbId, hist.type, hist.seasonNumber, hist.episodeNumber)
                                        )
                                    },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = hist.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val ep = if (hist.type == "tv" && hist.seasonNumber != null && hist.episodeNumber != null) {
                                            "T${hist.seasonNumber}:E${hist.episodeNumber} · "
                                        } else {
                                            ""
                                        }
                                        Text(
                                            text = "$ep${formatSeconds(hist.progress)} / ${formatSeconds(hist.duration)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        text = "${hist.percentage.toInt()}%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = CrimsonPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                GlassPillButton(
                    onClick = {
                        showAccountSheet = false
                        GoogleAuthHelper.signOut(credentialManager, scope)
                    },
                    selected = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Sair da Conta Google", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTopNavbar(
    photoUrl: String?,
    onLogoClick: () -> Unit,
    onSearchClick: () -> Unit,
    onAccountClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        GlassContainer(
            strong = true,
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CinePlusLogo(
                    compact = true,
                    modifier = Modifier.clickable(onClick = onLogoClick),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, GlassBorderHighlight, CircleShape)
                            .testTag("top_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Buscar",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onAccountClick)
                            .testTag("account_avatar_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        AccountAvatar(photoUrl = photoUrl, sizeDp = 38)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountAvatar(
    photoUrl: String?,
    sizeDp: Int,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(CrimsonPrimary.copy(alpha = 0.25f))
            .border(1.5.dp, CrimsonPrimary.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (!photoUrl.isNullOrBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Conta Google",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = "Conta Google",
                tint = Color.White,
                modifier = Modifier.size((sizeDp * 0.55f).dp),
            )
        }
    }
}

private fun isTabSelected(
    tab: NavTab,
    currentRoute: String?,
    currentCategoryArg: String?,
): Boolean {
    return if (tab.category == null) {
        currentRoute == CineRoutes.HOME
    } else {
        currentRoute?.startsWith("category/") == true && currentCategoryArg == tab.category.routeId
    }
}
