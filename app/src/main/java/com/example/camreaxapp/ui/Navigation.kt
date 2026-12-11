package com.example.camreaxapp.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.camreaxapp.ui.gallery.GalleryFragment
import com.example.camreaxapp.ui.photo.CameraFragment
import com.example.camreaxapp.ui.video.VideoFragment

object Routes {
    const val PHOTO = "photo"
    const val VIDEO = "video"
    const val GALLERY = "gallery"
}

@Composable
fun AppNavigation(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Routes.PHOTO
    ) {
        composable(Routes.PHOTO) {
            CameraFragment(
                onNavigateToVideo = { navController.navigate(Routes.VIDEO) },
                onNavigateToGallery = { navController.navigate(Routes.GALLERY) }
            )
        }
        composable(Routes.VIDEO) {
            VideoFragment(
                onNavigateToPhoto = { navController.popBackStack(Routes.PHOTO, false) },
                onNavigateToGallery = { navController.navigate(Routes.GALLERY) }
            )
        }
        composable(Routes.GALLERY) {
            GalleryFragment(
                onNavigateToPhoto = { navController.popBackStack(Routes.PHOTO, false) }
            )
        }
    }
}