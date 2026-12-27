package id.sarama.autora.feature.car

import androidx.compose.runtime.Composable

/**
 * Tema 3 Mobil (Ref: 1798335297132.jpg) — BLUEPRINT RADIAL
 * Menggunakan layout Radial Cluster lengkap (dial multi-tick cyan/amber, 5 pil satelit,
 * kartu berlekuk KUNCI/BUKA PINTU, dan baris KEAMANAN & SISTEM) dipadukan dengan
 * hero mobil wireframe blueprint cyan yang ikonik (Dark & Light).
 */
@Composable
internal fun CarNordicMistCockpit(
    state: CarCockpitState,
    palette: CarCockpitPalette,
    callbacks: CarCockpitCallbacks
) {
    CarExecutiveChampagneCockpit(
        state = state,
        palette = palette,
        callbacks = callbacks
    )
}
