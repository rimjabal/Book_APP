package com.example.booksapp_rimjabal;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final String BOOKS_BASE_URL = "https://www.googleapis.com/books/v1/volumes";
    private static final String GOOGLE_API_KEY = BuildConfig.GOOGLE_API_KEY;

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private RecyclerView recyclerView;
    private MybookAdapter myMovieAdapter;
    private TextInputEditText searchEditText;
    private TextInputLayout searchInputLayout;
    private ImageButton logoutButton, menuButton, filterButton;
    private MaterialButton vibeSearchBtn;
    private ChipGroup chipGroup;
    private ProgressBar progressBar;
    private BottomNavigationView bottomNav;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private RequestQueue requestQueue;

    private int currentPage = 0;
    private static final int PAGE_SIZE = 20;
    private boolean isLoading = false;
    private String selectedCategory = "";
    private String currentSearchQuery = "";
    private String sortBy = "relevance";

    private final List<MybookData> allFetchedBooks = new ArrayList<>();
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private Runnable searchRunnable;

    private static final String[][] CATEGORIES = {
            {"Fiction", "fiction"},
            {"Mystery", "mystery"},
            {"Sci-Fi", "science+fiction"},
            {"Romance", "romance"},
            {"History", "history"},
            {"Biography", "biography"},
            {"Self Help", "self+help"},
            {"Horror", "horror"},
            {"Fantasy", "fantasy"},
            {"Thriller", "thriller"}
    };

    private final ActivityResultLauncher<Intent> voiceSearchLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> results =
                            result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (results != null && !results.isEmpty())
                        searchEditText.setText(results.get(0));
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mAuth = FirebaseAuth.getInstance();
        db    = FirebaseFirestore.getInstance();

        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        requestQueue = Volley.newRequestQueue(this);

        drawerLayout      = findViewById(R.id.drawerLayout);
        navigationView    = findViewById(R.id.navigationView);
        searchEditText    = findViewById(R.id.editTextSearch);
        searchInputLayout = findViewById(R.id.searchInputLayout);
        logoutButton      = findViewById(R.id.logoutButton);
        menuButton        = findViewById(R.id.menuButton);
        filterButton      = findViewById(R.id.filterButton);
        vibeSearchBtn     = findViewById(R.id.vibeSearchBtn);
        chipGroup         = findViewById(R.id.chipGroup);
        progressBar       = findViewById(R.id.progressBar);
        recyclerView      = findViewById(R.id.recyclerView);
        bottomNav         = findViewById(R.id.bottomNav);

        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        recyclerView.setLayoutManager(layoutManager);
        myMovieAdapter = new MybookAdapter(new MybookData[0], this);
        recyclerView.setAdapter(myMovieAdapter);

        updateNavHeader(user);
        setupNavigationDrawer();
        buildCategoryChips();
        fetchBooks(false);
        setupListeners(layoutManager);
    }

    private void updateNavHeader(FirebaseUser user) {
        View headerView = navigationView.getHeaderView(0);
        TextView nameTv  = headerView.findViewById(R.id.userNameTextView);
        TextView emailTv = headerView.findViewById(R.id.userEmailTextView);
        emailTv.setText(user.getEmail());
        db.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(snap -> {
                    nameTv.setText(snap.exists() ? snap.getString("name") : "Reader");
                });
    }

    private void setupNavigationDrawer() {
        menuButton.setOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if      (id == R.id.nav_profile)       startActivity(new Intent(this, ProfileActivity.class));
            else if (id == R.id.nav_watched)        startActivity(new Intent(this, ReadbookActivity.class));
            else if (id == R.id.nav_favorites)      startActivity(new Intent(this, FavoritesActivity.class));
            else if (id == R.id.nav_mood_recommend) startActivity(new Intent(this, MoodScanActivity.class));
            drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });

        if (bottomNav != null) {
            bottomNav.setOnItemSelectedListener(item -> {
                int id = item.getItemId();
                if (id == R.id.nav_home) {
                    recyclerView.smoothScrollToPosition(0);
                } else if (id == R.id.nav_vibe) {
                    startActivity(new Intent(this, VibeSearchActivity.class));
                } else if (id == R.id.nav_read) {
                    startActivity(new Intent(this, ReadbookActivity.class));
                } else if (id == R.id.nav_mood) {
                    startActivity(new Intent(this, MoodScanActivity.class));
                } else if (id == R.id.nav_account) {
                    startActivity(new Intent(this, ProfileActivity.class));
                }
                return true;
            });
        }
    }

    private void buildCategoryChips() {
        for (String[] cat : CATEGORIES) {
            Chip chip = new Chip(this);
            chip.setText(cat[0]);
            chip.setTag(cat[1]);
            chip.setCheckable(true);
            chip.setClickable(true);
            chipGroup.addView(chip);
        }
    }

    private void setupListeners(LinearLayoutManager layoutManager) {
        searchEditText.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (searchRunnable != null) searchHandler.removeCallbacks(searchRunnable);
                searchRunnable = () -> {
                    currentSearchQuery = s.toString().trim();
                    currentPage = 0;
                    allFetchedBooks.clear();
                    myMovieAdapter.clearMovies();
                    fetchBooks(false);
                };
                searchHandler.postDelayed(searchRunnable, 600);
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        searchInputLayout.setEndIconOnClickListener(v -> startVoiceSearch());

        if (vibeSearchBtn != null)
            vibeSearchBtn.setOnClickListener(v ->
                    startActivity(new Intent(this, VibeSearchActivity.class)));

        if (logoutButton != null)
            logoutButton.setOnClickListener(v -> {
                mAuth.signOut();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            });

        if (filterButton != null)
            filterButton.setOnClickListener(this::showFilterMenu);

        recyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 0 && !isLoading) {
                    int visible = layoutManager.getChildCount();
                    int total   = layoutManager.getItemCount();
                    int past    = layoutManager.findFirstVisibleItemPosition();
                    if (visible + past >= total - 5) {
                        currentPage += PAGE_SIZE;
                        fetchBooks(true);
                    }
                }
            }
        });

        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                selectedCategory = "";
            } else {
                Chip chip = findViewById(checkedIds.get(0));
                selectedCategory = (chip != null && chip.getTag() != null)
                        ? (String) chip.getTag() : "";
            }
            currentPage = 0;
            allFetchedBooks.clear();
            myMovieAdapter.clearMovies();
            fetchBooks(false);
        });
    }

    private void startVoiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak the book title or author...");
        try { voiceSearchLauncher.launch(intent); }
        catch (Exception e) {
            Toast.makeText(this, "Voice search not supported", Toast.LENGTH_SHORT).show();
        }
    }

    private void showFilterMenu(View view) {
        PopupMenu popup = new PopupMenu(this, view);
        popup.getMenu().add(1, 1, 1, "Relevance");
        popup.getMenu().add(1, 2, 2, "Newest First");
        popup.setOnMenuItemClickListener(item -> {
            sortBy = (item.getItemId() == 2) ? "newest" : "relevance";
            currentPage = 0;
            allFetchedBooks.clear();
            myMovieAdapter.clearMovies();
            fetchBooks(false);
            return true;
        });
        popup.show();
    }

    private void fetchBooks(boolean isLoadMore) {
        if (isLoading) return;
        isLoading = true;
        progressBar.setVisibility(View.VISIBLE);

        String query;
        if (!currentSearchQuery.isEmpty() && !selectedCategory.isEmpty()) {
            query = currentSearchQuery + "+subject:" + selectedCategory;
        } else if (!currentSearchQuery.isEmpty()) {
            query = currentSearchQuery;
        } else if (!selectedCategory.isEmpty()) {
            query = "subject:" + selectedCategory;
        } else {
            query = "subject:fiction";
        }

        String url;
        try {
            url = BOOKS_BASE_URL
                    + "?q=" + URLEncoder.encode(query, "UTF-8")
                    + "&orderBy=" + sortBy
                    + "&maxResults=" + PAGE_SIZE
                    + "&startIndex=" + currentPage
                    + "&printType=books"
                    + "&langRestrict=en"
                    + "&key=" + GOOGLE_API_KEY;
        } catch (UnsupportedEncodingException e) {
            url = BOOKS_BASE_URL + "?q=" + query
                    + "&maxResults=" + PAGE_SIZE
                    + "&startIndex=" + currentPage
                    + "&key=" + GOOGLE_API_KEY;
        }

        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    isLoading = false;
                    progressBar.setVisibility(View.GONE);
                    try {
                        JSONArray items = response.optJSONArray("items");
                        if (items == null) return;
                        List<MybookData> batch = parseBooksJson(items);
                        allFetchedBooks.addAll(batch);
                        myMovieAdapter.addMovies(batch.toArray(new MybookData[0]));
                    } catch (JSONException e) { e.printStackTrace(); }
                },
                error -> {
                    isLoading = false;
                    progressBar.setVisibility(View.GONE);
                    Log.e("BOOKS_API", "Error: " + error.getMessage());
                    Toast.makeText(this, "Could not load books", Toast.LENGTH_SHORT).show();
                });
        requestQueue.add(request);
    }

    private List<MybookData> parseBooksJson(JSONArray items) throws JSONException {
        List<MybookData> list = new ArrayList<>();
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.getJSONObject(i);
            String bookId = item.getString("id");
            JSONObject vi = item.getJSONObject("volumeInfo");

            String title  = vi.optString("title", "Unknown Title");
            String date   = vi.optString("publishedDate", "N/A");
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
            JSONObject imgLinks = vi.optJSONObject("imageLinks");
            if (imgLinks != null) {
                thumbnail = imgLinks.optString("thumbnail", "")
                        .replace("http://", "https://");
            }

            MybookData book = new MybookData(bookId, title, date, thumbnail, rating);
            book.setAuthors(ab.toString());
            list.add(book);
        }
        return list;
    }
}