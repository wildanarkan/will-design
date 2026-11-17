package com.willone.willdesign.core.domain

import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.DesignCategory
import javax.inject.Inject

/** Pure filtering logic for the catalog screen (search + category chip). */
class FilterDesignsUseCase @Inject constructor() {
    operator fun invoke(designs: List<Design>, query: String, category: DesignCategory?): List<Design> {
        val q = query.trim()
        return designs.filter { d ->
            (category == null || d.category == category) &&
                (q.isEmpty() || d.title.contains(q, ignoreCase = true) || d.style.contains(q, ignoreCase = true))
        }
    }
}
