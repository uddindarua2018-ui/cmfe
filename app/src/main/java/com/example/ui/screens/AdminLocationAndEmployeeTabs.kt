package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.UserRole
import com.example.model.WorkLocation
import com.example.theme.EmeraldContainer
import com.example.theme.EmeraldSuccess
import com.example.theme.MarineTealDark
import com.example.theme.MarineTealLight
import com.example.theme.MarineTealPrimary
import com.example.theme.MarineTealSoft
import com.example.theme.RedContainer
import com.example.theme.RedDanger
import com.example.theme.SlateBorder
import com.example.theme.SlateSurface
import com.example.theme.SlateSurfaceAlt
import com.example.theme.SlateTextMuted
import com.example.theme.SlateTextSecondary
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FeedbackBanner
import com.example.util.LocationHelper
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AdminLocationTab(
    allLocations: List<WorkLocation>,
    supabaseClient: SupabaseClient,
    onReloadLocations: suspend () -> Unit,
    onRemoveLocationLocally: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var editId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var lat by remember { mutableStateOf("") }
    var lng by remember { mutableStateOf("") }
    var radiusM by remember { mutableStateOf("150") }
    var isActive by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var deleteCandidate by remember { mutableStateOf<WorkLocation?>(null) }

    fun resetForm() {
        editId = null
        name = ""
        lat = ""
        lng = ""
        radiusM = "150"
        isActive = true
    }

    fun captureCurrentGps() {
        scope.launch {
            busy = true
            val coords = runCatching { LocationHelper.captureCurrentLocation(context) }.getOrNull()
            if (coords != null) {
                lat = String.format(Locale.US, "%.6f", coords.lat)
                lng = String.format(Locale.US, "%.6f", coords.lng)
                feedback = FeedbackMessage(
                    "Captured current coordinates (±${coords.accuracyM.roundToInt()}m).",
                    isError = false
                )
            } else {
                feedback = FeedbackMessage(
                    "Could not get GPS coordinates. Enable device location services and retry.",
                    isError = true
                )
            }
            busy = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            captureCurrentGps()
        } else {
            feedback = FeedbackMessage(
                "Location permission is required to capture current coordinates.",
                isError = true
            )
        }
    }

    val filteredLocations = remember(allLocations, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) allLocations
        else allLocations.filter { loc ->
            loc.name.lowercase(Locale.US).contains(q) ||
                loc.lat.toString().contains(q) ||
                loc.lng.toString().contains(q)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MarineTealPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (editId != null) "Edit Work Location" else "Add Geofence Site",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                captureCurrentGps()
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        },
                        enabled = !busy,
                        border = BorderStroke(1.dp, MarineTealLight),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MarineTealSoft,
                            contentColor = MarineTealDark
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("admin_use_current_gps_button")
                    ) {
                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Use GPS")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Site Name") },
                    placeholder = { Text("Contai Marine Office") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_site_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = lat,
                        onValueChange = { lat = it },
                        label = { Text("Latitude") },
                        placeholder = { Text("21.7785") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lng,
                        onValueChange = { lng = it },
                        label = { Text("Longitude") },
                        placeholder = { Text("87.7495") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = radiusM,
                    onValueChange = { radiusM = it.filter(Char::isDigit) },
                    label = { Text("Geofence Radius (meters)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isActive = !isActive }
                    ) {
                        Checkbox(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = CheckboxDefaults.colors(checkedColor = MarineTealPrimary)
                        )
                        Text(
                            text = "Active geofence site",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (editId != null) {
                            OutlinedButton(
                                onClick = ::resetForm,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = {
                                val parsedLat = lat.trim().toDoubleOrNull()
                                val parsedLng = lng.trim().toDoubleOrNull()
                                val parsedRad = radiusM.trim().toDoubleOrNull()
                                if (name.isBlank() || parsedLat == null || parsedLng == null || parsedRad == null || parsedRad <= 0) {
                                    feedback = FeedbackMessage(
                                        "Enter valid location name, latitude, longitude, and radius.",
                                        isError = true
                                    )
                                    return@Button
                                }
                                scope.launch {
                                    busy = true
                                    feedback = null
                                    runCatching {
                                        supabaseClient.saveWorkLocation(
                                            editId = editId,
                                            name = name.trim(),
                                            lat = parsedLat,
                                            lng = parsedLng,
                                            radiusM = parsedRad,
                                            isActive = isActive
                                        )
                                        onReloadLocations()
                                        feedback = FeedbackMessage(
                                            if (editId != null) "Work location updated." else "Work location added.",
                                            isError = false
                                        )
                                        resetForm()
                                    }.onFailure { err ->
                                        feedback = FeedbackMessage(
                                            err.message ?: "Failed to save work location.",
                                            isError = true
                                        )
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_save_site_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (editId != null) "Update" else "Save Site")
                        }
                    }
                }

                FeedbackBanner(feedback = feedback)
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search geofence locations (${allLocations.size})") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_site_search_input")
        )

        if (filteredLocations.isEmpty()) {
            EmptyStateCard(
                title = "No matching locations",
                subtitle = if (allLocations.isEmpty()) {
                    "Add an office or vessel yard geofence above."
                } else {
                    "No geofence locations match \"$searchQuery\"."
                },
                icon = Icons.Filled.LocationOn
            )
        } else {
            filteredLocations.forEach { loc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SlateSurface),
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = loc.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (loc.isActive) EmeraldContainer else SlateSurfaceAlt,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (loc.isActive) "Active" else "Inactive",
                                        color = if (loc.isActive) EmeraldSuccess else SlateTextMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${String.format(Locale.US, "%.5f", loc.lat)}, ${String.format(Locale.US, "%.5f", loc.lng)} · Radius ${loc.radiusM.roundToInt()}m",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextMuted
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    editId = loc.id
                                    name = loc.name
                                    lat = loc.lat.toString()
                                    lng = loc.lng.toString()
                                    radiusM = loc.radiusM.roundToInt().toString()
                                    isActive = loc.isActive
                                    feedback = null
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_site_${loc.id ?: loc.name}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit location", tint = MarineTealPrimary)
                            }
                            IconButton(
                                onClick = { deleteCandidate = loc },
                                enabled = !busy && !loc.id.isNullOrBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_site_${loc.id ?: loc.name}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete location", tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleteCandidate = null },
            title = { Text("Delete Work Location?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove \"${target.name}\" (${target.radiusM.roundToInt()}m geofence)? Staff will no longer be able to punch inside this zone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id ?: return@Button
                        scope.launch {
                            busy = true
                            runCatching {
                                supabaseClient.deleteWorkLocation(id)
                                onRemoveLocationLocally(id)
                                if (editId == id) resetForm()
                                feedback = FeedbackMessage("Deleted location ${target.name}.", isError = false)
                                deleteCandidate = null
                            }.onFailure { err ->
                                feedback = FeedbackMessage(err.message ?: "Failed to delete location.", isError = true)
                                deleteCandidate = null
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger),
                    modifier = Modifier.testTag("confirm_delete_site_button")
                ) {
                    Text(if (busy) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }, enabled = !busy) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun AdminEmployeeTab(
    allEmployees: List<Employee>,
    supabaseClient: SupabaseClient,
    onRefreshAll: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()

    var editId by remember { mutableStateOf<String?>(null) }
    var employeeCode by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.EMPLOYEE.apiValue) }
    var roleMenuExpanded by remember { mutableStateOf(false) }
    var joiningDate by remember { mutableStateOf("") }
    var authUserId by remember { mutableStateOf("") }
    var isActive by remember { mutableStateOf(true) }
    var reason by remember { mutableStateOf("Staff profile update") }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<FeedbackMessage?>(null) }
    var deleteCandidate by remember { mutableStateOf<Employee?>(null) }

    fun resetForm() {
        editId = null
        employeeCode = ""
        fullName = ""
        role = UserRole.EMPLOYEE.apiValue
        joiningDate = ""
        authUserId = ""
        isActive = true
        reason = "Staff profile update"
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateSurface),
            border = BorderStroke(1.dp, SlateBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.People, contentDescription = null, tint = MarineTealPrimary, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (editId != null) "Edit Staff Member" else "Add / Link Staff Member",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = employeeCode,
                        onValueChange = { employeeCode = it },
                        label = { Text("Employee Code") },
                        placeholder = { Text("CM-101") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        placeholder = { Text("Staff full name") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { roleMenuExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("admin_employee_role_selector")
                        ) {
                            Text(
                                text = "Role: ${role.replace('_', ' ').uppercase(Locale.US)}",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select role")
                        }
                        DropdownMenu(
                            expanded = roleMenuExpanded,
                            onDismissRequest = { roleMenuExpanded = false }
                        ) {
                            UserRole.entries.forEach { r ->
                                DropdownMenuItem(
                                    text = { Text(r.apiValue.replace('_', ' ').uppercase(Locale.US)) },
                                    onClick = {
                                        role = r.apiValue
                                        roleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = joiningDate,
                        onValueChange = { joiningDate = it },
                        label = { Text("Joining (YYYY-MM-DD)") },
                        placeholder = { Text("2026-01-01") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = authUserId,
                    onValueChange = { authUserId = it },
                    label = { Text("Supabase Auth User UUID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Audit Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { isActive = !isActive }
                    ) {
                        Checkbox(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            colors = CheckboxDefaults.colors(checkedColor = MarineTealPrimary)
                        )
                        Text("Active account", style = MaterialTheme.typography.bodySmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (editId != null) {
                            OutlinedButton(
                                onClick = ::resetForm,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Cancel")
                            }
                        }
                        Button(
                            onClick = {
                                if (employeeCode.isBlank() || fullName.isBlank() || reason.isBlank()) {
                                    feedback = FeedbackMessage(
                                        "Employee code, full name, and reason are required.",
                                        isError = true
                                    )
                                    return@Button
                                }
                                scope.launch {
                                    busy = true
                                    feedback = null
                                    runCatching {
                                        supabaseClient.adminUpsertEmployee(
                                            id = editId,
                                            employeeCode = employeeCode.trim(),
                                            fullName = fullName.trim(),
                                            role = role,
                                            joiningDate = joiningDate.trim().takeIf { it.isNotEmpty() },
                                            authUserId = authUserId.trim().takeIf { it.isNotEmpty() },
                                            isActive = isActive,
                                            reason = reason.trim()
                                        )
                                        onRefreshAll()
                                        feedback = FeedbackMessage(
                                            if (editId != null) "Employee profile updated." else "New employee created.",
                                            isError = false
                                        )
                                        resetForm()
                                    }.onFailure { err ->
                                        feedback = FeedbackMessage(err.message ?: "Failed to save employee.", isError = true)
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            colors = ButtonDefaults.buttonColors(containerColor = MarineTealPrimary),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("admin_save_employee_button")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (editId != null) "Update" else "Save Staff")
                        }
                    }
                }

                FeedbackBanner(feedback = feedback)
            }
        }

        allEmployees.forEach { emp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = SlateSurface),
                border = BorderStroke(1.dp, SlateBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(emp.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = emp.employeeCode,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextMuted
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Surface(color = MarineTealSoft, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = emp.role.replace('_', ' ').uppercase(Locale.US),
                                    color = MarineTealDark,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (!emp.isActive) {
                                Surface(color = RedContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "Inactive",
                                        color = RedDanger,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (!emp.joiningDate.isNullOrBlank()) {
                            Text(
                                text = "Joined: ${emp.joiningDate}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = SlateTextMuted,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                editId = emp.id
                                employeeCode = emp.employeeCode
                                fullName = emp.fullName
                                role = emp.role
                                joiningDate = emp.joiningDate.orEmpty()
                                authUserId = emp.authUserId.orEmpty()
                                isActive = emp.isActive
                                feedback = null
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit employee", tint = MarineTealPrimary)
                        }
                        IconButton(
                            onClick = { deleteCandidate = emp },
                            enabled = !busy,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete employee", tint = RedDanger)
                        }
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!busy) deleteCandidate = null },
            title = { Text("Remove Employee?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${target.fullName} (${target.employeeCode})? This writes an audit entry in Supabase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            runCatching {
                                supabaseClient.adminDeleteEmployee(target.id, "Removed by admin")
                                onRefreshAll()
                                if (editId == target.id) resetForm()
                                feedback = FeedbackMessage("Removed ${target.fullName}.", isError = false)
                                deleteCandidate = null
                            }.onFailure { err ->
                                feedback = FeedbackMessage(err.message ?: "Failed to remove employee.", isError = true)
                                deleteCandidate = null
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger)
                ) {
                    Text(if (busy) "Removing..." else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }, enabled = !busy) {
                    Text("Cancel")
                }
            }
        )
    }
}
