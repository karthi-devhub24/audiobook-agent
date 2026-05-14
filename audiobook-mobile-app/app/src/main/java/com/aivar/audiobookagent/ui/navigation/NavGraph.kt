package com.aivar.audiobookagent.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aivar.audiobookagent.ui.book.BookScreen
import com.aivar.audiobookagent.ui.library.LibraryScreen

sealed class Screen(val route: String) {
    object Library : Screen("library")
    object Book : Screen("book/{bookId}") {
        fun createRoute(bookId: String) = "book/$bookId"
    }
}

@Composable
fun NavGraph() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Library.route
    ) {
        composable(Screen.Library.route) {
            LibraryScreen(
                onOpenBook = { bookId ->
                    navController.navigate(Screen.Book.createRoute(bookId))
                }
            )
        }

        composable(
            route = Screen.Book.route,
            arguments = listOf(navArgument("bookId") { type = NavType.StringType })
        ) { backStackEntry ->
            val bookId = backStackEntry.arguments?.getString("bookId") ?: return@composable
            BookScreen(
                bookId = bookId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
