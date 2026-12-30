package com.qwibbler.salarm.salah;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.maplibre.android.maps.Style;
import org.maplibre.android.style.sources.RasterSource;
import org.maplibre.android.style.sources.Source;
import org.maplibre.android.style.sources.TileSet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages maximum zoom constraints based on map type (vector vs. satellite/raster),
 * tile provider capabilities, and TileJSON metadata.
 */
public class MapZoomManager {

    /**
     * Application-level maximum zoom limit for vector maps (overzooming supported by MapLibre).
     */
    public static final double DEFAULT_VECTOR_MAX_ZOOM = 22.0;

    /**
     * Tile provider identifiers
     */
    public static final String PROVIDER_CARTO_VECTOR = "carto-vector";
    public static final String PROVIDER_ESRI_SATELLITE = "esri-satellite";
    public static final String PROVIDER_ESRI_TOPO = "esri-topo";
    public static final String PROVIDER_DEFAULT_RASTER = "default-raster";

    /**
     * Configurable default maximum zoom limit for ESRI Satellite imagery tiles.
     */
    public static final double DEFAULT_ESRI_SATELLITE_MAX_ZOOM = 19.0;

    /**
     * Configurable default maximum zoom limit for ESRI Topo tiles.
     */
    public static final double DEFAULT_ESRI_TOPO_MAX_ZOOM = 19.0;

    /**
     * Configurable default fallback maximum zoom limit for unknown raster providers.
     */
    public static final double DEFAULT_RASTER_FALLBACK_MAX_ZOOM = 19.0;

    private static final Map<String, Double> PROVIDER_MAX_ZOOM_MAP = new ConcurrentHashMap<>();

    static {
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_CARTO_VECTOR, DEFAULT_VECTOR_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_ESRI_SATELLITE, DEFAULT_ESRI_SATELLITE_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_ESRI_TOPO, DEFAULT_ESRI_TOPO_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_DEFAULT_RASTER, DEFAULT_RASTER_FALLBACK_MAX_ZOOM);
    }

    /**
     * Configures the maximum zoom limit for a specific tile provider.
     *
     * @param providerId the identifier of the tile provider
     * @param maxZoom    the new maximum zoom limit
     */
    public static void setProviderMaxZoom(@NonNull String providerId, double maxZoom) {
        PROVIDER_MAX_ZOOM_MAP.put(providerId, maxZoom);
    }

    /**
     * Gets the configured maximum zoom limit for a specific tile provider.
     *
     * @param providerId the identifier of the tile provider
     * @return the configured maximum zoom limit
     */
    public static double getProviderMaxZoom(@NonNull String providerId) {
        Double zoom = PROVIDER_MAX_ZOOM_MAP.get(providerId);
        if (zoom != null) {
            return zoom;
        }
        return DEFAULT_RASTER_FALLBACK_MAX_ZOOM;
    }

    /**
     * Resets provider max zoom configurations back to defaults.
     */
    public static void resetProviderMaxZooms() {
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_CARTO_VECTOR, DEFAULT_VECTOR_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_ESRI_SATELLITE, DEFAULT_ESRI_SATELLITE_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_ESRI_TOPO, DEFAULT_ESRI_TOPO_MAX_ZOOM);
        PROVIDER_MAX_ZOOM_MAP.put(PROVIDER_DEFAULT_RASTER, DEFAULT_RASTER_FALLBACK_MAX_ZOOM);
    }

    /**
     * Determines the effective maximum zoom limit for the given map type, style, and tile sets.
     * <p>
     * 1. Vector maps: Allow normal vector map zooming up to application maximum (22.0).
     * Vector maps are not restricted by individual source tile limits since MapLibre supports overzooming.
     * 2. Satellite / raster maps:
     * - Prefer detecting maximum zoom programmatically from TileSet metadata (maxzoom).
     * - Prefer detecting maximum zoom programmatically from loaded RasterSource metadata.
     * - If automatic detection is unavailable, fall back to the tile provider's documented capabilities.
     *
     * @param mapType  current MapType
     * @param style    active MapLibre Style
     * @param tileSets active TileSet objects configured for the map
     * @return the calculated maximum zoom constraint
     */
    public static double getEffectiveMaxZoom(@NonNull QiblaFragment.MapType mapType,
                                             @Nullable Style style,
                                             @Nullable TileSet[] tileSets) {
        // 1. Vector maps: Use application-level maximum zoom (22.0)
        // Overzooming vector maps is fully supported in MapLibre, so do not restrict by source tile limits.
        if (mapType.isVector()) {
            Double vectorMax = PROVIDER_MAX_ZOOM_MAP.get(mapType.getProviderId());
            return vectorMax != null ? vectorMax : DEFAULT_VECTOR_MAX_ZOOM;
        }

        // 2. Satellite / raster maps:
        // Check programmatically configured TileSet metadata (maxzoom) first
        if (tileSets != null) {
            for (TileSet tileSet : tileSets) {
                if (tileSet != null) {
                    Float maxZoomObj = tileSet.maxZoom;
                    if (maxZoomObj != null && maxZoomObj > 0f) {
                        return maxZoomObj.doubleValue();
                    }
                }
            }
        }

        // Check if loaded style sources provide provider/source maxZoom metadata
        if (style != null && style.isFullyLoaded()) {
            for (Source source : style.getSources()) {
                if (source instanceof RasterSource) {
                    Double providerZoom = PROVIDER_MAX_ZOOM_MAP.get(source.getId());
                    if (providerZoom != null) {
                        return providerZoom;
                    }
                }
            }
        }

        // Fallback: Use configurable maximum zoom based on tile provider documented capabilities
        Double providerZoom = PROVIDER_MAX_ZOOM_MAP.get(mapType.getProviderId());
        if (providerZoom != null) {
            return providerZoom;
        }

        return mapType.getProviderMaxZoom();
    }
}
