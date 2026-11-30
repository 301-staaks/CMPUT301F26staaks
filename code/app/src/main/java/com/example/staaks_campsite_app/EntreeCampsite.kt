package com.example.staaks_campsite_app.Entree

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.staaks_campsite_app.ConversationViewModel
import com.example.staaks_campsite_app.data.CampsiteRepository
import com.example.staaks_campsite_app.data.model.Campsite
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import com.example.staaks_campsite_app.data.LotteryRepository
import com.example.staaks_campsite_app.EntrantLotteryJoin
import com.example.staaks_campsite_app.PinMap
import com.example.staaks_campsite_app.StoredImage
import com.example.staaks_campsite_app.UserProfileImagePreview
import com.example.staaks_campsite_app.data.ConversationRepository
import com.example.staaks_campsite_app.data.ReviewRepository
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.model.Conversation
import com.example.staaks_campsite_app.data.model.Message
import com.example.staaks_campsite_app.data.model.User
import com.example.staaks_campsite_app.data.model.UserType
import com.example.staaks_campsite_app.session.SessionManager
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlin.math.roundToInt
import com.example.staaks_campsite_app.CampsiteTagBadges
import com.example.staaks_campsite_app.data.model.CampsiteTag


class CampsiteViewModel(
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val repo: CampsiteRepository = CampsiteRepository()

    private val campsiteId: String = checkNotNull(savedStateHandle["campsiteId"])
    val campsite: Campsite?
        get() = repo.campsites.find { it.id == campsiteId }

    fun addOrUpdateCampsite(campsite: Campsite) {
        repo.addOrUpdateCampsite(campsite)
    }
}

/**
 * Looks up the campsite matching [campsiteID] in the [CampsiteRepository] and displays its name,
 * rating, image carousel, description and details (location, capacity, price per night). If no
 * campsite matches, an empty placeholder campsite is shown instead.
 *
 * The "View Lotteries" button is not implemented yet.
 *
 * @param navController controls navigation to other screens
 * @param campsiteID the id of the campsite to display.
 * @param lotteryRepository repository for lottery data
 * @param entrantId the id of the current user
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntreeCampsite(
    navController: NavController,
    campsiteID: String,
    lotteryRepository: LotteryRepository,
    entrantId: String,
    previewMode: Boolean = false
) {

    // this whole new block is for when an entrant is seeing the campsite and the admin deletes it
    // it changes to This campsite is no longer available
    // keeps one repository while this campsite screen is open
    val campRepo = remember(campsiteID) {
        CampsiteRepository()
    }

    var reviewRepository = remember { ReviewRepository() }
    var reviews = reviewRepository.getReviewsForCampsite(campsiteID)
    var reviewScreen by remember { mutableStateOf(false) }
    var userRepository = remember { UserRepository() }
    val users = userRepository.users

    // stops listening when the screen leaves
    DisposableEffect(campRepo) {
        onDispose {
            campRepo.close()
        }
    }

    // waits for the campsite data before checking whether it exists
    if (campRepo.isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading campsite...")
        }

        return
    }

    val loadError = campRepo.loadError

    // shows a connection error instead of saying the campsite was deleted
    if (loadError != null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(loadError)
        }

        return
    }

    // finds the campsite in the current list
    val campsite = campRepo.campsites.find {
        it.id == campsiteID
    }


    // hides the details and buttons if the campsite no longer exists
    if (campsite == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("This campsite is no longer available.")
        }

        return
    }
// until here
    val imageNum = campsite.images.size

    val address = campsite.address
    val coords = campsite.coords
    val tags = remember(campsite.tags) { campsite.tags.mapNotNull { name -> runCatching { CampsiteTag.valueOf(name) }.getOrNull() }.distinct() }

    val scrollState = rememberScrollState()

    if (!reviewScreen) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        navController.popBackStack()
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color(0xFF009E60),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBackIosNew,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Text(
                    text = campsite.name,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1B5E20),
                    modifier = Modifier.weight(1f)
                )

                Text(
                    text = "⭐ ${String.format("%.1f", campsite.rating)} (${campsite.ratingCount})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE65100)
                )
            }

            if (imageNum > 0) {
                HorizontalMultiBrowseCarousel(
                    state = rememberCarouselState { imageNum },
                    modifier = Modifier
                        .fillMaxWidth()
                        .wrapContentHeight()
                        .padding(top = 8.dp, bottom = 16.dp),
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

            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(color = Color(0xFFF1F8E9), shape = RoundedCornerShape(8.dp))
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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

            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .background(color = Color(0xFFF5F5F5), shape = RoundedCornerShape(8.dp))
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
            }

            Spacer(modifier = Modifier.weight(1f))

            if (address == null) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            } else {
                if (coords.latitude == 0.0 && coords.longitude == 0.0) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 300.dp, height = 50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(16.dp)
                    ) {
                        Text(text = "Exact location not available.")
                    }
                } else {
                    PinMap(
                        position = LatLng(coords.latitude, coords.longitude),
                        snippet = address,
                        title = campsite.name,
                        modifier = Modifier.width(300.dp).height(300.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Button(
                    onClick = { reviewScreen = true },
                    shape = RectangleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF009E60),
                        contentColor = Color.White
                    ),
                    enabled = !previewMode
                ) { Text("Reviews") }
            }


            if (!previewMode) {
                EntrantLotteryJoin(
                    campsiteId = campsite.id,
                    lotteryRepository = lotteryRepository,
                    entrantId = entrantId
                )
            } else {
                Text("Lottery joining is not available in preview mode.")
            }
        }
    }


    if (reviewScreen) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        reviewScreen = false
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color(0xFF009E60),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBackIosNew,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = campsite?.name ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${reviews.size} review${if (reviews.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (reviews.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No reviews yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(items = reviews, key = { it.id }) { review ->
                        EntrantReviewCard(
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
private fun EntrantReviewCard(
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