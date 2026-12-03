package mx.unacar.carmenaar.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArAlignmentTest {
    @Test fun camaraEnEjesDelMundo() {
        assertEquals(0f, ArAlignment.cameraBearing(0f, 1f), 0.001f)
        assertEquals(90f, ArAlignment.cameraBearing(-1f, 0f), 0.001f)
        assertEquals(180f, ArAlignment.cameraBearing(0f, -1f), 0.001f)
        assertEquals(270f, ArAlignment.cameraBearing(1f, 0f), 0.001f)
    }

    @Test fun norteSeCalibraConYawDeCamaraNoConOrientacionDePlano() {
        // La cámara mira al este en el mundo real, pero hacia -Z en ARCore.
        val offset = ArAlignment.northOffset(0f, 90f)
        assertEquals(-0f, ArAlignment.targetRotation(offset, 90.0), 0.001f)
        assertEquals(-90f, ArAlignment.targetRotation(offset, 180.0), 0.001f)
    }

    @Test fun orientacionPermaneceEstableAlGirarTelefono() {
        val antes = ArAlignment.northOffset(25f, 350f)
        val despues = ArAlignment.northOffset(65f, 30f)
        assertEquals(antes, despues, 0.001f)
        assertEquals(ArAlignment.targetRotation(antes, 60.0),
            ArAlignment.targetRotation(despues, 60.0), 0.001f)
    }

    @Test fun rumboDesdePoseArDeshaceLaCalibracion() {
        val offset = ArAlignment.northOffset(25f, 350f)
        assertEquals(350f, ArAlignment.geographicHeading(25f, offset), 0.001f)
        // Girar la cámara 90° en ARCore equivale a girar 90° respecto al norte, sin brújula.
        assertEquals(80f, ArAlignment.geographicHeading(115f, offset), 0.001f)
    }

    @Test fun noCalibraMirandoVerticalmente() {
        assertFalse(ArAlignment.canCalibrate(0f, 0f))
        assertFalse(ArAlignment.canCalibrate(0.1f, 0.1f))
        assertTrue(ArAlignment.canCalibrate(0f, 1f))
    }

    @Test fun calibracionEsperaQuietudDeAmbosSensores() {
        val calibration = ArHeadingCalibration()
        assertEquals(null, calibration.sample(0f, 90f, 0L))
        assertEquals(null, calibration.sample(0f, 90f, 1_000_000_000L))
        assertEquals(270f, calibration.sample(0f, 90f, 1_200_000_000L)!!, 0.001f)
    }

    @Test fun calibracionReiniciaSiCamaraGiraOCompassSigueEstabilizandose() {
        val calibration = ArHeadingCalibration()
        calibration.sample(0f, 90f, 0L)
        assertEquals(null, calibration.sample(20f, 90f, 1_200_000_000L))
        assertEquals(null, calibration.sample(20f, 100f, 2_400_000_000L))
        assertEquals(null, calibration.sample(20f, 100f, 3_000_000_000L))
        assertEquals(280f, calibration.sample(20f, 100f, 3_600_000_000L)!!, 0.001f)
        calibration.reset()
        assertEquals(null, calibration.sample(20f, 100f, 5_000_000_000L))
    }

    @Test fun calibracionToleraCrucePorNorte() {
        val calibration = ArHeadingCalibration()
        calibration.sample(359f, 359f, 0L)
        assertEquals(0f, calibration.sample(1f, 1f, 1_200_000_000L)!!, 0.001f)
    }

    @Test fun calibracionReiniciaSiRetrocedeElReloj() {
        val calibration = ArHeadingCalibration()
        calibration.sample(0f, 90f, 2_000_000_000L)
        assertEquals(null, calibration.sample(0f, 90f, 1_000_000_000L))
        assertEquals(null, calibration.sample(0f, 90f, 2_000_000_000L))
        assertEquals(270f, calibration.sample(0f, 90f, 2_200_000_000L)!!, 0.001f)
    }

    @Test fun rotacionDeFlechaRespetaLosCuatroRumbos() {
        assertEquals(0f, ArAlignment.targetRotation(0f, 0.0), 0.001f)
        assertEquals(-90f, ArAlignment.targetRotation(0f, 90.0), 0.001f)
        assertEquals(-180f, ArAlignment.targetRotation(0f, 180.0), 0.001f)
        assertEquals(-270f, ArAlignment.targetRotation(0f, 270.0), 0.001f)
        assertEquals(-90f, ArAlignment.targetRotation(350f, 100.0), 0.001f)
    }
}
