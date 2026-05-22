package com.example.booksapp_rimjabal;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import java.util.List;
import java.util.Locale;

public class ReadbookAdapter extends RecyclerView.Adapter<ReadbookAdapter.ViewHolder> {

    public interface OnFavoriteClickListener {
        // positionIndex — use this to look up the real string book ID in the activity
        void onFavoriteClick(int positionIndex, boolean isFavorite);
    }

    private final List<MybookData> books;
    private final List<Boolean>     favorites;
    private final Context           context;
    private final OnFavoriteClickListener listener;

    public ReadbookAdapter(List<MybookData> books, List<Boolean> favorites,
                           Context context, OnFavoriteClickListener listener) {
        this.books     = books;
        this.favorites = favorites;
        this.context   = context;
        this.listener  = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_watched_book, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MybookData book = books.get(position);
        boolean     isFav = favorites.get(position);

        holder.title.setText(book.getMovieName());
        // Show authors if available, else published date
        String sub = (book.getAuthors() != null && !book.getAuthors().isEmpty())
                ? book.getAuthors() : book.getMovieDate();
        holder.date.setText(sub);
        holder.rating.setText(String.format(Locale.getDefault(), "%.1f", book.getRating()));

        Glide.with(context)
                .load(book.getMovieImage())
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(holder.poster);

        holder.favIcon.setImageResource(isFav
                ? android.R.drawable.btn_star_big_on
                : android.R.drawable.btn_star_big_off);

        holder.favIcon.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            boolean newFav = !favorites.get(pos);
            favorites.set(pos, newFav);
            holder.favIcon.setImageResource(newFav
                    ? android.R.drawable.btn_star_big_on
                    : android.R.drawable.btn_star_big_off);
            listener.onFavoriteClick(pos, newFav);   // pass position, not int ID
        });
    }

    @Override
    public int getItemCount() { return books.size(); }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView poster, favIcon;
        TextView  title, date, rating;
        ViewHolder(@NonNull View v) {
            super(v);
            poster  = v.findViewById(R.id.imageview);
            title   = v.findViewById(R.id.textName);
            date    = v.findViewById(R.id.textdate);
            rating  = v.findViewById(R.id.textRating);
            favIcon = v.findViewById(R.id.favIcon);
        }
    }
}
