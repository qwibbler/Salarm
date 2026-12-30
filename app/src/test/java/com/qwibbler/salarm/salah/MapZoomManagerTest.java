package com.qwibbler.salarm.salah;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.maplibre.android.style.sources.TileSet;

public class MapZoomManagerTest {

    @Before
    public void setUp() {
        MapZoomManager.resetProviderMaxZooms();
    }

    @After
    public void tearDown() {
        MapZoomManager.resetProviderMaxZooms();
    }

    @Test
    public void vectorMap_usesApplicationVectorMaxZoom() {
        double standardMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.STANDARD, null, null);
        assertEquals(22.0, standardMax, 0.001);

        double darkMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.DARK, null, null);
        assertEquals(22.0, darkMax, 0.001);
    }

    @Test
    public void vectorMap_ignoresTileSetMaxZoom_becauseOverzoomingIsSupported() {
        TileSet vectorTileSet = new TileSet("2.1.0", "https://example.com/tiles/{z}/{x}/{y}.pbf");
        vectorTileSet.setMaxZoom(14.0f);

        double maxZoom = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.STANDARD, null, new TileSet[]{vectorTileSet});
        assertEquals(22.0, maxZoom, 0.001);
    }

    @Test
    public void satelliteMap_usesProgrammaticTileSetMetadata_whenAvailable() {
        TileSet satelliteTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}");
        satelliteTileSet.setMaxZoom(18.0f);

        double maxZoom = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.SATELLITE, null, new TileSet[]{satelliteTileSet});
        assertEquals(18.0, maxZoom, 0.001);
    }

    @Test
    public void satelliteMap_fallsBackToProviderCapability_whenTileSetMetadataIsMissing() {
        TileSet emptyMetadataTileSet = new TileSet("2.1.0", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}");

        double maxZoom = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.SATELLITE, null, new TileSet[]{emptyMetadataTileSet});
        assertEquals(19.0, maxZoom, 0.001);
    }

    @Test
    public void hybridAndTopoMaps_useProviderDefaultCapabilities() {
        double hybridMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.HYBRID, null, null);
        assertEquals(19.0, hybridMax, 0.001);

        double topoMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.TOPOGRAPHICAL, null, null);
        assertEquals(19.0, topoMax, 0.001);
    }

    @Test
    public void setProviderMaxZoom_dynamicallyUpdatesZoomLimits() {
        MapZoomManager.setProviderMaxZoom(MapZoomManager.PROVIDER_ESRI_SATELLITE, 17.5);

        double updatedMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.SATELLITE, null, null);
        assertEquals(17.5, updatedMax, 0.001);

        MapZoomManager.resetProviderMaxZooms();
        double resetMax = MapZoomManager.getEffectiveMaxZoom(QiblaFragment.MapType.SATELLITE, null, null);
        assertEquals(19.0, resetMax, 0.001);
    }
}
