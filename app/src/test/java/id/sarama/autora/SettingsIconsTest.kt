package id.sarama.autora

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import id.sarama.autora.ui.components.PatternGridIcon
import id.sarama.autora.ui.screens.SettingsIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsIconsTest {

    /** Bentuk ikon tanpa namanya, supaya ikon yang sama dengan nama berbeda tetap ketahuan. */
    private fun shape(icon: ImageVector): String = shape(icon.root)

    private fun shape(group: VectorGroup): String = group.joinToString("|") { node ->
        when (node) {
            is VectorPath -> node.pathData.toString()
            is VectorGroup -> shape(node)
        }
    }

    @Test
    fun everyFunction_hasItsOwnIcon() {
        val icons = SettingsIcons.byFunction + ("Pola aplikasi" to PatternGridIcon)
        val shared = icons.entries.groupBy({ shape(it.value) }, { it.key }).values.filter { it.size > 1 }
        assertTrue("Ikon dipakai lebih dari satu fungsi: $shared", shared.isEmpty())
    }

    @Test
    fun everyIcon_hasShapeOnTheSameGrid() {
        SettingsIcons.byFunction.forEach { (function, icon) ->
            assertTrue("$function tidak punya bentuk", shape(icon).length > 20)
            assertEquals(function, 24f, icon.viewportWidth, 0f)
            assertEquals(function, 24f, icon.viewportHeight, 0f)
        }
    }

    @Test
    fun byFunction_listsEveryIcon() {
        val declared = SettingsIcons::class.java.declaredMethods
            .filter { it.returnType == ImageVector::class.java && it.parameterCount == 0 }
        assertEquals(declared.size, SettingsIcons.byFunction.size)
    }
}
