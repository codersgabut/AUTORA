package id.sarama.autora

import id.sarama.autora.ui.screens.carGuideCategories
import id.sarama.autora.ui.screens.motorGuideCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideUsageContentTest {

    @Test
    fun motorAndCarGuideCategories_haveFourUniqueClassifiedSections() {
        assertEquals(4, motorGuideCategories.size)
        assertEquals(4, carGuideCategories.size)
        assertEquals(
            listOf("koneksi", "kontrol", "keamanan", "perawatan"),
            motorGuideCategories.map { it.id }
        )
        assertEquals(
            listOf("koneksi", "kontrol", "keamanan", "perawatan"),
            carGuideCategories.map { it.id }
        )
    }

    @Test
    fun allGuideTopics_areConciseAndNonBlank() {
        (motorGuideCategories + carGuideCategories).forEach { category ->
            assertTrue("Category ${category.id} must have title", category.title.isNotBlank())
            assertTrue("Category ${category.id} must have summary", category.summary.isNotBlank())
            assertTrue("Category ${category.id} must have >= 3 topics", category.topics.size >= 3)
            category.topics.forEach { topic ->
                assertTrue("Topic title in ${category.id} must not be blank", topic.title.isNotBlank())
                assertTrue("Topic detail in ${category.id} must not be blank", topic.detail.isNotBlank())
            }
        }
    }

    @Test
    fun guideContent_coversV279FeaturesAndAutoraBranding() {
        val motorText = motorGuideCategories.joinToString(" ") { "${it.summary} " + it.topics.joinToString(" ") { t -> "${t.title} ${t.detail}" } }
        val carText = carGuideCategories.flatMap { it.topics }.joinToString(" ") { "${it.title} ${it.detail}" }

        assertTrue(motorText.contains("Autora_Setup_XXXX"))
        assertTrue(motorText.contains("Autora_XXXX"))
        assertFalse(motorText.contains("Buka Jok"))
        assertTrue(motorText.contains("2 menit"))
        assertTrue(motorText.contains("Perlindungan Salin Sinyal"))
        assertTrue(motorText.contains("11,6 V"))

        assertTrue(carText.contains("Autora_XXXX"))
        assertTrue(carText.contains("Daftarkan Remote"))
        assertTrue(carText.contains("Perlindungan Salin Sinyal"))
        assertTrue(carText.contains("11,6 V"))
        assertTrue(carText.contains("reset"))
    }
}
