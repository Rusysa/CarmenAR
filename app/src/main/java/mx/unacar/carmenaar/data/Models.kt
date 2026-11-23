package mx.unacar.carmenaar.data

/** Escenario hidrometeorologico precargado (simulacion offline). */
data class Escenario(
    val id: String,
    val nombre: String,
    val nivelAlerta: Int,
    val tiranteBase: Double,
    val descripcion: String,
)

/** Colonia con su cota de terreno y su factor de exposicion a anegaciones. */
data class Colonia(
    val id: String,
    val nombre: String,
    val lat: Double,
    val lon: Double,
    val cotaTerreno: Double,
    val factorRiesgo: Double,
    val poblacionAprox: Int,
    val descripcion: String,
)

/** Refugio temporal precargado en el dispositivo. */
data class Refugio(
    val id: String,
    val nombre: String,
    val direccion: String,
    val lat: Double,
    val lon: Double,
    val capacidad: Int,
    val tipo: String,
    val coloniaId: String,
    val accesible: Boolean,
    val notas: String,
    val estadoOperativo: String = "conceptual",
    val fuente: String = "",
)

data class DatasetMeta(
    val nombre: String,
    val version: String,
    val fechaActualizacion: String,
    val fuente: String,
    val advertencia: String,
)

data class CarmenDataset(
    val meta: DatasetMeta,
    val escenarios: List<Escenario>,
    val colonias: List<Colonia>,
    val refugios: List<Refugio>,
) {
    fun escenario(id: String): Escenario =
        escenarios.firstOrNull { it.id == id } ?: escenarios.first()

    fun colonia(id: String): Colonia =
        colonias.firstOrNull { it.id == id } ?: colonias.first()

    fun refugio(id: String): Refugio =
        refugios.firstOrNull { it.id == id } ?: refugios.first()
}
