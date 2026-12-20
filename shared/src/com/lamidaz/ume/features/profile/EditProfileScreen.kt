package com.lamidaz.ume.features.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lamidaz.ume.core.components.UMeAvatar
import com.lamidaz.ume.core.components.UMeButton
import com.lamidaz.ume.core.components.UMeButtonVariant
import com.lamidaz.ume.core.components.UMeCard
import com.lamidaz.ume.core.components.UMeIcon
import com.lamidaz.ume.core.components.UMeIconType
import com.lamidaz.ume.core.components.UMeTextField
import com.lamidaz.ume.core.components.UMeVerticalScrollContainer
import com.lamidaz.ume.core.config.AppConstants
import com.lamidaz.ume.core.data.UserProfileCache
import com.lamidaz.ume.core.media.CompressedImage
import com.lamidaz.ume.core.media.MediaUploadTarget
import com.lamidaz.ume.core.media.compressImage
import com.lamidaz.ume.core.media.decodeImageBitmap
import com.lamidaz.ume.core.media.formatFileSize
import com.lamidaz.ume.core.media.rememberImagePicker
import com.lamidaz.ume.core.storage.UserSettingsStore
import com.lamidaz.ume.features.auth.domain.model.AuthUser
import com.lamidaz.ume.features.profile.presentation.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

@Composable
fun EditProfileScreen(
    user: AuthUser?,
    onProfileSaved: (displayName: String, username: String, bio: String?, avatarUrl: String?) -> Unit,
    onCancel: () -> Unit,
    viewModel: ProfileViewModel = koinViewModel(),
    modifier: Modifier = Modifier
) {
    val isUpdating by viewModel.isUpdating.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()

    var displayName by remember(user?.id) { mutableStateOf(user?.displayName ?: "") }
    var username by remember(user?.id) { mutableStateOf(user?.username ?: "") }
    var bio by remember(user?.id) { mutableStateOf(user?.bio ?: "") }
    var existingAvatarUrl by remember(user?.id) { mutableStateOf(user?.avatarUrl) }

    var pendingAvatar by remember { mutableStateOf<CompressedImage?>(null) }
    var pendingAvatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    // Fetch latest bio/avatar from DB when opening Edit Profile
    LaunchedEffect(user?.id) {
        val uid = user?.id ?: return@LaunchedEffect
        val latest = UserProfileCache.fetchProfile(uid, forceRefresh = true)
        if (latest != null) {
            if (displayName.isBlank()) displayName = latest.displayName
            if (username.isBlank()) username = latest.username
            if (bio.isBlank() && !latest.bio.isNullOrBlank()) bio = latest.bio
            if (existingAvatarUrl.isNullOrBlank() && !latest.avatarUrl.isNullOrBlank()) {
                existingAvatarUrl = latest.avatarUrl
            }
        }
    }

    val scope = rememberCoroutineScope()
    val pickAvatar = rememberImagePicker { picked ->
        if (picked == null) return@rememberImagePicker
        scope.launch {
            isProcessingPhoto = true
            val qualityPref = UserSettingsStore.current.uploadQuality
            val compressed = withContext(Dispatchers.Default) {
                compressImage(
                    bytes = picked.bytes,
                    maxDimension = (MediaUploadTarget.AVATAR.maxDimension * qualityPref.scaleFactor).roundToInt().coerceIn(320, 768),
                    initialQuality = (MediaUploadTarget.AVATAR.initialQuality + qualityPref.qualityDelta).coerceIn(55, 92),
                    maxBytes = (MediaUploadTarget.AVATAR.maxBytes * qualityPref.scaleFactor).roundToInt().coerceIn(80 * 1024, 300 * 1024)
                )
            }
            val bitmap = withContext(Dispatchers.Default) {
                decodeImageBitmap(compressed.bytes)
            }
            pendingAvatar = compressed
            pendingAvatarBitmap = bitmap
            isProcessingPhoto = false
        }
    }

    val scrollState = rememberScrollState()

    UMeVerticalScrollContainer(
        state = scrollState,
        modifier = modifier.fillMaxSize()
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Profile Photo Section
        UMeCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UMeAvatar(
                        name = displayName.ifBlank { user?.displayName ?: "U" },
                        avatarUrl = if (pendingAvatarBitmap == null) existingAvatarUrl else null,
                        localBitmap = pendingAvatarBitmap,
                        size = 108.dp,
                        borderColor = MaterialTheme.colorScheme.primaryContainer,
                        borderWidth = 4.dp,
                        onClick = { if (!isUpdating && !isProcessingPhoto) pickAvatar() }
                    )

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .clickable(enabled = !isUpdating && !isProcessingPhoto) { pickAvatar() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isProcessingPhoto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            UMeIcon(
                                type = UMeIconType.CAMERA,
                                size = 18.dp,
                                tint = Color.White,
                                contentDescription = "Change profile photo"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UMeButton(
                        text = if (pendingAvatar != null || !existingAvatarUrl.isNullOrBlank()) "Change Photo" else "Upload Photo",
                        onClick = { pickAvatar() },
                        variant = UMeButtonVariant.SECONDARY,
                        enabled = !isUpdating && !isProcessingPhoto,
                        modifier = Modifier.height(38.dp)
                    )
                    if (pendingAvatar != null) {
                        UMeButton(
                            text = "Undo",
                            onClick = {
                                pendingAvatar = null
                                pendingAvatarBitmap = null
                            },
                            variant = UMeButtonVariant.OUTLINED,
                            enabled = !isUpdating,
                            modifier = Modifier.height(38.dp)
                        )
                    }
                }

                if (pendingAvatar != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val info = pendingAvatar!!
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        val message = if (info.savingsPercent > 5) {
                            "Photo optimized • ${formatFileSize(info.compressedSizeBytes)} (${info.savingsPercent}% smaller)"
                        } else {
                            "Photo ready • ${formatFileSize(info.compressedSizeBytes)}"
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Account Info Section
        UMeCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Profile Details",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                UMeTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = "Full Name",
                    placeholder = "Your real name",
                    supportingText = "This is shown on your posts, comments, and chats.",
                    enabled = !isUpdating,
                    modifier = Modifier.fillMaxWidth()
                )

                UMeTextField(
                    value = username,
                    onValueChange = { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '.' } },
                    label = "Username",
                    placeholder = "yourname",
                    supportingText = "Letters, numbers, dots, and underscores only.",
                    leadingIcon = {
                        Text(
                            text = "@",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    },
                    enabled = !isUpdating,
                    modifier = Modifier.fillMaxWidth()
                )

                UMeTextField(
                    value = bio,
                    onValueChange = { if (it.length <= AppConstants.Limits.BIO_MAX_LENGTH) bio = it },
                    label = "Bio",
                    placeholder = "Write a short bio about yourself...",
                    supportingText = "${bio.length}/${AppConstants.Limits.BIO_MAX_LENGTH} characters",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isUpdating,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (statusMessage != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        UMeButton(
            text = if (isUpdating) "Saving..." else "Save Changes",
            onClick = {
                viewModel.updateProfile(
                    displayName = displayName,
                    username = username,
                    bio = bio,
                    existingAvatarUrl = existingAvatarUrl,
                    newAvatarImage = pendingAvatar,
                    onSuccessCallback = { newName, newUsername, newBio, newAvatarUrl ->
                        onProfileSaved(newName, newUsername, newBio, newAvatarUrl)
                    }
                )
            },
            isLoading = isUpdating,
            enabled = !isProcessingPhoto,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        UMeButton(
            text = "Cancel",
            onClick = onCancel,
            variant = UMeButtonVariant.OUTLINED,
            enabled = !isUpdating,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
    }
}
