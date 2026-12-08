package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.auth.authStateFlow
import com.example.data.auth.signOutUser
import com.example.data.firebase.configureAppCheck
import com.example.monetization.AdMobBannerStrip
import com.example.monetization.MonetizationManager
import com.example.ui.screens.AiStudioScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MyStoreScreen
import com.example.ui.screens.ProMembershipScreen
import com.example.ui.screens.SwapsScreen
import com.example.ui.theme.DigiMarketplaceTheme
import com.example.ui.viewmodel.MarketplaceViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class StripeDeepLinkEvent(
    val isSuccess: Boolean,
    val customerId: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class DigiDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE("explore", "Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    STUDIO("studio", "AI Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    SWAPS("swaps", "Swaps", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz),
    STORE("store", "My Store", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    PRO("pro", "Pro", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium)
}

class MainActivity : ComponentActivity() {

    private val _stripeDeepLink = MutableStateFlow<StripeDeepLinkEvent?>(null)
    private val stripeDeepLink: StateFlow<StripeDeepLinkEvent?> = _stripeDeepLink.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1 (MANDATORY): Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // Initialize Google Mobile Ads SDK for Free-tier monetization
        MonetizationManager.initializeGoogleAds(this)

        handleStripeIntent(intent)

        enableEdgeToEdge()

        setContent {
            DigiMarketplaceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(
                        stripeDeepLinkFlow = stripeDeepLink,
                        onConsumeStripeDeepLink = { _stripeDeepLink.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStripeIntent(intent)
    }

    private fun handleStripeIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        if (data.scheme == "digimarketplace" && data.host == "pro") {
            val path = data.path.orEmpty()
            val customerId = data.getQueryParameter("customer_id")
            when {
                path.startsWith("/success") -> {
                    _stripeDeepLink.value = StripeDeepLinkEvent(isSuccess = true, customerId = customerId)
                }
                path.startsWith("/cancel") -> {
                    _stripeDeepLink.value = StripeDeepLinkEvent(isSuccess = false)
                }
            }
        }
    }
}

@Composable
fun AppRoot(
    stripeDeepLinkFlow: StateFlow<StripeDeepLinkEvent?>,
    onConsumeStripeDeepLink: () -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        // Gate all feature screens & Firestore listeners behind Google Sign-In
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        // Key both Compose hierarchy and ViewModel by uid so switching accounts isolates state cleanly
        key(user.uid) {
            AuthenticatedDigiMarketplaceApp(
                currentUserId = user.uid,
                stripeDeepLinkFlow = stripeDeepLinkFlow,
                onConsumeStripeDeepLink = onConsumeStripeDeepLink
            )
        }
    }
}

@Composable
private fun AuthenticatedDigiMarketplaceApp(
    currentUserId: String,
    stripeDeepLinkFlow: StateFlow<StripeDeepLinkEvent?>,
    onConsumeStripeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MarketplaceViewModel = viewModel(
        key = currentUserId,
        factory = MarketplaceViewModel.provideFactory(currentUserId)
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val stripeEvent by stripeDeepLinkFlow.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val isProMember = (profileState as? UiState.Success)?.data?.proActive == true
    var currentTab by rememberSaveable { mutableStateOf(DigiDestination.EXPLORE) }

    BackHandler(enabled = currentTab != DigiDestination.EXPLORE) {
        currentTab = DigiDestination.EXPLORE
    }

    LaunchedEffect(stripeEvent) {
        val event = stripeEvent ?: return@LaunchedEffect
        currentTab = DigiDestination.PRO
        viewModel.handleStripeDeepLinkReturn(
            isSuccess = event.isSuccess,
            customerId = event.customerId
        )
        onConsumeStripeDeepLink()
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    Column {
                        AdMobBannerStrip(isProMember = isProMember)
                        NavigationBar {
                            DigiDestination.entries.forEach { dest ->
                                val selected = currentTab == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        DigiDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (useRail) {
                        AdMobBannerStrip(isProMember = isProMember)
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (currentTab) {
                            DigiDestination.EXPLORE -> ExploreScreen(
                                viewModel = viewModel,
                                onNavigateToStudio = { currentTab = DigiDestination.STUDIO }
                            )
                            DigiDestination.STUDIO -> AiStudioScreen(
                                viewModel = viewModel,
                                onPublished = { currentTab = DigiDestination.EXPLORE }
                            )
                            DigiDestination.SWAPS -> SwapsScreen(viewModel = viewModel)
                            DigiDestination.STORE -> MyStoreScreen(
                                viewModel = viewModel,
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
                            )
                            DigiDestination.PRO -> ProMembershipScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }
}
