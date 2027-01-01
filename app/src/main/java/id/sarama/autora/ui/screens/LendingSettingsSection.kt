package id.sarama.autora.ui.screens

internal val LENDING_HOUR_OPTIONS = listOf(6 to "6 jam", 24 to "1 hari", 72 to "3 hari")

internal fun formatRemainingMinutes(minutes: Int): String = when {
    minutes >= 1440 -> "${minutes / 1440} hari ${(minutes % 1440) / 60} jam"
    minutes >= 60 -> "${minutes / 60} jam ${minutes % 60} menit"
    else -> "$minutes menit"
}
