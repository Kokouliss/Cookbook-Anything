package com.cookbookanything.app.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import kotlinx.coroutines.launch
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import com.cookbookanything.app.ui.components.LocalSharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import com.cookbookanything.app.BuildConfig
import com.cookbookanything.app.MainEvent
import com.cookbookanything.app.MainViewModel
import com.cookbookanything.app.R
import com.cookbookanything.app.feature.account.AccountRoute
import com.cookbookanything.app.feature.calendar.CalendarRoute
import com.cookbookanything.app.feature.calendar.MealRoute
import com.cookbookanything.app.feature.calendar.MealViewModel
import com.cookbookanything.app.feature.categories.CategoriesRoute
import com.cookbookanything.app.feature.cook.CookModeRoute
import com.cookbookanything.app.feature.recipedetail.RecipeDetailRoute
import com.cookbookanything.app.feature.recipedetail.RecipeDetailViewModel
import com.cookbookanything.app.feature.recipeedit.RecipeEditRoute
import com.cookbookanything.app.feature.recipeedit.RecipeEditViewModel
import com.cookbookanything.app.feature.recipelist.RecipeListRoute
import com.cookbookanything.app.feature.settings.ImportGuideScreen
import com.cookbookanything.app.feature.settings.SettingsScreen
import com.cookbookanything.app.feature.shopping.ShoppingListRoute
import com.cookbookanything.app.feature.whatsnew.WhatsNew
import com.cookbookanything.app.feature.whatsnew.WhatsNewDialog
import com.cookbookanything.app.ui.components.AppIcon
import com.cookbookanything.core.domain.FreeTier

private val topLevelKeys: List<NavKey> = listOf(RecipeListKey, CalendarKey, SettingsKey)

@Composable
fun CookbookApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStack = rememberNavBackStack(RecipeListKey)
    val snackbarHostState = remember { SnackbarHostState() }
    var showPaywall by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    // Shown once after an update, and again from Settings on request.
    var showWhatsNew by rememberSaveable { mutableStateOf(WhatsNew.isUnseen(context)) }
    val importFailedMessage = stringResource(R.string.import_failed)
    val scanFailedMessage = stringResource(R.string.scan_not_recipe)
    val scanUnavailableMessage = stringResource(R.string.scan_unavailable)
    val backupSavedMessage = stringResource(R.string.backup_saved)
    val backupFailedMessage = stringResource(R.string.backup_failed)
    val nothingNewMessage = stringResource(R.string.backup_nothing_new)
    val undoLabel = stringResource(R.string.undo)
    val resources = context.resources
    val openCalendar = {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        backStack.add(CalendarKey)
        Unit
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MainEvent.OpenRecipe -> {
                    backStack.add(RecipeDetailKey(event.recipeId))
                    if (event.startCooking) backStack.add(CookModeKey(event.recipeId))
                }
                MainEvent.OpenShoppingList -> backStack.add(ShoppingListKey)
                MainEvent.OpenCalendar -> openCalendar()
                is MainEvent.NewRecipeFromText -> backStack.add(RecipeEditKey(pastedText = event.text))
                is MainEvent.NewRecipeFromPhotos -> backStack.add(RecipeEditKey(photoUris = event.uris))
                MainEvent.ImportFailed -> snackbarHostState.showSnackbar(importFailedMessage)
                is MainEvent.ScanFailed -> snackbarHostState.showSnackbar(if (event.unavailable) scanUnavailableMessage else scanFailedMessage)
                MainEvent.LimitReached -> showPaywall = true
                is MainEvent.BackupSaved ->
                    snackbarHostState.showSnackbar(if (event.success) backupSavedMessage else backupFailedMessage)
                is MainEvent.BackupRestored -> snackbarHostState.showSnackbar(
                    if (event.added == 0) {
                        nothingNewMessage
                    } else {
                        resources.getQuantityString(R.plurals.backup_restored, event.added, event.added)
                    },
                )
                // Its own coroutine, so the long wait for Undo does not hold up the events behind it.
                is MainEvent.RecipeDeleted -> launch {
                    var undone = false
                    try {
                        undone = snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.recipe_deleted, event.title),
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Long,
                        ) == SnackbarResult.ActionPerformed
                    } finally {
                        // Also when the screen is torn down mid-wait: the delete that was asked for still happens.
                        if (undone) viewModel.undoDelete(event.recipeId) else viewModel.finishDelete(event.recipeId)
                    }
                }
            }
        }
    }

    val currentKey = backStack.lastOrNull()
    Scaffold(
        bottomBar = {
            if (currentKey in topLevelKeys) {
                CookbookBottomBar(
                    currentKey = currentKey,
                    onSelect = { key ->
                        // The recipe list stays at the bottom of the stack, so Back from another tab returns to it.
                        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
                        if (key != RecipeListKey) backStack.add(key)
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // Each screen has its own Scaffold that handles the system bars.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { padding ->
        // A recipe's photo grows from its tile into the recipe page, and back.
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier
                        .padding(padding)
                        .consumeWindowInsets(padding),
                    onBack = { backStack.removeLastOrNull() },
                    transitionSpec = { pageTurn(forward = true) },
                    popTransitionSpec = { pageTurn(forward = false) },
                    predictivePopTransitionSpec = { pageTurn(forward = false) },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        entry<RecipeListKey> {
                            RecipeListRoute(
                                onAddRecipe = {
                                    if (uiState.canAddRecipe) {
                                        backStack.add(RecipeEditKey())
                                    } else {
                                        showPaywall = true
                                    }
                                },
                                onOpenRecipe = { backStack.add(RecipeDetailKey(it)) },
                                onImportRecipe = viewModel::importFile,
                                onScanRecipe = viewModel::importScan,
                                onManageCategories = { backStack.add(CategoriesKey) },
                                onOpenCalendar = { backStack.add(CalendarKey) },
                                onOpenShoppingList = { backStack.add(ShoppingListKey) },
                                backupOverdue = uiState.backup.overdue,
                                onOpenSettings = { backStack.add(SettingsKey) },
                            )
                        }
                        entry<RecipeDetailKey> { key ->
                            RecipeDetailRoute(
                                onBack = { backStack.removeLastOrNull() },
                                onEdit = { backStack.add(RecipeEditKey(key.recipeId)) },
                                onStartCooking = { servings, measurement -> backStack.add(CookModeKey(key.recipeId, servings, measurement)) },
                                onOpenRecipe = { backStack.add(RecipeDetailKey(it)) },
                                viewModel = hiltViewModel<RecipeDetailViewModel, RecipeDetailViewModel.Factory> { factory ->
                                    factory.create(key.recipeId)
                                },
                            )
                        }
                        entry<RecipeEditKey> { key ->
                            RecipeEditRoute(
                                onClose = { backStack.removeLastOrNull() },
                                onSaved = { recipeId ->
                                    backStack.removeLastOrNull()
                                    // A new recipe opens on its page; an edited one is already underneath.
                                    if (key.recipeId == null) backStack.add(RecipeDetailKey(recipeId))
                                },
                                // The link was already saved once: the editor closes and the saved recipe opens.
                                onOpenRecipe = { recipeId ->
                                    backStack.removeLastOrNull()
                                    backStack.add(RecipeDetailKey(recipeId))
                                },
                                viewModel = hiltViewModel<RecipeEditViewModel, RecipeEditViewModel.Factory> { factory ->
                                    factory.create(key.recipeId, key.pastedText, key.photoUris)
                                },
                            )
                        }
                        entry<CookModeKey> { key ->
                            CookModeRoute(
                                servings = key.servings,
                                measurement = key.measurement,
                                onClose = { backStack.removeLastOrNull() },
                                viewModel = hiltViewModel<RecipeDetailViewModel, RecipeDetailViewModel.Factory> { factory ->
                                    factory.create(key.recipeId)
                                },
                            )
                        }
                        entry<ShoppingListKey> {
                            ShoppingListRoute(onBack = { backStack.removeLastOrNull() }, onPlanMeal = openCalendar, onOpenRecipe = { backStack.add(RecipeDetailKey(it)) })
                        }
                        entry<CategoriesKey> {
                            CategoriesRoute(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<ImportGuideKey> {
                            ImportGuideScreen(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<AccountKey> {
                            AccountRoute(onBack = { backStack.removeLastOrNull() })
                        }
                        entry<CalendarKey> {
                            CalendarRoute(
                                onOpenRecipe = { backStack.add(RecipeDetailKey(it)) },
                                onOpenShoppingList = { backStack.add(ShoppingListKey) },
                                onOpenMeal = { recipeIds, serveAt -> backStack.add(MealKey(recipeIds, serveAt)) },
                            )
                        }
                        entry<MealKey> { key ->
                            MealRoute(
                                serveAt = key.serveAt,
                                onBack = { backStack.removeLastOrNull() },
                                viewModel = hiltViewModel<MealViewModel, MealViewModel.Factory> { factory -> factory.create(key.recipeIds) },
                            )
                        }
                        entry<SettingsKey> {
                            SettingsScreen(
                                recipeCount = uiState.recipeCount,
                                unlocked = uiState.unlocked,
                                onUnlock = { showPaywall = true },
                                onManageCategories = { backStack.add(CategoriesKey) },
                                onOpenImportGuide = { backStack.add(ImportGuideKey) },
                                translateImports = uiState.translateImports,
                                onTranslateImports = viewModel::setTranslateImports,
                                onSaveBackup = viewModel::saveBackup,
                                onRestoreBackup = viewModel::importFile,
                                backup = uiState.backup,
                                onPickBackupFolder = viewModel::setBackupFolder,
                                onClearBackupFolder = viewModel::clearBackupFolder,
                                account = uiState.account,
                                onOpenAccount = { backStack.add(AccountKey) },
                                onSignOut = viewModel::signOut,
                                onShowWhatsNew = { showWhatsNew = true },
                            )
                        }
                    },
                )
            }
        }
    }

    if (showWhatsNew) {
        WhatsNewDialog(
            onDismiss = {
                WhatsNew.markSeen(context)
                showWhatsNew = false
            },
        )
    }

    if (showPaywall) {
        PaywallDialog(
            onUnlock = {
                viewModel.unlock()
                showPaywall = false
            },
            onDismiss = { showPaywall = false },
        )
    }
}

@Composable
internal fun CookbookBottomBar(currentKey: NavKey?, onSelect: (NavKey) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = currentKey == RecipeListKey,
            onClick = { onSelect(RecipeListKey) },
            icon = { TabIcon(R.drawable.ic_cookbook, R.drawable.ic_cookbook_filled, currentKey == RecipeListKey) },
            label = { Text(stringResource(R.string.tab_recipes)) },
        )
        NavigationBarItem(
            selected = currentKey == CalendarKey,
            onClick = { onSelect(CalendarKey) },
            icon = { TabIcon(R.drawable.ic_calendar, R.drawable.ic_calendar_filled, currentKey == CalendarKey) },
            label = { Text(stringResource(R.string.tab_calendar)) },
        )
        NavigationBarItem(
            selected = currentKey == SettingsKey,
            onClick = { onSelect(SettingsKey) },
            icon = { TabIcon(R.drawable.ic_settings, R.drawable.ic_settings_filled, currentKey == SettingsKey) },
            label = { Text(stringResource(R.string.tab_settings)) },
        )
    }
}

/** Outline while the tab is closed, filled while it is open: the shape says it as well as the colour. */
@Composable
private fun TabIcon(outline: Int, filled: Int, selected: Boolean) {
    Crossfade(targetState = selected, label = "tab icon") { on ->
        AppIcon(if (on) filled else outline, contentDescription = null)
    }
}

@Composable
private fun PaywallDialog(onUnlock: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { AppIcon(R.drawable.ic_lock, contentDescription = null) },
        title = { Text(stringResource(R.string.paywall_title)) },
        text = { Text(stringResource(R.string.paywall_text, FreeTier.RECIPE_LIMIT)) },
        confirmButton = {
            // shortcut: test builds unlock for free until Google Play Billing is wired in
            if (BuildConfig.DEBUG) {
                TextButton(onClick = onUnlock) { Text(stringResource(R.string.paywall_unlock_test)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

private const val PAGE_TURN_MILLIS = 220

/** A screen comes in from the right like a page turned forward, and goes back the other way. */
private fun pageTurn(forward: Boolean): ContentTransform {
    val direction = if (forward) 1 else -1
    return (fadeIn(tween(PAGE_TURN_MILLIS)) + slideInHorizontally(tween(PAGE_TURN_MILLIS)) { direction * it / 12 })
        .togetherWith(fadeOut(tween(PAGE_TURN_MILLIS)) + slideOutHorizontally(tween(PAGE_TURN_MILLIS)) { -direction * it / 12 })
}
