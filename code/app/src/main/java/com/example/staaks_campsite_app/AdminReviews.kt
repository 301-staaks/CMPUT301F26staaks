package com.example.staaks_campsite_app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.ReviewRepository
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.model.Review

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminReviews(navController: NavController) {

    // one repository for the life of this screen (closed in onDispose below)
    val campsiteRepository = remember { CampsiteRepository() }
    val campsites = campsiteRepository.campsites


    val userRepository = remember { UserRepository() }
    val users = userRepository.users

    val reviewRepository = remember { ReviewRepository() }
    val reviews = reviewRepository.reviews


    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var screenActive by remember { mutableStateOf(true) }

    var deleteReview by remember { mutableStateOf<Review?>(null) }

    DisposableEffect(campsiteRepository) {
        screenActive = true
        onDispose {
            screenActive = false
            campsiteRepository.close()
        }
    }

    // val (not var) so it smart-casts to non-null inside lambdas


    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) showDeleteDialog = false
            },
            title = { Text("Delete Review?") },
            text = {
                Text(
                    "This will remove the review and update the campsite's rating"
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

                        reviewRepository.deleteReview(
                            review = deleteReview!!
                        )
                        isDeleting = false
                        showDeleteDialog = false

                    }
                ) { Text(if (isDeleting) "Deleting..." else "Delete") }
            }
        )
    }

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Reviews", homeRoute = "admin_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = adminTabs) }
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = reviews,
                key = { review -> review.id }
            ) { review ->
                val campsiteName = campsites.find { it.id == review.campsiteId }
                    ?.name.orEmpty()
                val reviewer = users.find { it.id == review.userId }

                AdminReviewCard(
                    campsiteName = campsiteName,
                    reviewerName = reviewer?.name.orEmpty(),
                    profileImageId = reviewer?.profileImageId.orEmpty(),
                    rating = review.rating.toInt(),
                    comment = review.comment,
                    isDeleting = isDeleting,
                    onDelete = {
                        deleteError = null
                        deleteReview = review
                        showDeleteDialog = true
                    }
                )
            }
        }
    }
}

@Composable
private fun AdminReviewCard(
    campsiteName: String,
    reviewerName: String,
    profileImageId: String,
    rating: Int,
    comment: String,
    isDeleting: Boolean,
    onDelete: () -> Unit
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
            Text(
                text = campsiteName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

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

            TextButton(
                enabled = !isDeleting,
                onClick = onDelete,
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = Color(0xFFB3261E)
                )
            ) {
                Text(if (isDeleting) "Deleting..." else "Delete Review")
            }
        }
    }
}