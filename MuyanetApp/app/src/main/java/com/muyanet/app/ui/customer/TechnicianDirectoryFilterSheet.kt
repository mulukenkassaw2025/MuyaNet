package com.muyanet.app.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.AvailabilityStatus
import com.muyanet.app.data.model.ServiceCategory
import com.muyanet.app.ui.components.CustomButton
import com.muyanet.app.ui.components.CustomOutlinedButton
import com.muyanet.app.ui.theme.BrandPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TechnicianDirectoryFilterSheet(
    categories: List<ServiceCategory>,
    selectedCategoryId: String?,
    availabilityFilter: AvailabilityStatus?,
    onCategorySelected: (String) -> Unit,
    onAvailabilitySelected: (AvailabilityStatus?) -> Unit,
    onClearAll: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Filter Technicians",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Clear all",
                style = MaterialTheme.typography.labelLarge,
                color = BrandPrimary,
                modifier = Modifier.padding(top = 4.dp)
                    .let { mod ->
                        mod.then(
                            Modifier.padding(0.dp) // clickable applied via Surface elsewhere; keep simple
                        )
                    }
            )
        }

        if (categories.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Service",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { category ->
                        val selected = selectedCategoryId == category.id
                        FilterChip(
                            selected = selected,
                            onClick = { onCategorySelected(category.id) },
                            label = { Text(category.name) },
                            shape = RoundedCornerShape(50.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandPrimary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Availability",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = availabilityFilter == null,
                    onClick = { onAvailabilitySelected(null) },
                    label = { Text("Any") },
                    shape = RoundedCornerShape(50.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandPrimary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
                AvailabilityStatus.values().forEach { status ->
                    val selected = availabilityFilter == status
                    FilterChip(
                        selected = selected,
                        onClick = { onAvailabilitySelected(if (selected) null else status) },
                        label = { Text(status.displayName) },
                        shape = RoundedCornerShape(50.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandPrimary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CustomOutlinedButton(
                text = "Clear all",
                onClick = onClearAll,
                modifier = Modifier.weight(1f)
            )
            CustomButton(
                text = "Apply",
                onClick = onDone,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
