package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.graphics.BitmapFactory
import android.os.TransactionTooLargeException
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialCustomException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.SignatureAccentHairline
import com.example.ui.components.obsidianRoyalAtmosphere
import com.example.ui.theme.BrandRedBright
import com.example.ui.theme.BrandRedContainer
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueGlow
import com.example.ui.theme.ElectricBlueOnSoft
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.MetallicOrange
import com.example.ui.theme.MetallicOrangeBright
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianMidnight
import com.example.ui.theme.RoyalElectricBlue
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "Auth"

private val interactiveGoogleSignInInFlight = AtomicBoolean(false)

/**
 * Unwraps nested ContextWrappers (e.g., Compose ContextThemeWrapper, dialogs, bottom sheets,
 * MIUI/HyperOS/MagicOS wrappers) to retrieve the host Activity without throwing ClassCastException.
 */
internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun ensureFirebaseInitializedSafely(context: Context): Boolean {
    return try {
        val appCtx = context.applicationContext ?: context
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        FirebaseApp.getApps(appCtx).isNotEmpty()
    } catch (t: Throwable) {
        Log.e(TAG, "FirebaseApp initialization check failed", t)
        false
    }
}

private fun diagnosePlayServicesStatus(context: Context?): String? {
    if (context == null) return null
    val status = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context.applicationContext ?: context)
    }.getOrNull() ?: return null
    return when (status) {
        ConnectionResult.SERVICE_MISSING ->
            "Google Play Services is not installed on this device. Install or enable Google Play Services to use Google Sign-In."
        ConnectionResult.SERVICE_DISABLED ->
            "Google Play Services is disabled on this device. Enable Google Play Services in device Settings and try again."
        ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED ->
            "Google Play Services needs an update on this device. Update Google Play Services and try again."
        ConnectionResult.SERVICE_INVALID ->
            "Google Play Services is not supported or invalid on this device."
        else -> null
    }
}

internal fun mapGoogleSignInErrorMessage(throwable: Throwable, context: Context? = null): String {
    val root = generateSequence(throwable) { it.cause }.lastOrNull() ?: throwable
    return when {
        throwable is NoCredentialException -> {
            diagnosePlayServicesStatus(context)
                ?: "No Google account available on this device. Add a Google account in device Settings and try again."
        }
        throwable is GetCredentialUnsupportedException ||
            throwable is GetCredentialProviderConfigurationException -> {
            diagnosePlayServicesStatus(context)
                ?: "Google Sign-In is unavailable on this device. Update or enable Google Play Services and try again."
        }
        throwable is GetCredentialInterruptedException ->
            "Google Sign-In was interrupted. Please tap Sign in with Google again."
        throwable is GoogleIdTokenParsingException ->
            "Unable to read Google account credentials. Please try again."
        throwable is FirebaseNetworkException || root is FirebaseNetworkException ->
            "No internet connection. Connect to Wi-Fi or mobile data and try again."
        throwable is FirebaseAuthException -> {
            when (throwable.errorCode) {
                "ERROR_USER_DISABLED" -> "This Google account has been disabled."
                "ERROR_OPERATION_NOT_ALLOWED" -> "Google Sign-In is not enabled for this Firebase project."
                "ERROR_INVALID_CREDENTIAL" -> "Google Sign-In verification failed. Please try again."
                "ERROR_NETWORK_REQUEST_FAILED" -> "Network error during Google Sign-In. Check your internet and try again."
                else -> throwable.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Firebase authentication failed. Please try again."
            }
        }
        throwable is TransactionTooLargeException || root is TransactionTooLargeException ->
            "Google Sign-In response exceeded device limit. Update Google Play Services and try again."
        throwable is SecurityException || root is SecurityException ->
            "Google Sign-In verification failed on this device. Ensure the official C&A GAS app is installed and Google Play Services is enabled."
        throwable is GetCredentialCustomException -> {
            diagnosePlayServicesStatus(context)
                ?: throwable.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In could not complete. Please try again."
        }
        throwable is GetCredentialException -> {
            val raw = throwable.errorMessage?.toString().orEmpty().ifBlank { throwable.localizedMessage.orEmpty() }
            if (raw.contains("28436") || raw.contains("DEVELOPER_ERROR", ignoreCase = true) || raw.contains("10:")) {
                "Google Sign-In configuration mismatch (SHA-1 / OAuth client). Please install the latest official C&A GAS release."
            } else {
                diagnosePlayServicesStatus(context)
                    ?: raw.takeIf { it.isNotBlank() }
                    ?: "Google Sign-In failed. Please try again."
            }
        }
        else -> {
            diagnosePlayServicesStatus(context)
                ?: throwable.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed. Please try again."
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    runCatching { trySend(currentUser) }
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        runCatching { trySend(firebaseAuth.currentUser) }
    }
    runCatching { addAuthStateListener(listener) }
        .onFailure { Log.e(TAG, "Failed to attach Firebase AuthStateListener", it) }
    awaitClose {
        runCatching { removeAuthStateListener(listener) }
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    if (!ensureFirebaseInitializedSafely(context)) {
        onUnauthenticated()
        return null
    }
    val existingUser = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existingUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Throwable) {
        onUnauthenticated()
        return null
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return null
    }

    val autoSignInHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.w(TAG, "Silent Google auto sign-in recovered from error: ${throwable.message}")
            onUnauthenticated()
        }
    }

    return scope.launch(autoSignInHandler) {
        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            if (activity.isFinishing || activity.isDestroyed) {
                onUnauthenticated()
                return@launch
            }
            val result = credentialManager.getCredential(
                context = MutableContextWrapper(activity),
                request = request
            )
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onUnauthenticated()
                    return@launch
                }
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                if (!activity.isFinishing && !activity.isDestroyed) {
                    onAuthSuccess()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Silent Google auto sign-in skipped: ${t.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (!interactiveGoogleSignInInFlight.compareAndSet(false, true)) {
        Log.d(TAG, "Ignoring duplicate Google Sign-In click while request is already in flight.")
        return
    }

    val activity = context.findActivity()
    if (activity == null || activity.isFinishing || activity.isDestroyed) {
        interactiveGoogleSignInInFlight.set(false)
        onAuthError("Unable to launch Google Sign-In right now. Please try again.")
        return
    }

    if (!ensureFirebaseInitializedSafely(activity)) {
        interactiveGoogleSignInInFlight.set(false)
        onAuthError("Cloud authentication services are not ready. Please restart or retry.")
        return
    }

    val clientId = try {
        activity.getString(R.string.default_web_client_id).trim()
    } catch (_: Throwable) {
        interactiveGoogleSignInInFlight.set(false)
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    if (clientId.isBlank()) {
        interactiveGoogleSignInInFlight.set(false)
        onAuthError("Google Sign-In configuration is empty. Please install the official release APK.")
        return
    }

    val authExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        interactiveGoogleSignInInFlight.set(false)
        if (throwable !is CancellationException) {
            Log.e(TAG, "Recovered uncaught Google Sign-In failure", throwable)
            onAuthError(mapGoogleSignInErrorMessage(throwable, activity))
        }
    }

    scope.launch(authExceptionHandler) {
        try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            if (activity.isFinishing || activity.isDestroyed) {
                onAuthCancelled()
                return@launch
            }

            val result = credentialManager.getCredential(
                context = MutableContextWrapper(activity),
                request = request
            )
            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleIdCred.idToken
                if (token.isBlank()) {
                    onAuthError("Google returned an empty sign-in token. Please try again.")
                    return@launch
                }
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                if (!activity.isFinishing && !activity.isDestroyed) {
                    onAuthSuccess()
                }
            } else {
                onAuthError("Unexpected credential type received. Please try again.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            // Rethrow so LeftCompositionCancellationException on AuthScreen unmount never logs as failure
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Google Sign-In failed", t)
            onAuthError(mapGoogleSignInErrorMessage(t, activity))
        } finally {
            interactiveGoogleSignInInFlight.set(false)
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onPreSignOutCleanup: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    val signOutHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Log.w(TAG, "Recovered non-fatal sign-out error", throwable)
        }
    }
    scope.launch(signOutHandler) {
        withContext(NonCancellable) {
            interactiveGoogleSignInInFlight.set(false)
            try {
                onPreSignOutCleanup()
            } catch (t: Throwable) {
                Log.w(TAG, "Cleanup before sign-out warning: ${t.message}")
            }
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to clear credential state: ${t.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBeforeSignInClick: () -> Unit = {},
    credentialManagerOverride: CredentialManager? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            if (isLoading || interactiveGoogleSignInInFlight.get()) return@Button
            val credentialManager = credentialManagerOverride
                ?: runCatching { CredentialManager.create(context) }.getOrNull()
            if (credentialManager == null) {
                onAuthError("Google Sign-In services are unavailable on this device.")
                return@Button
            }
            onBeforeSignInClick()
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        colors = ButtonDefaults.buttonColors(
            containerColor = RoyalElectricBlue,
            contentColor = Color.White
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Sign in with Google",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun GoogleAuthScreen(
    onAuthSuccess: () -> Unit,
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: (() -> Unit)? = null,
    isSplashVisible: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager by produceState<CredentialManager?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) {
            runCatching { CredentialManager.create(context) }.getOrNull()
        }
    }
    var authError by remember { mutableStateOf<String?>(null) }
    var checkingAutoSignIn by remember { mutableStateOf(false) }
    var autoSignInAttempted by remember { mutableStateOf(false) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            autoSignInJob?.cancel()
            autoSignInJob = null
        }
    }

    LaunchedEffect(isSplashVisible, credentialManager) {
        val cm = credentialManager ?: return@LaunchedEffect
        if (!isSplashVisible && !autoSignInAttempted) {
            autoSignInAttempted = true
            checkingAutoSignIn = true
            autoSignInJob = attemptAutoSignIn(
                context = context,
                credentialManager = cm,
                onAuthSuccess = {
                    checkingAutoSignIn = false
                    onAuthSuccess()
                },
                onUnauthenticated = {
                    checkingAutoSignIn = false
                },
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val bannerBitmap by produceState<ImageBitmap?>(initialValue = null, context) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inSampleSize = 1
                        }
                        BitmapFactory.decodeResource(
                            context.resources,
                            R.drawable.img_company_banner,
                            opts
                        )?.asImageBitmap()
                    }.getOrNull()
                }
            }
            val authLogoBitmap by produceState<ImageBitmap?>(initialValue = null, context) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        val opts = BitmapFactory.Options().apply {
                            inScaled = false
                            inSampleSize = 1
                        }
                        BitmapFactory.decodeResource(
                            context.resources,
                            R.drawable.ic_ca_gas_logo,
                            opts
                        )?.asImageBitmap()
                    }.getOrNull()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .obsidianRoyalAtmosphere()
            ) {
                bannerBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "C&A Gas Banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.22f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ObsidianMidnight.copy(alpha = 0.72f),
                                    ObsidianDeep.copy(alpha = 0.90f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = MetallicOrange,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "INDUSTRIAL & LPG",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = Color.White.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, ElectricBlueGlow.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "ONLINE CLOUD SYNC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (onToggleDarkMode != null) {
                            Surface(
                                color = Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
                            ) {
                                IconButton(
                                    onClick = onToggleDarkMode,
                                    modifier = Modifier.testTag("google_auth_dark_mode_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (darkModeEnabled) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = if (darkModeEnabled) "Switch to Light Mode" else "Switch to Warehouse Dark Mode",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                1.5.dp,
                                Brush.linearGradient(
                                    listOf(
                                        com.example.ui.theme.CaGasLogoGold,
                                        com.example.ui.theme.CaGasLogoBlue,
                                        com.example.ui.theme.CaGasLogoGreen,
                                        com.example.ui.theme.CaGasLogoOrange
                                    )
                                )
                            ),
                            modifier = Modifier
                                .size(60.dp)
                                .testTag("google_auth_ca_gas_logo")
                        ) {
                            val safeLogoBitmap = authLogoBitmap
                            if (safeLogoBitmap != null) {
                                Image(
                                    bitmap = safeLogoBitmap,
                                    contentDescription = "C&A GAS Official Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = "C&A",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "C&A GAS",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Smart Gas Management • Online Cloud Sync",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.86f)
                            )
                        }
                    }
                }
            }
            SignatureAccentHairline(height = 2.5.dp)

            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LuxuryGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    accentGlow = RoyalElectricBlue
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = ElectricBlueSoft,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalElectricBlue.copy(alpha = 0.25f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = null,
                                        tint = ElectricBlueOnSoft
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Connect Google Cloud Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Sync entries live across all staff vehicles & Admin",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    tint = MetallicOrangeBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Sign in with Google once, then pick your assigned vehicle account with your 4-digit PIN (stays signed in until you log out).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        authError?.let { errorMsg ->
                            Surface(
                                color = BrandRedContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMsg,
                                    color = BrandRedBright,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (checkingAutoSignIn) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = ElectricBlueBright
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Checking existing Google session...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        GoogleSignInButton(
                            credentialManagerOverride = credentialManager,
                            onBeforeSignInClick = {
                                autoSignInJob?.cancel()
                                autoSignInJob = null
                                checkingAutoSignIn = false
                                authError = null
                            },
                            onAuthSuccess = {
                                authError = null
                                onAuthSuccess()
                            },
                            onAuthError = { msg -> authError = msg }
                        )
                    }
                }
            }
        }
    }
}
