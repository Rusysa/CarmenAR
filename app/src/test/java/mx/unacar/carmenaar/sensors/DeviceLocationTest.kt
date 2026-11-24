package mx.unacar.carmenaar.sensors

import mx.unacar.carmenaar.domain.LocationFixPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceLocationTest {
    private val current = DeviceLocation(
        lat = 18.65, lon = -91.81, accuracyM = 8f, provider = "gps",
        elapsedRealtimeNanos = 1_000_000_000L, ageMillis = 0L,
        permissionGranted = true, precisePermissionGranted = true,
        providersEnabled = true, gpsEnabled = true, networkEnabled = false,
        isListening = true,
    )

    @Test fun emptyStateDoesNotInventAFix() {
        val empty = DeviceLocation()
        assertFalse(empty.hasFix)
        assertFalse(empty.hasUsableFix)
        assertFalse(empty.isStale)
    }

    @Test fun validatesBothCoordinatesIncludingFiniteValues() {
        for (invalid in listOf(Double.NaN, Double.POSITIVE_INFINITY, 91.0, -91.0)) {
            assertFalse(current.copy(lat = invalid).hasFix)
        }
        for (invalid in listOf(Double.NaN, Double.NEGATIVE_INFINITY, 181.0, -181.0)) {
            assertFalse(current.copy(lon = invalid).hasFix)
        }
        assertFalse(current.copy(lat = null).hasFix)
        assertFalse(current.copy(lon = null).hasFix)
        assertTrue(current.copy(lat = 0.0, lon = 0.0).hasFix)
        assertTrue(current.copy(lat = 90.0, lon = -180.0).hasFix)
    }

    @Test fun retainedFixIsNotCurrentAfterPermissionRevocation() {
        val revoked = current.copy(permissionGranted = false)
        assertTrue(revoked.hasFix)
        assertFalse(revoked.hasUsableFix)
        assertTrue(revoked.statusMessage.contains("ajustes de la app"))
    }

    @Test fun disablingProvidersInvalidatesRankingButRetainsCoordinate() {
        val disabled = current.copy(providersEnabled = false)
        assertTrue(disabled.hasFix)
        assertFalse(disabled.hasUsableFix)
        assertTrue(disabled.statusMessage.contains("Activa la ubicación"))
    }

    @Test fun expiredOrUnknownAgeCannotBeUsedAsCurrent() {
        assertTrue(current.copy(ageMillis = LocationFixPolicy.MAX_FIX_AGE_MILLIS).hasUsableFix)
        for (age in listOf(null, LocationFixPolicy.MAX_FIX_AGE_MILLIS + 1L)) {
            val retained = current.copy(ageMillis = age)
            assertTrue(retained.isStale)
            assertFalse(retained.hasUsableFix)
            assertTrue(retained.statusMessage.contains("desactualizada"))
        }
    }

    @Test fun approximateNetworkFixIsRealNotASimulation() {
        assertTrue(current.copy(
            provider = "network", precisePermissionGranted = false,
            gpsEnabled = false, networkEnabled = true, accuracyM = 900f,
        ).hasUsableFix)
    }

    @Test fun unknownProviderStateDoesNotInventDisabledProviders() {
        assertTrue(current.copy(providersEnabled = null).hasUsableFix)
    }

    @Test fun timeoutIsVisibleAndDoesNotInvalidateRecentCache() {
        val timedOut = current.copy(acquisitionTimedOut = true)
        assertTrue(timedOut.hasUsableFix)
        assertTrue(timedOut.statusMessage.contains("20 s"))
        assertTrue(timedOut.statusMessage.contains("continúa"))
    }

    @Test fun timeoutAlsoExplainsMissingOrStaleFix() {
        assertTrue(current.copy(lat = null, lon = null, acquisitionTimedOut = true)
            .statusMessage.contains("20 s"))
        assertTrue(current.copy(ageMillis = 200_000L, acquisitionTimedOut = true)
            .statusMessage.contains("20 s"))
    }

    @Test fun permissionAndProviderProblemsTakePrecedenceOverTimeout() {
        assertTrue(current.copy(permissionGranted = false, acquisitionTimedOut = true)
            .statusMessage.contains("ajustes de la app"))
        assertTrue(current.copy(providersEnabled = false, acquisitionTimedOut = true)
            .statusMessage.contains("Activa la ubicación"))
    }

    @Test fun pausedSensorDoesNotClaimToBeAcquiring() {
        assertTrue(current.copy(isListening = false).statusMessage.contains("pausa"))
        assertTrue(current.copy(lat = null, lon = null).statusMessage.contains("Buscando"))
    }
}
