package mx.unacar.carmenaar.data

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal enum class FuenteMapa { EN_LINEA, DESCARGADO, INCLUIDO }
internal class DescargaMapa(val mapa: MapaCarmen, val raw: String)

/** Flujo de caché y red anterior. No se empaqueta en la aplicación. */
internal class LegacyMapRepository(
    private val filesDir: File,
    private val leerAsset: () -> String,
    private val descargarMapa: suspend (MapaMeta) -> String = OverpassClient::descargarMapa,
) {
    private val archivoDescarga get() = File(filesDir, DOWNLOAD_NAME)

    fun loadLocal(): Result<Pair<MapaCarmen, FuenteMapa>> = resultadoCancelable {
        val descargado = if (archivoDescarga.exists()) {
            resultadoCancelable { parse(archivoDescarga.readText(Charsets.UTF_8)) }.getOrNull()
        } else null
        if (descargado != null) descargado to FuenteMapa.DESCARGADO
        else parse(leerAsset()) to FuenteMapa.INCLUIDO
    }

    suspend fun fetchOnline(): Result<DescargaMapa> = withContext(Dispatchers.IO) {
        resultadoCancelable {
            currentCoroutineContext().ensureActive()
            val raw = descargarMapa(parse(leerAsset()).meta)
            currentCoroutineContext().ensureActive()
            val descarga = DescargaMapa(parse(raw), raw)
            currentCoroutineContext().ensureActive()
            descarga
        }
    }

    fun guardarDescarga(raw: String) {
        val temporal = File(filesDir, "$DOWNLOAD_NAME.tmp")
        try {
            temporal.writeText(raw, Charsets.UTF_8)
            Files.move(
                temporal.toPath(), archivoDescarga.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
            )
        } finally {
            temporal.delete()
        }
    }

    fun borrarDescarga() { archivoDescarga.delete() }

    private inline fun <T> resultadoCancelable(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelacion: CancellationException) {
        throw cancelacion
    } catch (error: Exception) {
        Result.failure(error)
    }

    companion object {
        const val ASSET_NAME = MapRepository.ASSET_NAME
        const val DOWNLOAD_NAME = "mapa_carmen_descargado.json"
        fun parse(raw: String) = MapRepository.parse(raw)
    }
}
