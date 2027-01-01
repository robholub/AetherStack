package com.example.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.FilterCenterFocus
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ObservatoryBackdrop
import com.example.ui.screens.ArchiveScreen
import com.example.ui.screens.BatchScreen
import com.example.ui.screens.EditScreen
import com.example.ui.screens.GraphsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightMuted
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.AetherViewModel

private sealed class AetherDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    data object Studio : AetherDest(
        "studio",
        R.string.nav_studio,
        Icons.Rounded.FilterCenterFocus,
        Icons.Outlined.FilterCenterFocus,
        "nav_studio"
    )
    data object Edit : AetherDest(
        "edit",
        R.string.nav_edit,
        Icons.Rounded.Tune,
        Icons.Outlined.Tune,
        "nav_edit"
    )
    data object Graphs : AetherDest(
        "graphs",
        R.string.nav_graphs,
        Icons.Rounded.AutoGraph,
        Icons.Outlined.AutoGraph,
        "nav_graphs"
    )
    data object Batch : AetherDest(
        "batch",
        R.string.nav_batch,
        Icons.Rounded.Layers,
        Icons.Outlined.Layers,
        "nav_batch"
    )
    data object Archive : AetherDest(
        "archive",
        R.string.nav_gallery,
        Icons.Rounded.PhotoLibrary,
        Icons.Outlined.PhotoLibrary,
        "nav_archive"
    )
}

private val TopLevelDestinations = listOf(
    AetherDest.Studio,
    AetherDest.Edit,
    AetherDest.Graphs,
    AetherDest.Batch,
    AetherDest.Archive
)

private val VIDEO_MIME_TYPES = arrayOf(
    "video/mp4",
    "video/mp2t",
    "video/vnd.dlna.mpeg-tts",
    "video/*",
    "application/octet-stream"
)

@Composable
fun AetherNavHost(viewModel: AetherViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val context = LocalContext.current

    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val batchState by viewModel.batchState.collectAsStateWithLifecycle()
    val archiveRecords by viewModel.archiveRecords.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Foreground service continues reliably whether granted or denied */ }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationPermission) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val singleVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ensureNotificationPermission()
            viewModel.selectVideo(uri)
        }
    }

    val multiVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addBatchUris(uris)
        }
    }

    val savePngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCurrentToUri(uri)
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun shareCurrentPng() {
        val intent = viewModel.buildShareIntent(
            baseName = studioState.telemetry?.sourceName ?: "aether_planet"
        )
        if (intent != null) {
            context.startActivity(Intent.createChooser(intent, "Share Stacked PNG"))
        }
    }

    fun saveAsCurrentPng() {
        val base = studioState.telemetry?.sourceName?.substringBeforeLast('.') ?: "aether_planet"
        savePngLauncher.launch("${base}_stacked.png")
    }

    ObservatoryBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        Column(
                            modifier = Modifier.shadow(
                                elevation = 16.dp,
                                ambientColor = Color.Black,
                                spotColor = ReticleCyan.copy(alpha = 0.25f)
                            )
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                ReticleCyan.copy(alpha = 0.50f),
                                                Color.White.copy(alpha = 0.28f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            NavigationBar(
                                containerColor = Color(0xFF0C1322),
                                windowInsets = WindowInsets.navigationBars,
                                tonalElevation = 8.dp
                            ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                val badgeCount = if (dest == AetherDest.Batch) batchState.items.size else 0
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        if (badgeCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = SolarAmber, contentColor = VoidBlack) {
                                                        Text(badgeCount.toString())
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ReticleCyan,
                                        selectedTextColor = ReticleCyan,
                                        unselectedIconColor = StarlightMuted,
                                        unselectedTextColor = StarlightMuted,
                                        indicatorColor = ReticleCyan.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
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
                        NavigationRail(
                            containerColor = DeepSpace.copy(alpha = 0.92f),
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ReticleCyan,
                                        selectedTextColor = ReticleCyan,
                                        unselectedIconColor = StarlightMuted,
                                        unselectedTextColor = StarlightMuted,
                                        indicatorColor = ReticleCyan.copy(alpha = 0.16f)
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = AetherDest.Studio.route,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(AetherDest.Studio.route) {
                            StudioScreen(
                                state = studioState,
                                onPickVideo = { singleVideoLauncher.launch(VIDEO_MIME_TYPES) },
                                onRunDemo = { target ->
                                    ensureNotificationPermission()
                                    viewModel.runDemo(target)
                                },
                                onStartStack = {
                                    ensureNotificationPermission()
                                    viewModel.startStudioProcessing()
                                },
                                onCancelStack = { viewModel.cancelStudioProcessing() },
                                onSelectPreviewMode = { viewModel.setPreviewMode(it) },
                                onUpdateConfig = { transform, reEnhance ->
                                    viewModel.updateConfig(transform, reEnhance)
                                },
                                onResetEnhancements = { viewModel.resetEnhancements() },
                                onExportGallery = { viewModel.exportCurrentToGallery() },
                                onSaveAsPng = ::saveAsCurrentPng,
                                onSharePng = ::shareCurrentPng,
                                onOpenEdit = { navigateTopLevel(AetherDest.Edit.route) },
                                onOpenGraphs = { navigateTopLevel(AetherDest.Graphs.route) },
                                onClearError = { viewModel.clearError() }
                            )
                        }

                        composable(AetherDest.Edit.route) {
                            EditScreen(
                                state = studioState,
                                onUpdateConfig = { transform, reEnhance ->
                                    viewModel.updateConfig(transform, reEnhance)
                                },
                                onResetEnhancements = { viewModel.resetEnhancements() },
                                onExportGallery = { viewModel.exportCurrentToGallery() },
                                onSaveAsPng = ::saveAsCurrentPng,
                                onSharePng = ::shareCurrentPng,
                                onRestackForDrizzle = {
                                    ensureNotificationPermission()
                                    viewModel.startStudioProcessing()
                                    navigateTopLevel(AetherDest.Studio.route)
                                },
                                onGoToStudio = { navigateTopLevel(AetherDest.Studio.route) }
                            )
                        }

                        composable(AetherDest.Graphs.route) {
                            GraphsScreen(
                                telemetry = studioState.telemetry,
                                onGoToStudio = { navigateTopLevel(AetherDest.Studio.route) }
                            )
                        }

                        composable(AetherDest.Batch.route) {
                            BatchScreen(
                                state = batchState,
                                keepTopPercent = studioState.config.keepTopPercent,
                                onAddVideos = { multiVideoLauncher.launch(VIDEO_MIME_TYPES) },
                                onAddDemoPair = { viewModel.addDemoPairToBatch() },
                                onRunQueue = {
                                    ensureNotificationPermission()
                                    viewModel.runBatchQueue()
                                },
                                onCancelQueue = { viewModel.cancelBatchQueue() },
                                onRemoveItem = { viewModel.removeBatchItem(it) },
                                onClearDone = { viewModel.clearCompletedBatchItems() },
                                onToggleAutoExport = { viewModel.setBatchAutoExport(it) }
                            )
                        }

                        composable(AetherDest.Archive.route) {
                            ArchiveScreen(
                                records = archiveRecords,
                                onOpenRecord = { record ->
                                    viewModel.loadRecordIntoStudio(record)
                                    navigateTopLevel(AetherDest.Studio.route)
                                },
                                onExportRecord = { viewModel.exportArchiveRecordToGallery(it) },
                                onDeleteRecord = { viewModel.deleteArchiveRecord(it) },
                                onGoToStudio = { navigateTopLevel(AetherDest.Studio.route) }
                            )
                        }
                    }
                }
            }
        }
    }
}
