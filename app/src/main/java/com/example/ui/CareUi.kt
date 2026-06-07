package com.example.ui

import android.content.Context
import kotlinx.coroutines.launch
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.db.DiagnosisRecord
import com.example.ui.theme.*
import com.example.api.DiagnosisResponse
import com.example.api.ConditionDiagnosis
import com.example.viewmodel.AnalysisUiState
import com.example.viewmodel.DiagnosisViewModel
import com.example.viewmodel.FileAttachment
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.text.SimpleDateFormat
import java.util.*

enum class AppScreen {
    Home,
    PastAnalysis,
    About
}

@Composable
fun CareAppContent(viewModel: DiagnosisViewModel) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var activeScreen by remember { mutableStateOf(AppScreen.Home) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = SurfaceSlate,
                drawerContentColor = Color.White,
                modifier = Modifier.width(300.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                // App Logo / Drawer Title
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Care.ai Logo",
                        tint = NeonCyan,
                        modifier = Modifier
                            .size(32.dp)
                            .drawBehind {
                                drawCircle(
                                    color = NeonCyan.copy(alpha = 0.25f),
                                    radius = size.width * 0.7f
                                )
                            }
                    )
                    Text(
                        text = "Care.ai",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = (-0.5).sp
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider(color = BorderSlate, thickness = 1.dp, modifier = Modifier.padding(horizontal = 24.dp))
                Spacer(modifier = Modifier.height(16.dp))

                // Navigation Items
                DrawerItem(
                    title = "Home",
                    icon = Icons.Default.Home,
                    isSelected = activeScreen == AppScreen.Home,
                    onClick = {
                        activeScreen = AppScreen.Home
                        coroutineScope.launch { drawerState.close() }
                    }
                )

                DrawerItem(
                    title = "Past Analysis",
                    icon = Icons.Default.List,
                    isSelected = activeScreen == AppScreen.PastAnalysis,
                    onClick = {
                        activeScreen = AppScreen.PastAnalysis
                        coroutineScope.launch { drawerState.close() }
                    }
                )

                DrawerItem(
                    title = "About",
                    icon = Icons.Default.Info,
                    isSelected = activeScreen == AppScreen.About,
                    onClick = {
                        activeScreen = AppScreen.About
                        coroutineScope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    // Drifting glassmorphic soft blurred blobs using custom RadialGradients
                    drawAmbientBlurs(size.width, size.height)
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header navigation bar
                CareHeader(
                    activeScreen = activeScreen,
                    onMenuClicked = {
                        coroutineScope.launch { drawerState.open() }
                    }
                )

                // Main screen content with fade-in animation transitions
                Crossfade(
                    targetState = activeScreen,
                    animationSpec = tween(durationMillis = 350),
                    label = "ScreenTransition"
                ) { screen ->
                    when (screen) {
                        AppScreen.Home -> DiagnoseScreen(viewModel = viewModel)
                        AppScreen.PastAnalysis -> PastAnalysisScreen(viewModel = viewModel)
                        AppScreen.About -> AboutScreen(onStartDiagnosis = { activeScreen = AppScreen.Home })
                    }
                }
            }
        }
    }
}

// Custom Premium Drawer Item
@Composable
fun DrawerItem(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) NeonCyan.copy(alpha = 0.12f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (isSelected) NeonCyan.copy(alpha = 0.3f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) NeonCyan else TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) Color.White else TextSecondary
        )
    }
}

// --- Background Blur Renderer ---
private fun DrawScope.drawAmbientBlurs(width: Float, height: Float) {
    // 1. Full flat background gradient (SpaceBlack to DarkSteel)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(SpaceBlack, DarkSteel)
        )
    )

    // 2. Cyan top-right drifting blur blob
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                NeonCyan.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.1f),
            radius = width * 0.6f
        ),
        center = androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.1f),
        radius = width * 0.6f
    )

    // 3. Purple bottom-left drifting blur blob
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                DeepViolet.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = androidx.compose.ui.geometry.Offset(width * 0.15f, height * 0.85f),
            radius = width * 0.55f
        ),
        center = androidx.compose.ui.geometry.Offset(width * 0.15f, height * 0.85f),
        radius = width * 0.55f
    )
}

// --- Header Navigation ---
@Composable
fun CareHeader(
    activeScreen: AppScreen,
    onMenuClicked: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = onMenuClicked,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Menu Drawer",
                    tint = NeonCyan,
                    modifier = Modifier.size(26.dp)
                )
            }

            // Logo (Pulse heart with Care.ai text)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Care Logo",
                    tint = NeonCyan,
                    modifier = Modifier
                        .size(24.dp)
                        .drawBehind {
                            // Soft logo glow halo back drop
                            drawCircle(
                                color = NeonCyan.copy(alpha = 0.35f),
                                radius = size.width * 0.7f
                            )
                        }
                )
                Text(
                    text = "Care.ai",
                    fontSize = 20.sp,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = (-0.5).sp
                )
            }
        }

        // Active page indicator badge
        Box(
            modifier = Modifier
                .background(NeonCyan.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                .border(1.dp, NeonCyan.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = when (activeScreen) {
                    AppScreen.Home -> "HOME"
                    AppScreen.PastAnalysis -> "HISTORY"
                    AppScreen.About -> "ABOUT"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan,
                letterSpacing = 0.5.sp
            )
        }
    }
}

// ==========================================================
// DIAGNOSE SCREEN
// ==========================================================
@Composable
fun DiagnoseScreen(viewModel: DiagnosisViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val symptomsText by viewModel.symptomsText.collectAsState()
    val attachedImages by viewModel.attachedRawImages.collectAsState()
    val attachedReports by viewModel.attachedReports.collectAsState()
    val uiState by viewModel.analysisState.collectAsState()
    val historyLog by viewModel.diagnosticHistory.collectAsState()

    // File Pickers
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { viewModel.attachImage(it) }
    }

    val reportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.attachReport(context, it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Headers
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Text(
                    text = "Understand Your Symptoms",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    color = Color.White,
                    letterSpacing = (-1).sp
                )
                Text(
                    text = "With care.ai's on-device assessment portal, describe conditions and attach documents to analyze health vectors securely in real-time.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            AnimatedVisibility(
                visible = uiState is AnalysisUiState.Success,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                if (uiState is AnalysisUiState.Success) {
                    val result = (uiState as AnalysisUiState.Success).response
                    DiagnosisResultCard(
                        result = result,
                        onReset = { viewModel.resetState() }
                    )
                }
            }

            // Standard Form Layout (display only when success is not displayed or loading)
            if (uiState !is AnalysisUiState.Success) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = SurfaceSlate.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .border(1.dp, BorderSlate, RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Text(
                        text = "Start Your Analysis",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    // 1. Text Field Input description
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(18.dp), tint = NeonCyan)
                            Text("Describe your symptoms in detail", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                        OutlinedTextField(
                            value = symptomsText,
                            onValueChange = { viewModel.updateSymptoms(it) },
                            placeholder = { Text("e.g. I have a lingering headache, temperature spikes, or rash marks around my forearm...", color = TextTertiary, fontSize = 14.sp) },
                            minLines = 4,
                            maxLines = 6,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("symptoms_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                unfocusedContainerColor = Color.Black.copy(alpha = 0.2f),
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = BorderSlate,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                        )
                    }

                    // 2. Photo Grid / Picker
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = NeonCyan)
                                Text("Upload condition photos", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                            Text(
                                "Optional",
                                fontSize = 11.sp,
                                color = TextTertiary,
                                modifier = Modifier
                                    .background(BorderSlate, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        // Selector target
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.3f))
                                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (attachedImages.size < 5) {
                                        galleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                }
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text("Drag & drop images here or browse", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                                Text("Supports JPG, PNG, WEBP — up to 5 photos", fontSize = 11.sp, color = TextTertiary)
                            }
                        }

                        // Chosen thumbnails
                        if (attachedImages.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 8.dp)
                            ) {
                                items(attachedImages) { uri ->
                                    Box(
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, BorderHighlight, RoundedCornerShape(10.dp))
                                    ) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "Selected image",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                        IconButton(
                                            onClick = { viewModel.removeImage(uri) },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(22.dp)
                                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Document / Report uploading
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = IndigoPurple)
                                Text("Upload medical reports", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                            Text(
                                "Optional",
                                fontSize = 11.sp,
                                color = TextTertiary,
                                modifier = Modifier
                                    .background(BorderSlate, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.3f))
                                .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (attachedReports.size < 3) {
                                        reportLauncher.launch(arrayOf("application/pdf", "image/*"))
                                    }
                                }
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = IndigoPurple,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text("Load diagnostic files or reports", fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.Medium)
                                Text("Supports PDF, JPG, PNG — blood tests, x-rays", fontSize = 11.sp, color = TextTertiary)
                            }
                        }

                        // Report files listing
                        if (attachedReports.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                attachedReports.forEach { report ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color.White.copy(alpha = 0.03f), RoundedCornerShape(10.dp))
                                            .border(1.dp, BorderSlate, RoundedCornerShape(10.dp))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (report.isPdf) Icons.Default.Share else Icons.Default.Info,
                                                contentDescription = null,
                                                tint = if (report.isPdf) AlertError else IndigoPurple,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = report.name,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = String.format(Locale.getDefault(), "%.1f KB", report.sizeKb),
                                                    fontSize = 11.sp,
                                                    color = TextTertiary
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { viewModel.removeReport(report) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove",
                                                tint = TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 4. Submit button or loading indicator
                    val isButtonEnabled = symptomsText.isNotBlank() || attachedImages.isNotEmpty() || attachedReports.isNotEmpty()
                    if (uiState is AnalysisUiState.Loading) {
                        Button(
                            onClick = {},
                            enabled = false,
                            colors = ButtonDefaults.buttonColors(
                                disabledContainerColor = BorderSlate,
                                disabledContentColor = TextSecondary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = NeonCyan,
                                    strokeWidth = 2.dp
                                )
                                Text("Analyzing...", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.performAiAnalysis(context)
                            },
                            enabled = isButtonEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = Color.White.copy(alpha = 0.05f),
                                disabledContentColor = TextTertiary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("submit_button")
                        ) {
                            val backgroundBrush = if (isButtonEnabled) {
                                Brush.horizontalGradient(
                                    colors = listOf(NeonCyan, IndigoPurple, DeepViolet)
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.Transparent)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (isButtonEnabled) Modifier.background(backgroundBrush) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Analyze with AI",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Handles displaying Error statuses inside the input form cleanly
                    if (uiState is AnalysisUiState.Error) {
                        Surface(
                            color = AlertError.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AlertError.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = AlertError, modifier = Modifier.size(20.dp))
                                Text(
                                    text = (uiState as AnalysisUiState.Error).message,
                                    fontSize = 13.sp,
                                    color = AlertError,
                                    lineHeight = 18.sp
                                )
                            }
                        }
                    }
                }
            }

            // Form finished without bottom history log list anymore
        }
    }
}

// ==========================================================
// PAST DIAGNOSES HISTORIC LIST SCREEN
// ==========================================================
@Composable
fun PastAnalysisScreen(viewModel: DiagnosisViewModel) {
    val historyLog by viewModel.diagnosticHistory.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Text(
                    text = "Past Analyses",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    color = Color.White,
                    letterSpacing = (-1).sp
                )
                Text(
                    text = "A secure local cache of your previous symptom analysis results. No data is shared with external clouds.",
                    fontSize = 14.sp,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (historyLog.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = SurfaceSlate.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .border(1.dp, BorderSlate, RoundedCornerShape(24.dp))
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Empty History",
                        tint = TextTertiary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "No Analyses Found",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Once you describe your symptoms and perform an AI assessment, your local history records will appear securely here.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                HistorySection(
                    historyList = historyLog,
                    onDelete = { viewModel.deleteHistoryItem(it) },
                    onClearAll = { viewModel.clearAllHistory() }
                )
            }
        }
    }
}

// ==========================================================
// RESULTS CARD LAYOUT
// ==========================================================
@Composable
fun DiagnosisResultCard(
    result: DiagnosisResponse,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = SurfaceSlate.copy(alpha = 0.8f),
                shape = RoundedCornerShape(24.dp)
            )
            .border(1.dp, BorderSlate, RoundedCornerShape(24.dp))
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Analysis Results", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            IconButton(
                onClick = onReset,
                modifier = Modifier
                    .size(28.dp)
                    .background(Color.White.copy(alpha = 0.05f), CircleShape)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }

        // Urgency level banner matching returned status
        val bannerColor = when (result.urgencyLevel) {
            "error" -> AlertError
            "warning" -> AlertWarning
            else -> AlertSuccess
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(bannerColor.copy(alpha = 0.1f))
                .border(1.dp, bannerColor.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (result.urgencyLevel) {
                        "error" -> Icons.Default.Warning
                        "warning" -> Icons.Default.Info
                        else -> Icons.Default.CheckCircle
                    },
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(36.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.recommendationTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = result.recommendationText,
                        fontSize = 13.sp,
                        color = TextSecondary,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // List of Potential matching conditions
        Text(
            text = "Potential Conditions",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = TextSecondary,
            letterSpacing = 1.sp
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            result.conditions.forEach { condition ->
                var isExpanded by remember { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.02f), RoundedCornerShape(14.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(14.dp))
                        .clickable { isExpanded = !isExpanded }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = condition.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .background(NeonCyan.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .border(1.dp, NeonCyan.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${condition.prob} Match",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan
                            )
                        }
                    }

                    // Collapsible description
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            HorizontalDivider(color = BorderSlate, thickness = 1.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = condition.desc,
                                fontSize = 13.sp,
                                color = TextSecondary,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }

        // Disclaimer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.01f), RoundedCornerShape(12.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(12.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
            Text(
                text = "Medical Disclaimer: This is an AI-powered informational tool and does not provide medical advice, diagnosis, or treatment. Always consult a licensed clinician for treatment assessments.",
                fontSize = 11.sp,
                color = TextSecondary,
                lineHeight = 16.sp,
                fontStyle = FontStyle.Italic
            )
        }

        OutlinedButton(
            onClick = onReset,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = Color.White
            ),
            border = BorderStroke(1.dp, BorderSlate),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Start New Analysis", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ==========================================================
// HISTORY ARCHIVE LOG
// ==========================================================
@Composable
fun HistorySection(
    historyList: List<DiagnosisRecord>,
    onDelete: (Int) -> Unit,
    onClearAll: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Past Diagnostic Records",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Clear All",
                fontSize = 12.sp,
                color = AlertError,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { onClearAll() }
                    .padding(4.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            historyList.forEach { record ->
                var isExpanded by remember { mutableStateOf(false) }
                val parsedConditions = remember(record.conditionsJson) {
                    deserializeConditions(record.conditionsJson)
                }

                val borderTint = when (record.urgencyLevel) {
                    "error" -> AlertError
                    "warning" -> AlertWarning
                    else -> AlertSuccess
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceSlate.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .border(1.dp, BorderSlate, RoundedCornerShape(16.dp))
                        .clickable { isExpanded = !isExpanded }
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatDate(record.timestamp),
                                fontSize = 11.sp,
                                color = TextTertiary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = record.symptomsText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(borderTint.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                    .border(1.dp, borderTint.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = record.urgencyLevel.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = borderTint
                                )
                            }
                            IconButton(
                                onClick = { onDelete(record.id) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TextTertiary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Inside collapsing history
                    AnimatedVisibility(
                        visible = isExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            HorizontalDivider(color = BorderSlate, thickness = 1.dp)

                            Column {
                                Text("Recommendation:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                                Text(record.recommendationTitle, fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(record.recommendationText, fontSize = 13.sp, color = TextSecondary)
                            }

                            if (parsedConditions.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Suggested Conditions:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                                    parsedConditions.forEach { cond ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(cond.name, fontSize = 13.sp, color = NeonCyan)
                                            Text(cond.prob, fontSize = 13.sp, color = NeonCyan, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================================
// ABOUT SCREEN COMPOSE
// ==========================================================
@Composable
fun AboutScreen(onStartDiagnosis: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Hero Section
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(NeonCyan.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    .border(1.dp, NeonCyan.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(12.dp), tint = NeonCyan)
                    Text("OUR STORY", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                }
            }

            Text(
                text = "Making Healthcare\nAccessible to Everyone",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                color = Color.White,
                lineHeight = 34.sp,
                letterSpacing = (-0.5).sp
            )

            Text(
                text = "Care.ai was created with the foundational conviction that everyone deserves immediate, smart health evaluations where they are.",
                fontSize = 14.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        // Three grid cards
        AboutCard(
            title = "Why Care.ai?",
            description = "Millions of individuals experience subtle symptoms daily but postpone clinical visits due to financial or geographical barriers. Care.ai bridges that interval, providing rapid, preliminary algorithmic assessments to guide personal awareness.",
            icon = Icons.Default.Info,
            accentColor = NeonCyan
        )

        AboutCard(
            title = "How It Works?",
            description = "Driven by Google's Gemini LLMs, Care.ai synthesizes written health descriptors, condition snapshots, and medical reports. It holistically cross-references inputs immediately to return probability matches and helpful diagnostic alerts.",
            icon = Icons.Default.Refresh,
            accentColor = IndigoPurple
        )

        AboutCard(
            title = "Highly Secured Storage",
            description = "Health details belong exclusively to you. Care.ai features highly secured storage preventing data to leak. All diagnostic inputs are parsed securely in real-time.",
            icon = Icons.Default.CheckCircle,
            accentColor = AlertSuccess
        )

        // Creator card (nindo aka Shreyansh Kumar Rao)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.02f), RoundedCornerShape(24.dp))
                .border(1.dp, BorderSlate, RoundedCornerShape(24.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .background(NeonCyan.copy(alpha = 0.1f), CircleShape)
                        .border(1.dp, NeonCyan.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "Code",
                        tint = NeonCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Column {
                    Text("CREATED BY", fontSize = 11.sp, color = IndigoPurple, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("nindo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("aka Shreyansh Kumar Rao", fontSize = 13.sp, color = TextSecondary)
                }
            }

            Text(
                text = "Care.ai was built with the vision of democratizing clinical awareness — providing intelligent, premium symptoms scanning to everyone, completely free.",
                fontSize = 13.sp,
                color = TextSecondary,
                lineHeight = 18.sp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("“", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                    Text(
                        text = "I built Care.ai because I believe no one should have to wonder in silence whether their symptoms are serious. Technology should ease that anxiety, not add to it.",
                        fontSize = 12.sp,
                        color = Color.White,
                        lineHeight = 18.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // CTA Section bottom
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Ready to try it?", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Get an instant AI-powered health analysis in seconds.", fontSize = 13.sp, color = TextSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onStartDiagnosis,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = SpaceBlack
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Start Diagnosis", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun AboutCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.02f), RoundedCornerShape(18.dp))
            .border(1.dp, BorderSlate, RoundedCornerShape(18.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(accentColor.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                .border(1.dp, accentColor.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
        }
        Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text(
            text = description,
            fontSize = 13.sp,
            color = TextSecondary,
            lineHeight = 18.sp
        )
    }
}

// ==========================================================
// DESERIALIZATION HELPERS & DATES
// ==========================================================

private fun deserializeConditions(json: String): List<ConditionDiagnosis> {
    return try {
        val moshi = Moshi.Builder().build()
        val type = Types.newParameterizedType(List::class.java, Map::class.java)
        val adapter = moshi.adapter<List<Map<String, String>>>(type)
        val rawList = adapter.fromJson(json) ?: emptyList()
        rawList.map {
            ConditionDiagnosis(
                name = it["name"] ?: "",
                prob = it["prob"] ?: "",
                desc = it["desc"] ?: ""
            )
        }
    } catch (e: Exception) {
        emptyList()
    }
}

private fun formatDate(timestamp: Long): String {
    val date = Date(timestamp)
    val sdf = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
    return sdf.format(date)
}
