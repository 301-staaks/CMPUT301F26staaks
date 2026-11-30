package com.example.staaks_campsite_app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.staaks_campsite_app.data.UserRepository
import com.example.staaks_campsite_app.data.model.User
import com.example.staaks_campsite_app.data.model.UserType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class UsersListViewModel(
    private val repo: UserRepository = UserRepository()
) : ViewModel() {
    val users: StateFlow<List<User>> = repo.observeUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteUser(user: User) {
        repo.deleteUser(user)
    }
}

@Composable
fun AdminUsersScreen(
    navController: NavController,
    viewModel: UsersListViewModel = viewModel()
) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    var userToDelete by remember {mutableStateOf<User?>(null)}
    val userListFilter = remember { mutableStateListOf(UserType.ADMIN, UserType.OWNER, UserType.ENTRANT) }

    Scaffold(
        topBar = { UiTopRow(navController = navController, title = "Users", homeRoute = "admin_main") },
        bottomBar = { UiBottomRow(navController = navController, tabs = adminTabs)}
    ) {
            innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()            // Makes the row span the full width
                    .background(color = Color.LightGray)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly

            ) {
                Button(
                    onClick = { if (userListFilter.contains(UserType.ENTRANT)) { userListFilter.remove(UserType.ENTRANT) } else { userListFilter.add(UserType.ENTRANT) } },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (userListFilter.contains(UserType.ENTRANT)) { Color(0xFF009E60) } else { Color.Gray },
                        contentColor = Color.White,
                    ),
                ) { Text("Entrees") }

                Button(
                    onClick = { if (userListFilter.contains(UserType.OWNER)) { userListFilter.remove(UserType.OWNER) } else { userListFilter.add(UserType.OWNER) } },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (userListFilter.contains(UserType.OWNER)) { Color(0xFF009E60) } else { Color.Gray },
                        contentColor = Color.White
                    )
                ) { Text("Owners") }

                Button(
                    onClick = { if (userListFilter.contains(UserType.ADMIN)) { userListFilter.remove(UserType.ADMIN) } else { userListFilter.add(UserType.ADMIN) } },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (userListFilter.contains(UserType.ADMIN)) { Color(0xFF009E60) } else { Color.Gray },
                        contentColor = Color.White
                    )
                ) { Text("Admins") }
            }



            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(users) { index, user ->
                    if (user.type in userListFilter) {
                        UserRow(
                            user = user,
                            canDelete = user.type != UserType.ADMIN,
                            onClick = {
                                navController.navigate("admin_user/${user.id}")
                            },
                            onDelete = {
                                userToDelete = user
                            }
                        )
                        if (index < users.lastIndex) {
                            HorizontalDivider()
                        }
                    }
                }
            }

            userToDelete?.let { user ->
                AlertDialog(
                    onDismissRequest = { userToDelete = null },
                    confirmButton = {
                        TextButton(onClick = {
                            viewModel.deleteUser(user)
                            userToDelete = null
                        }) { Text("Delete") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            userToDelete = null
                        }) { Text("Cancel") }
                    },
                    title = { Text("Delete User") },
                    text = { Text("Are you sure you want to delete ${user.name}?") }

                )
            }
        }
    }
}



@Composable
fun UserRow(
    user: User,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 5.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White,
            contentColor = Color(0xFF202124)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserProfileImagePreview(60.dp, user.profileImageId)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val roleColor = when (user.type) {
                    UserType.ADMIN -> Color(0xFF1B5E20)
                    UserType.OWNER -> Color(0xFF81C784)
                    UserType.ENTRANT -> Color(0xFFE6F4EC)
                }
                Surface(
                    shape = CircleShape,
                    color = roleColor,
                    contentColor = if (user.type == UserType.ADMIN) {
                        Color.White
                    } else {
                        Color(0xFF1B5E20)
                    }
                ) {
                    Text(
                        text = user.type.toString(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Text(
                    text = "Email: ${user.email}",
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = "Phone: ${user.phone}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            DeleteButton(onDeleteClick = onDelete, enabled = canDelete)
        }
    }
}
@Composable
fun CircularProfilePicture(
    size: Dp = 60.dp,
    imageId: String = "",
) {
    UserProfileImagePreview(size = size, imageId = imageId)
}

@Composable
fun DeleteButton(
    onDeleteClick: () -> Unit,
    enabled: Boolean = true,
) {
    IconButton(
        onClick = onDeleteClick,
        enabled = enabled,
    ) {
        Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = "Delete item"
        )
    }
}