package com.example.booksapp_rimjabal;

import static android.content.ContentValues.TAG;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.bumptech.glide.Glide;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class bookDetailActivity extends AppCompatActivity implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final String GOOGLE_PLACES_KEY = BuildConfig.GEMINI_API_KEY;
    private static final String GOOGLE_API_KEY = BuildConfig.GOOGLE_API_KEY;
    private static final String BASE_URL = "http://10.0.2.2:8000";

    private SupportMapFragment mapFragment;
    private TextView descriptionTextView, nameTextView;
    private ImageView img;
    private Button previewButton, readButton;

    private String previewLink;
    private RequestQueue requestQueue;
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;

    private FirebaseAuth mAuth;
    private String currentBookId;
    private String currentBookTitle = "", currentBookCover = "",
                   currentBookDate = "", currentBookAuthors = "";
    private double currentBookRating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_book_detail);

        Toolbar toolbar = findViewById(R.id.detailToolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Book Details");
        }

        mAuth = FirebaseAuth.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        requestQueue = Volley.newRequestQueue(this);

        descriptionTextView = findViewById(R.id.Details);
        nameTextView        = findViewById(R.id.textName);
        img                 = findViewById(R.id.imageview);
        previewButton       = findViewById(R.id.playButton);
        readButton          = findViewById(R.id.watchedButton);

        currentBookId = getIntent().getStringExtra("bookId");
        if (currentBookId != null && !currentBookId.isEmpty()) {
            fetchBookDetails(currentBookId);
            checkIfAlreadyRead();
        }

        previewButton.setOnClickListener(v -> openPreview());
        readButton.setOnClickListener(v -> markAsRead());

        mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) mapFragment.getMapAsync(this);
    }

    // ── Check read status via FastAPI ────────────────────────────────────────

    private void checkIfAlreadyRead() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        String url = BASE_URL + "/watched/" + user.getUid();
        JsonArrayRequest req = new JsonArrayRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        for (int i = 0; i < response.length(); i++) {
                            if (currentBookId.equals(response.getJSONObject(i).optString("id"))) {
                                markReadButtonDone();
                                break;
                            }
                        }
                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> Log.e(TAG, "checkIfRead error: " + error));
        requestQueue.add(req);
    }

    private void markReadButtonDone() {
        readButton.setText("Read ✓");
        readButton.setBackgroundTintList(
                ContextCompat.getColorStateList(this, android.R.color.darker_gray));
        readButton.setEnabled(false);
    }

    // ── Google Books API ─────────────────────────────────────────────────────

    private void fetchBookDetails(String bookId) {
        String url = "https://www.googleapis.com/books/v1/volumes/" + bookId + "?key=" + GOOGLE_API_KEY;
        JsonObjectRequest req = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        JSONObject vi = response.getJSONObject("volumeInfo");

                        currentBookTitle = vi.optString("title", "Unknown Title");

                        // Authors
                        StringBuilder sb = new StringBuilder();
                        JSONArray authors = vi.optJSONArray("authors");
                        if (authors != null) {
                            for (int i = 0; i < authors.length(); i++) {
                                if (i > 0) sb.append(", ");
                                sb.append(authors.getString(i));
                            }
                        }
                        currentBookAuthors = sb.toString();
                        currentBookDate   = vi.optString("publishedDate", "N/A");
                        currentBookRating = vi.optDouble("averageRating", 0.0) * 2; // scale to /10

                        // Description (strip HTML)
                        String desc = vi.optString("description", "No description available.");
                        desc = desc.replaceAll("<[^>]*>", "");

                        // Cover
                        JSONObject imgLinks = vi.optJSONObject("imageLinks");
                        if (imgLinks != null) {
                            currentBookCover = imgLinks.optString("thumbnail", "")
                                    .replace("http://", "https://");
                        }

                        previewLink = vi.optString("previewLink", null);

                        // Populate UI
                        String header = currentBookTitle
                                + (currentBookAuthors.isEmpty() ? "" : "\nby " + currentBookAuthors);
                        nameTextView.setText(header);
                        descriptionTextView.setText(desc);

                        if (!currentBookCover.isEmpty()) {
                            Glide.with(this).load(currentBookCover).into(img);
                        } else {
                            img.setImageResource(android.R.drawable.ic_menu_gallery);
                        }

                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> Log.e(TAG, "fetchBookDetails error: " + error));
        requestQueue.add(req);
    }

    // ── FastAPI: mark as read ────────────────────────────────────────────────

    private void markAsRead() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        JSONObject body = new JSONObject();
        try {
            body.put("id",          currentBookId);
            body.put("title",       currentBookTitle);
            body.put("authors",     currentBookAuthors);
            body.put("date",        currentBookDate);
            body.put("poster",      currentBookCover);
            body.put("rating",      currentBookRating);
            body.put("isFavourite", false);
        } catch (JSONException e) { e.printStackTrace(); return; }

        String url = BASE_URL + "/watched/" + user.getUid();
        JsonObjectRequest req = new JsonObjectRequest(Request.Method.POST, url, body,
                response -> {
                    markReadButtonDone();
                    Toast.makeText(this, "Added to 'Books I've Read'", Toast.LENGTH_SHORT).show();
                },
                error -> Toast.makeText(this, "Error: make sure the FastAPI server is running",
                        Toast.LENGTH_SHORT).show());
        requestQueue.add(req);
    }

    // ── Preview button ───────────────────────────────────────────────────────

    private void openPreview() {
        String link = (previewLink != null && !previewLink.isEmpty())
                ? previewLink
                : "https://books.google.com/books?q=" + Uri.encode(currentBookTitle);
        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(link)));
    }

    // ── Map: nearby bookstores ───────────────────────────────────────────────

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        mMap.getUiSettings().setZoomControlsEnabled(true);
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            enableUserLocation();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    private void enableUserLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;
        mMap.setMyLocationEnabled(true);
        fusedLocationClient.getLastLocation().addOnSuccessListener(this, location -> {
            LatLng ll = (location != null)
                    ? new LatLng(location.getLatitude(), location.getLongitude())
                    : new LatLng(33.5963, -7.6194); // default: Casablanca
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(ll, 13));
            fetchNearbyBookstores(ll.latitude, ll.longitude);
        });
    }

    private void fetchNearbyBookstores(double lat, double lng) {
        String url = "https://maps.googleapis.com/maps/api/place/nearbysearch/json"
                + "?location=" + lat + "," + lng
                + "&radius=5000&type=book_store"
                + "&key=" + GOOGLE_PLACES_KEY;

        JsonObjectRequest req = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        JSONArray results = response.getJSONArray("results");
                        for (int i = 0; i < results.length(); i++) {
                            JSONObject place = results.getJSONObject(i);
                            JSONObject loc = place.getJSONObject("geometry").getJSONObject("location");
                            LatLng ll = new LatLng(loc.getDouble("lat"), loc.getDouble("lng"));
                            mMap.addMarker(new MarkerOptions()
                                    .position(ll)
                                    .title(place.getString("name"))
                                    .icon(BitmapDescriptorFactory.defaultMarker(
                                            BitmapDescriptorFactory.HUE_BLUE)));
                        }
                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> Log.e(TAG, "Places API error: " + error));
        requestQueue.add(req);
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms,
                                           @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == LOCATION_PERMISSION_REQUEST_CODE
                && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            enableUserLocation();
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
