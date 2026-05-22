package com.example.booksapp_rimjabal;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ReadbookActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ReadbookAdapter adapter;
    private FirebaseAuth mAuth;
    private List<MybookData> readList = new ArrayList<>();
    private List<Boolean> favoritesList = new ArrayList<>();
    // Parallel list of string book IDs (since MyMovieData.getMovieId() returns 0)
    private List<String> bookIds = new ArrayList<>();

    private ProgressBar progressBar;
    private FloatingActionButton aiRecommendBtn;

    private static final String BASE_URL = "http://10.0.2.2:8000";
    private static final String GEMINI_API_KEY = BuildConfig.GEMINI_API_KEY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_watched_books);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Books I've Read");
        }

        mAuth = FirebaseAuth.getInstance();
        recyclerView   = findViewById(R.id.recyclerViewWatched);
        progressBar    = findViewById(R.id.progressBarWatched);
        aiRecommendBtn = findViewById(R.id.aiRecommendBtn);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        loadReadBooks();

        if (aiRecommendBtn != null)
            aiRecommendBtn.setOnClickListener(v -> getAIRecommendations());
    }

    // ── Load from FastAPI ────────────────────────────────────────────────────

    private void loadReadBooks() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        String url = BASE_URL + "/watched/" + user.getUid();
        JsonArrayRequest req = new JsonArrayRequest(Request.Method.GET, url, null,
                response -> {
                    readList.clear();
                    favoritesList.clear();
                    bookIds.clear();
                    try {
                        for (int i = 0; i < response.length(); i++) {
                            JSONObject obj = response.getJSONObject(i);
                            String bookId = obj.optString("id", "");
                            MybookData book = new MybookData(
                                    bookId,
                                    obj.optString("title", ""),
                                    obj.optString("date", ""),
                                    obj.optString("poster", ""),
                                    obj.optDouble("rating", 0.0)
                            );
                            book.setAuthors(obj.optString("authors", ""));
                            readList.add(book);
                            favoritesList.add(obj.optBoolean("isFavourite", false));
                            bookIds.add(bookId);
                        }
                        adapter = new ReadbookAdapter(
                                readList, favoritesList, this,
                                // Callback receives list-position index as "movieId"
                                (posIdx, isFav) -> {
                                    String id = (posIdx >= 0 && posIdx < bookIds.size())
                                            ? bookIds.get(posIdx) : "";
                                    updateFavouriteStatus(id, isFav);
                                }
                        );
                        recyclerView.setAdapter(adapter);
                    } catch (JSONException e) {
                        e.printStackTrace();
                        Toast.makeText(this, "Error parsing server data", Toast.LENGTH_SHORT).show();
                    }
                },
                error -> Toast.makeText(this, "Start your FastAPI server first!", Toast.LENGTH_LONG).show()
        );
        Volley.newRequestQueue(this).add(req);
    }

    // ── PATCH favourite via FastAPI ──────────────────────────────────────────

    private void updateFavouriteStatus(String bookId, boolean isFav) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null || bookId.isEmpty()) return;

        String url = BASE_URL + "/watched/" + user.getUid() + "/" + bookId + "?is_fav=" + isFav;
        StringRequest req = new StringRequest(Request.Method.PATCH, url,
                response -> Toast.makeText(this,
                        isFav ? "Added to Favorites ★" : "Removed from Favorites",
                        Toast.LENGTH_SHORT).show(),
                error -> Toast.makeText(this, "Failed to update favourite", Toast.LENGTH_SHORT).show()
        );
        Volley.newRequestQueue(this).add(req);
    }

    // ── AI Recommendations ───────────────────────────────────────────────────

    private void getAIRecommendations() {
        if (readList.isEmpty()) {
            Toast.makeText(this, "Read some books first!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        if (aiRecommendBtn != null) aiRecommendBtn.setEnabled(false);

        StringBuilder titles = new StringBuilder();
        for (MybookData b : readList) titles.append(b.getMovieName()).append(", ");

        String prompt = "I have read these books: " + titles +
                "Return ONLY one single English word describing their genre/vibe for a book search. " +
                "Examples: 'mystery', 'romance', 'thriller', 'fantasy', 'biography'. Just one word.";

        new Thread(() -> {
            try {
                JSONObject body = new JSONObject()
                        .put("contents", new org.json.JSONArray()
                                .put(new JSONObject()
                                        .put("parts", new org.json.JSONArray()
                                                .put(new JSONObject().put("text", prompt)))));

                java.net.URL url = new java.net.URL(
                        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                        + GEMINI_API_KEY);
                javax.net.ssl.HttpsURLConnection conn =
                        (javax.net.ssl.HttpsURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.getOutputStream().write(body.toString().getBytes("UTF-8"));
                conn.getOutputStream().close();

                int code = conn.getResponseCode();
                java.io.InputStream is = code == 200 ? conn.getInputStream() : conn.getErrorStream();
                java.io.BufferedReader reader =
                        new java.io.BufferedReader(new java.io.InputStreamReader(is));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                if (code == 200) {
                    String keyword = new JSONObject(sb.toString())
                            .getJSONArray("candidates").getJSONObject(0)
                            .getJSONObject("content").getJSONArray("parts")
                            .getJSONObject(0).getString("text")
                            .trim().toLowerCase().replaceAll("[^a-z]", "");

                    runOnUiThread(() -> {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        if (aiRecommendBtn != null) aiRecommendBtn.setEnabled(true);
                        Intent intent = new Intent(ReadbookActivity.this, VibeSearchActivity.class);
                        intent.putExtra("vibe_query", keyword);
                        startActivity(intent);
                    });
                } else {
                    runOnUiThread(() -> {
                        if (progressBar != null) progressBar.setVisibility(View.GONE);
                        if (aiRecommendBtn != null) aiRecommendBtn.setEnabled(true);
                        Toast.makeText(this, "AI error, try again", Toast.LENGTH_SHORT).show();
                    });
                }
            } catch (Exception e) {
                Log.e("AI_ERR", e.toString());
                runOnUiThread(() -> {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                    if (aiRecommendBtn != null) aiRecommendBtn.setEnabled(true);
                    Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
