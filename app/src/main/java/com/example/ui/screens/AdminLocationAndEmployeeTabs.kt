package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseClient
import com.example.model.Employee
import com.example.model.FeedbackMessage
import com.example.model.UserRole
import com.example.model.WorkLocation
import com.example.ui.components.AttendDeskDatePickerDialog
import com.example.ui.components.FeedbackBanner
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.Red600
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate600
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Teal700
import com.example.util.TimeAndGeo
import kotlinx.coroutines.launch
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
fun AdminLocationsTab(
    locations: List<WorkLocation>,
    supabase: SupabaseClient,
    onLocationDeletedLocally: (String) -> Unit = {},
    onReload: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var editLocId by remember { mutableStateOf("") }
    var locName by remember { mutableStateOf("") }
    var locLat by remember { mutableStateOf("") }
    var locLng by remember { mutableStateOf("") }
    var locRadius by remember { mutableStateOf("500") }
    var locActive by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<FeedbackMessage?>(null) }
    var locationSearch by remember { mutableStateOf("") }
    var deleteLocationTarget by remember { mutableStateOf<WorkLocation?>(null) }

    val filteredLocations = remember(locations, locationSearch) {
        val q = locationSearch.trim().lowercase()
        if (q.isEmpty()) {
            locations
        } else {
            locations.filter { loc ->
                loc.name.lowercase().contains(q) ||
                    loc.lat.toString().contains(q) ||
                    loc.lng.toString().contains(q)
            }
        }
    }

    fun resetForm() {
        editLocId = ""
        locName = ""
        locLat = ""
        locLng = ""
        locRadius = "500"
        locActive = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editLocId.isNotBlank()) "Edit Location" else "Add Work Location",
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900
                        )
                        if (editLocId.isNotBlank()) {
                            TextButton(onClick = { resetForm() }) {
                                Text("Cancel Edit", color = Slate500)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = locName,
                        onValueChange = { locName = it },
                        label = { Text("Location Name") },
                        placeholder = { Text("e.g. Main Office") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = locLat,
                            onValueChange = { locLat = it },
                            label = { Text("Latitude") },
                            placeholder = { Text("22.572646") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = locLng,
                            onValueChange = { locLng = it },
                            label = { Text("Longitude") },
                            placeholder = { Text("88.363895") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = locRadius,
                            onValueChange = { locRadius = it.filter(Char::isDigit) },
                            label = { Text("Radius (m)") },
                            placeholder = { Text("500") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Checkbox(
                                checked = locActive,
                                onCheckedChange = { locActive = it },
                                colors = CheckboxDefaults.colors(checkedColor = Teal700)
                            )
                            Text("Location Active", style = MaterialTheme.typography.bodySmall, color = Slate800)
                        }
                    }

                    FeedbackBanner(msg)

                    Button(
                        onClick = {
                            if (busy) return@Button
                            msg = null
                            val parsedLat = locLat.toDoubleOrNull()
                            val parsedLng = locLng.toDoubleOrNull()
                            val parsedRadius = locRadius.toDoubleOrNull()
                            when {
                                locName.trim().isBlank() -> msg = FeedbackMessage("Location name is required.", true)
                                parsedLat == null || parsedLat < -90 || parsedLat > 90 -> msg = FeedbackMessage("Enter a valid latitude (-90 to 90).", true)
                                parsedLng == null || parsedLng < -180 || parsedLng > 180 -> msg = FeedbackMessage("Enter a valid longitude (-180 to 180).", true)
                                parsedRadius == null || parsedRadius <= 0 -> msg = FeedbackMessage("Radius must be greater than 0 meters.", true)
                                else -> scope.launch {
                                    busy = true
                                    val cleanLat = round(parsedLat * 10_000_000.0) / 10_000_000.0
                                    val cleanLng = round(parsedLng * 10_000_000.0) / 10_000_000.0
                                    val cleanRad = parsedRadius.roundToInt()
                                    val cleanName = locName.trim()
                                    runCatching {
                                        supabase.saveWorkLocation(
                                            editId = editLocId.ifBlank { null },
                                            name = cleanName,
                                            lat = cleanLat,
                                            lng = cleanLng,
                                            radiusM = cleanRad,
                                            isActive = locActive
                                        )
                                        msg = FeedbackMessage(
                                            if (editLocId.isNotBlank()) "Updated \"$cleanName\" (Radius: ${cleanRad}m)."
                                            else "Added new location \"$cleanName\" (Radius: ${cleanRad}m).",
                                            isError = false
                                        )
                                        resetForm()
                                        onReload()
                                    }.onFailure { err ->
                                        msg = FeedbackMessage("Location save error: ${err.message}", isError = true)
                                    }
                                    busy = false
                                }
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editLocId.isNotBlank()) "Save Location Changes" else "Add Location")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (locationSearch.isBlank()) {
                        "Configured Work Locations (${locations.size})"
                    } else {
                        "Configured Work Locations (${filteredLocations.size} of ${locations.size})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900
                )
                OutlinedTextField(
                    value = locationSearch,
                    onValueChange = { locationSearch = it },
                    placeholder = { Text("Search ${locations.size} locations by name or lat/lng...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (locationSearch.isNotBlank()) {
                            IconButton(onClick = { locationSearch = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear location search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("locations_search_input")
                )
                FeedbackBanner(msg)
            }
        }

        if (filteredLocations.isEmpty()) {
            item {
                Text(
                    text = if (locations.isEmpty()) "No work locations configured." else "No locations match \"$locationSearch\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
            }
        } else {
            items(
                items = filteredLocations,
                key = { it.id ?: "${it.name}_${it.lat}_${it.lng}" }
            ) { loc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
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
                            Text(loc.name, style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text(
                                text = "${loc.lat}, ${loc.lng}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                            Text(
                                text = "Radius ${loc.radiusM.roundToInt()}m · ${if (loc.isActive) "Active" else "Inactive"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (loc.isActive) Emerald700 else Slate400
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    editLocId = loc.id.orEmpty()
                                    locName = loc.name
                                    locLat = loc.lat.toString()
                                    locLng = loc.lng.toString()
                                    locRadius = loc.radiusM.roundToInt().toString()
                                    locActive = loc.isActive
                                    msg = null
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit", fontSize = 12.sp)
                            }
                            if (!loc.id.isNullOrBlank()) {
                                IconButton(
                                    onClick = { deleteLocationTarget = loc },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_location_${loc.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Delete ${loc.name}",
                                        tint = Red600
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val locToDelete = deleteLocationTarget
    if (locToDelete != null && !locToDelete.id.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { if (!busy) deleteLocationTarget = null },
            title = { Text("Delete this location?") },
            text = {
                Text("Remove geofence location \"${locToDelete.name}\" (${locToDelete.radiusM.roundToInt()}m radius) permanently?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idToDelete = locToDelete.id
                        scope.launch {
                            busy = true
                            runCatching {
                                supabase.deleteWorkLocation(idToDelete)
                                if (editLocId == idToDelete) {
                                    resetForm()
                                }
                                onLocationDeletedLocally(idToDelete)
                                deleteLocationTarget = null
                                msg = FeedbackMessage("Deleted location \"${locToDelete.name}\".", isError = false)
                                onReload()
                            }.onFailure { err ->
                                deleteLocationTarget = null
                                msg = FeedbackMessage("Delete failed: ${err.message}", isError = true)
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Red600),
                    modifier = Modifier.testTag("confirm_delete_location_button")
                ) {
                    Text(if (busy) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!busy) deleteLocationTarget = null },
                    enabled = !busy
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminEmployeesTab(
    employees: List<Employee>,
    supabase: SupabaseClient,
    onDataChanged: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var editEmpId by remember { mutableStateOf("") }
    var empCode by remember { mutableStateOf("") }
    var empFullName by remember { mutableStateOf("") }
    var empRole by remember { mutableStateOf(UserRole.EMPLOYEE) }
    var empJoiningDate by remember { mutableStateOf(TimeAndGeo.getTodayISO()) }
    var empAuthUid by remember { mutableStateOf("") }
    var empReason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<FeedbackMessage?>(null) }
    var deleteTarget by remember { mutableStateOf<Employee?>(null) }

    var roleMenuExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun resetForm() {
        editEmpId = ""
        empCode = ""
        empFullName = ""
        empRole = UserRole.EMPLOYEE
        empJoiningDate = TimeAndGeo.getTodayISO()
        empAuthUid = ""
        empReason = ""
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editEmpId.isNotBlank()) "Edit Employee ($empCode)" else "Link Supabase Auth User",
                            style = MaterialTheme.typography.titleMedium,
                            color = Slate900
                        )
                        if (editEmpId.isNotBlank()) {
                            TextButton(onClick = { resetForm() }) {
                                Text("Clear", color = Slate500)
                            }
                        }
                    }

                    Surface(
                        color = Slate50,
                        border = BorderStroke(1.dp, Slate200),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = Teal700, modifier = Modifier.size(18.dp))
                            Text(
                                "Login credentials (email & password) must be created in Supabase Authentication -> Users first. Paste the generated Auth User UUID below to link or edit an employee profile.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate600
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = empCode,
                            onValueChange = { empCode = it },
                            label = { Text("Code") },
                            placeholder = { Text("EMP003") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1f)
                        )

                        ExposedDropdownMenuBox(
                            expanded = roleMenuExpanded,
                            onExpandedChange = { roleMenuExpanded = !roleMenuExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            OutlinedTextField(
                                value = empRole.apiValue,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Role") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = roleMenuExpanded,
                                onDismissRequest = { roleMenuExpanded = false }
                            ) {
                                UserRole.entries.forEach { role ->
                                    DropdownMenuItem(
                                        text = { Text(role.apiValue) },
                                        onClick = {
                                            empRole = role
                                            roleMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = empFullName,
                        onValueChange = { empFullName = it },
                        label = { Text("Full Name") },
                        placeholder = { Text("Employee full name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        ) {
                            Text("Joined: $empJoiningDate", fontFamily = MonoFontFamily, fontSize = 11.sp)
                        }
                        OutlinedTextField(
                            value = empAuthUid,
                            onValueChange = { empAuthUid = it },
                            label = { Text("Auth User UUID") },
                            placeholder = { Text("Paste UUID") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.weight(1.2f)
                        )
                    }

                    OutlinedTextField(
                        value = empReason,
                        onValueChange = { empReason = it },
                        label = { Text("Audit Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FeedbackBanner(msg)

                    Button(
                        onClick = {
                            if (busy) return@Button
                            msg = null
                            if (empCode.trim().isBlank() || empFullName.trim().isBlank()) {
                                msg = FeedbackMessage("Employee code and full name are required.", true)
                                return@Button
                            }
                            if (editEmpId.isBlank() && empAuthUid.trim().isBlank()) {
                                msg = FeedbackMessage(
                                    "Please paste an Auth User UUID created in Supabase Authentication, or select an existing employee to edit.",
                                    true
                                )
                                return@Button
                            }
                            scope.launch {
                                busy = true
                                val existing = employees.firstOrNull { it.id == editEmpId }
                                runCatching {
                                    supabase.adminUpsertEmployee(
                                        id = editEmpId.ifBlank { null },
                                        employeeCode = empCode.trim(),
                                        fullName = empFullName.trim(),
                                        role = empRole.apiValue,
                                        joiningDate = empJoiningDate.ifBlank { TimeAndGeo.getTodayISO() },
                                        authUserId = empAuthUid.trim().ifBlank { null },
                                        isActive = existing?.isActive ?: true,
                                        reason = empReason.trim().ifBlank {
                                            if (editEmpId.isNotBlank()) "Updated via Admin Panel" else "Linked Auth User via Admin Panel"
                                        }
                                    )
                                    msg = FeedbackMessage(
                                        if (editEmpId.isNotBlank()) "Employee profile updated." else "Auth user linked and profile saved.",
                                        false
                                    )
                                    resetForm()
                                    onDataChanged()
                                }.onFailure { err ->
                                    msg = FeedbackMessage("Save error: ${err.message}", true)
                                }
                                busy = false
                            }
                        },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal700),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (editEmpId.isNotBlank()) "Update Employee Profile" else "Link Auth Profile")
                    }
                }
            }
        }

        item {
            Text("Team Directory (${employees.size})", style = MaterialTheme.typography.titleSmall, color = Slate900)
        }

        items(employees, key = { it.id }) { e ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Slate200),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.fullName, style = MaterialTheme.typography.titleSmall, color = Slate900)
                            Text(
                                text = "${e.employeeCode} · ${e.role} · ${if (e.isActive) "Active" else "Inactive"}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (e.isActive) Slate600 else Slate400
                            )
                            Text(
                                text = if (!e.authUserId.isNullOrBlank()) "Auth Linked" else "No Auth UUID",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate400
                            )
                        }
                        IconButton(onClick = { deleteTarget = e }, enabled = !busy) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${e.fullName}", tint = Red600)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                editEmpId = e.id
                                empCode = e.employeeCode
                                empFullName = e.fullName
                                empRole = UserRole.fromString(e.role)
                                empJoiningDate = e.joiningDate ?: TimeAndGeo.getTodayISO()
                                empAuthUid = e.authUserId.orEmpty()
                                empReason = ""
                                msg = null
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit / Link", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                if (busy) return@OutlinedButton
                                scope.launch {
                                    busy = true
                                    val nextActive = !e.isActive
                                    runCatching {
                                        supabase.adminUpsertEmployee(
                                            id = e.id,
                                            employeeCode = e.employeeCode,
                                            fullName = e.fullName,
                                            role = e.role,
                                            joiningDate = e.joiningDate,
                                            authUserId = e.authUserId,
                                            isActive = nextActive,
                                            reason = if (nextActive) "Activated via Admin Panel" else "Deactivated via Admin Panel"
                                        )
                                        msg = FeedbackMessage("${e.employeeCode} is now ${if (nextActive) "Active" else "Inactive"}.", false)
                                        onDataChanged()
                                    }.onFailure { err ->
                                        msg = FeedbackMessage("Status update error: ${err.message}", true)
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (e.isActive) Icons.Filled.PersonOff else Icons.Filled.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (e.isActive) "Deactivate" else "Activate", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Employee?") },
            text = {
                Text("Are you sure you want to permanently delete ${target.employeeCode} (${target.fullName})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            runCatching {
                                supabase.adminDeleteEmployee(target.id, "Deleted via Admin Panel")
                                msg = FeedbackMessage("${target.employeeCode} - ${target.fullName} deleted.", false)
                                deleteTarget = null
                                onDataChanged()
                            }.onFailure { err ->
                                msg = FeedbackMessage("Delete error: ${err.message}", true)
                            }
                            busy = false
                        }
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Red600)
                ) {
                    Text(if (busy) "Deleting..." else "Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showDatePicker) {
        AttendDeskDatePickerDialog(empJoiningDate, { showDatePicker = false }, { empJoiningDate = it })
    }
}
