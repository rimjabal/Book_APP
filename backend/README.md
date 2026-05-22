# Book Explorer — FastAPI Backend

## Setup
```bash
cd backend
pip install -r requirements.txt
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

The server runs on http://localhost:8000  
From the Android Emulator use http://10.0.2.2:8000

## Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET    | /watched/{uid}            | All books the user has read |
| POST   | /watched/{uid}            | Mark a book as read |
| PATCH  | /watched/{uid}/{book_id}  | Toggle favourite (`?is_fav=true/false`) |
| DELETE | /watched/{uid}/{book_id}  | Remove from read list |
| GET    | /favourites/{uid}         | Favourite books only |
| GET    | /stats/{uid}              | { books_read, favourites } |
| GET    | /profile/{uid}            | Load profile |
| POST   | /profile/{uid}            | Save profile |

Interactive docs: http://localhost:8000/docs

## Database
SQLite — `books.db` is created automatically on first run.

## Data split: Firebase vs FastAPI

| Data | Where stored |
|------|-------------|
| User auth (email/password) | Firebase Authentication |
| User name | Firebase Firestore (`users/{uid}`) |
| Books read, favourites | **FastAPI + SQLite** |
| Read count, fav count | **FastAPI** (`/stats/`) |
| Profile sync (optional) | **FastAPI** `/profile/` |
