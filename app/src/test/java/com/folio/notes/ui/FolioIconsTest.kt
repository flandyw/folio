package com.folio.notes.ui

import androidx.compose.ui.graphics.vector.ImageVector
import org.junit.Assert.assertTrue
import org.junit.Test

class FolioIconsTest {
    @Test fun composeParsesEveryGlyph() {
        val getters = FolioIcons::class.java.declaredMethods.filter {
            it.returnType == ImageVector::class.java && it.parameterCount == 0
        }
        assertTrue(getters.size >= 217)
        for (getter in getters) {
            val icon = getter.invoke(FolioIcons) as ImageVector
            assertTrue(getter.name, icon.root.size > 0)
        }
    }
}
