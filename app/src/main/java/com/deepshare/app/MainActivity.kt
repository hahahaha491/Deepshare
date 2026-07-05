package com.deepshare.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.deepshare.app.ui.AppViewModel
import com.deepshare.app.ui.AuthScreen
import com.deepshare.app.ui.CommentsScreen
import com.deepshare.app.ui.CommunityScreen
import com.deepshare.app.ui.FeedScreen
import com.deepshare.app.ui.PlansScreen
import com.deepshare.app.ui.PlayerScreen
import com.deepshare.app.ui.ProfileScreen
import com.deepshare.app.ui.UploadScreen
import com.google.android.gms.ads.MobileAds
import com.stripe.android.PaymentConfiguration

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PaymentConfiguration.init(applicationContext, BuildConfig.STRIPE_PK)
        Thread { MobileAds.initialize(this) }.start()
        setContent { DeepShareApp() }
    }
}

@Composable
fun DeepShareApp() {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) darkColorScheme(primary = Color(0xFFEF5350))
        else lightColorScheme(primary = Color(0xFFD32F2F)),
    ) {
        val vm: AppViewModel = viewModel()
        val nav = rememberNavController()
        val backStack by nav.currentBackStackEntryAsState()
        val route = backStack?.destination?.route

        val bottomRoutes = listOf(
            Triple("feed", "Beranda", Icons.Filled.Home),
            Triple("upload", "Upload", Icons.Filled.AddCircle),
            Triple("community", "Komunitas", Icons.Filled.Groups),
            Triple("profile", "Profil", Icons.Filled.Person),
        )
        val showBar = route in bottomRoutes.map { it.first }

        Scaffold(
            bottomBar = {
                if (showBar) {
                    NavigationBar {
                        bottomRoutes.forEach { (r, label, icon) ->
                            NavigationBarItem(
                                selected = route == r,
                                onClick = {
                                    nav.navigate(r) {
                                        popUpTo("feed") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = if (vm.session.username != null) "feed" else "auth",
                modifier = Modifier.padding(padding),
            ) {
                composable("auth") {
                    AuthScreen(vm) {
                        nav.navigate("feed") { popUpTo("auth") { inclusive = true } }
                    }
                }
                composable("feed") {
                    FeedScreen(
                        vm,
                        onOpenPost = { nav.navigate("post/${it.id}") },
                        onOpenComments = { nav.navigate("comments/${it.id}") },
                    )
                }
                composable("post/{id}") { entry ->
                    val id = entry.arguments?.getString("id")
                    val post = vm.feed.find { it.id == id }
                    if (post != null) PlayerScreen(vm, post) else Text("Post tidak ditemukan")
                }
                composable("comments/{id}") { entry ->
                    val id = entry.arguments?.getString("id") ?: return@composable
                    CommentsScreen(vm, id)
                }
                composable("upload") {
                    UploadScreen(vm) {
                        vm.refreshFeed()
                        nav.navigate("feed") { launchSingleTop = true }
                    }
                }
                composable("community") { CommunityScreen(vm) }
                composable("profile") {
                    ProfileScreen(
                        vm,
                        onPlans = { nav.navigate("plans") },
                        onLogout = {
                            nav.navigate("auth") { popUpTo("feed") { inclusive = true } }
                        },
                    )
                }
                composable("plans") { PlansScreen(vm) }
            }
        }
    }
}
