package com.xavierclavel.cooknco.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.savedstate.read
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.xavierclavel.cooknco.DeepLinks
import com.xavierclavel.cooknco.PushNotifications
import com.xavierclavel.cooknco.di.AppGraph
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import com.xavierclavel.cooknco.data.AccountSettings
import com.xavierclavel.cooknco.ui.auth.AuthState
import com.xavierclavel.cooknco.ui.auth.AuthViewModel
import com.xavierclavel.cooknco.platform.EnsureNotificationPermission
import com.xavierclavel.cooknco.platform.rememberUrlOpener
import com.xavierclavel.cooknco.ui.auth.EmailVerificationSentScreen
import com.xavierclavel.cooknco.ui.auth.LoginScreen
import com.xavierclavel.cooknco.ui.auth.SignupScreen
import com.xavierclavel.cooknco.ui.cookbook.CookbookEditScreen
import com.xavierclavel.cooknco.ui.cookbook.CookbookEditViewModel
import com.xavierclavel.cooknco.ui.cookbook.CookbookScreen
import com.xavierclavel.cooknco.ui.cookbook.CookbookViewModel
import com.xavierclavel.cooknco.ui.main.MainScreen
import com.xavierclavel.cooknco.ui.recipe.CookModeScreen
import com.xavierclavel.cooknco.ui.recipe.IngredientScreen
import com.xavierclavel.cooknco.ui.recipe.IngredientViewModel
import com.xavierclavel.cooknco.ui.recipe.RecipeEditScreen
import com.xavierclavel.cooknco.ui.user.ChangePasswordScreen
import com.xavierclavel.cooknco.ui.user.ChangePasswordViewModel
import com.xavierclavel.cooknco.ui.user.FollowListScreen
import com.xavierclavel.cooknco.ui.user.FollowListViewModel
import com.xavierclavel.cooknco.ui.user.McpClientsScreen
import com.xavierclavel.cooknco.ui.user.McpClientsViewModel
import com.xavierclavel.cooknco.ui.user.FollowTab
import com.xavierclavel.cooknco.ui.user.UserEditScreen
import com.xavierclavel.cooknco.ui.user.UserEditViewModel
import com.xavierclavel.cooknco.ui.user.UserProfileScreen
import com.xavierclavel.cooknco.ui.user.UserProfileViewModel
import com.xavierclavel.cooknco.ui.user.UserSettingsScreen
import com.xavierclavel.cooknco.ui.user.UserSettingsViewModel
import com.xavierclavel.cooknco.ui.recipe.RecipeEditViewModel
import com.xavierclavel.cooknco.ui.recipe.RecipeScreen
import com.xavierclavel.cooknco.ui.recipe.RecipesScreen
import com.xavierclavel.cooknco.ui.recipe.RecipesViewModel
import com.xavierclavel.cooknco.ui.recipe.RecipeViewModel
import com.xavierclavel.cooknco.ui.splash.SplashScreen
import com.xavierclavel.cooknco.ui.wrapped.WrappedScreen
import com.xavierclavel.cooknco.ui.wrapped.WrappedViewModel

private object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val EMAIL_VERIFICATION_SENT = "email_verification_sent"
    const val MAIN = "main"
    const val RECIPE = "recipe/{recipeId}"
    const val RECIPE_EDIT = "recipe/{recipeId}/edit"
    const val RECIPE_CREATE = "recipe/create"
    const val RECIPE_COOK_MODE = "recipe/{recipeId}/cook?servings={servings}"
    const val COOKBOOK = "cookbook/{cookbookId}"
    const val COOKBOOK_EDIT = "cookbook/{cookbookId}/edit"
    const val COOKBOOK_CREATE = "cookbook/create"
    const val USER = "user/{userId}"
    const val USER_EDIT = "user/{userId}/edit"
    const val USER_FOLLOWERS = "user/{userId}/followers"
    const val USER_FOLLOWING = "user/{userId}/following"
    const val RECIPES = "recipes"
    const val SETTINGS = "settings"
    const val PASSWORD = "settings/password"
    const val MCP_CLIENTS = "settings/mcp-clients"
    const val INGREDIENT = "ingredient/{ingredientId}"
    /** Cooknco Wrapped. Also what [WebRoutes] maps `/wrapped` to, for the announcement that opens it. */
    const val WRAPPED = "wrapped"
}

@Composable
fun AppNavigation(viewModel: AuthViewModel, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        modifier = modifier,
    ) {
        composable(Routes.SPLASH) { SplashScreen() }

        composable(Routes.LOGIN) {
            val state by viewModel.loginState.collectAsState()
            val urlOpener = rememberUrlOpener()
            LoginScreen(
                state = state,
                onEmailChange = viewModel::updateLoginEmail,
                onPasswordChange = viewModel::updateLoginPassword,
                onTogglePasswordVisibility = viewModel::toggleLoginPasswordVisibility,
                onLogin = viewModel::login,
                onNavigateToSignup = { navController.navigate(Routes.SIGNUP) },
                onForgotPassword = { /* TODO: password reset screen */ },
                onLoginWithGoogle = { viewModel.loginWithGoogle(urlOpener) },
            )
        }

        composable(Routes.SIGNUP) {
            val state by viewModel.signupState.collectAsState()
            val signupSuccess by viewModel.signupSuccess.collectAsState()
            val urlOpener = rememberUrlOpener()

            LaunchedEffect(signupSuccess) {
                if (signupSuccess) {
                    viewModel.resetSignupSuccess()
                    navController.navigate(Routes.EMAIL_VERIFICATION_SENT) {
                        popUpTo(Routes.SIGNUP) { inclusive = true }
                    }
                }
            }

            SignupScreen(
                state = state,
                onUsernameChange = viewModel::updateSignupUsername,
                onEmailChange = viewModel::updateSignupEmail,
                onPasswordChange = viewModel::updateSignupPassword,
                onConfirmPasswordChange = viewModel::updateSignupConfirmPassword,
                onTogglePasswordVisibility = viewModel::toggleSignupPasswordVisibility,
                onToggleConfirmPasswordVisibility = viewModel::toggleSignupConfirmPasswordVisibility,
                onSignup = viewModel::signup,
                onNavigateToLogin = { navController.popBackStack() },
                onSignupWithGoogle = { viewModel.loginWithGoogle(urlOpener) },
            )
        }

        composable(Routes.EMAIL_VERIFICATION_SENT) {
            EmailVerificationSentScreen(
                onBackToLogin = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.MAIN) {
            val user = (authState as? AuthState.Authenticated)?.user ?: return@composable
            MainScreen(
                user = user,
                onNavigateToSettings = { navController.navigate(Routes.SETTINGS) },
                onNavigateToUser = { userId -> navController.navigate("user/$userId") },
                onNavigateToEditProfile = { navController.navigate("user/${user.id}/edit") },
                onNavigateToFollowers = { navController.navigate("user/${user.id}/followers") },
                onNavigateToFollowing = { navController.navigate("user/${user.id}/following") },
                onNavigateToRecipe = { recipeId ->
                    navController.navigate("recipe/$recipeId")
                },
                onNavigateToEditRecipe = { recipeId ->
                    if (recipeId != null) {
                        navController.navigate("recipe/$recipeId/edit")
                    } else {
                        navController.navigate(Routes.RECIPE_CREATE)
                    }
                },
                onNavigateToIngredient = { navController.navigate("ingredient/$it") },
                onNavigateToCookbook = { id ->
                    navController.navigate("cookbook/$id")
                },
                onNavigateToEditCookbook = { id ->
                    if (id != null) {
                        navController.navigate("cookbook/$id/edit")
                    } else {
                        navController.navigate(Routes.COOKBOOK_CREATE)
                    }
                },
                onNavigateToWrapped = { navController.navigate(Routes.WRAPPED) },
            )
        }

        composable(Routes.WRAPPED) {
            val wrappedViewModel: WrappedViewModel = viewModel(factory = WrappedViewModel.factory())
            WrappedScreen(
                viewModel = wrappedViewModel,
                onClose = { navController.popBackStack() },
                onRecipeClick = { navController.navigate("recipe/$it") },
            )
        }

        composable(
            route = Routes.RECIPE,
            arguments = listOf(navArgument("recipeId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val recipeId = backStackEntry.arguments?.read { getLongOrNull("recipeId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val recipeViewModel: RecipeViewModel = viewModel(
                key = "recipe_$recipeId",
                factory = RecipeViewModel.factory(recipeId, currentUserId),
            )
            RecipeScreen(
                recipeId = recipeId,
                currentUserId = currentUserId,
                isPremium = (authState as? AuthState.Authenticated)?.user?.isPremium == true,
                onNavigateToEdit = { id -> navController.navigate("recipe/$id/edit") },
                onNavigateBack = { navController.popBackStack() },
                onNavigateToUser = { userId -> navController.navigate("user/$userId") },
                onNavigateToCookMode = { id, servings -> navController.navigate("recipe/$id/cook?servings=$servings") },
                onNavigateToIngredient = { id -> navController.navigate("ingredient/$id") },
                viewModel = recipeViewModel,
            )
        }

        composable(
            route = Routes.RECIPE_EDIT,
            arguments = listOf(navArgument("recipeId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val recipeId = backStackEntry.arguments?.read { getLongOrNull("recipeId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val editViewModel: RecipeEditViewModel = viewModel(
                key = "recipe_edit_$recipeId",
                factory = RecipeEditViewModel.factory(recipeId, currentUserId),
            )
            RecipeEditScreen(
                recipeId = recipeId,
                currentUserId = currentUserId,
                isPremium = (authState as? AuthState.Authenticated)?.user?.isPremium == true,
                onNavigateBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    // Back to the recipe the editor was opened from, which reads the recipe
                    // again as it comes back (RecipeViewModel.reloadIfStale). Pushing a fresh
                    // copy on top of it instead left the one read before the edit a back-press
                    // away — the same recipe, without the picture just given to it — between
                    // the cook and wherever they had opened it from.
                    if (!navController.popBackStack("recipe/$savedId", inclusive = false)) {
                        navController.navigate("recipe/$savedId") {
                            popUpTo("recipe/$recipeId/edit") { inclusive = true }
                        }
                    }
                },
                viewModel = editViewModel,
            )
        }

        composable(route = Routes.RECIPE_CREATE) {
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val createViewModel: RecipeEditViewModel = viewModel(
                key = "recipe_create",
                factory = RecipeEditViewModel.factory(null, currentUserId),
            )
            RecipeEditScreen(
                recipeId = null,
                currentUserId = currentUserId,
                isPremium = (authState as? AuthState.Authenticated)?.user?.isPremium == true,
                onNavigateBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    navController.navigate("recipe/$savedId") {
                        popUpTo(Routes.RECIPE_CREATE) { inclusive = true }
                    }
                },
                viewModel = createViewModel,
            )
        }

        composable(
            route = Routes.RECIPE_COOK_MODE,
            arguments = listOf(
                navArgument("recipeId") { type = NavType.LongType },
                // Optional: the timer's notification opens cook mode too, and it knows
                // nothing about how many portions are being cooked. Zero means the recipe's
                // own yield.
                navArgument("servings") { type = NavType.IntType; defaultValue = 0 },
            ),
        ) { backStackEntry ->
            val recipeId = backStackEntry.arguments?.read { getLongOrNull("recipeId") } ?: return@composable
            val servings = backStackEntry.arguments?.read { getIntOrNull("servings") } ?: 0
            CookModeScreen(
                recipeId = recipeId,
                servings = servings,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        // Cookbook create — must be declared BEFORE cookbook/{cookbookId}
        composable(route = Routes.COOKBOOK_CREATE) {
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val currentUsername = (authState as? AuthState.Authenticated)?.user?.username ?: ""
            val createViewModel: CookbookEditViewModel = viewModel(
                key = "cookbook_create",
                factory = CookbookEditViewModel.factory(
                    null,
                    currentUserId,
                    currentUsername,
                    (authState as? AuthState.Authenticated)?.user?.version ?: 0L,
                ),
            )
            CookbookEditScreen(
                cookbookId = null,
                currentUserId = currentUserId,
                currentUsername = currentUsername,
                onNavigateBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    navController.navigate("cookbook/$savedId") {
                        popUpTo(Routes.COOKBOOK_CREATE) { inclusive = true }
                    }
                },
                viewModel = createViewModel,
            )
        }

        composable(
            route = Routes.COOKBOOK,
            arguments = listOf(navArgument("cookbookId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val cookbookId = backStackEntry.arguments?.read { getLongOrNull("cookbookId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val cookbookViewModel: CookbookViewModel = viewModel(
                key = "cookbook_$cookbookId",
                factory = CookbookViewModel.factory(cookbookId, currentUserId),
            )
            CookbookScreen(
                cookbookId = cookbookId,
                currentUserId = currentUserId,
                canExport = (authState as? AuthState.Authenticated)?.user?.isPremium == true,
                onNavigateToEdit = { id -> navController.navigate("cookbook/$id/edit") },
                onNavigateBack = { navController.popBackStack() },
                onNavigateToRecipe = { recipeId -> navController.navigate("recipe/$recipeId") },
                onNavigateToUser = { userId -> navController.navigate("user/$userId") },
                viewModel = cookbookViewModel,
            )
        }

        composable(
            route = Routes.COOKBOOK_EDIT,
            arguments = listOf(navArgument("cookbookId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val cookbookId = backStackEntry.arguments?.read { getLongOrNull("cookbookId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val currentUsername = (authState as? AuthState.Authenticated)?.user?.username ?: ""
            val editViewModel: CookbookEditViewModel = viewModel(
                key = "cookbook_edit_$cookbookId",
                factory = CookbookEditViewModel.factory(
                    cookbookId,
                    currentUserId,
                    currentUsername,
                    (authState as? AuthState.Authenticated)?.user?.version ?: 0L,
                ),
            )
            CookbookEditScreen(
                cookbookId = cookbookId,
                currentUserId = currentUserId,
                currentUsername = currentUsername,
                onNavigateBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    navController.navigate("cookbook/$savedId") {
                        popUpTo("cookbook/$cookbookId/edit") { inclusive = true }
                    }
                },
                viewModel = editViewModel,
            )
        }

        // ── Recipes browse / search ───────────────────────────────────────────
        composable(Routes.RECIPES) {
            val recipesViewModel: RecipesViewModel = viewModel(
                factory = RecipesViewModel.factory(),
            )
            RecipesScreen(
                viewModel = recipesViewModel,
                onNavigateBack = { navController.popBackStack() },
                onRecipeClick = { recipeId -> navController.navigate("recipe/$recipeId") },
                onUserClick = { userId -> navController.navigate("user/$userId") },
            )
        }

        // ── User profile ──────────────────────────────────────────────────────
        composable(
            route = Routes.USER,
            arguments = listOf(navArgument("userId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.read { getLongOrNull("userId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val profileViewModel: UserProfileViewModel = viewModel(
                key = "user_$userId",
                factory = UserProfileViewModel.factory(userId, currentUserId),
            )
            UserProfileScreen(
                viewModel = profileViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEdit = { navController.navigate("user/$userId/edit") },
                onNavigateToRecipe = { recipeId -> navController.navigate("recipe/$recipeId") },
                onNavigateToSettings = null,
                onNavigateToFollowers = { navController.navigate("user/$userId/followers") },
                onNavigateToFollowing = { navController.navigate("user/$userId/following") },
            )
        }

        // Followers and Following are one screen with a switch (see FollowListScreen), so
        // both routes land on it and only differ in which tab opens.
        listOf(
            Routes.USER_FOLLOWERS to FollowTab.FOLLOWERS,
            Routes.USER_FOLLOWING to FollowTab.FOLLOWING,
        ).forEach { (route, initialTab) ->
            composable(
                route = route,
                arguments = listOf(navArgument("userId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val userId = backStackEntry.arguments?.read { getLongOrNull("userId") } ?: return@composable
                val followListViewModel: FollowListViewModel = viewModel(
                    key = "follow_list_$userId",
                    factory = FollowListViewModel.factory(userId, initialTab),
                )
                FollowListScreen(
                    viewModel = followListViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToUser = { navController.navigate("user/$it") },
                )
            }
        }

        composable(
            route = Routes.USER_EDIT,
            arguments = listOf(navArgument("userId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.read { getLongOrNull("userId") } ?: return@composable
            val editViewModel: UserEditViewModel = viewModel(
                key = "user_edit_$userId",
                factory = UserEditViewModel.factory(userId),
            )
            UserEditScreen(
                viewModel = editViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(Routes.SETTINGS) {
            val isLoggingOut by viewModel.isLoggingOut.collectAsState()
            val settingsViewModel: UserSettingsViewModel = viewModel(factory = UserSettingsViewModel.factory())
            val urlOpener = rememberUrlOpener()
            UserSettingsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToPassword = { navController.navigate(Routes.PASSWORD) },
                onNavigateToMcpClients = { navController.navigate(Routes.MCP_CLIENTS) },
                onOpenPrivacyPolicy = { urlOpener.open(WebRoutes.PRIVACY_POLICY_URL) },
                onLogout = viewModel::logout,
                // The same sign-out, because that is all that is left to do: the account the
                // session belonged to no longer exists, and `logout` tolerates a call it
                // cannot authenticate.
                onAccountDeleted = viewModel::logout,
                isLoggingOut = isLoggingOut,
            )
        }

        composable(
            route = Routes.INGREDIENT,
            arguments = listOf(navArgument("ingredientId") { type = NavType.LongType }),
        ) { backStackEntry ->
            val ingredientId = backStackEntry.arguments?.read { getLongOrNull("ingredientId") } ?: return@composable
            val currentUserId = (authState as? AuthState.Authenticated)?.user?.id ?: 0L
            val ingredientViewModel: IngredientViewModel = viewModel(
                key = "ingredient_$ingredientId",
                factory = IngredientViewModel.factory(ingredientId, currentUserId),
            )
            IngredientScreen(
                viewModel = ingredientViewModel,
                onNavigateBack = { navController.popBackStack() },
                onRecipeClick = { navController.navigate("recipe/$it") },
            )
        }

        composable(Routes.MCP_CLIENTS) {
            val mcpViewModel: McpClientsViewModel = viewModel(factory = McpClientsViewModel.factory())
            McpClientsScreen(
                viewModel = mcpViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable(Routes.PASSWORD) {
            val passwordViewModel: ChangePasswordViewModel = viewModel(factory = ChangePasswordViewModel.factory())
            ChangePasswordScreen(
                viewModel = passwordViewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }

    LaunchedEffect(authState) {
        val destination = when (authState) {
            is AuthState.Loading -> return@LaunchedEffect
            is AuthState.Authenticated -> Routes.MAIN
            is AuthState.Unauthenticated -> Routes.LOGIN
        }
        // The whole stack goes, not just the splash. Popping to SPLASH stops working the
        // moment it leaves the stack — which is on the very first transition — so signing
        // out would otherwise leave the session's screens one back-press away, and signing
        // back in would stack a second MAIN on top of the first, ViewModels and all.
        navController.navigate(destination) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    // Asked for once there is an account to notify, not on the login screen: Android shows
    // this prompt exactly once, so it is worth spending on a user who has somewhere to be
    // notified about. See EnsureNotificationPermission.
    EnsureNotificationPermission(request = authState is AuthState.Authenticated)

    /**
     * Keyed on *whether* we are signed in rather than on [authState] itself, by the three
     * effects below. The state carries the user, so re-reading the profile would otherwise
     * restart each of them — which would ask the account its settings again, cancel the
     * retries `registerCurrentDevice` needs on a fresh install, and navigate a replayed
     * route a second time.
     */
    val signedIn = authState is AuthState.Authenticated

    /**
     * Asks the account what it reads in — its language and its units — as soon as there is
     * a session to ask under.
     *
     * Here rather than on the settings screen, which is where it used to be and nowhere
     * else. Both values are cached on the handset so a launch draws in them straight away,
     * and a cache nothing but that screen refreshed went on drawing a ladder the account
     * had since changed from the web, or the one the previous account on this phone read
     * on. Opening settings repaired it on the spot, so the fault could not be seen from the
     * one screen that showed the value. See [AccountSettings].
     */
    LaunchedEffect(signedIn) {
        if (signedIn) AccountSettings.sync(AppGraph.userRepository, AppGraph.devicePreferences)
    }

    /**
     * Brings the offline copy of this cook's recipes up to date, once there is a session.
     *
     * Started and then left to itself: it fetches nothing the screens are waiting on, reports
     * nothing, and a launch that cannot reach the server simply has it do nothing. Keyed on
     * [signedIn] like the rest, so it runs once per session rather than on every recomposition
     * — and [AppGraph.offlineSync] refuses a second run of its own accord anyway, which is
     * what makes the refresh gestures safe to add later.
     *
     * The pictures on disk are read back first, before anything is drawn: [OfflineImages.resolve]
     * answers from memory because composition cannot suspend, so a launch that skipped this
     * would draw every pinned recipe from its URL and find no network behind it.
     */
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        AppGraph.offlineImages.refresh()
        val userId = (authState as? AuthState.Authenticated)?.user?.id ?: return@LaunchedEffect
        AppGraph.offlineSync.sync(userId)
    }

    /**
     * Registers this device once there is an account to register it against, and again on
     * every launch: a token can be rotated while the app is not running, in which case
     * `onNewToken` fired with no session to send it under.
     */
    LaunchedEffect(signedIn) {
        // Skipped when push is switched off for this handset (settings): registration runs
        // on every launch, so without this it would undo the switch the next morning.
        if (signedIn && AppGraph.devicePreferences.pushEnabled.first()) {
            AppGraph.pushRepository.registerCurrentDevice()
        }
    }

    /**
     * Opens what a tapped notification, or a tapped cooknco.eu link, pointed at.
     *
     * One collector for both: they carry the same routes, translated from the same paths by
     * [WebRoutes], and a link tapped while a notification is still replayed must not navigate
     * twice.
     *
     * Gated on being signed in, and replayed by both bridges, so a tap that cold-starts the
     * app waits for the session to be restored rather than bouncing off the login screen.
     */
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        merge(PushNotifications.taps, DeepLinks.routes).collect { route ->
            navController.navigate(route)
        }
    }
}
