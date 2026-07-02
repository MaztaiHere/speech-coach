package com.example.speechcoach.ui;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RatingBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.speechcoach.R;
import com.example.speechcoach.data.SpeechSession;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SpeechAdapter extends RecyclerView.Adapter<SpeechAdapter.ViewHolder> {

    private List<SpeechSession> sessions;

    public SpeechAdapter(List<SpeechSession> sessions) {
        this.sessions = sessions;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Inflate the item layout (item_session.xml)
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_session, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SpeechSession session = sessions.get(position);

        // 1. Format and Set Date
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd • hh:mm a", Locale.getDefault());
        holder.tvDate.setText(sdf.format(new Date(session.timestamp)));

        // 2. Set Score (WPM)
        holder.tvScore.setText(String.format("%.0f WPM", session.wpm));

        // 3. Set Summary Text
        holder.tvSummary.setText("Fillers: " + session.fillerWords + " | Gestures: " + session.openHands);

        // 4. Set Rating (The stars on the card)
        holder.ratingBarSmall.setRating(session.rating);

        // 5. Handle Click -> Open Review
        holder.itemView.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), AnalysisActivity.class);

            // Pass Core Data
            intent.putExtra("WPM", session.wpm);
            intent.putExtra("FILLERS", session.fillerWords);
            intent.putExtra("TRANSCRIPT", session.transcript);

            // Pass Analysis Data (Report & Rating)
            intent.putExtra("AI_REPORT", session.aiReport);
            intent.putExtra("RATING", session.rating);

            // Pass Gesture Data
            intent.putExtra("OPEN_HANDS", session.openHands);
            intent.putExtra("CLOSED_HANDS", session.closedHands);
            intent.putExtra("POINTING", session.pointing);
            intent.putExtra("HIDDEN_HANDS", session.hiddenHands);

            // Set Review Mode Flag
            intent.putExtra("REVIEW_MODE", true);

            v.getContext().startActivity(intent);
        });
    }

    @Override
    public int getItemCount() {
        return sessions.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvDate, tvScore, tvSummary;
        RatingBar ratingBarSmall;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDate = itemView.findViewById(R.id.tvDate);
            tvScore = itemView.findViewById(R.id.tvScore);
            tvSummary = itemView.findViewById(R.id.tvSummary);
            ratingBarSmall = itemView.findViewById(R.id.ratingBarSmall);
        }
    }
}