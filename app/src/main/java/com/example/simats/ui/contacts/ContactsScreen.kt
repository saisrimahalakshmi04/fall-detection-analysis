package com.example.simats.ui.contacts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextOverflow
import com.example.simats.ui.components.ClinicalBottomNavBar
import com.example.simats.ui.theme.CardBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.simats.data.repository.CareContact
import com.example.simats.ui.components.BarChartIcon
import com.example.simats.ui.components.BellIcon
import com.example.simats.ui.components.ClockHistoryIcon
import com.example.simats.ui.components.HomeIcon
import com.example.simats.ui.components.InfoCircleIcon
import com.example.simats.ui.components.PhoneIcon
import com.example.simats.ui.components.TopBackBar
import com.example.simats.ui.components.UserCircleIcon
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
fun ContactsScreen(
    viewModel: ContactsViewModel = remember { ContactsViewModel() },
    onNavigateBack: () -> Unit = {},
    onNavigateCaregiver: () -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateHistory: () -> Unit = {},
    onNavigateReports: () -> Unit = {},
    onNavigateAlerts: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val data = uiState.contactsData
    val context = LocalContext.current

    var showAddDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<CareContact?>(null) }
    var deletingContact by remember { mutableStateOf<CareContact?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refreshData()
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
                .padding(bottom = 84.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                TopBackBar(
                    onNavigateBack = onNavigateBack,
                    showBell = false,
                )

                Text(
                    text = data.categoryText,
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
                        text = data.title,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.padding(top = 4.dp),
                    )

                    Surface(
                        shape = CircleShape,
                        color = PrimaryBlue,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable {
                                viewModel.clearMessages()
                                showAddDialog = true
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = data.description,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextSecondary,
                    lineHeight = 20.sp,
                )
            }

            if (uiState.isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = PrimaryBlue,
                    trackColor = Color(0xFFE2E8F0),
                )
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        fontSize = 12.sp,
                        color = Color(0xFFB91C1C),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (!uiState.successMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFDCFCE7),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = uiState.successMessage.orEmpty(),
                        fontSize = 12.sp,
                        color = PulseTeal,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Empty State or Saved Emergency Contacts List
            if (data.contacts.isEmpty() && !uiState.isLoading) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No emergency contacts yet",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Add at least one trusted family member, guardian, or friend so SOS alerts can notify them immediately.",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            lineHeight = 18.sp,
                        )
                    }
                }
            } else {
                data.contacts.forEach { contact ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable {
                                viewModel.clearMessages()
                                editingContact = contact
                            },
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardBorder),
                        shadowElevation = 2.dp,
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = TagBackground,
                                        modifier = Modifier.size(46.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = contact.initials,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryBlue,
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.padding(end = 8.dp)) {
                                        Text(
                                            text = contact.name,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = contact.relation,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Normal,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFDCFCE7),
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val dialUri = Uri.parse("tel:${contact.countryCode}${contact.phoneNumber}")
                                            context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                                        },
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        PhoneIcon(
                                            modifier = Modifier.size(18.dp),
                                            color = PulseTeal,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = contact.fullPhone.ifBlank { "${contact.countryCode} ${contact.phoneNumber}" },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = TextPrimary,
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (contact.isPrimary) Color(0xFFDCFCE7) else Color(0xFFEDF5FF),
                                    ) {
                                        Text(
                                            text = "● ${contact.tagText}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (contact.isPrimary) PulseTeal else PrimaryBlue,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }

                                    Text(
                                        text = "Edit",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryBlue,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                viewModel.clearMessages()
                                                editingContact = contact
                                            }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    )

                                    Text(
                                        text = "Delete",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { deletingContact = contact }
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Add Emergency Contact Button
            Surface(
                onClick = {
                    viewModel.clearMessages()
                    showAddDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFFEDF5FF),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    UserCircleIcon(
                        modifier = Modifier.size(18.dp),
                        color = PrimaryBlue,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "+ Add Emergency Contact",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue,
                    )
                }
            }

            // SOS Alert History Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "SOS Alert History (${data.sosHistory.size})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (data.sosHistory.isEmpty()) {
                            Text(
                                text = "No SOS alerts have been triggered yet.",
                                fontSize = 13.sp,
                                color = TextSecondary,
                            )
                        } else {
                            data.sosHistory.forEachIndexed { idx, alert ->
                                val (badgeBg, badgeFg, badgeLabel) = when (alert.deliveryStatus.uppercase()) {
                                    "DELIVERED" -> Triple(Color(0xFFDCFCE7), PulseTeal, "Delivered (${alert.deliveredCount}/${alert.totalContacts})")
                                    "PARTIAL" -> Triple(Color(0xFFFEF3C7), Color(0xFFD97706), "Partial (${alert.deliveredCount}/${alert.totalContacts})")
                                    "NOT_CONFIGURED" -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "Not Sent · Gateway Unconfigured")
                                    else -> Triple(Color(0xFFFEE2E2), Color(0xFFDC2626), "Delivery Failed")
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = alert.createdAt.ifBlank { "Recent SOS" },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = badgeBg,
                                        ) {
                                            Text(
                                                text = badgeLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeFg,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = alert.locationText,
                                        fontSize = 11.sp,
                                        color = PrimaryBlue,
                                    )
                                    if (alert.providerSummary.isNotBlank()) {
                                        Text(
                                            text = alert.providerSummary,
                                            fontSize = 11.sp,
                                            color = TextSecondary,
                                            lineHeight = 15.sp,
                                        )
                                    }
                                }

                                if (idx < data.sosHistory.lastIndex) {
                                    HorizontalDivider(color = OrbitLineColor, thickness = 1.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Disclaimer Banner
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

        // Bottom Navigation Bar
        ClinicalBottomNavBar(
            selectedTab = uiState.selectedTab,
            onTabSelected = { tab ->
                viewModel.onTabSelected(tab)
                when (tab) {
                    DashboardTab.HOME -> onNavigateHome()
                    DashboardTab.HEALTH, DashboardTab.REPORTS -> onNavigateReports()
                    DashboardTab.HISTORY -> onNavigateHistory()
                    DashboardTab.NOTIFICATIONS, DashboardTab.ALERTS -> onNavigateAlerts()
                    DashboardTab.PROFILE -> onNavigateProfile()
                    DashboardTab.MEDICATIONS -> onNavigateHome()
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (showAddDialog) {
        AddEditEmergencyContactDialog(
            initialContact = null,
            isSaving = uiState.isSaving,
            errorMessage = uiState.errorMessage,
            onDismiss = {
                viewModel.clearMessages()
                showAddDialog = false
            },
            onSave = { name, cc, phone, relation, isPrimary, shareLocation ->
                viewModel.addContact(name, cc, phone, relation, isPrimary, shareLocation) {
                    showAddDialog = false
                }
            },
        )
    }

    val editTarget = editingContact
    if (editTarget != null) {
        AddEditEmergencyContactDialog(
            initialContact = editTarget,
            isSaving = uiState.isSaving,
            errorMessage = uiState.errorMessage,
            onDismiss = {
                viewModel.clearMessages()
                editingContact = null
            },
            onSave = { name, cc, phone, relation, isPrimary, shareLocation ->
                viewModel.updateContact(editTarget.id, name, cc, phone, relation, isPrimary, shareLocation) {
                    editingContact = null
                }
            },
        )
    }

    val deleteTarget = deletingContact
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingContact = null },
            containerColor = Color.White,
            title = {
                Text(text = "Delete Contact?", fontWeight = FontWeight.Bold, color = TextPrimary)
            },
            text = {
                Text(
                    text = "Remove ${deleteTarget.name} (${deleteTarget.fullPhone}) from your emergency contacts?",
                    color = TextSecondary,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteContact(deleteTarget.id) {
                            deletingContact = null
                        }
                    },
                ) {
                    Text(text = "Delete", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingContact = null }) {
                    Text(text = "Cancel", color = TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun AddEditEmergencyContactDialog(
    initialContact: CareContact?,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, countryCode: String, phone: String, relationship: String, isPrimary: Boolean, shareLocation: Boolean) -> Unit,
) {
    val isEdit = initialContact != null
    var name by remember(initialContact?.id) { mutableStateOf(initialContact?.name.orEmpty()) }
    var countryCode by remember(initialContact?.id) { mutableStateOf(initialContact?.countryCode ?: "+91") }
    var phone by remember(initialContact?.id) { mutableStateOf(initialContact?.phoneNumber.orEmpty()) }
    var relation by remember(initialContact?.id) { mutableStateOf(initialContact?.relation ?: "Parent") }
    var isPrimary by remember(initialContact?.id) { mutableStateOf(initialContact?.isPrimary ?: false) }
    var shareLocation by remember(initialContact?.id) { mutableStateOf(initialContact?.shareLocation ?: true) }

    val countryPresets = listOf("+91", "+1", "+44", "+61", "+971")
    val relationPresets = listOf("Parent", "Guardian", "Spouse", "Son", "Daughter", "Friend", "Doctor")

    Dialog(onDismissRequest = onDismiss) {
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
                    text = if (isEdit) "Edit Emergency Contact" else "Add Emergency Contact",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEE2E2),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            fontSize = 12.sp,
                            color = Color(0xFFB91C1C),
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text = "Contact Name *", fontSize = 12.sp, color = TextSecondary)
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Mobile Number with Country Code *", fontSize = 12.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        countryPresets.forEach { preset ->
                            val sel = countryCode == preset
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) PrimaryBlue else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { countryCode = preset },
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) Color.White else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BasicTextField(
                            value = countryCode,
                            onValueChange = { countryCode = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            textStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue),
                            modifier = Modifier
                                .width(76.dp)
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )

                        BasicTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(text = "Relationship *", fontSize = 12.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        relationPresets.forEach { preset ->
                            val sel = relation.equals(preset, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) TagBackground else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { relation = preset },
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) PrimaryBlue else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    BasicTextField(
                        value = relation,
                        onValueChange = { relation = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 14.sp, color = TextPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Primary Emergency Contact", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(text = "Contacted first in an emergency", fontSize = 11.sp, color = TextSecondary)
                    }
                    Switch(
                        checked = isPrimary,
                        onCheckedChange = { isPrimary = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PulseTeal,
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Share Emergency Location", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(text = "Include live GPS link in SOS alerts", fontSize = 11.sp, color = TextSecondary)
                    }
                    Switch(
                        checked = shareLocation,
                        onCheckedChange = { shareLocation = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PulseTeal,
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    ) {
                        Text(text = "Cancel", color = TextSecondary, fontSize = 14.sp)
                    }

                    Button(
                        onClick = { onSave(name, countryCode, phone, relation, isPrimary, shareLocation) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .weight(1.2f)
                            .height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = if (isEdit) "Save Changes" else "Save Contact",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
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
fun ContactsScreenPreview() {
    FallTheme {
        ContactsScreen()
    }
}
