package com.pdxzone.test_osmdroid_lostrat;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.os.Bundle;
import android.util.Log;
import com.google.android.material.snackbar.Snackbar;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.MapTileProviderArray;
import org.osmdroid.tileprovider.MapTileProviderBasic;
import org.osmdroid.tileprovider.modules.IArchiveFile;
import org.osmdroid.tileprovider.modules.MBTilesFileArchive;
import org.osmdroid.tileprovider.modules.MapTileFileArchiveProvider;
import org.osmdroid.tileprovider.modules.MapTileModuleProviderBase;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.CopyrightOverlay;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;
import org.osmdroid.mapsforge.MapsForgeTileSource;
import org.osmdroid.mapsforge.MapsForgeTileProvider;
import org.osmdroid.tileprovider.util.SimpleRegisterReceiver;


import org.mapsforge.map.android.graphics.AndroidGraphicFactory;
import org.mapsforge.map.rendertheme.XmlRenderTheme;
import org.mapsforge.map.android.rendertheme.AssetsRenderTheme;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_PERMISSIONS_REQUEST_CODE = 1;
    private MapView mapView;
    private IMapController mapController;
    private MyLocationNewOverlay locationOverlay;
    private File portlandMap;
    private File forestParkMap;
    MapsForgeTileSource fromFiles;
    MapsForgeTileProvider forge;

    private int minZoom = 2;
    private int maxZoom = 21;

    private enum MapSource {
        ONLINE_MAPNIK,
        OFFLINE_PORTLAND,
        OFFLINE_FOREST_PARK,
        ONLINE_USGS_TOPO
    }

    private MapSource currentMapSource = MapSource.OFFLINE_PORTLAND;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidGraphicFactory.createInstance(this.getApplication());

        // Handle edge-to-edge display
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            int navigationBarHeight = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            v.setPadding(0, statusBarHeight, 0, navigationBarHeight);
            return insets;
        });

        setContentView(R.layout.activity_main);

        Configuration.getInstance().setUserAgentValue(getPackageName());

        portlandMap = copyAssetToInternalStorage("maps/portland-202502.map", "portland-202502.map");
        forestParkMap = copyAssetToInternalStorage("mbtiles/ForestPark-z15-202306.mbtiles", "ForestPark-z15-202306.mbtiles");


        if (portlandMap == null || forestParkMap == null) {
            Snackbar.make(findViewById(android.R.id.content), "Error copying map file", Snackbar.LENGTH_LONG).show();
            return;
        }

        mapView = findViewById(R.id.map);
        mapController = mapView.getController();

        mapView.setTilesScaledToDpi(true);
        mapView.setMultiTouchControls(true);
        mapView.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.ALWAYS);
        mapView.setZoomLevel(16D);

        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        mapView.getOverlays().add(this.locationOverlay);

        CopyrightOverlay copyrightOverlay = new CopyrightOverlay(this);
        mapView.getOverlays().add(copyrightOverlay);
        mapView.addMapListener(new org.osmdroid.events.DelayedMapListener(new org.osmdroid.events.MapListener() {
            public boolean onZoom(final org.osmdroid.events.ZoomEvent e) {
                Log.i("MAIN", "onZoom: " + e.toString());
//                mapView.postDelayed(() -> {
//                    if (mapView.getTileProvider() != null) {
//                        mapView.getTileProvider().clearTileCache();
//                        mapView.invalidate();
//                    }
//                }, 100);
                return false;
//                return true;
            }

            public boolean onScroll(final org.osmdroid.events.ScrollEvent e) {
                Log.i("MAIN", "onScroll: " + e.toString());
//                mapView.postDelayed(() -> {
//                    if (mapView.getTileProvider() != null) {
//                        mapView.getTileProvider().clearTileCache();
//                        mapView.invalidate();
//                    }
//                }, 200);
                return false;
//                return true;
            }
        }, 300));

        requestLocationPermissions();

        FloatingActionButton fabCenterMap = findViewById(R.id.fab_center_map);
        fabCenterMap.setOnClickListener(v -> centerMap());

        FloatingActionButton fabToggleMap = findViewById(R.id.fab_toggle_map);
        fabToggleMap.setOnClickListener(v -> toggleMapSource());

        switchToCurrentMapSource();
    }

    private void switchToCurrentMapSource() {
        switch (currentMapSource) {
            case ONLINE_MAPNIK:
                switchToOnlineMapnik();
                break;
            case OFFLINE_PORTLAND:
                switchToOfflinePortlandMap();
                break;
            case OFFLINE_FOREST_PARK:
                switchToOfflineForestParkMap();
                break;
            case ONLINE_USGS_TOPO:
                switchToOnlineUsgsTopo();
                break;
        }
        mapView.setMinZoomLevel((double) minZoom);
        mapView.setMaxZoomLevel((double) maxZoom + 2);
    }

    private void switchToOnlineMapnik() {
        minZoom = 2;
        maxZoom = 19;
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double zoom = mapView.getZoomLevelDouble();

        mapView.setTileProvider(new MapTileProviderBasic(getApplicationContext(), TileSourceFactory.MAPNIK));
        mapView.setTileSource(TileSourceFactory.MAPNIK);

        mapController.setCenter(center);
        mapController.setZoom(zoom);

        Toast.makeText(this, "Switched to Online Map (Mapnik)", Toast.LENGTH_SHORT).show();
        centerMap();
    }

    private void switchToOnlineUsgsTopo() {
        minZoom = 2;
        maxZoom = 18;
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double zoom = mapView.getZoomLevelDouble();

        mapView.setTileProvider(new MapTileProviderBasic(getApplicationContext(), TileSourceFactory.USGS_TOPO));
        mapView.setTileSource(TileSourceFactory.USGS_TOPO);

        mapController.setCenter(center);
        mapController.setZoom(zoom);

        Toast.makeText(this, "Switched to Online Map (USGS Topo)", Toast.LENGTH_SHORT).show();
        centerMap();
    }

    private void switchToOfflinePortlandMap() {
        minZoom = 10;
        maxZoom = 18;
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double zoom = mapView.getZoomLevelDouble();

        float gridScaleFactor = DisplayScalingUtils.getLineScaleFactor(this, 0.6f);

        try {
            XmlRenderTheme theme = new AssetsRenderTheme(getApplicationContext().getAssets(), "themes/", "default-path.xml");
            fromFiles = MapsForgeTileSource.createFromFiles(new File[]{portlandMap}, theme, "default-path.xml");

            fromFiles.setUserScaleFactor(gridScaleFactor);


            forge = new MapsForgeTileProvider(
                    new SimpleRegisterReceiver(this),
                    fromFiles, null);

            mapView.setTileProvider(forge);

            if (fromFiles.getBoundsOsmdroid() != null && !fromFiles.getBoundsOsmdroid().contains(mapView.getMapCenter())) {
                mapController.setCenter(fromFiles.getBoundsOsmdroid().getCenterWithDateLine());
            } else {
                mapController.setCenter(center);
            }
            mapController.setZoom(zoom);

            Toast.makeText(this, "Switched to Offline Map (Portland)", Toast.LENGTH_SHORT).show();

        } catch (Exception ex) {
            ex.printStackTrace();
            Toast.makeText(this, "Error creating mapsforge tile source: " + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void switchToOfflineForestParkMap() {
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double zoom = mapView.getZoomLevelDouble();

        try {
            mapView.getTileProvider().clearTileCache();

            MBTilesMetaData metaData = new MBTilesMetaData(forestParkMap);
            minZoom = metaData.getMinZoom();
            maxZoom = metaData.getMaxZoom();

            if (zoom > maxZoom) {
                zoom = maxZoom;
            }

            ITileSource tileSource = new XYTileSource("ForestPark", minZoom, maxZoom, 256, ".jpg", new String[]{});

            IArchiveFile[] archiveFiles = {MBTilesFileArchive.getDatabaseFileArchive(forestParkMap)};
            MapTileModuleProviderBase moduleProvider = new MapTileFileArchiveProvider(new SimpleRegisterReceiver(this), tileSource, archiveFiles);

            mapView.setTileProvider(new MapTileProviderArray(tileSource, null, new MapTileModuleProviderBase[]{moduleProvider}));
            moduleProvider.setTileSource(tileSource);

            org.osmdroid.util.BoundingBox bounds = metaData.getBounds();
            if (bounds != null && !bounds.contains(mapView.getMapCenter())) {
                mapController.setCenter(bounds.getCenter());
            } else {
                mapController.setCenter(center);
            }
            metaData.close();

            mapController.setZoom(zoom);
            Toast.makeText(this, "Switched to Offline Map (Forest Park)", Toast.LENGTH_SHORT).show();

        } catch (Exception ex) {
            ex.printStackTrace();
            Toast.makeText(this, "Error creating mbtiles tile source: " + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }


    private void toggleMapSource() {
        int nextMapIndex = (currentMapSource.ordinal() + 1) % MapSource.values().length;
        currentMapSource = MapSource.values()[nextMapIndex];
        switchToCurrentMapSource();
        mapView.invalidate();
    }

    private void requestLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_PERMISSIONS_REQUEST_CODE);
        } else {
            enableLocation();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSIONS_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableLocation();
            } else {
                Toast.makeText(this, "Location permission denied", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void enableLocation() {
        locationOverlay.enableMyLocation();
    }

    private void centerMap() {
        if (currentMapSource == MapSource.ONLINE_MAPNIK || currentMapSource == MapSource.ONLINE_USGS_TOPO) {
            if (locationOverlay.getMyLocation() != null) {
                mapController.animateTo(locationOverlay.getMyLocation());
                locationOverlay.enableFollowLocation();
            } else {
                Toast.makeText(this, "Waiting for location...", Toast.LENGTH_SHORT).show();
            }
        } else if (currentMapSource == MapSource.OFFLINE_PORTLAND) {
            locationOverlay.disableFollowLocation();
            GeoPoint portlandCenter = new GeoPoint(45.5231, -122.6765);
            mapController.setCenter(portlandCenter);
        } else if (currentMapSource == MapSource.OFFLINE_FOREST_PARK) {
            locationOverlay.disableFollowLocation();
            // You might want to center on a specific point in Forest Park
            GeoPoint forestParkCenter = new GeoPoint(45.55, -122.75);
            mapController.setCenter(forestParkCenter);
        }
    }

    private File copyAssetToInternalStorage(String assetPath, String fileName) {
        try {
            AssetManager assetManager = getAssets();
            InputStream inputStream = assetManager.open(assetPath);
            File outputFile = new File(getFilesDir(), fileName);
            FileOutputStream outputStream = new FileOutputStream(outputFile);
            byte[] buffer = new byte[4096];
            int length;
            while ((length = inputStream.read(buffer)) > 0) {
                outputStream.write(buffer, 0, length);
            }
            outputStream.close();
            inputStream.close();
            return outputFile;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        mapView.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationOverlay.enableMyLocation();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        mapView.onPause();
        locationOverlay.disableMyLocation();
    }
}