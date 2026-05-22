package com.example.booksapp_rimjabal;

import android.os.Bundle;
import android.view.MenuItem;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.android.volley.Request;
import com.android.volley.toolbox.JsonArrayRequest;
import com.android.volley.toolbox.StringRequest;
import com.android.volley.toolbox.Volley;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class FavoritesActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ReadbookAdapter adapter;
    private FirebaseAuth mAuth;

    private List<MybookData> favoriteList   = new ArrayList<>();
    private List<Boolean>     favStatusList  = new ArrayList<>();
    private List<String>      bookIds        = new ArrayList<>();

    private static final String BASE_URL = "http://10.0.2.2:8000";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorites);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("My Favorite Books");
        }

        mAuth = FirebaseAuth.getInstance();
        recyclerView = findViewById(R.id.recyclerViewFavorites);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        loadFavouriteBooks();
    }

    private void loadFavouriteBooks() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        // Use the dedicated /favourites/ endpoint
        String url = BASE_URL + "/favourites/" + user.getUid();
        JsonArrayRequest req = new JsonArrayRequest(Request.Method.GET, url, null,
                response -> {
                    favoriteList.clear();
                    favStatusList.clear();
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
                            favoriteList.add(book);
                            favStatusList.add(true);
                            bookIds.add(bookId);
                        }
                        adapter = new ReadbookAdapter(
                                favoriteList, favStatusList, this,
                                (posIdx, isFav) -> {
                                    String id = (posIdx >= 0 && posIdx < bookIds.size())
                                            ? bookIds.get(posIdx) : "";
                                    updateFavouriteStatus(id, isFav);
                                }
                        );
                        recyclerView.setAdapter(adapter);
                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> Toast.makeText(this, "Error connecting to backend", Toast.LENGTH_SHORT).show()
        );
        Volley.newRequestQueue(this).add(req);
    }

    private void updateFavouriteStatus(String bookId, boolean isFav) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null || bookId.isEmpty()) return;

        String url = BASE_URL + "/watched/" + user.getUid() + "/" + bookId + "?is_fav=" + isFav;
        StringRequest req = new StringRequest(Request.Method.PATCH, url,
                response -> { if (!isFav) loadFavouriteBooks(); },
                error -> Toast.makeText(this, "Failed to update", Toast.LENGTH_SHORT).show()
        );
        Volley.newRequestQueue(this).add(req);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) { onBackPressed(); return true; }
        return super.onOptionsItemSelected(item);
    }
}
