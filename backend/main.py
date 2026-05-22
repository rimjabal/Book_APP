import sqlite3
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from typing import List, Optional

app = FastAPI(title="Book Explorer API")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

DB_NAME = "books.db"

def get_conn():
    conn = sqlite3.connect(DB_NAME)
    conn.row_factory = sqlite3.Row
    return conn

def init_db():
    conn = get_conn()
    cursor = conn.cursor()

    # Books use STRING ids (Google Books format e.g. "zyTCAlFPjgYC")
    cursor.execute('''
        CREATE TABLE IF NOT EXISTS read_books (
            user_id     TEXT NOT NULL,
            book_id     TEXT NOT NULL,
            title       TEXT NOT NULL,
            authors     TEXT DEFAULT '',
            published   TEXT DEFAULT '',
            cover_url   TEXT DEFAULT '',
            rating      REAL DEFAULT 0.0,
            is_favourite INTEGER DEFAULT 0,
            added_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
            PRIMARY KEY (user_id, book_id)
        )
    ''')

    # User profiles (mirrors Firebase; kept here so the app can also
    # retrieve profile data without a Firestore call)
    cursor.execute('''
        CREATE TABLE IF NOT EXISTS profiles (
            user_id TEXT PRIMARY KEY,
            name    TEXT,
            email   TEXT
        )
    ''')

    conn.commit()
    conn.close()

init_db()


# ── Pydantic models ──────────────────────────────────────────────────────────

class Book(BaseModel):
    id: str                      # Google Books string ID
    title: str
    authors: Optional[str] = ""
    date: str                    # publishedDate
    poster: str                  # cover thumbnail URL
    rating: float = 0.0
    isFavourite: bool = False

class UserProfile(BaseModel):
    name: str
    email: str


# ── Read-books endpoints ─────────────────────────────────────────────────────

@app.get("/watched/{user_id}", response_model=List[Book])
def get_read_books(user_id: str):
    """Return all books the user has marked as read."""
    conn = get_conn()
    rows = conn.execute(
        "SELECT book_id, title, authors, published, cover_url, rating, is_favourite "
        "FROM read_books WHERE user_id = ? ORDER BY added_at DESC",
        (user_id,)
    ).fetchall()
    conn.close()
    return [
        Book(
            id=r["book_id"],
            title=r["title"],
            authors=r["authors"],
            date=r["published"],
            poster=r["cover_url"],
            rating=r["rating"],
            isFavourite=bool(r["is_favourite"]),
        )
        for r in rows
    ]


@app.post("/watched/{user_id}", status_code=201)
def mark_as_read(user_id: str, book: Book):
    """Mark a book as read. Idempotent — safe to call multiple times."""
    conn = get_conn()
    try:
        conn.execute(
            '''INSERT INTO read_books
               (user_id, book_id, title, authors, published, cover_url, rating, is_favourite)
               VALUES (?, ?, ?, ?, ?, ?, ?, ?)
               ON CONFLICT(user_id, book_id) DO NOTHING''',
            (user_id, book.id, book.title, book.authors or "",
             book.date, book.poster, book.rating, int(book.isFavourite))
        )
        conn.commit()
    finally:
        conn.close()
    return {"status": "success"}


@app.patch("/watched/{user_id}/{book_id}")
def update_favourite(user_id: str, book_id: str, is_fav: bool):
    """Toggle favourite status of a read book."""
    conn = get_conn()
    result = conn.execute(
        "UPDATE read_books SET is_favourite = ? WHERE user_id = ? AND book_id = ?",
        (int(is_fav), user_id, book_id)
    )
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        raise HTTPException(status_code=404, detail="Book not found in read list")
    return {"status": "updated", "is_favourite": is_fav}


@app.delete("/watched/{user_id}/{book_id}", status_code=200)
def remove_from_read(user_id: str, book_id: str):
    """Remove a book from the read list."""
    conn = get_conn()
    result = conn.execute(
        "DELETE FROM read_books WHERE user_id = ? AND book_id = ?",
        (user_id, book_id)
    )
    conn.commit()
    conn.close()
    if result.rowcount == 0:
        raise HTTPException(status_code=404, detail="Book not found")
    return {"status": "deleted"}


@app.get("/favourites/{user_id}", response_model=List[Book])
def get_favourites(user_id: str):
    """Return only favourite books (shortcut for FavoritesActivity)."""
    conn = get_conn()
    rows = conn.execute(
        "SELECT book_id, title, authors, published, cover_url, rating, is_favourite "
        "FROM read_books WHERE user_id = ? AND is_favourite = 1 ORDER BY added_at DESC",
        (user_id,)
    ).fetchall()
    conn.close()
    return [
        Book(
            id=r["book_id"], title=r["title"], authors=r["authors"],
            date=r["published"], poster=r["cover_url"],
            rating=r["rating"], isFavourite=True,
        )
        for r in rows
    ]


# ── Profile endpoints ────────────────────────────────────────────────────────

@app.get("/profile/{user_id}", response_model=UserProfile)
def get_profile(user_id: str):
    conn = get_conn()
    row = conn.execute(
        "SELECT name, email FROM profiles WHERE user_id = ?", (user_id,)
    ).fetchone()
    conn.close()
    if not row:
        raise HTTPException(status_code=404, detail="Profile not found")
    return UserProfile(name=row["name"], email=row["email"])


@app.post("/profile/{user_id}")
def save_profile(user_id: str, profile: UserProfile):
    conn = get_conn()
    conn.execute(
        "INSERT OR REPLACE INTO profiles (user_id, name, email) VALUES (?, ?, ?)",
        (user_id, profile.name, profile.email)
    )
    conn.commit()
    conn.close()
    return {"status": "success"}


# ── Stats endpoint ───────────────────────────────────────────────────────────

@app.get("/stats/{user_id}")
def get_stats(user_id: str):
    """Summary stats for the profile screen."""
    conn = get_conn()
    total = conn.execute(
        "SELECT COUNT(*) FROM read_books WHERE user_id = ?", (user_id,)
    ).fetchone()[0]
    favourites = conn.execute(
        "SELECT COUNT(*) FROM read_books WHERE user_id = ? AND is_favourite = 1", (user_id,)
    ).fetchone()[0]
    conn.close()
    return {"books_read": total, "favourites": favourites}
