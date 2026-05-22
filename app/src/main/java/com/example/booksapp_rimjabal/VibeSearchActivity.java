package com.example.booksapp_rimjabal;

import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;

public class VibeSearchActivity extends AppCompatActivity {

    private TextInputEditText editTextVibe;
    private MaterialButton btnSearchVibe;
    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private TextView tvEmptyState;
    private static final String GOOGLE_API_KEY = BuildConfig.GOOGLE_API_KEY;
    private MybookAdapter adapter;
    private RequestQueue requestQueue;

    private static final String GEMINI_API_KEY = BuildConfig.GEMINI_API_KEY;
    private static final String BOOKS_URL = "https://www.googleapis.com/books/v1/volumes";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_vibe_search);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("AI Book Vibe Search");
        }

        editTextVibe = findViewById(R.id.editTextVibe);
        btnSearchVibe = findViewById(R.id.btnSearchVibe);
        recyclerView = findViewById(R.id.recyclerViewVibe);
        progressBar = findViewById(R.id.progressBarVibe);
        tvEmptyState = findViewById(R.id.tvEmptyState);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new MybookAdapter(new MybookData[0], this);
        recyclerView.setAdapter(adapter);

        requestQueue = Volley.newRequestQueue(this);

        btnSearchVibe.setOnClickListener(v -> { hideKeyboard(); performVibeSearch(); });

        String vibeQuery = getIntent().getStringExtra("vibe_query");
        if (vibeQuery != null && !vibeQuery.isEmpty()) {
            editTextVibe.setText(vibeQuery);
            performVibeSearch();
        }
    }

    private void hideKeyboard() {
        View view = getCurrentFocus();
        if (view != null) {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    private void performVibeSearch() {
        String query = editTextVibe.getText().toString().trim();
        if (query.isEmpty()) {
            Toast.makeText(this, "Describe the kind of book you're looking for!", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);
        btnSearchVibe.setEnabled(false);
        tvEmptyState.setVisibility(View.GONE);
        adapter.clearMovies();

        String prompt = "You are an expert book librarian. I will give you a mood or description. " +
                "Return ONLY one single English word that best describes the book genre or subject for a search. " +
                "Examples: 'romance', 'mystery', 'thriller', 'fantasy', 'biography', 'history'. " +
                "No explanation, just one word. Query: " + query;

        new Thread(() -> {
            try {
                JSONObject requestBody = new JSONObject()
                        .put("contents", new JSONArray()
                                .put(new JSONObject()
                                        .put("parts", new JSONArray()
                                                .put(new JSONObject().put("text", prompt)))));

                URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + GEMINI_API_KEY);
                HttpsURLConnection conn = (HttpsURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);

                OutputStream os = conn.getOutputStream();
                os.write(requestBody.toString().getBytes("UTF-8"));
                os.close();

                int responseCode = conn.getResponseCode();
                java.io.InputStream is = responseCode == 200 ? conn.getInputStream() : conn.getErrorStream();
                BufferedReader reader = new BufferedReader(new InputStreamReader(is));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();

                if (responseCode == 200) {
                    JSONObject jsonResponse = new JSONObject(sb.toString());
                    String keyword = jsonResponse
                            .getJSONArray("candidates").getJSONObject(0)
                            .getJSONObject("content").getJSONArray("parts")
                            .getJSONObject(0).getString("text")
                            .trim();

                    Log.d("VibeSearch", "AI Keyword: " + keyword);
                    runOnUiThread(() -> fetchBooksFromGoogle(keyword));
                } else {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        btnSearchVibe.setEnabled(true);
                        tvEmptyState.setText("AI Error. Check your Gemini API key.");
                        tvEmptyState.setVisibility(View.VISIBLE);
                    });
                }
            } catch (Exception e) {
                Log.e("VIBE_ERROR", e.toString());
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    btnSearchVibe.setEnabled(true);
                    tvEmptyState.setText("Error: " + e.getMessage());
                    tvEmptyState.setVisibility(View.VISIBLE);
                });
            }
        }).start();
    }

    private void fetchBooksFromGoogle(String keyword) {
        String searchQuery;
        try {
            searchQuery = URLEncoder.encode("subject:" + keyword, "UTF-8");
        } catch (Exception e) {
            searchQuery = "subject:" + keyword;
        }

        String url = BOOKS_URL + "?q=" + searchQuery
                + "&orderBy=relevance&maxResults=20&printType=books&langRestrict=en&key=" + BuildConfig.GOOGLE_API_KEY;

        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    progressBar.setVisibility(View.GONE);
                    btnSearchVibe.setEnabled(true);
                    try {
                        JSONArray items = response.optJSONArray("items");
                        if (items == null || items.length() == 0) {
                            // Fallback: plain keyword search
                            fetchBooksFallback(keyword);
                            return;
                        }
                        List<MybookData> bookList = parseBooksJson(items);
                        adapter.addMovies(bookList.toArray(new MybookData[0]));
                    } catch (JSONException e) {
                        e.printStackTrace();
                        tvEmptyState.setText("Something went wrong.");
                        tvEmptyState.setVisibility(View.VISIBLE);
                    }
                },
                error -> {
                    progressBar.setVisibility(View.GONE);
                    btnSearchVibe.setEnabled(true);
                    Toast.makeText(this, "Network error", Toast.LENGTH_SHORT).show();
                });
        requestQueue.add(request);
    }

    private void fetchBooksFallback(String keyword) {
        String url;
        try {
            url = BOOKS_URL + "?q=" + URLEncoder.encode(keyword, "UTF-8")
                    + "&maxResults=20&printType=books&langRestrict=en&key=" + GOOGLE_API_KEY;
        } catch (Exception e) {
            url = BOOKS_URL + "?q=" + keyword + "&maxResults=20&key=" + GOOGLE_API_KEY;
        }
        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        JSONArray items = response.optJSONArray("items");
                        if (items == null || items.length() == 0) {
                            tvEmptyState.setText("No books found for this vibe. Try describing it differently!");
                            tvEmptyState.setVisibility(View.VISIBLE);
                            return;
                        }
                        List<MybookData> bookList = parseBooksJson(items);
                        adapter.addMovies(bookList.toArray(new MybookData[0]));
                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> Toast.makeText(this, "Network error", Toast.LENGTH_SHORT).show());
        requestQueue.add(request);
    }

    private List<MybookData> parseBooksJson(JSONArray items) throws JSONException {
        List<MybookData> list = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            String bookId = item.getString("id");
            JSONObject vi = item.getJSONObject("volumeInfo");
            String title = vi.optString("title", "Unknown");
            String date = vi.optString("publishedDate", "N/A");
            double rating = vi.optDouble("averageRating", 0.0) * 2;

            StringBuilder ab = new StringBuilder();
            JSONArray authors = vi.optJSONArray("authors");
            if (authors != null) {
                for (int j = 0; j < authors.length(); j++) {
                    if (j > 0) ab.append(", ");
                    ab.append(authors.getString(j));
                }
            }

            String thumbnail = "";
            JSONObject imageLinks = vi.optJSONObject("imageLinks");
            if (imageLinks != null) {
                thumbnail = imageLinks.optString("thumbnail", "").replace("http://", "https://");
            }

            MybookData book = new MybookData(bookId, title, date, thumbnail, rating);
            book.setAuthors(ab.toString());
            list.add(book);
        }
        return list;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) { finish(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
