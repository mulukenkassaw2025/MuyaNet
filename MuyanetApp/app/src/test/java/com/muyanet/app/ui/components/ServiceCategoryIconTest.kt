package com.muyanet.app.ui.components

import com.muyanet.app.R
import com.muyanet.app.data.model.ServiceCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceCategoryIconTest {
    @Test
    fun resolvesIconFromExplicitIconNameFirst() {
        val category = ServiceCategory(
            id = "cat-1",
            name = "Home Fix",
            iconName = "electrical"
        )
        assertEquals(R.drawable.ic_category_electrical, serviceCategoryIconRes(category))
    }

    @Test
    fun resolvesIconFromCategoryNameAndIdWhenIconNameAbsent() {
        assertEquals(
            R.drawable.ic_category_plumbing,
            serviceCategoryIconRes(ServiceCategory(id = "plumbing", name = "Plumbing"))
        )
        assertEquals(
            R.drawable.ic_category_cleaning,
            serviceCategoryIconRes(ServiceCategory(id = "cat-2", name = "Deep House Cleaning"))
        )
        assertEquals(
            R.drawable.ic_category_hvac,
            serviceCategoryIconRes(ServiceCategory(id = "cat-3", name = "AC & Refrigeration"))
        )
    }

    @Test
    fun fallsBackToGeneralIconForUnknownCategory() {
        val category = ServiceCategory(id = "misc", name = "Custom Odd Jobs")
        assertEquals(R.drawable.ic_category_general, serviceCategoryIconRes(category))
    }
}
