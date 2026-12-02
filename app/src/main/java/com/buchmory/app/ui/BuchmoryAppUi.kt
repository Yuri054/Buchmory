package com.buchmory.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.buchmory.app.data.BookSearchResult
import com.buchmory.app.ui.book.BookDetailScreen
import com.buchmory.app.ui.calendar.CalendarScreen
import com.buchmory.app.ui.edit.EditBookScreen
import com.buchmory.app.ui.library.LibraryScreen
import com.buchmory.app.ui.search.SearchScreen
import com.buchmory.app.ui.stats.StatsScreen

object Routes {
    const val LIBRARY = "library"
    const val CALENDAR = "calendar"
    const val STATS = "stats"
    const val BOOK = "book/{bookId}"
    const val SEARCH = "search"
    const val EDIT = "edit?bookId={bookId}&draft={draft}"

    fun book(id: Long) = "book/$id"
    fun edit(id: Long? = null) = if (id == null) "edit" else "edit?bookId=$id"
    fun editDraft(result: BookSearchResult) = "edit?draft=${Uri.encode(result.toJson())}"
}

private enum class TopLevel(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    LIBRARY(Routes.LIBRARY, "Library", Icons.Outlined.LocalLibrary, Icons.Filled.LocalLibrary),
    CALENDAR(Routes.CALENDAR, "Calendar", Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    STATS(Routes.STATS, "Stats", Icons.Outlined.BarChart, Icons.Filled.BarChart),
}

@Composable
fun BuchmoryAppUi() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevel.entries.any { it.route == currentRoute }

    Scaffold(
        // Each screen draws its own top bar and handles system insets itself.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevel.entries.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null) },
                            label = { Text(dest.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    onBookClick = { navController.navigate(Routes.book(it)) },
                    onAddBook = { navController.navigate(Routes.SEARCH) },
                )
            }
            composable(Routes.CALENDAR) {
                CalendarScreen(onBookClick = { navController.navigate(Routes.book(it)) })
            }
            composable(Routes.STATS) {
                StatsScreen(onBookClick = { navController.navigate(Routes.book(it)) })
            }
            composable(
                Routes.BOOK,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
            ) {
                BookDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(Routes.edit(it)) },
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    onBack = { navController.popBackStack() },
                    onPick = { navController.navigate(Routes.editDraft(it)) },
                    onAddManually = { navController.navigate(Routes.edit()) },
                )
            }
            composable(
                Routes.EDIT,
                arguments = listOf(
                    navArgument("bookId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("draft") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                EditBookScreen(
                    onClose = { navController.popBackStack() },
                    onSaved = { id, isNew ->
                        if (isNew) {
                            // Leave search and the form behind; land on the new book.
                            navController.popBackStack(Routes.LIBRARY, inclusive = false)
                            navController.navigate(Routes.book(id))
                        } else {
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
    }
}
