package com.example.staaks_campsite_app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.staaks_campsite_app.data.model.CampsiteTag

// This file and its functions are from Google, Gemini, "how can i implement tags for a campsite app
// in kotlin jetpack compose" 2026-11-30

/**
 * Row of filter chips to select campsite tags.
 *
 * @param availableTags the tags to choose from
 * @param selectedTags the tags already selected
 * @param onToggleTag called when a tag is toggled
 * @param modifier the modifier to apply
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampsiteFilterSection(
    availableTags: List<CampsiteTag>,
    selectedTags: Set<CampsiteTag>,
    onToggleTag: (CampsiteTag) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        availableTags.forEach { tag ->
            val isSelected = tag in selectedTags
            FilterChip(
                selected = isSelected,
                onClick = { onToggleTag(tag) },
                label = { Text(tag.label) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else null
            )
        }
    }
}


/**
 * Row of badges to show campsite tags.
 *
 * @param tags the tags to show
 * @param modifier the modifier to apply
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CampsiteTagBadges(
    tags: List<CampsiteTag>,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = tag.label,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
