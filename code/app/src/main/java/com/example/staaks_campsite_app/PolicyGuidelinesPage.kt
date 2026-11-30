package com.example.staaks_campsite_app


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController


/**
 * Policy guidelines page.
 *
 * Need to flesh out the actuale policy and guidlines.
 *
 * @param navController controls navigation to other screens.
 */
@Composable
fun PolicyGuidelinesPage(navController: NavController) {
    var username by remember { mutableStateOf("johndoe999") }
    var name by remember { mutableStateOf("John Doe") }
    var email by remember { mutableStateOf("johndoa@gmail.com") }
    var phone by remember { mutableStateOf("123 456 7890") }
    var notiToggle by remember { mutableStateOf(true) }
    var editToggle by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { UiTopRow(navController, "Policy", "entree_main")},
        bottomBar = {UiBottomRow(navController, entrantTabs )}

    ) { innerPadding ->
        // =======================================================
        // 3. INNER SCREEN CONTENT
        // =======================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding) // Fits exactly between Top & Bottom menus
        ) {
            /*
            -------------------------------------------------------------------------------------------------------------------------------------
            Create Main Content of Page Here
            -------------------------------------------------------------------------------------------------------------------------------------
             */
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text("1. Don't be racist \n2. Keep it PG-13\n")
            }
        }
    }
}