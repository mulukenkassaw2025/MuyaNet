package com.muyanet.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.muyanet.app.R
import com.muyanet.app.data.model.ServiceCategory

private val CategoryIconMappings: List<Pair<List<String>, Int>> = listOf(
    listOf("plumb", "pipe", "water", "drain", "sink", "sanitary") to R.drawable.ic_category_plumbing,
    listOf("electr", "wire", "wiring", "power", "light", "solar", "volt") to R.drawable.ic_category_electrical,
    listOf("carpent", "wood", "furniture", "cabinet", "joinery") to R.drawable.ic_category_carpentry,
    listOf("clean", "housekeep", "janitor", "laundry", "maid") to R.drawable.ic_category_cleaning,
    listOf("paint", "decor", "plaster", "wall") to R.drawable.ic_category_painting,
    listOf("hvac", "ac", "air_condition", "cool", "heat", "vent", "refriger") to R.drawable.ic_category_hvac,
    listOf("applianc", "fridge", "washer", "stove", "oven", "tv", "electronic") to R.drawable.ic_category_appliance,
    listOf("mason", "construct", "tile", "tiling", "roof", "brick", "concrete", "renovat") to R.drawable.ic_category_masonry,
    listOf("auto", "car", "mechanic", "vehicle", "motor") to R.drawable.ic_category_automotive,
    listOf("secur", "lock", "cctv", "camera", "alarm", "gate", "weld", "metal") to R.drawable.ic_category_security,
    listOf("it", "tech", "comput", "network", "wifi", "phone", "dish", "satellite") to R.drawable.ic_category_it,
    listOf("garden", "lawn", "landscap", "plant", "pest") to R.drawable.ic_category_gardening
)

private val WordBoundaryKeywords = setOf("it", "ac", "car", "tv", "vent", "heat", "gate")

private fun matchesKeyword(candidate: String, keyword: String): Boolean =
    if (keyword in WordBoundaryKeywords) {
        Regex("""(^|[^a-z0-9])${Regex.escape(keyword)}([^a-z0-9]|$)""").containsMatchIn(candidate)
    } else {
        candidate.contains(keyword)
    }

@DrawableRes
fun serviceCategoryIconRes(category: ServiceCategory): Int {
    val candidates = listOfNotNull(
        category.iconName?.lowercase(),
        category.id.lowercase(),
        category.name.lowercase()
    )
    for (candidate in candidates) {
        val match = CategoryIconMappings.firstOrNull { (keywords, _) ->
            keywords.any { keyword -> matchesKeyword(candidate, keyword) }
        }
        if (match != null) return match.second
    }
    return R.drawable.ic_category_general
}

@Composable
fun ServiceCategoryIcon(
    category: ServiceCategory,
    modifier: Modifier = Modifier,
    containerSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Surface(
        modifier = modifier.size(containerSize),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = serviceCategoryIconRes(category)),
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
