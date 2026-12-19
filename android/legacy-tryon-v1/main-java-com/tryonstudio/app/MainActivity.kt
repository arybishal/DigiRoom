package com.tryonstudio.app

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.tryonstudio.app.data.*
import com.tryonstudio.app.ui.*

class TryOnApp : Application() {
    lateinit var repository: StudioRepository
    override fun onCreate() {
        super.onCreate()
        repository = RemoteRepository(this, SessionStore(this))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as TryOnApp).repository
        setContent { StudioTheme { AppRoot(repo) } }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AppRoot(repo: StudioRepository) {
    val authVm: AuthVm = viewModel(factory = vmFactory { AuthVm(repo) })
    val session by authVm.session.collectAsState(initial = null)
    var onboarded by remember { mutableStateOf(false) }

    when {
        session == null -> Box(Modifier.padding()) { LoadingState() }
        !session!!.loggedIn && !onboarded -> OnboardingScreen { onboarded = true }
        !session!!.loggedIn -> AuthScreen(authVm)
        else -> MainScaffold(repo, session!!)
    }
}

@Composable
fun MainScaffold(repo: StudioRepository, session: Session) {
    val nav = rememberNavController()
    val tabs = listOf(
        Tab("home", "Home", Icons.Outlined.Home),
        Tab("models", "Models", Icons.Outlined.Person),
        Tab("tryon", "Try-On", Icons.Outlined.AutoAwesome),
        Tab("gallery", "Gallery", Icons.Outlined.GridView),
        Tab("settings", "Settings", Icons.Outlined.Settings)
    )
    val current by nav.currentBackStackEntryAsState()
    val route = current?.destination?.route ?: "home"
    val showTabs = tabs.any { it.route == route }

    val homeVm: HomeVm = viewModel(factory = vmFactory { HomeVm(repo) })
    val modelsVm: ModelsVm = viewModel(factory = vmFactory { ModelsVm(repo) })
    val productsVm: ProductsVm = viewModel(factory = vmFactory { ProductsVm(repo) })
    val tryOnVm: TryOnVm = viewModel(factory = vmFactory { TryOnVm(repo) })
    val jobVm: JobVm = viewModel(factory = vmFactory { JobVm(repo) })
    val galleryVm: GalleryVm = viewModel(factory = vmFactory { GalleryVm(repo) })
    val providersVm: ProvidersVm = viewModel(factory = vmFactory { ProvidersVm(repo) })
    val settingsVm: SettingsVm = viewModel(factory = vmFactory { SettingsVm(repo) })

    fun goTab(r: String) = nav.navigate(r) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true; restoreState = true
    }

    Scaffold(containerColor = Tokens.Surface, bottomBar = {
        if (showTabs) NavigationBar(containerColor = Tokens.Surface, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
            tabs.forEach { tab ->
                NavigationBarItem(selected = route == tab.route, onClick = { goTab(tab.route) },
                    icon = { Icon(tab.icon, tab.label) }, label = { Text(tab.label) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Tokens.Black, selectedTextColor = Tokens.Black,
                        unselectedIconColor = Tokens.Faint, unselectedTextColor = Tokens.Faint,
                        indicatorColor = Tokens.Soft))
            }
        }
    }) { padding ->
        NavHost(nav, startDestination = "home", Modifier.padding(padding)) {
            composable("home") {
                HomeScreen(homeVm, session.displayName,
                    goTryOn = { goTab("tryon") }, goModels = { goTab("models") },
                    goProducts = { nav.navigate("products") }, goGallery = { goTab("gallery") },
                    goProviders = { nav.navigate("providers") }, openJob = { nav.navigate("job/$it") })
            }
            composable("models") { ModelsScreen(modelsVm, open = { nav.navigate("model/$it") }, add = { nav.navigate("model/add") }) }
            composable("model/add") {
                AddModelScreen(modelsVm, repo, back = { nav.popBackStack() },
                    done = { nav.navigate("model/$it") { popUpTo("models") } })
            }
            composable("model/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                ModelDetailScreen(modelsVm, e.arguments!!.getString("id")!!, repo,
                    back = { nav.popBackStack() }, useInTryOn = { goTab("tryon") })
            }
            composable("products") {
                ProductsScreen(productsVm, open = { nav.navigate("product/$it") },
                    add = { nav.navigate("product/add") }, back = { nav.popBackStack() })
            }
            composable("product/add") {
                AddProductScreen(productsVm, repo, back = { nav.popBackStack() },
                    done = { nav.navigate("product/$it") { popUpTo("products") } })
            }
            composable("product/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                ProductDetailScreen(productsVm, e.arguments!!.getString("id")!!, repo,
                    back = { nav.popBackStack() }, useInTryOn = { goTab("tryon") })
            }
            composable("tryon") {
                TryOnScreen(tryOnVm, openJob = { nav.navigate("job/$it") },
                    goProviders = { nav.navigate("providers") }, goModels = { goTab("models") },
                    goProducts = { nav.navigate("products") })
            }
            composable("job/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                JobScreen(jobVm, e.arguments!!.getString("id")!!, back = { nav.popBackStack() },
                    openJob = { nav.navigate("job/$it") })
            }
            composable("gallery") { GalleryScreen(galleryVm, openJob = { nav.navigate("job/$it") }, goTryOn = { goTab("tryon") }) }
            composable("providers") { ProvidersScreen(providersVm, back = { nav.popBackStack() }) }
            composable("settings") { SettingsScreen(settingsVm, goProviders = { nav.navigate("providers") }) }
        }
    }
}

inline fun <reified T : androidx.lifecycle.ViewModel> vmFactory(crossinline create: () -> T) =
    object : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <V : androidx.lifecycle.ViewModel> create(modelClass: Class<V>): V = create() as V
    }
