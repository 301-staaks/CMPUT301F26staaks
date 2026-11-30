package com.example.staaks_campsite_app

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * shows and downloads the qr code for one campsite
 */
@Composable
fun CampsiteQrSection(campsiteId: String) {
    val context = LocalContext.current

    var qrImage by remember(campsiteId) {
        mutableStateOf<Bitmap?>(null)
    }

    var message by remember(campsiteId) {
        mutableStateOf<String?>(null)
    }

    // keeps the image being saved if the screen is refreshed
    var imageToSave by remember {
        mutableStateOf<Bitmap?>(null)
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val image = imageToSave
        imageToSave = null

        if (uri != null) {
            val saved = try {
                image != null &&
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            image.compress(Bitmap.CompressFormat.PNG, 100, stream)
                        } == true
            } catch (_: Exception) {
                false
            }

            message = if (saved) {
                "QR code saved."
            } else {
                "Could not save the QR code. Please try again."
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = {
                try {
                    check(campsiteId.isNotBlank()) {
                        "The campsite ID is empty"
                    }

                    qrImage = CampsiteQrCode.createImage(campsiteId)
                    message = "QR code generated."
                } catch (error: Exception) {
                    message = "Could not generate QR: ${error.message}"
                }
            },
            modifier = Modifier
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF009E60),
                contentColor = Color.White
            )
        ) {
            Text("Generate QR")
        }

        val image = qrImage
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Campsite QR code",
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )

            OutlinedButton(
                onClick = {
                    try {
                        imageToSave = image
                        downloadLauncher.launch("campsite-qr.png")
                    } catch (_: Exception) {
                        imageToSave = null
                        message = "Could not open the download screen."
                    }
                },
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color(0xFF28613D)
                )
            ) {
                Text("Download QR")
            }
        }

        val currentMessage = message
        if (currentMessage != null) {
            Text(
                text = currentMessage,
                textAlign = TextAlign.Center
            )
        }
    }
}

