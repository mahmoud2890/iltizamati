package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ObligationGroupEntity
import com.example.data.model.GroupColorPalette
import com.example.data.model.GroupIconOption
import com.example.data.model.ObligationCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditorSheet(
    editingGroup: ObligationGroupEntity?,
    onDismiss: () -> Unit,
    onSave: (ObligationGroupEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editingGroup) { mutableStateOf(editingGroup?.name ?: "") }
    var iconKey by remember(editingGroup) {
        mutableStateOf(editingGroup?.iconKey ?: GroupIconOption.HOME.key)
    }
    var colorValue by remember(editingGroup) {
        mutableLongStateOf(editingGroup?.colorValue ?: GroupColorPalette.options.first())
    }
    var defaultType by remember(editingGroup) {
        mutableStateOf(editingGroup?.defaultType ?: ObligationCategory.EXPENSE.name)
    }
    var monthlyBudgetText by remember(editingGroup) {
        val initial = editingGroup?.monthlyBudget ?: 0.0
        mutableStateOf(
            if (initial <= 0.0) ""
            else if (initial == initial.toLong().toDouble()) initial.toLong().toString()
            else initial.toString()
        )
    }
    var showError by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingGroup == null) "إضافة مفتاح جديد" else "تعديل المفتاح",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (editingGroup != null && onDelete != null) {
                    IconButton(
                        onClick = { onDelete(editingGroup.id) },
                        modifier = Modifier.testTag("delete_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف المفتاح",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    showError = false
                },
                label = { Text("اسم المفتاح (مثال: مصاريف السيارة، السفر...)") },
                singleLine = true,
                isError = showError,
                supportingText = if (showError) {
                    { Text("يرجى كتابة اسم للمفتاح") }
                } else null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "اختر لون المفتاح",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(GroupColorPalette.options) { value ->
                        val selected = value == colorValue
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorValue = value },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "اللون المختار",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "اختر أيقونة المفتاح",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(GroupIconOption.entries) { option ->
                        val selected = option.key == iconKey
                        val accent = Color(colorValue)
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) accent else accent.copy(alpha = 0.12f))
                                .clickable { iconKey = option.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = option.key,
                                tint = if (selected) Color.White else accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "نوع البنود الافتراضي داخل المفتاح",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ObligationCategory.entries.forEach { cat ->
                        val selected = defaultType == cat.name
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { defaultType = cat.name }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.shortTitleAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = monthlyBudgetText,
                onValueChange = { input ->
                    val cleaned = input.replace(',', '.')
                    if (cleaned.all { it.isDigit() || it == '.' }) {
                        monthlyBudgetText = cleaned
                    }
                },
                label = { Text("سقف الميزانية الشهرية للمفتاح (اختياري)") },
                placeholder = { Text("مثال: 3000 (اتركه فارغاً بدون حد)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_budget_input")
            )

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        showError = true
                    } else {
                        val budgetVal = monthlyBudgetText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        val saved = (editingGroup ?: ObligationGroupEntity(
                            name = trimmed,
                            iconKey = iconKey,
                            colorValue = colorValue,
                            defaultType = defaultType,
                            monthlyBudget = budgetVal
                        )).copy(
                            name = trimmed,
                            iconKey = iconKey,
                            colorValue = colorValue,
                            defaultType = defaultType,
                            monthlyBudget = budgetVal
                        )
                        onSave(saved)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_group_button")
            ) {
                Text(
                    text = if (editingGroup == null) "إضافة المفتاح" else "حفظ التعديلات",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
