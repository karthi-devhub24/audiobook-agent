package com.aivar.audiobookagent.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aivar.audiobookagent.ui.book.BookScreen
import com.aivar.audiobookagent.ui.library.LibraryScreen
import com.aivar.audiobookagent.ui.library.LibraryViewModel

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
            val libraryBackStackEntry = remember(backStackEntry) {
                navController.getBackStackEntry(Screen.Library.route)
            }
            val libraryViewModel: LibraryViewModel = hiltViewModel(libraryBackStackEntry)
            BookScreen(
                bookId = bookId,
                onBack = { navController.popBackStack() },
                libraryViewModel = libraryViewModel
            )
        }
    }
}
