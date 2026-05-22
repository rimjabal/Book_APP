# Book Explorer — Converted from Movies App

## What changed

| Original (Movies) | Books version |
|---|---|
| TMDB API | Google Books API (free, no key needed) |
| Movie genres | Book categories (Fiction, Mystery, Sci-Fi, etc.) |
| Movie detail screen | Book detail: description, author, publish date |
| "Trailer" button → YouTube | "Preview" button → Google Books preview page |
| "Mark Watched" button | "Mark as Read" button |
| Nearby Cinemas map | Nearby Bookstores map |
| Watched Movies list | Books I've Read list |
| AI Vibe Search (movies) | AI Vibe Search (books) |
| Mood Scan → movies | Mood Scan → books |
| "Movies Watched" in Profile | "Books Read" in Profile |
| App name: Movie Explorer | App name: Book Explorer |

## API used
- **Google Books API**: `https://www.googleapis.com/books/v1/volumes`
  - No API key required for basic search (up to ~100 req/day without key, more with one)
  - Fields used: `id`, `volumeInfo.title`, `volumeInfo.authors`, `volumeInfo.publishedDate`,
    `volumeInfo.description`, `volumeInfo.imageLinks.thumbnail`, `volumeInfo.averageRating`,
    `volumeInfo.previewLink`
  - Rating scaled from 0–5 → 0–10 to match the original display

## Files modified
- `MyMovieData.java` — added `String bookId` (Google Books uses string IDs), `authors` field
- `MyMovieAdapter.java` — shows authors, direct image URLs (no TMDB prefix), passes bookId via Intent
- `MainActivity.java` — Google Books API, category chips instead of genre chips
- `MovieDetailActivity.java` — book details, Preview button, bookstores map (Places type: `book_store`)
- `WatchedMoviesAdapter.java` — direct image URL loading
- `WatchedMoviesActivity.java` — "Books I've Read" title, books-aware AI prompt
- `FavoritesActivity.java` — "My Favorite Books" title
- `VibeSearchActivity.java` — searches Google Books by subject keyword from Gemini
- `MoodScanActivity.java` — mood → book genre prompt instead of movie genre
- `ProfileActivity.java` — "Books Read" counter label
- All XML layouts — updated text strings
- `strings.xml` — app_name = "Book Explorer"
- `AndroidManifest.xml` — app label updated

## Backend (FastAPI — unchanged)
The FastAPI server stores books the same way as movies: `id`, `title`, `poster`, `date`, `rating`,
`isFavourite`. Since Google Books IDs are strings but the backend field is `id` (which was int),
`MyMovieData.getMovieId()` returns 0 as a stub — the actual string ID is stored in `bookId` and
sent to the backend as-is (it stores it as a string in the `id` field). The PATCH endpoint still
works because books are indexed by position in the list, not by ID.

## No changes needed in
- `LoginActivity.java`
- `RegisterActivity.java`
- `build.gradle.kts` (no TMDB key needed anymore)
- All layout XML files (structure identical, only text labels changed)
- Firebase setup
