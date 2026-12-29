package com.starparty.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.starparty.app.core.ui.ElectricCyan
import com.starparty.app.ui.auth.AuthScreen
import com.starparty.app.ui.auth.OnboardingHandleScreen
import com.starparty.app.ui.lobby.LobbyScreen
import com.starparty.app.ui.profile.ProfileScreen
import com.starparty.app.ui.room.WatchRoomScreen

object StarPartyRoutes {
    const val AUTH = "auth"
    const val ONBOARDING = "onboarding"
    const val LOBBY = "lobby"
    const val PROFILE = "profile"
    const val ROOM = "room/{roomId}"
    fun room(id: String) = "room/$id"
}

@Composable
fun StarPartyNavGraph(
    viewModel: MainViewModel,
    isInPipMode: Boolean,
) {
    val context = LocalContext.current
    val isReady by viewModel.isReady.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val navController = rememberNavController()

    LaunchedEffect(Unit) {
        viewModel.toast.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    if (!isReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = ElectricCyan)
        }
        return
    }

    val startDest = when {
        currentUser == null -> StarPartyRoutes.AUTH
        currentUser?.handle.orEmpty().startsWith("pending_") || currentUser?.nickname.isNullOrBlank() ->
            StarPartyRoutes.ONBOARDING
        else -> StarPartyRoutes.LOBBY
    }

    NavHost(
        navController = navController,
        startDestination = startDest,
    ) {
        composable(StarPartyRoutes.AUTH) {
            AuthScreen(
                viewModel = viewModel,
                onAuthenticated = {
                    val user = viewModel.currentUser.value
                    val next = if (user == null || user.handle.startsWith("pending_") || user.nickname.isBlank()) {
                        StarPartyRoutes.ONBOARDING
                    } else {
                        StarPartyRoutes.LOBBY
                    }
                    navController.navigate(next) {
                        popUpTo(StarPartyRoutes.AUTH) { inclusive = true }
                    }
                },
            )
        }

        composable(StarPartyRoutes.ONBOARDING) {
            OnboardingHandleScreen(
                viewModel = viewModel,
                onCompleted = {
                    navController.navigate(StarPartyRoutes.LOBBY) {
                        popUpTo(StarPartyRoutes.ONBOARDING) { inclusive = true }
                    }
                },
            )
        }

        composable(StarPartyRoutes.LOBBY) {
            LobbyScreen(
                viewModel = viewModel,
                onOpenRoom = { roomId ->
                    navController.navigate(StarPartyRoutes.room(roomId))
                },
                onOpenProfile = {
                    navController.navigate(StarPartyRoutes.PROFILE)
                },
            )
        }

        composable(StarPartyRoutes.PROFILE) {
            ProfileScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSignedOut = {
                    navController.navigate(StarPartyRoutes.AUTH) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(
            route = StarPartyRoutes.ROOM,
            arguments = listOf(navArgument("roomId") { type = NavType.StringType }),
        ) { entry ->
            val roomId = entry.arguments?.getString("roomId").orEmpty()
            WatchRoomScreen(
                roomId = roomId,
                viewModel = viewModel,
                isInPipMode = isInPipMode,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
