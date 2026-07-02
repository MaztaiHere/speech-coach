package com.example.speechcoach.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.speechcoach.R;

import java.util.ArrayList;
import java.util.List;

/**
 * StatsFragment — shows WPM, filler count, overall star rating,
 * and a ListView breaking down the 4 gesture categories.
 */
public class StatsFragment extends Fragment {

    private static final String ARG_WPM         = "wpm";
    private static final String ARG_FILLERS      = "fillers";
    private static final String ARG_RATING       = "rating";
    private static final String ARG_OPEN         = "open_hands";
    private static final String ARG_CLOSED       = "closed_hands";
    private static final String ARG_POINTING     = "pointing";
    private static final String ARG_HIDDEN       = "hidden_hands";

    private RatingBar ratingBar; // kept for async rating updates

    public static StatsFragment newInstance(float wpm, int fillers, float rating,
                                            int open, int closed, int pointing, int hidden) {
        StatsFragment f = new StatsFragment();
        Bundle b = new Bundle();
        b.putFloat(ARG_WPM, wpm);
        b.putInt(ARG_FILLERS, fillers);
        b.putFloat(ARG_RATING, rating);
        b.putInt(ARG_OPEN, open);
        b.putInt(ARG_CLOSED, closed);
        b.putInt(ARG_POINTING, pointing);
        b.putInt(ARG_HIDDEN, hidden);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_stats, container, false);

        Bundle args = getArguments();
        if (args == null) return root;

        float wpm     = args.getFloat(ARG_WPM);
        int   fillers = args.getInt(ARG_FILLERS);
        float rating  = args.getFloat(ARG_RATING);
        int   open    = args.getInt(ARG_OPEN);
        int   closed  = args.getInt(ARG_CLOSED);
        int   pointing = args.getInt(ARG_POINTING);
        int   hidden  = args.getInt(ARG_HIDDEN);

        ((TextView) root.findViewById(R.id.tvWpm)).setText(String.format("%.0f WPM", wpm));
        ((TextView) root.findViewById(R.id.tvFillers)).setText(fillers + " Fillers");
        ratingBar = root.findViewById(R.id.rbSessionRating);
        ratingBar.setRating(rating);

        // Gesture breakdown — ListView with 4 items
        List<String> gestureList = new ArrayList<>();
        gestureList.add("🤚  Open / Expressive Hands:   " + open + "x");
        gestureList.add("✊  Closed Fist (tense):        " + closed + "x");
        gestureList.add("☝️  Pointing:                   " + pointing + "x");
        gestureList.add("🙈  Hands Hidden / Behind back: " + hidden + "x");

        ListView lv = root.findViewById(R.id.lvGestures);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_list_item_1,
                gestureList
        );
        lv.setAdapter(adapter);

        // Fix non-scrollable ListView inside ScrollView height
        setListViewHeightBasedOnItems(lv);

        return root;
    }

    /**
     * Called from AnalysisActivity after the Gemini report arrives asynchronously
     * to update the rating displayed in the Overview tab.
     */
    public void setRating(float rating) {
        if (ratingBar != null) {
            ratingBar.setRating(rating);
        } else if (getArguments() != null) {
            // Fragment not yet attached — store in args so onCreateView picks it up
            getArguments().putFloat(ARG_RATING, rating);
        }
    }

    /** Makes a ListView not scrollable by expanding to full content height. */
    private void setListViewHeightBasedOnItems(ListView lv) {
        ArrayAdapter<?> adapter = (ArrayAdapter<?>) lv.getAdapter();
        if (adapter == null) return;
        int totalHeight = 0;
        for (int i = 0; i < adapter.getCount(); i++) {
            View item = adapter.getView(i, null, lv);
            item.measure(
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            totalHeight += item.getMeasuredHeight();
        }
        ViewGroup.LayoutParams params = lv.getLayoutParams();
        params.height = totalHeight + (lv.getDividerHeight() * (adapter.getCount() - 1));
        lv.setLayoutParams(params);
        lv.requestLayout();
    }
}
