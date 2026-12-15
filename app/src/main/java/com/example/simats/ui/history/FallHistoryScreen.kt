package com.example.simats.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.theme.CardBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.simats.data.repository.EventTagType
import com.example.simats.data.repository.HistoryFilter
import com.example.simats.data.repository.HistoryRepository
import com.example.simats.data.repository.TimelineEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.CapturedPhotoImage
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.FullScreenPhotoDialog
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.IncidentVideoPlayerDialog
import com.example.simats.ui.components.InfoCircleIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
import java.io.File
import com.example.simats.ui.dashboard.DashboardTab
import com.example.simats.ui.theme.BackgroundEnd
import com.example.simats.ui.theme.BackgroundMiddle
import com.example.simats.ui.theme.BackgroundStart
import com.example.simats.ui.theme.FallTheme
import com.example.simats.ui.theme.OrbitLineColor
import com.example.simats.ui.theme.PrimaryBlue
import com.example.simats.ui.theme.PulseTeal
import com.example.simats.ui.theme.TagBackground
import com.example.simats.ui.theme.TextPrimary
import com.example.simats.ui.theme.TextSecondary
import com.example.simats.ui.theme.TextTeal

@Composable
fun FallHistoryScreen(
    viewModel: HistoryViewModel = remember { HistoryViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onBottomTabSelected: (DashboardTab) -> Unit = { if (it == DashboardTab.HOME) onNavigateHome() },
    isCaregiverMode: Boolean = false,
    videosOnlyMode: Boolean = false,
    showBottomBar: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.historyData
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refreshData()
    }

    var selectedEventForEdit by remember { mutableStateOf<TimelineEvent?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var fullScreenPhotoEvent by remember { mutableStateOf<TimelineEvent?>(null) }
    var playVideoEvent by remember { mutableStateOf<TimelineEvent?>(null) }
    var deleteConfirmEvent by remember { mutableStateOf<TimelineEvent?>(null) }

    val todayHuman = remember {
        try {
            SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date())
        } catch (_: Exception) {
            ""
        }
    }

    val filteredEvents = remember(
        uiState.selectedFilter,
        uiState.selectedDateFilter,
        uiState.searchQuery,
        data.events,
        videosOnlyMode,
    ) {
        val base = when {
            videosOnlyMode -> data.events.filter {
                !it.videoPath.isNullOrBlank() || !it.videoUrl.isNullOrBlank()
            }
            uiState.selectedFilter == HistoryFilter.ALL_EVENTS -> data.events
            uiState.selectedFilter == HistoryFilter.POSSIBLE_FALLS -> data.events.filter {
                (it.tagType == EventTagType.EMERGENCY) || (it.tagType == EventTagType.RESOLVED)
            }
            else -> data.events.filter { it.tagType == EventTagType.DISMISSED }
        }
        val byDate = when (uiState.selectedDateFilter) {
            HistoryDateFilter.ALL -> base
            HistoryDateFilter.TODAY -> base.filter {
                it.dateString.contains("Today", ignoreCase = true) ||
                    (todayHuman.isNotBlank() && it.dateString.contains(todayHuman, ignoreCase = true))
            }
            HistoryDateFilter.WITH_VIDEO -> base.filter {
                !it.videoPath.isNullOrBlank() || !it.videoUrl.isNullOrBlank()
            }
        }
        val q = uiState.searchQuery.trim()
        if (q.isBlank()) {
            byDate
        } else {
            byDate.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true) ||
                    it.roomName.contains(q, ignoreCase = true) ||
                    it.personName.contains(q, ignoreCase = true) ||
                    it.incidentId.contains(q, ignoreCase = true) ||
                    it.dateString.contains(q, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        BackgroundStart,
                        BackgroundMiddle,
                        BackgroundEnd,
                    ),
                ),
            )
            .systemBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = if (showBottomBar) 82.dp else 24.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = true,
                )

                Text(
                    text = if (videosOnlyMode) "FALL DETECTION VIDEOS" else data.categoryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextTeal,
                    letterSpacing = 0.5.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (videosOnlyMode) "Saved Fall Videos" else data.title,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    if (!videosOnlyMode) {
                        Surface(
                            shape = CircleShape,
                            color = PrimaryBlue,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { showAddDialog = true },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Search bar + Date Filter Pills (Caregiver search/date filter & Video search)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    if (uiState.searchQuery.isEmpty()) {
                        Text(
                            text = "Search by patient, location, incident ID, or date...",
                            fontSize = 13.sp,
                            color = TextSecondary,
                        )
                    }
                    BasicTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChanged,
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 13.sp, color = TextPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (!videosOnlyMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistoryDateFilter.entries.forEach { df ->
                        val active = uiState.selectedDateFilter == df
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.onDateFilterSelected(df) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) PrimaryBlue.copy(alpha = 0.14f) else Color.White,
                            border = BorderStroke(1.dp, if (active) PrimaryBlue else CardBorder),
                        ) {
                            Text(
                                text = df.label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) PrimaryBlue else TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp),
                            )
                        }
                    }
                }
            }

            uiState.downloadStatusMessage?.let { dlMsg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFECFDF5),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(dlMsg, fontSize = 12.sp, color = Color(0xFF065F46), modifier = Modifier.weight(1f))
                        Text(
                            text = "OK",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier.clickable { viewModel.clearDownloadStatus() },
                        )
                    }
                }
            }

            // Segmented Filter Selector Pill
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFE7EFF8),
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HistoryFilter.entries.forEach { filter ->
                        val isSelected = filter == uiState.selectedFilter
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { viewModel.onFilterSelected(filter) },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) Color.White else Color.Transparent,
                            shadowElevation = if (isSelected) 2.dp else 0.dp,
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when (filter) {
                                        HistoryFilter.ALL_EVENTS -> "All events"
                                        HistoryFilter.POSSIBLE_FALLS -> "Possible falls"
                                        HistoryFilter.DISMISSED -> "Dismissed"
                                    },
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PrimaryBlue else TextSecondary,
                                )
                            }
                        }
                    }
                }
            }

            // Overview Summary Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = data.summaryTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = data.summarySubtitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                            color = TextSecondary,
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = TagBackground,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ClockHistoryIcon(
                                modifier = Modifier.size(24.dp),
                                color = PrimaryBlue,
                            )
                        }
                    }
                }
            }

            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data.sectionTitle,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Text(
                    text = "Tap event to edit",
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
            }

            // Vertical Timeline Event List
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (filteredEvents.isEmpty()) {
                    Text(
                        text = if (videosOnlyMode) {
                            "No saved fall detection videos yet. Recordings captured during verified fall events will appear here."
                        } else {
                            "No events in this category."
                        },
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    filteredEvents.forEachIndexed { index, event ->
                        val isLast = index == (filteredEvents.size - 1)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                        ) {
                            // Timeline Dot & Vertical Connector Line Column
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(20.dp)
                                    .fillMaxHeight(),
                            ) {
                                Box(
                                    modifier = Modifier.padding(top = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (event.isRedDot) Color(0xFFDC2626) else PulseTeal,
                                        modifier = Modifier.size(10.dp),
                                    ) {}
                                }

                                if (!isLast) {
                                    Canvas(
                                        modifier = Modifier
                                            .width(2.dp)
                                            .weight(1f)
                                            .padding(top = 4.dp),
                                    ) {
                                        drawLine(
                                            color = OrbitLineColor,
                                            start = Offset(size.width / 2, 0f),
                                            end = Offset(size.width / 2, size.height),
                                            strokeWidth = size.width,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Timeline Event Content Card
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = if (!isLast) 8.dp else 0.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { selectedEventForEdit = event },
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardBorder),
                                shadowElevation = 2.dp,
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = event.dateString,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = TextSecondary,
                                        )

                                        val tagBg = when (event.tagType) {
                                            EventTagType.EMERGENCY -> Color(0xFFFEE2E2)
                                            EventTagType.RESOLVED -> Color(0xFFDCFCE7)
                                            EventTagType.DISMISSED -> Color(0xFFF1F5F9)
                                        }
                                        val tagColor = when (event.tagType) {
                                            EventTagType.EMERGENCY -> Color(0xFFDC2626)
                                            EventTagType.RESOLVED -> PulseTeal
                                            EventTagType.DISMISSED -> TextSecondary
                                        }

                                        Surface(
                                            shape = CircleShape,
                                            color = tagBg,
                                        ) {
                                            Text(
                                                text = "● ${event.tagText}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = tagColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }

                                    Text(
                                        text = event.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                    )

                                    Text(
                                        text = event.subtitle,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        color = TextSecondary,
                                        lineHeight = 16.sp,
                                    )

                                    val hasPhoto by produceState(
                                        initialValue = !event.photoUrl.isNullOrBlank(),
                                        key1 = event.incidentId,
                                        key2 = event.photoPath,
                                        key3 = event.photoUrl,
                                    ) {
                                        value = if (!event.photoUrl.isNullOrBlank()) {
                                            true
                                        } else if (event.photoPath.isNullOrBlank()) {
                                            false
                                        } else {
                                            withContext(Dispatchers.IO) { File(event.photoPath).exists() }
                                        }
                                    }
                                    val hasVideo by produceState(
                                        initialValue = false,
                                        key1 = event.incidentId,
                                        key2 = event.videoPath,
                                        key3 = event.videoUrl,
                                    ) {
                                        value = withContext(Dispatchers.IO) {
                                            HistoryRepository.resolveVerifiedVideoForEvent(event) != null
                                        }
                                    }
                                    if (event.incidentId.isNotBlank() || hasPhoto || hasVideo || event.notificationStatus.isNotBlank()) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (event.incidentId.isNotBlank()) {
                                                Text(
                                                    text = event.incidentId,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PrimaryBlue,
                                                )
                                            }
                                            if (hasPhoto) {
                                                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFEDF5FF)) {
                                                    Text(
                                                        text = "Photo",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PrimaryBlue,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                            if (hasVideo) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFFDCFCE7),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { playVideoEvent = event },
                                                ) {
                                                    Text(
                                                        text = "▶ Play Video",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PulseTeal,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    )
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFFEDF5FF),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable {
                                                            val path = HistoryRepository.resolveVerifiedVideoForEvent(event)
                                                            if (!path.isNullOrBlank()) {
                                                                viewModel.downloadVideoToDownloads(context, path, event.incidentId)
                                                            }
                                                        },
                                                ) {
                                                    Text(
                                                        text = "↓ Save",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = PrimaryBlue,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    )
                                                }
                                                if (!isCaregiverMode) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color(0xFFFEE2E2),
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .clickable { deleteConfirmEvent = event },
                                                    ) {
                                                        Text(
                                                            text = "Delete",
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFFDC2626),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            if (event.personName.isNotBlank()) {
                                                Text(
                                                    text = "· ${event.personName}",
                                                    fontSize = 10.sp,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Disclaimer Banner Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFEDF5FF),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InfoCircleIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = data.disclaimerText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        if (showBottomBar) {
            ClinicalBottomNavBar(
                selectedTab = DashboardTab.HISTORY,
                onTabSelected = { tab ->
                    viewModel.onTabSelected(tab)
                    onBottomTabSelected(tab)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    // --- EVENT DETAILS AND EDIT DIALOG ---

    if (selectedEventForEdit != null) {
        val event = selectedEventForEdit!!
        var status by remember { mutableStateOf(event.tagText) }
        var details by remember { mutableStateOf(event.subtitle) }
        var location by remember { mutableStateOf(event.title.replace("Possible fall · ", "").replace("Event · ", "")) }

        Dialog(onDismissRequest = { selectedEventForEdit = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Event Details & Edit",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Text(
                        text = "Time: ${event.dateString}",
                        fontSize = 12.sp,
                        color = TextSecondary,
                    )

                    if (event.incidentId.isNotBlank() || event.personName.isNotBlank() ||
                        event.detectionResult.isNotBlank() || event.notificationStatus.isNotBlank() ||
                        event.gpsLocation.isNotBlank()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (event.incidentId.isNotBlank()) {
                                    Text(text = "Incident ID: ${event.incidentId}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                }
                                if (event.personName.isNotBlank()) {
                                    Text(text = "Person: ${event.personName}", fontSize = 11.sp, color = TextPrimary)
                                }
                                if (event.detectionResult.isNotBlank()) {
                                    Text(text = "Detection: ${event.detectionResult}", fontSize = 11.sp, color = TextPrimary)
                                }
                                if (event.notificationStatus.isNotBlank()) {
                                    Text(text = "SOS Status: ${event.notificationStatus}", fontSize = 11.sp, color = TextSecondary)
                                }
                                if (event.gpsLocation.isNotBlank()) {
                                    Text(text = "GPS: ${event.gpsLocation}", fontSize = 11.sp, color = PrimaryBlue)
                                }
                                if (event.recordingStatus.isNotBlank()) {
                                    Text(text = "Video Status: ${event.recordingStatus}", fontSize = 11.sp, color = TextSecondary)
                                }
                                if (event.recordingStartTime.isNotBlank()) {
                                    val recWindow = if (event.recordingEndTime.isNotBlank()) {
                                        "${event.recordingStartTime} → ${event.recordingEndTime}"
                                    } else {
                                        event.recordingStartTime
                                    }
                                    Text(text = "Recorded: $recWindow", fontSize = 11.sp, color = TextSecondary)
                                }
                            }
                        }
                    }

                    // Actual Captured Fall Photo & Video Evidence (Authorized Caregiver Viewer)
                    val photoExists by produceState(
                        initialValue = !event.photoUrl.isNullOrBlank(),
                        key1 = event.incidentId,
                        key2 = event.photoPath,
                        key3 = event.photoUrl,
                    ) {
                        value = if (!event.photoUrl.isNullOrBlank()) {
                            true
                        } else if (event.photoPath.isNullOrBlank()) {
                            false
                        } else {
                            withContext(Dispatchers.IO) { File(event.photoPath).exists() }
                        }
                    }
                    val playableVideo by produceState<String?>(
                        initialValue = null,
                        key1 = event.incidentId,
                        key2 = event.videoPath,
                        key3 = event.videoUrl,
                    ) {
                        value = withContext(Dispatchers.IO) {
                            HistoryRepository.resolveVerifiedVideoForEvent(event)
                        }
                    }

                    if (photoExists) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = "Captured Fall Photograph (tap to enlarge)", fontSize = 12.sp, color = TextSecondary)
                            CapturedPhotoImage(
                                photoPath = event.photoPath,
                                photoUrl = event.photoUrl,
                                contentDescription = "Incident photo",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { fullScreenPhotoEvent = event },
                            )
                        }
                    }

                    if (!playableVideo.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { playVideoEvent = event },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                shape = RoundedCornerShape(21.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            ) {
                                Text(
                                    text = "▶ Play Video",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Button(
                                onClick = {
                                    viewModel.downloadVideoToDownloads(context, playableVideo.orEmpty(), event.incidentId)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                shape = RoundedCornerShape(21.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PulseTeal),
                            ) {
                                Text(
                                    text = "↓ Download",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Video unavailable for this incident",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Location", fontSize = 12.sp, color = TextSecondary)
                        BasicTextField(
                            value = location,
                            onValueChange = { location = it },
                            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )
                    }

                    Text(text = "Status", fontSize = 12.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Emergency", "Resolved", "Dismissed").forEach { opt ->
                            val isSelected = opt.equals(status, ignoreCase = true)
                            val bg = when (opt) {
                                "Emergency" -> if (isSelected) Color(0xFFDC2626) else Color(0xFFFEE2E2)
                                "Resolved" -> if (isSelected) PulseTeal else Color(0xFFDCFCE7)
                                else -> if (isSelected) TextSecondary else Color(0xFFF1F5F9)
                            }
                            val textCol = if (isSelected) Color.White else when (opt) {
                                "Emergency" -> Color(0xFFDC2626)
                                "Resolved" -> PulseTeal
                                else -> TextSecondary
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { status = opt },
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                            ) {
                                Text(
                                    text = opt,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textCol,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Event Details & Notes", fontSize = 12.sp, color = TextSecondary)
                        BasicTextField(
                            value = details,
                            onValueChange = { details = it },
                            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )
                    }

                    // Quick Caregiver Actions: Acknowledge & Resolve
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = {
                                viewModel.acknowledgeEvent(event.id, event.incidentId)
                                selectedEventForEdit = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEF3C7)),
                        ) {
                            Text(text = "Acknowledge", color = Color(0xFFB45309), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                viewModel.resolveEvent(event.id, event.incidentId)
                                selectedEventForEdit = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDCFCE7)),
                        ) {
                            Text(text = "Resolve", color = PulseTeal, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Delete button
                    Button(
                        onClick = {
                            viewModel.deleteEvent(event.id)
                            selectedEventForEdit = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(21.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE2E2)),
                    ) {
                        Text(text = "Delete Record", color = Color(0xFFDC2626), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    // Save / Cancel buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { selectedEventForEdit = null },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                        ) {
                            Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                        }

                        Button(
                            onClick = {
                                viewModel.editEvent(event.id, status, details, location)
                                selectedEventForEdit = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        ) {
                            Text(text = "Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // --- ADD EVENT DIALOG ---
    if (showAddDialog) {
        var location by remember { mutableStateOf("Living room") }
        var status by remember { mutableStateOf("Emergency") }
        var details by remember { mutableStateOf("Possible fall detected by care team.") }

        Dialog(onDismissRequest = { showAddDialog = false }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Log Fall Event",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Location", fontSize = 12.sp, color = TextSecondary)
                        BasicTextField(
                            value = location,
                            onValueChange = { location = it },
                            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )
                    }

                    Text(text = "Status", fontSize = 12.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("Emergency", "Resolved", "Dismissed").forEach { opt ->
                            val isSelected = opt.equals(status, ignoreCase = true)
                            val bg = when (opt) {
                                "Emergency" -> if (isSelected) Color(0xFFDC2626) else Color(0xFFFEE2E2)
                                "Resolved" -> if (isSelected) PulseTeal else Color(0xFFDCFCE7)
                                else -> if (isSelected) TextSecondary else Color(0xFFF1F5F9)
                            }
                            val textCol = if (isSelected) Color.White else when (opt) {
                                "Emergency" -> Color(0xFFDC2626)
                                "Resolved" -> PulseTeal
                                else -> TextSecondary
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { status = opt },
                                shape = RoundedCornerShape(10.dp),
                                color = bg,
                            ) {
                                Text(
                                    text = opt,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textCol,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(text = "Details / Notes", fontSize = 12.sp, color = TextSecondary)
                        BasicTextField(
                            value = details,
                            onValueChange = { details = it },
                            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showAddDialog = false },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                        ) {
                            Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                        }

                        Button(
                            onClick = {
                                viewModel.logNewEvent(location, status, details)
                                showAddDialog = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        ) {
                            Text(text = "Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    val photoEvent = fullScreenPhotoEvent
    if (photoEvent != null && (!photoEvent.photoPath.isNullOrBlank() || !photoEvent.photoUrl.isNullOrBlank())) {
        FullScreenPhotoDialog(
            photoPath = photoEvent.photoPath,
            photoUrl = photoEvent.photoUrl,
            title = "Fall Photo · ${photoEvent.personName.ifBlank { "Incident" }}",
            subtitle = "${photoEvent.incidentId} · ${photoEvent.dateString}",
            onDismiss = { fullScreenPhotoEvent = null },
        )
    }

    val vidEvent = playVideoEvent
    val vidTarget by produceState<String?>(
        initialValue = null,
        key1 = vidEvent?.incidentId,
        key2 = vidEvent?.videoPath,
        key3 = vidEvent?.videoUrl,
    ) {
        value = vidEvent?.let {
            withContext(Dispatchers.IO) { HistoryRepository.resolveVerifiedVideoForEvent(it) }
        }
    }
    if (vidEvent != null && !vidTarget.isNullOrBlank()) {
        IncidentVideoPlayerDialog(
            incidentId = vidEvent.incidentId,
            videoPathOrUrl = vidTarget.orEmpty(),
            title = "Incident Video · ${vidEvent.personName.ifBlank { "Recording" }}",
            subtitle = "${vidEvent.incidentId} · ${vidEvent.dateString}",
            onDismiss = { playVideoEvent = null },
        )
    }

    deleteConfirmEvent?.let { ev ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteConfirmEvent = null },
            title = { Text("Delete Fall Recording?", fontWeight = FontWeight.Bold, color = TextPrimary) },
            text = { Text("This will remove the event record (${ev.incidentId.ifBlank { ev.dateString }}) from your history.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteEvent(ev.id)
                        deleteConfirmEvent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { deleteConfirmEvent = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun DashboardBottomNavBar(
    selectedTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavBarItem(
                title = "Home",
                icon = { HomeIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HOME) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HOME,
            ) { onTabSelected(DashboardTab.HOME) }

            NavBarItem(
                title = "History",
                icon = { ClockHistoryIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.HISTORY) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.HISTORY,
            ) { onTabSelected(DashboardTab.HISTORY) }

            NavBarItem(
                title = "Reports",
                icon = { BarChartIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.REPORTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.REPORTS,
            ) { onTabSelected(DashboardTab.REPORTS) }

            NavBarItem(
                title = "Alerts",
                icon = { BellIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.ALERTS) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.ALERTS,
            ) { onTabSelected(DashboardTab.ALERTS) }

            NavBarItem(
                title = "Profile",
                icon = { UserCircleIcon(modifier = Modifier.size(20.dp), color = if (selectedTab == DashboardTab.PROFILE) PrimaryBlue else TextSecondary) },
                isSelected = selectedTab == DashboardTab.PROFILE,
            ) { onTabSelected(DashboardTab.PROFILE) }
        }
    }
}

@Composable
private fun NavBarItem(
    title: String,
    icon: @Composable () -> Unit,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(CircleShape)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        icon()
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) PrimaryBlue else TextSecondary,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun FallHistoryScreenPreview() {
    FallTheme {
        FallHistoryScreen()
    }
}
