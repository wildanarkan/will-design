package com.willone.willdesign.core.domain

import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.DesignCategory
import com.willone.willdesign.core.model.ModelInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterDesignsUseCaseTest {
    private fun d(id: String, title: String, cat: DesignCategory, style: String = "Modern") = Design(
        id, title, cat, style, "", "", "", emptyList(), ModelInfo("u", 1, "h", 1), emptyList(),
    )

    private val all = listOf(
        d("a", "Industrial Loft Living Room", DesignCategory.LIVING_ROOM, "Industrial Loft"),
        d("b", "Modern Bed Room", DesignCategory.BED_ROOM),
        d("c", "Focus Workspace", DesignCategory.WORKSPACE, "Minimalist"),
    )
    private val filter = FilterDesignsUseCase()

    @Test fun `no filters returns everything`() = assertEquals(3, filter(all, "", null).size)

    @Test fun `category filter`() = assertEquals(listOf("b"), filter(all, "", DesignCategory.BED_ROOM).map { it.id })

    @Test fun `search is case insensitive and matches style`() {
        assertEquals(listOf("a"), filter(all, "  LOFT ", null).map { it.id })
        assertEquals(listOf("c"), filter(all, "minimal", null).map { it.id })
    }

    @Test fun `search and category combine`() = assertEquals(emptyList<String>(), filter(all, "loft", DesignCategory.WORKSPACE).map { it.id })
}
