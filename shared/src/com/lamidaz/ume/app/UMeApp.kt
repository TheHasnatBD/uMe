package com.lamidaz.ume.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeKeyboardBridge
import com.lamidaz.ume.core.components.UMeLogoMark
import com.lamidaz.ume.core.components.UMeLogoVariant
import com.lamidaz.ume.core.components.UMeNavKey
import com.lamidaz.ume.core.components.UMeTopAppBar
import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.data.AppBadgeCounts
import com.lamidaz.ume.core.data.BadgeCountsRepository
import com.lamidaz.ume.core.data.PresenceRepository
import com.lamidaz.ume.core.di.initKoin
import com.lamidaz.ume.core.layout.AdaptiveLayout
import com.lamidaz.ume.core.layout.WindowWidthSizeClass
import com.lamidaz.ume.core.navigation.BrowserRouter
import com.lamidaz.ume.core.navigation.Screen
import com.lamidaz.ume.core.navigation.UMeBottomNavigationBar
import com.lamidaz.ume.core.navigation.UMeNavigationDrawer
import com.lamidaz.ume.core.navigation.UMeNavigationRail
import com.lamidaz.ume.core.storage.UserSettingsStore
import com.lamidaz.ume.core.theme.UMeBrandPurple
import com.lamidaz.ume.core.theme.UMeTheme
import com.lamidaz.ume.features.auth.domain.model.AuthState
import com.lamidaz.ume.features.auth.presentation.AuthContainer
import com.lamidaz.ume.features.auth.presentation.AuthViewModel
import com.lamidaz.ume.features.feed.FeedScreen
import com.lamidaz.ume.features.friends.FriendsScreen
import com.lamidaz.ume.features.messages.MessagesScreen
import com.lamidaz.ume.features.notifications.NotificationsScreen
import com.lamidaz.ume.features.profile.EditProfileScreen
import com.lamidaz.ume.features.profile.ProfileScreen
import com.lamidaz.ume.features.profile.UserProfileDetailScreen
import com.lamidaz.ume.features.settings.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.seconds

@Composable
fun UMeApp() {
    // Initialize Koin DI once safely across all platforms & hot reload
    remember { initKoin() }

    val authViewModel: AuthViewModel = koinViewModel()
    val authState by authViewModel.authState.collectAsState()

    val userPrefs by UserSettingsStore.preferences.collectAsState()
    val themeMode = userPrefs.themeMode

    // Restore initial screen from browser URL on Web (e.g. refreshing /#/friends stays on Friends)
    var currentScreen by remember {
        mutableStateOf(Screen.fromRoute(BrowserRouter.currentRoute()) ?: Screen.Feed)
    }
    var backStack by remember { mutableStateOf<List<Screen>>(emptyList()) }
    var badgeCounts by remember { mutableStateOf(AppBadgeCounts()) }
    var pendingDirectChatUserId by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    val refreshBadges: () -> Unit = {
        scope.launch {
            badgeCounts = BadgeCountsRepository.fetchBadgeCounts()
        }
    }

    val navigateTo: (Screen, Boolean) -> Unit = { target, pushToBackStack ->
        if (pushToBackStack && currentScreen != target) {
            backStack = backStack + currentScreen
        } else if (!pushToBackStack) {
            backStack = emptyList()
        }
        currentScreen = target
        BrowserRouter.navigate(route = target.route, title = target.title, replace = false)
        refreshBadges()
    }

    val navigateBack: () -> Unit = {
        if (backStack.isNotEmpty()) {
            val prev = backStack.last()
            backStack = backStack.dropLast(1)
            currentScreen = prev
            BrowserRouter.navigate(route = prev.route, title = prev.title, replace = true)
        } else {
            currentScreen = Screen.Feed
            BrowserRouter.navigate(route = Screen.Feed.route, title = Screen.Feed.title, replace = true)
        }
        refreshBadges()
    }

    UMeTheme(themeMode = themeMode) {
        when (val state = authState) {
            is AuthState.Initializing -> {
                Box(
                    modifier = Modifier.fillMaxSize().background(UMeBrandPurple),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        UMeLogoMark(
                            size = 54.dp,
                            variant = UMeLogoVariant.WHITE
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        CircularProgressIndicator(
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.28f),
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp
                        )
                    }
                }
            }
            is AuthState.Authenticated -> {
                val user = state.user

                // Sync browser URL & tab title on auth entry and when user switches pages
                LaunchedEffect(user.id, currentScreen) {
                    BrowserRouter.navigate(
                        route = currentScreen.route,
                        title = currentScreen.title,
                        replace = true
                    )
                }

                // Listen to browser Back / Forward buttons on Web
                DisposableEffect(user.id) {
                    val dispose = BrowserRouter.observeRouteChanges { newRoute ->
                        val parsed = Screen.fromRoute(newRoute)
                        if (parsed != null && parsed != currentScreen) {
                            currentScreen = parsed
                            refreshBadges()
                        }
                    }
                    onDispose { dispose() }
                }

                // Keep user's online status & last_seen updated while app is active
                LaunchedEffect(user.id, userPrefs.showOnlineStatus) {
                    while (isActive) {
                        PresenceRepository.updatePresence(isOnline = userPrefs.showOnlineStatus)
                        delay(AppConstants.Timing.PRESENCE_HEARTBEAT_SECONDS.seconds)
                    }
                }

                LaunchedEffect(user.id) {
                    refreshBadges()
                    while (isActive) {
                        delay(AppConstants.Timing.BADGE_REFRESH_SECONDS.seconds)
                        badgeCounts = BadgeCountsRepository.fetchBadgeCounts()
                    }
                }

                val openUserProfile: (String) -> Unit = { targetUserId ->
                    if (targetUserId == user.id) {
                        navigateTo(Screen.Profile, true)
                    } else {
                        navigateTo(Screen.UserProfile(targetUserId), true)
                    }
                }

                val isSubScreen = currentScreen is Screen.EditProfile || currentScreen is Screen.UserProfile

                // Handle Escape key from Web keyboard bridge
                LaunchedEffect(isSubScreen) {
                    UMeKeyboardBridge.events.collect { navKey ->
                        if (navKey == UMeNavKey.ESCAPE && isSubScreen && !UMeKeyboardBridge.isTextInputFocused) {
                            navigateBack()
                        }
                    }
                }

                AdaptiveLayout(
                    modifier = Modifier.onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val mod = event.isCtrlPressed || event.isMetaPressed
                        when {
                            event.key == Key.Escape && isSubScreen -> {
                                navigateBack()
                                true
                            }
                            mod && event.key == Key.One -> {
                                navigateTo(Screen.Feed, false)
                                true
                            }
                            mod && event.key == Key.Two -> {
                                navigateTo(Screen.Messages, false)
                                true
                            }
                            mod && event.key == Key.Three -> {
                                navigateTo(Screen.Friends, false)
                                true
                            }
                            mod && event.key == Key.Four -> {
                                navigateTo(Screen.Notifications, false)
                                true
                            }
                            mod && event.key == Key.Five -> {
                                navigateTo(Screen.Profile, false)
                                true
                            }
                            mod && event.key == Key.Six -> {
                                navigateTo(Screen.Settings, false)
                                true
                            }
                            else -> false
                        }
                    }
                ) { windowSizeClass ->
                    val isCompact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.COMPACT
                    val isMedium = windowSizeClass.widthSizeClass == WindowWidthSizeClass.MEDIUM
                    val isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.EXPANDED

                    Scaffold(
                        topBar = {
                            UMeTopAppBar(
                                title = currentScreen.title,
                                userName = user.displayName,
                                userAvatarUrl = user.avatarUrl,
                                showBackButton = isSubScreen,
                                showSettingsAction = isCompact && !isSubScreen,
                                onBackClick = navigateBack,
                                onSettingsClick = { navigateTo(Screen.Settings, false) },
                                onProfileClick = { navigateTo(Screen.Profile, false) }
                            )
                        },
                        bottomBar = {
                            if (isCompact && !isSubScreen) {
                                UMeBottomNavigationBar(
                                    currentScreen = currentScreen,
                                    badgeCounts = badgeCounts,
                                    onScreenSelected = { navigateTo(it, false) }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            if (isMedium) {
                                UMeNavigationRail(
                                    currentScreen = currentScreen,
                                    badgeCounts = badgeCounts,
                                    onScreenSelected = { navigateTo(it, false) }
                                )
                            } else if (isExpanded) {
                                UMeNavigationDrawer(
                                    currentScreen = currentScreen,
                                    badgeCounts = badgeCounts,
                                    onScreenSelected = { navigateTo(it, false) }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                when (val screen = currentScreen) {
                                    is Screen.Feed -> FeedScreen(
                                        currentUser = user,
                                        onAuthorClick = openUserProfile
                                    )
                                    is Screen.Messages -> MessagesScreen(
                                        currentUserId = user.id,
                                        pendingDirectChatUserId = pendingDirectChatUserId,
                                        onPendingDirectChatHandled = { pendingDirectChatUserId = null },
                                        onOpenProfile = openUserProfile,
                                        onUnreadChanged = refreshBadges
                                    )
                                    is Screen.Friends -> FriendsScreen(
                                        currentUserId = user.id,
                                        onOpenProfile = openUserProfile,
                                        onRelationshipsChanged = refreshBadges
                                    )
                                    is Screen.Notifications -> NotificationsScreen(
                                        onOpenProfile = openUserProfile,
                                        onOpenFriendsRequests = { navigateTo(Screen.Friends, false) },
                                        onUnreadChanged = refreshBadges
                                    )
                                    is Screen.Profile -> ProfileScreen(
                                        user = user,
                                        onEditProfile = { navigateTo(Screen.EditProfile, true) },
                                        onOpenSettings = { navigateTo(Screen.Settings, false) }
                                    )
                                    is Screen.EditProfile -> EditProfileScreen(
                                        user = user,
                                        onProfileSaved = { newName, newUsername, newBio, newAvatarUrl ->
                                            authViewModel.applyProfileUpdate(newName, newUsername, newBio, newAvatarUrl)
                                            navigateBack()
                                        },
                                        onCancel = navigateBack
                                    )
                                    is Screen.UserProfile -> UserProfileDetailScreen(
                                        userId = screen.userId,
                                        currentUserId = user.id,
                                        onEditOwnProfile = { navigateTo(Screen.EditProfile, true) },
                                        onMessageUser = { targetId ->
                                            pendingDirectChatUserId = targetId
                                            navigateTo(Screen.Messages, false)
                                        },
                                        onOpenProfile = openUserProfile,
                                        onRelationshipsChanged = refreshBadges
                                    )
                                    is Screen.Settings -> SettingsScreen(
                                        currentThemeMode = themeMode,
                                        onSelectThemeMode = { UserSettingsStore.setThemeMode(it) },
                                        onEditProfile = { navigateTo(Screen.EditProfile, true) },
                                        onOpenNotifications = { navigateTo(Screen.Notifications, false) },
                                        onSignOut = {
                                            scope.launch {
                                                PresenceRepository.updatePresence(isOnline = false)
                                                backStack = emptyList()
                                                currentScreen = Screen.Feed
                                                badgeCounts = AppBadgeCounts()
                                                authViewModel.signOut()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                AuthContainer(viewModel = authViewModel)
            }
        }
    }
}
