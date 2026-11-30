package com.example.staaks_campsite_app.data.model


// This file is from Google, Gemini, "how can i implement tags for a campsite app in kotlin jetpack
// compose" 2026-11-30
enum class TagCategory(val title: String) {
    ACCESS("Site & Access"),
    UTILITIES("Hookups & Utilities"),
    AMENITIES("Amenities"),
    ENVIRONMENT("Environment"),
    RULES("Rules & Vibe")
}

enum class CampsiteTag(
    val label: String,
    val category: TagCategory
) {
    TENT_ONLY("Tent-Only", TagCategory.ACCESS),
    RV_FRIENDLY("RV-Friendly", TagCategory.ACCESS),
    BOONDOCKING("Dispersed / Boondocking", TagCategory.ACCESS),
    FULL_HOOKUPS("Full Hookups", TagCategory.UTILITIES),
    CELL_SIGNAL("Cell Signal", TagCategory.UTILITIES),
    FIRE_PIT("Fire Pit", TagCategory.AMENITIES),
    BEAR_BOX("Bear Box", TagCategory.AMENITIES),
    WATERFRONT("Waterfront", TagCategory.ENVIRONMENT),
    PET_FRIENDLY("Pet-Friendly", TagCategory.RULES)
}
