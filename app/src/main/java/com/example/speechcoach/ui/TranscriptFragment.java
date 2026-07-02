package com.example.speechcoach.ui;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.speechcoach.R;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TranscriptFragment — shows the full speech transcript with
 * filler words highlighted in red/bold.
 */
public class TranscriptFragment extends Fragment {

    private static final String ARG_TRANSCRIPT = "transcript";

    public static TranscriptFragment newInstance(String transcript) {
        TranscriptFragment f = new TranscriptFragment();
        Bundle b = new Bundle();
        b.putString(ARG_TRANSCRIPT, transcript);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_transcript, container, false);

        TextView tv = root.findViewById(R.id.tvFullTranscript);
        Bundle args = getArguments();
        if (args != null) {
            String transcript = args.getString(ARG_TRANSCRIPT, "");
            tv.setText(highlightFillers(transcript));
        }
        return root;
    }

    private SpannableString highlightFillers(String text) {
        if (text == null || text.isEmpty()) return new SpannableString("No transcript available.");
        SpannableString s = new SpannableString(text);
        Pattern p = Pattern.compile("(?i)\\b(um|uh|like|basically|literally|actually|so|i mean)\\b");
        Matcher m = p.matcher(text);
        while (m.find()) {
            s.setSpan(new ForegroundColorSpan(Color.RED), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return s;
    }
}
