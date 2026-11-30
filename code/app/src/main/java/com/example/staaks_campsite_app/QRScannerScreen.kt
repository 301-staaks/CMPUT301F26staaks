package com.example.staaks_campsite_app


import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.Firebase
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory


/**
 * Scans campsite QR codes and opens the matching campsite details.
 *
 * @param navController controls navigation to other screens.
 */
@Composable
fun QRScannerScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var message by remember { mutableStateOf<String?>(null) }
    var scanFinished by remember { mutableStateOf(false) }
    var checkingCampsite by remember { mutableStateOf(false) }
    var screenActive by remember { mutableStateOf(false) }

    val scanner = remember(context) {
        DecoratedBarcodeView(context).apply {
            setDecoderFactory(DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE)))
            setStatusText("")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }

    val scanCallback = remember(scanner, navController) {
        object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult) {
                if (!screenActive || scanFinished) return

                scanFinished = true
                val campsiteId = CampsiteQrCode.readCampsiteId(result.text.orEmpty())

                if (campsiteId == null) {
                    message = "This is not a valid campsite QR code."
                    return
                }

                checkingCampsite = true
                message = "Checking campsite..."

                Firebase.firestore.collection("campsites")
                    .document(campsiteId)
                    .get(Source.SERVER)
                    .addOnCompleteListener { task ->
                        if (!screenActive) return@addOnCompleteListener

                        checkingCampsite = false

                        when {
                            !task.isSuccessful -> {
                                message = "Could not check the campsite. Try again."
                            }

                            task.result?.exists() != true -> {
                                message = "This campsite is no longer available."
                            }

                            else -> {
                                navController.navigate(
                                    "entree_campsite/${Uri.encode(campsiteId)}"
                                ) {
                                    popUpTo("qr_scanner_screen") {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
            }
        }
    }

    DisposableEffect(scanner, lifecycleOwner, permissionGranted) {
        screenActive = true

        fun updateCamera() {
            val resumed = lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)

            if (permissionGranted && resumed) {
                scanner.resume()
            } else {
                scanner.pause()
            }
        }

        val observer = LifecycleEventObserver { _, _ -> updateCamera() }
        lifecycleOwner.lifecycle.addObserver(observer)
        updateCamera()
        updateCamera()

        onDispose {
            screenActive = false
            lifecycleOwner.lifecycle.removeObserver(observer)
            scanner.pause()
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            scanner.decodeSingle(scanCallback)
        }
    }
    Scaffold(
        topBar = { UiTopRow(navController, "QR Scanner", "entree_main")},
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
            if (permissionGranted) {
                AndroidView(
                    factory = { scanner },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Camera access is needed to scan QR codes.")

                    Button(
                        onClick = {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    ) {
                        Text("Allow camera")
                    }
                }
            }

        }






        message?.let { Text(it) }

        if (permissionGranted && scanFinished && !checkingCampsite) {
            Button(
                onClick = {
                    message = null
                    scanFinished = false
                    scanner.decodeSingle(scanCallback)
                }
            ) {
                Text("Scan again")
            }
        }
    }
}