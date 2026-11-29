package com.example.staaks_campsite_app

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.staaks_campsite_app.data.DemoData
import com.example.staaks_campsite_app.data.getDeviceId

/**
 * TEMPORARY, debug builds only: buttons to load and remove demo data in the live Firebase.
 * delete this file, DemoData.kt and the call in ProfileScreen when the demo is over.
 */
@Composable
fun DemoDataPanel() {
    val context = LocalContext.current
    val isDebugBuild = remember(context) {
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
    if (!isDebugBuild) return

    var confirmLoad by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("DEBUG: demo data")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { confirmLoad = true }) { Text("Load demo data") }
            Button(onClick = {
                status = "Removing..."
                DemoData.remove()
                    .addOnSuccessListener { status = "Demo data removed" }
                    .addOnFailureListener { status = "Failed: ${it.message}" }
            }) { Text("Remove demo data") }
        }
        if (status.isNotBlank()) Text(status)
    }

    if (confirmLoad) {
        AlertDialog(
            onDismissRequest = { confirmLoad = false },
            title = { Text("Load demo data?") },
            text = { Text("This writes demo documents (ids starting demo_) to the live Firebase project.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLoad = false
                    status = "Loading..."
                    DemoData.load(getDeviceId(context))
                        .addOnSuccessListener { status = "Demo data loaded" }
                        .addOnFailureListener { status = "Failed: ${it.message}" }
                }) { Text("Load") }
            },
            dismissButton = { TextButton(onClick = { confirmLoad = false }) { Text("Cancel") } }
        )
    }
}
