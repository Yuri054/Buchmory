package com.buchmory.app.ui

import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.buchmory.app.BuchmoryApplication
import com.buchmory.app.data.BookSearchResult
import com.buchmory.app.ui.add.AddBookSheet
import com.buchmory.app.ui.book.BookDetailScreen
import com.buchmory.app.ui.edit.EditBookScreen
import com.buchmory.app.ui.home.HomeScreen
import com.buchmory.app.ui.insights.InsightsScreen
import com.buchmory.app.ui.library.LibraryScreen
import com.buchmory.app.ui.log.LogSessionScreen
import com.buchmory.app.ui.notes.NotesScreen
import com.buchmory.app.ui.search.SearchScreen
import com.buchmory.app.ui.settings.SettingsScreen
import com.buchmory.app.ui.update.UpdateDialog
import com.buchmory.app.data.GildroidManager
import com.buchmory.app.ui.words.WordEditScreen

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val NOTES = "notes"
    const val INSIGHTS = "insights"
    const val SETTINGS = "settings"
    const val BOOK = "book/{bookId}"
    const val SEARCH = "search?query={query}"
    const val EDIT = "edit?bookId={bookId}&draft={draft}"
    const val LOG = "log/{bookId}?sessionId={sessionId}"
    const val WORD = "word?wordId={wordId}&bookId={bookId}"

    fun book(id: Long) = "book/$id"
    fun search(query: String? = null) = if (query == null) "search" else "search?query=${Uri.encode(query)}"
    fun edit(id: Long? = null) = if (id == null) "edit" else "edit?bookId=$id"
    fun log(bookId: Long, sessionId: Long? = null) =
        if (sessionId == null) "log/$bookId" else "log/$bookId?sessionId=$sessionId"
    fun word(wordId: Long? = null, bookId: Long? = null) = buildString {
        append("word")
        val params = listOfNotNull(wordId?.let { "wordId=$it" }, bookId?.let { "bookId=$it" })
        if (params.isNotEmpty()) append("?").append(params.joinToString("&"))
    }
    fun editDraft(result: BookSearchResult) = "edit?draft=${Uri.encode(result.toJson())}"
}

private enum class TopLevel(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME(Routes.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    LIBRARY(Routes.LIBRARY, "Library", Icons.Outlined.LocalLibrary, Icons.Filled.LocalLibrary),
    NOTES(Routes.NOTES, "Notes", Icons.Outlined.EditNote, Icons.Filled.EditNote),
    INSIGHTS(Routes.INSIGHTS, "Insights", Icons.Outlined.Insights, Icons.Filled.Insights),
}

@Composable
fun BuchmoryAppUi() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TopLevel.entries.any { it.route == currentRoute }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    val app = LocalContext.current.applicationContext as BuchmoryApplication
    val updater = app.updater
    val snackbar = remember { SnackbarHostState() }
    // After a reading log, say when the book should be finished at this pace.
    LaunchedEffect(Unit) {
        app.repository.logMessages.collect { snackbar.showSnackbar(it, withDismissAction = true, duration = SnackbarDuration.Long) }
    }
    // A book just finished, from any screen: celebrate it.
    var celebrating by remember { mutableStateOf<com.buchmory.app.data.Book?>(null) }
    LaunchedEffect(Unit) { app.repository.finishedBooks.collect { celebrating = it } }
    celebrating?.let { b -> androidx.compose.runtime.key(b.id) { com.buchmory.app.ui.components.FinishCelebration(b, onDone = { celebrating = null }) } }
    // Quietly look for a new release once per app start, unless Gildroid Manager keeps Buchmory up to date.
    LaunchedEffect(Unit) { if (!GildroidManager.isInstalled(app)) updater.check(silent = true) }
    UpdateDialog(updater)

    Scaffold(
        // Each screen draws its own top bar and handles system insets itself.
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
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
            startDestination = Routes.HOME,
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    onBookClick = { navController.navigate(Routes.book(it)) },
                    onAddBook = { showAddSheet = true },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onLogReading = { navController.navigate(Routes.log(it)) },
                    onAddWord = { navController.navigate(Routes.word(bookId = it)) },
                )
            }
            composable(Routes.LIBRARY) {
                LibraryScreen(
                    onBookClick = { navController.navigate(Routes.book(it)) },
                    onAddBook = { showAddSheet = true },
                )
            }
            composable(Routes.NOTES) {
                NotesScreen(
                    onBookClick = { navController.navigate(Routes.book(it)) },
                    onOpenWord = { navController.navigate(Routes.word(wordId = it)) },
                    onAddWord = { navController.navigate(Routes.word()) },
                )
            }
            composable(Routes.INSIGHTS) {
                InsightsScreen(onBookClick = { navController.navigate(Routes.book(it)) })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onCheckForUpdates = { updater.check(silent = false) },
                )
            }
            composable(
                Routes.BOOK,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType }),
            ) {
                BookDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate(Routes.edit(it)) },
                    onLogReading = { navController.navigate(Routes.log(it)) },
                    onEditSession = { bookId, sessionId -> navController.navigate(Routes.log(bookId, sessionId)) },
                    onAddWord = { navController.navigate(Routes.word(bookId = it)) },
                    onOpenWord = { navController.navigate(Routes.word(wordId = it)) },
                )
            }
            composable(
                Routes.LOG,
                arguments = listOf(
                    navArgument("bookId") { type = NavType.LongType },
                    navArgument("sessionId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) {
                LogSessionScreen(onClose = { navController.popBackStack() })
            }
            composable(
                Routes.WORD,
                arguments = listOf(
                    navArgument("wordId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument("bookId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
            ) {
                WordEditScreen(onClose = { navController.popBackStack() })
            }
            composable(
                Routes.SEARCH,
                arguments = listOf(
                    navArgument("query") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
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
                            navController.popBackStack(navController.graph.findStartDestination().id, inclusive = false)
                            navController.navigate(Routes.book(id))
                        } else {
                            navController.popBackStack()
                        }
                    },
                )
            }
        }
    }

    if (showAddSheet) {
        AddBookSheet(
            onDismiss = { showAddSheet = false },
            onSearch = { navController.navigate(Routes.search()) },
            onScanned = { isbn -> navController.navigate(Routes.search(isbn)) },
            onManual = { navController.navigate(Routes.edit()) },
        )
    }
}
