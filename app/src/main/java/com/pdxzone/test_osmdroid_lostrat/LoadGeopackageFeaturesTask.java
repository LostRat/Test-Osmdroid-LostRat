//package com.pdxzone.test_osmdroid_lostrat;
//
//import android.graphics.Color;
//import android.os.AsyncTask;
//import android.util.Log;
//
//import org.osmdroid.gpkg.overlay.OsmMapShapeConverter;
//import org.osmdroid.gpkg.overlay.features.PolylineOptions;
//import org.osmdroid.views.overlay.Overlay;
//
//import java.io.File;
//import java.util.ArrayList;
//import java.util.List;
//
//import mil.nga.geopackage.GeoPackage;
//import mil.nga.geopackage.GeoPackageFactory;
//import mil.nga.geopackage.GeoPackageManager;
//import mil.nga.geopackage.features.user.FeatureCursor;
//import mil.nga.geopackage.features.user.FeatureDao;
//import mil.nga.geopackage.features.user.FeatureRow;
//import mil.nga.geopackage.geom.GeoPackageGeometryData;
//import mil.nga.sf.Geometry;
//
//public class LoadGeopackageFeaturesTask extends AsyncTask<File, Void, List<Overlay>> {
//
//    @Override
//    protected List<Overlay> doInBackground(File... files) {
//        List<Overlay> loadedOverlays = new ArrayList<>();
//        File gpkgFile = files[0];
//
//        GeoPackageManager manager = GeoPackageFactory.getManager(getApplicationContext());
//        GeoPackage geoPackage = null;
//
//        try {
//            geoPackage = manager.open(gpkgFile.getName());
//            FeatureDao featureDao = geoPackage.getFeatureDao("multilinestrings");
//            FeatureCursor cursor = featureDao.queryForAll();
//
//            // This converter will turn GeoPackage geometries into osmdroid overlays
//            OsmMapShapeConverter converter = new OsmMapShapeConverter();
//
//            while (cursor.moveToNext()) {
//                FeatureRow row = cursor.getRow();
//                GeoPackageGeometryData geomData = row.getGeometry();
//                if (geomData != null && !geomData.isEmpty()) {
//                    Geometry geometry = geomData.getGeometry();
//
//                    // --- DYNAMIC STYLING ---
//                    // Create new styling options for each feature
//                    PolylineOptions polylineOptions = new PolylineOptions();
//                    String routeType = (String) row.getValue("route");
//                    if ("hiking".equals(routeType)) {
//                        polylineOptions.setColor(Color.GREEN);
//                    } else {
//                        polylineOptions.setColor(Color.GRAY); // for 'road'
//                    }
//                    polylineOptions.setWidth(8.0f);
//
//                    // Convert the shape with our custom style
//                    // The converter returns a list, as one feature might become multiple overlays
//                    loadedOverlays.addAll(converter.toOverlays(geometry, null, polylineOptions, null));
//                }
//            }
//            cursor.close();
//        } catch (Exception e) {
//            Log.e("GeoPackage", "Error reading GeoPackage features", e);
//        } finally {
//            if (geoPackage != null) {
//                geoPackage.close();
//            }
//        }
//        return loadedOverlays;
//    }
//
//    @Override
//    protected void onPostExecute(List<Overlay> result) {
//        if (result != null && !result.isEmpty()) {
//            geopackageFeatureOverlays.addAll(result);
//            mapView.getOverlays().addAll(geopackageFeatureOverlays);
//            mapView.invalidate();
//            Toast.makeText(getApplicationContext(), "Loaded " + result.size() + " features.", Toast.LENGTH_SHORT).show();
//        }
//    }
//}