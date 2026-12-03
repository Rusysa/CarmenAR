package mx.unacar.carmenaar.domain

import mx.unacar.carmenaar.data.Colonia
import mx.unacar.carmenaar.data.Escenario
import kotlin.math.roundToInt

/**
 * Niveles de riesgo usados por la interfaz. El color se resuelve en la capa UI
 * para mantener este modulo libre de dependencias de Android/Compose.
 */
enum class NivelRiesgo {
    BAJO,
    MEDIO,
    ALTO,
    MUY_ALTO,
    EXTREMO,
}

data class EvaluacionRiesgo(
    val escenario: Escenario,
    val colonia: Colonia,
    val tiranteM: Double,
    val nivel: NivelRiesgo,
    val titulo: String,
    val detalle: String,
    val recomendacion: String,
)

/**
 * Modelo demostrativo de tirante de agua.
 *
 * El prototipo no recibe datos hidrometricos en tiempo real (debe operar offline),
 * por lo que traduce un escenario precargado a un tirante estimado por colonia:
 *
 *   tirante = tiranteBase(escenario) * factorRiesgo(colonia) + ajustePorCota
 *   ajustePorCota = (2.30 - cotaTerreno(colonia)) * 0.15, acotado a [-0.10, 0.20]
 *
 * El resultado se acota a [0.00, 3.00] m y se redondea a centimetros.
 * Sustituir esta funcion por el modelo oficial de Proteccion Civil/CONAGUA
 * es el siguiente paso antes de cualquier uso operativo.
 *
 * Nota: la interfaz actual ya no muestra tirantes ni niveles de riesgo (la app no simula
 * inundaciones). Este módulo se conserva con sus pruebas para trabajo futuro.
 */
object RiskEngine {

    private const val COTA_REFERENCIA = 2.30
    private const val FACTOR_COTA = 0.15

    fun tiranteM(escenario: Escenario, colonia: Colonia): Double {
        val ajuste = ((COTA_REFERENCIA - colonia.cotaTerreno) * FACTOR_COTA)
            .coerceIn(-0.10, 0.20)
        val bruto = escenario.tiranteBase * colonia.factorRiesgo + ajuste
        return (bruto.coerceIn(0.0, 3.0) * 100).roundToInt() / 100.0
    }

    fun clasificar(tiranteM: Double): NivelRiesgo = when {
        tiranteM < 0.10 -> NivelRiesgo.BAJO
        tiranteM < 0.30 -> NivelRiesgo.MEDIO
        tiranteM < 0.60 -> NivelRiesgo.ALTO
        tiranteM < 1.00 -> NivelRiesgo.MUY_ALTO
        else -> NivelRiesgo.EXTREMO
    }

    fun evaluar(escenario: Escenario, colonia: Colonia): EvaluacionRiesgo {
        val tirante = tiranteM(escenario, colonia)
        val nivel = clasificar(tirante)
        return EvaluacionRiesgo(
            escenario = escenario,
            colonia = colonia,
            tiranteM = tirante,
            nivel = nivel,
            titulo = titulo(nivel),
            detalle = detalle(nivel),
            recomendacion = recomendacion(nivel),
        )
    }

    fun titulo(nivel: NivelRiesgo): String = when (nivel) {
        NivelRiesgo.BAJO -> "Riesgo bajo"
        NivelRiesgo.MEDIO -> "Riesgo medio"
        NivelRiesgo.ALTO -> "Riesgo alto"
        NivelRiesgo.MUY_ALTO -> "Riesgo muy alto"
        NivelRiesgo.EXTREMO -> "Riesgo extremo"
    }

    fun detalle(nivel: NivelRiesgo): String = when (nivel) {
        NivelRiesgo.BAJO -> "Sin anegacion esperada en calles de la colonia."
        NivelRiesgo.MEDIO -> "Anegaciones ligeras en calles bajas y banquetas."
        NivelRiesgo.ALTO -> "El agua puede cubrir banquetas y detener vehiculos."
        NivelRiesgo.MUY_ALTO -> "Tirante peligroso para personas y vehiculos."
        NivelRiesgo.EXTREMO -> "Inundacion severa con riesgo para la vida."
    }

    fun recomendacion(nivel: NivelRiesgo): String = when (nivel) {
        NivelRiesgo.BAJO -> "Manten el monitoreo y revisa tu ruta al refugio mas cercano."
        NivelRiesgo.MEDIO -> "Resguarda documentos y evita cruzar calles anegadas."
        NivelRiesgo.ALTO -> "Prepara tu evacuacion y sigue la ruta al refugio mas cercano."
        NivelRiesgo.MUY_ALTO -> "Evacua ahora. No intentes cruzar corrientes de agua."
        NivelRiesgo.EXTREMO -> "Evacuacion inmediata a un refugio temporal. Llama a emergencias."
    }
}
