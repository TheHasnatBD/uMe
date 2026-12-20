package com.lamidaz.ume.core.di

import com.lamidaz.ume.features.auth.data.repository.SupabaseAuthRepository
import com.lamidaz.ume.features.auth.domain.repository.AuthRepository
import com.lamidaz.ume.features.auth.presentation.AuthViewModel
import com.lamidaz.ume.features.feed.data.repository.SupabaseFeedRepository
import com.lamidaz.ume.features.feed.domain.repository.FeedRepository
import com.lamidaz.ume.features.feed.presentation.FeedViewModel
import com.lamidaz.ume.features.friends.data.repository.SupabaseFriendsRepository
import com.lamidaz.ume.features.friends.domain.repository.FriendsRepository
import com.lamidaz.ume.features.friends.presentation.FriendsViewModel
import com.lamidaz.ume.features.messages.data.repository.SupabaseMessagingRepository
import com.lamidaz.ume.features.messages.domain.repository.MessagingRepository
import com.lamidaz.ume.features.messages.presentation.MessagesViewModel
import com.lamidaz.ume.features.notifications.data.repository.SupabaseNotificationRepository
import com.lamidaz.ume.features.notifications.domain.repository.NotificationRepository
import com.lamidaz.ume.features.notifications.presentation.NotificationsViewModel
import com.lamidaz.ume.features.profile.data.repository.SupabaseProfileRepository
import com.lamidaz.ume.features.profile.domain.repository.ProfileRepository
import com.lamidaz.ume.features.profile.presentation.ProfileViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

val authModule: Module = module {
    single<AuthRepository> { SupabaseAuthRepository() }
    viewModel { AuthViewModel(repository = get()) }
}

val feedModule: Module = module {
    single<FeedRepository> { SupabaseFeedRepository() }
    viewModel { FeedViewModel(repository = get()) }
}

val friendsModule: Module = module {
    single<FriendsRepository> { SupabaseFriendsRepository() }
    viewModel { (currentUserId: String?, onRelationshipsChanged: () -> Unit) ->
        FriendsViewModel(
            repository = get(),
            currentUserId = currentUserId,
            onRelationshipsChanged = onRelationshipsChanged
        )
    }
}

val messagesModule: Module = module {
    single<MessagingRepository> { SupabaseMessagingRepository() }
    viewModel { (onUnreadChanged: () -> Unit) ->
        MessagesViewModel(
            repository = get(),
            onUnreadChanged = onUnreadChanged
        )
    }
}

val notificationsModule: Module = module {
    single<NotificationRepository> { SupabaseNotificationRepository() }
    viewModel { (onUnreadChanged: () -> Unit) ->
        NotificationsViewModel(
            repository = get(),
            onUnreadChanged = onUnreadChanged
        )
    }
}

val profileModule: Module = module {
    single<ProfileRepository> { SupabaseProfileRepository() }
    viewModel { ProfileViewModel(repository = get()) }
}

val uMeKoinModules: List<Module> = listOf(
    authModule,
    feedModule,
    friendsModule,
    messagesModule,
    notificationsModule,
    profileModule
)

/**
 * Idempotently initializes Koin DI across all KMP targets (Android, iOS, Desktop JVM, WasmJS).
 * Safe to call from Compose Previews or during hot reload.
 */
fun initKoin() {
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return
    startKoin {
        modules(uMeKoinModules)
    }
}
