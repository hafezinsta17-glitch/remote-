package com.example

import com.example.data.MapTileLayer
import com.example.data.OfflineIranGazetteer
import com.example.data.OfflineIranRoads
import com.example.data.OfflineMapTileStore
import com.example.data.PlaceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class OfflineGazetteerTest {

    private fun assetFile(name: String): File =
        File("src/main/assets/$name").let { file ->
            if (file.exists()) file else File("app/src/main/assets/$name")
        }

    private fun loadAssetPlaces() =
        assetFile("iran_offline_places.tsv").inputStream().use {
            OfflineIranGazetteer.parseFromStream(it)
        }

    @Test
    fun gazetteerAsset_coversAllProvincesCountiesAndDistrictCenters() {
        val places = loadAssetPlaces()
        val capitals = places.count { it.tier == PlaceTier.PROVINCE_CAPITAL }
        val counties = places.count { it.tier == PlaceTier.COUNTY_CENTER }
        val districts = places.count { it.tier == PlaceTier.DISTRICT_CENTER }

        assertEquals(31, capitals)
        assertTrue("Expected >= 250 county centers, got $counties", counties >= 250)
        assertTrue("Expected >= 350 district centers, got $districts", districts >= 350)
        assertTrue(places.all { it.lat in 24.0..40.5 && it.lon in 43.5..64.0 })
    }

    @Test
    fun gazetteerSearchAndNearestLookup_resolvesDistrictCentersOffline() {
        val places = loadAssetPlaces()

        val larijanResults = OfflineIranGazetteer.searchPlaces("لاريجان", places)
        assertTrue(larijanResults.any { it.nameFa.contains("رینه") && it.tier == PlaceTier.DISTRICT_CENTER })

        val nearestLarijan = OfflineIranGazetteer.findNearestPlace(35.8825, 52.1660, places)
        assertNotNull(nearestLarijan)
        assertTrue(nearestLarijan!!.place.nameFa.contains("رینه"))
        assertTrue(nearestLarijan.distanceKm < 1.5)
    }

    @Test
    fun downloadedVillagesRoadsAndTileMath_verifyCleanly() {
        val villages = GZIPInputStream(assetFile("iran_villages_fa.tsv.gz").inputStream()).use {
            OfflineIranGazetteer.parseFromStream(it)
        }
        assertTrue("Expected >= 50000 villages, got ${villages.size}", villages.size >= 50000)
        assertTrue(villages.all { it.tier == PlaceTier.VILLAGE })
        assertTrue(OfflineIranGazetteer.searchPlaces("ابیانه", villages).isNotEmpty())

        val roads = GZIPInputStream(assetFile("iran_roads.tsv.gz").inputStream()).use {
            OfflineIranRoads.parseFromStream(it)
        }
        assertTrue("Expected >= 500 Iran road polylines, got ${roads.size}", roads.size >= 500)
        assertTrue(OfflineIranRoads.visibleRoads(roads, 35.4, 36.0, 51.0, 51.8, 3).isNotEmpty())

        val tx = OfflineMapTileStore.lonToTileX(51.3890, 10)
        val ty = OfflineMapTileStore.latToTileY(35.6892, 10)
        assertEquals(658, tx)
        assertEquals(403, ty)
        assertEquals(
            "https://tile.openstreetmap.org/10/658/403.png",
            OfflineMapTileStore.buildTileUrl(MapTileLayer.OSM_DETAIL, 10, tx, ty)
        )
        assertEquals(
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/10/403/658",
            OfflineMapTileStore.buildTileUrl(MapTileLayer.SATELLITE, 10, tx, ty)
        )
    }
}
