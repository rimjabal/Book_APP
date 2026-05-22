package com.example.booksapp_rimjabal;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private EditText editName;
    private com.google.android.material.button.MaterialButton logoutProfileButton;
    private Button   saveProfileButton;
    private TextView watchedCountText;

    private FirebaseAuth     mAuth;
    private FirebaseFirestore db;
    private FirebaseUser      user;

    private static final String BASE_URL = "http://10.0.2.2:8000";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        Toolbar toolbar = findViewById(R.id.profileToolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("My Profile");
        }

        mAuth = FirebaseAuth.getInstance();
        db    = FirebaseFirestore.getInstance();
        user  = mAuth.getCurrentUser();

        editName          = findViewById(R.id.editName);
        saveProfileButton = findViewById(R.id.saveProfileButton);
        watchedCountText  = findViewById(R.id.watchedCountText);

        if (user != null) {
            loadNameFromFirestore();   // name from Firebase
            loadStatsFromFastAPI();    // read/fav counts from FastAPI
        }

        saveProfileButton.setOnClickListener(v -> saveProfile());

        logoutProfileButton = findViewById(R.id.logoutProfileButton);
        if (logoutProfileButton != null) {
            logoutProfileButton.setOnClickListener(v -> {
                mAuth.signOut();
                Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });
        }
    }

    // ── Firebase: load & save name ───────────────────────────────────────────

    private void loadNameFromFirestore() {
        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(snap -> {
                    if (snap.exists()) editName.setText(snap.getString("name"));
                });
    }

    private void saveProfile() {
        String name = editName.getText().toString().trim();
        if (TextUtils.isEmpty(name)) { editName.setError("Name is required"); return; }

        // Save to Firestore
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("email", user.getEmail());
        db.collection("users").document(user.getUid()).set(data)
                .addOnSuccessListener(v ->
                        Toast.makeText(this, "Profile updated ✓", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error saving profile", Toast.LENGTH_SHORT).show());

        // Also sync to FastAPI profile table
        syncProfileToFastAPI(name);
    }

    private void syncProfileToFastAPI(String name) {
        try {
            org.json.JSONObject body = new org.json.JSONObject();
            body.put("name", name);
            body.put("email", user.getEmail());
            String url = BASE_URL + "/profile/" + user.getUid();
            JsonObjectRequest req = new JsonObjectRequest(Request.Method.POST, url, body,
                    r -> {}, e -> {});
            Volley.newRequestQueue(this).add(req);
        } catch (Exception e) { e.printStackTrace(); }
    }

    // ── FastAPI: read/favourite stats ────────────────────────────────────────

    private void loadStatsFromFastAPI() {
        String url = BASE_URL + "/stats/" + user.getUid();
        JsonObjectRequest req = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    int read = response.optInt("books_read", 0);
                    int favs = response.optInt("favourites", 0);
                    watchedCountText.setText("Books Read: " + read + "   ★ Favourites: " + favs);
                },
                error -> watchedCountText.setText("Books Read: —")
        );
        Volley.newRequestQueue(this).add(req);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
