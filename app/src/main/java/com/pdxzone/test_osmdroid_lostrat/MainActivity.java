package com.pdxzone.test_osmdroid_lostrat;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.MapTileProviderBasic;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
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
    private boolean isOnlineMap = true;
    private File portlandMap;
    MapsForgeTileSource fromFiles;
    MapsForgeTileProvider forge;



    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidGraphicFactory.createInstance(this.getApplication());

        setContentView(R.layout.activity_main);

        Configuration.getInstance().setUserAgentValue(getPackageName());

        portlandMap = copyAssetToInternalStorage("maps/portland.map", "portland.map");

        if (portlandMap == null) {
            Toast.makeText(this, "Error copying map file", Toast.LENGTH_LONG).show();
            return;
        }

        mapView = findViewById(R.id.map);
        mapController = mapView.getController();

        mapView.setMultiTouchControls(true);
        mapView.setMinZoomLevel(2D);
        mapView.setMaxZoomLevel(21D);
        mapView.setBuiltInZoomControls(true);
        mapView.setZoomLevel(16D);

        locationOverlay = new MyLocationNewOverlay(new GpsMyLocationProvider(this), mapView);
        mapView.getOverlays().add(this.locationOverlay);

        requestLocationPermissions();

        FloatingActionButton fabCenterMap = findViewById(R.id.fab_center_map);
        fabCenterMap.setOnClickListener(v -> centerMap());

        FloatingActionButton fabToggleMap = findViewById(R.id.fab_toggle_map);
        fabToggleMap.setOnClickListener(v -> toggleMapSource());

//        switchToOnlineMap();
        switchToOfflineMap();
    }

    private void switchToOnlineMap() {
        GeoPoint center = (GeoPoint) mapView.getMapCenter();
        double zoom = mapView.getZoomLevelDouble();

        mapView.setTileProvider(new MapTileProviderBasic(getApplicationContext(), TileSourceFactory.MAPNIK));
        mapView.setTileSource(TileSourceFactory.MAPNIK);

        mapController.setCenter(center);
        mapController.setZoom(zoom);

        isOnlineMap = true;
        Toast.makeText(this, "Switched to Online Map", Toast.LENGTH_SHORT).show();
        centerMap();
    }

    private void switchToOfflineMap() {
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

            isOnlineMap = false;
            Toast.makeText(this, "Switched to Offline Map (Portland)", Toast.LENGTH_SHORT).show();

        } catch (Exception ex) {
            ex.printStackTrace();
            Toast.makeText(this, "Error creating mapsforge tile source: " + ex.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void toggleMapSource() {
        if (isOnlineMap) {
            switchToOfflineMap();
        } else {
            switchToOnlineMap();
        }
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
        if (isOnlineMap) {
            if (locationOverlay.getMyLocation() != null) {
                mapController.animateTo(locationOverlay.getMyLocation());
                locationOverlay.enableFollowLocation();
            } else {
                Toast.makeText(this, "Waiting for location...", Toast.LENGTH_SHORT).show();
            }
        } else {
            locationOverlay.disableFollowLocation();
            GeoPoint portlandCenter = new GeoPoint(45.5231, -122.6765);
            mapController.setCenter(portlandCenter);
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