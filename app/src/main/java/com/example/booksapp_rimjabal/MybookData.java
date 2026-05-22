package com.example.booksapp_rimjabal;

public class MybookData {
    private String movieId;   // Google Books uses string IDs
    private String movieName; // book title
    private String movieDate; // published date
    private String movieImage;// thumbnail URL
    private double rating;    // average rating (out of 5, we scale to 10)
    private String authors;   // extra field for book authors

    public MybookData(String movieId, String movieName, String movieDate, String movieImage, double rating) {
        this.movieId = movieId;
        this.movieName = movieName;
        this.movieDate = movieDate;
        this.movieImage = movieImage;
        this.rating = rating;
        this.authors = "";
    }

    // Convenience: numeric id for backward-compat (adapter uses getMovieId as int in some places)
    // We expose a String version and keep an int stub returning 0 for legacy code
    public int getMovieId() { return 0; }
    public String getBookId() { return movieId; }
    public String getMovieName() { return movieName; }
    public String getMovieDate() { return movieDate; }
    public String getMovieImage() { return movieImage; }
    public double getRating() { return rating; }
    public String getAuthors() { return authors; }
    public void setAuthors(String authors) { this.authors = authors; }
    public void setMovieId(String id) { this.movieId = id; }
}
