package com.example.staaks_campsite_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.ReviewRepository
import com.example.staaks_campsite_app.data.UserRepository
import androidx.compose.foundation.shape.CircleShape
import com.example.staaks_campsite_app.CampsiteTagBadges
import com.example.staaks_campsite_app.data.model.CampsiteTag
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminCampsite(navController: NavController, campsiteId: String) {

    // One repository for the life of this screen (closed in onDispose below)
    val campsiteRepository = remember { CampsiteRepository() }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var screenActive by remember { mutableStateOf(true) }

    var reviewRepository = remember { ReviewRepository() }
    var reviews = reviewRepository.getReviewsForCampsite(campsiteId)
    var reviewScreen by remember { mutableStateOf(false) }
    var userRepository = remember { UserRepository() }
    val users = userRepository.users

    DisposableEffect(campsiteRepository) {
        screenActive = true
        onDispose {
            screenActive = false
            campsiteRepository.close()
        }
    }

    // val (not var) so it smart-casts to non-null inside lambdas
    val campsite = campsiteRepository.campsites.firstOrNull { it.id == campsiteId }
    val images = campsite?.images.orEmpty()

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) showDeleteDialog = false
            },
            title = { Text("Delete campsite?") },
            text = {
                Text(
                    "This will remove the campsite, close its lotteries " +
                            "and cancel its active reservations."
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { showDeleteDialog = false }
                ) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true
                        deleteError = null

                        campsiteRepository.removeCampsiteByAdmin(
                            campsiteId = campsiteId,
                            onSuccess = {
                                if (screenActive) {
                                    isDeleting = false
                                    showDeleteDialog = false
                                    navController.navigate("admin_main") {
                                        popUpTo("admin_main") { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onError = { message ->
                                if (screenActive) {
                                    isDeleting = false
                                    showDeleteDialog = false
                                    deleteError = message
                                }
                            }
                        )
                    }
                ) { Text(if (isDeleting) "Deleting..." else "Delete") }
            }
        )
    }

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Campsite", homeRoute = "admin_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = adminTabs) }
    ) { innerPadding ->

        if (!reviewScreen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Row() {


                    Button(
                        onClick = { navController.popBackStack() },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF009E60),
                            contentColor = Color.White
                        )
                    ) { Text("Back") }

                    Spacer(modifier = Modifier.weight(1f))


                    Button(
                        onClick = { reviewScreen = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF009E60),
                            contentColor = Color.White
                        )
                    ) { Text("Reviews") }


                }

                if (campsiteRepository.isLoading) {
                    Text("Loading campsite...")
                }

                campsiteRepository.loadError?.let { message ->
                    Text(text = message, color = Color.Red)
                }

                deleteError?.let { message ->
                    Text(text = message, color = Color.Red)
                }

                if (campsite != null) {
                    val tags = remember(campsite.tags) { campsite.tags.mapNotNull { name -> runCatching { CampsiteTag.valueOf(name) }.getOrNull() }.distinct() }

                    // Name + rating
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = campsite.name,
                            fontSize = 24.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "⭐ ${
                                String.format(
                                    "%.1f",
                                    campsite.rating
                                )
                            } (${campsite.ratingCount})"
                        )
                    }

                    // Image carousel
                    if (images.isNotEmpty()) {
                        HorizontalMultiBrowseCarousel(
                            state = rememberCarouselState { images.size },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            preferredItemWidth = 186.dp,
                            itemSpacing = 8.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp)
                        ) { i ->
                            if (i in campsite.images.indices) {
                                val image = campsite.images[i]
                                StoredImage(
                                    imageId = image,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .maskClip(RoundedCornerShape(8.dp))
                                )
                            }
                        }
                    }

                    // Description


                    // Details
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(color = Color(0xFFF1F8E9), shape = RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Details",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                        Text(text = "📍 Location: ${campsite.location}", fontSize = 14.sp)
                        Text(text = "👥 Capacity: ${campsite.capacity} guests", fontSize = 14.sp)
                        Text(
                            text = "💰 Price per Night: \$${String.format("%.2f", campsite.price)}",
                            fontSize = 14.sp
                        )
                    }

                    // shows tags if there are any
                    if (tags.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .background(color = Color(0xFFF1F8E9), shape = RoundedCornerShape(8.dp))
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Features & Amenities",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B5E20)
                                )
                                CampsiteTagBadges(tags = tags)
                            }
                        }
                    } else {
                        Text("Not tags available.")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(color = Color(0xFFF5F5F5), shape = RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Description",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1B5E20)
                        )
                        Text(
                            text = campsite.description.ifBlank { "No description available." },
                            fontSize = 14.sp
                        )
                    }

                    // Delete
                    Button(
                        enabled = !isDeleting,
                        onClick = {
                            deleteError = null
                            showDeleteDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Red,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(if (isDeleting) "Deleting..." else "Delete Campsite")
                    }


                } else if (
                    !campsiteRepository.isLoading &&
                    campsiteRepository.loadError == null &&
                    !isDeleting
                ) {
                    Text("This campsite is no longer available.")
                }
            }
        }


        if (reviewScreen) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { reviewScreen = false },
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF009E60),
                        contentColor = Color.White
                    )
                ) { Text("Back") }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = reviews, key = { it.id }) { review ->
                        AdminReviewCard(
                            reviewerName = users.find { it.id == review.userId }?.name ?: "",
                            rating = review.rating.toInt(),
                            comment = review.comment,
                            profileImageId = users.find { it.id == review.userId }?.profileImageId ?: ""
                        )
                    }
                }
            }

        }
    }
}

@Composable
private fun AdminReviewCard(
    reviewerName: String,
    profileImageId: String,
    rating: Int,
    comment: String,
) {
    val stars = when {
        rating < 0 -> 0
        rating > 5 -> 5
        else -> rating
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White,
            contentColor = Color(0xFF202124)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(5) { index ->
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = if (index < stars) {
                            Color(0xFFFFB400)
                        } else {
                            Color(0xFFD6D6D6)
                        }
                    )
                }

                Text(
                    text = "$stars/5",
                    modifier = Modifier.padding(start = 4.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UserProfileImagePreview(36.dp, profileImageId)
                Text(reviewerName, style = MaterialTheme.typography.titleSmall)
            }

            Text(comment, style = MaterialTheme.typography.bodyMedium)
        }
    }
}