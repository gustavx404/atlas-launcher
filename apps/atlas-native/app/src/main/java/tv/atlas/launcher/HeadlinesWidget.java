package tv.atlas.launcher;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class HeadlinesWidget extends LinearLayout {
    private final LinearLayout stories;
    private final TextView updated;
    private final TextView sources;

    HeadlinesWidget(Context context, Runnable refresh) {
        super(context);
        setOrientation(VERTICAL);
        setBackground(AtlasStyle.glassPanel(this, 28));
        int pad = AtlasStyle.dp(this, 20);
        setPadding(pad, pad, pad, pad);
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(AtlasStyle.text(this, "Radar", 25, AtlasStyle.WHITE, true),
                new LayoutParams(0, -2, 1));
        ImageView button = AtlasStyle.glyph(this, R.drawable.ic_atlas_refresh);
        int inset = AtlasStyle.dp(this, 10);
        button.setPadding(inset, inset, inset, inset);
        AtlasStyle.makeFocusable(button);
        button.setContentDescription("Atualizar manchetes");
        button.setOnClickListener(view -> refresh.run());
        int size = AtlasStyle.dp(this, 40);
        header.addView(button, new LayoutParams(size, size));
        addView(header);
        stories = new LinearLayout(context);
        stories.setOrientation(VERTICAL);
        addView(stories, new LayoutParams(-1, 0, 1));
        updated = AtlasStyle.text(this, "", 12, AtlasStyle.MUTED, false);
        sources = AtlasStyle.text(this, "", 12, AtlasStyle.MUTED, false);
        sources.setSingleLine();
        sources.setEllipsize(TextUtils.TruncateAt.END);
        sources.setGravity(Gravity.END);
        LinearLayout footer = new LinearLayout(context);
        footer.setPadding(0, inset, 0, 0);
        footer.addView(updated);
        footer.addView(sources, new LayoutParams(0, -2, 1));
        addView(footer);
    }

    void setHeadlines(List<Headline> headlines) {
        boolean restoreFocus = stories.hasFocus();
        stories.removeAllViews();
        if (headlines.isEmpty()) {
            stories.addView(AtlasStyle.centered(this, "Sem manchetes disponíveis", 17,
                    AtlasStyle.MUTED, false), new LayoutParams(-1, -1));
            return;
        }
        List<Headline> leads = new ArrayList<>();
        for (Headline item : headlines) {
            if (leads.isEmpty() || !leads.get(0).category.equals(item.category)) leads.add(item);
            if (leads.size() == 2) break;
        }
        if (leads.size() == 1 && headlines.size() > 1) leads.add(headlines.get(1));
        for (Headline item : leads) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(VERTICAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            int inset = AtlasStyle.dp(this, 14);
            row.setPadding(inset, 0, inset, 0);
            AtlasStyle.makeFocusable(row);
            boolean cyber = "Cyber".equals(item.category);
            String topic = cyber ? "Segurança digital" : "Cenário global";
            row.addView(AtlasStyle.text(this, topic + "  ·  " + item.source, 13,
                    cyber ? AtlasStyle.CYAN : AtlasStyle.LAVENDER, true));
            TextView title = AtlasStyle.text(this, item.title, 18, AtlasStyle.WHITE, true);
            title.setMaxLines(leads.size() == 1 ? 5 : 3);
            title.setEllipsize(TextUtils.TruncateAt.END);
            title.setPadding(0, AtlasStyle.dp(this, 6), 0, 0);
            row.addView(title);
            if (leads.size() == 1 && !item.summary.isEmpty()) {
                TextView summary = AtlasStyle.text(this, item.summary, 15, AtlasStyle.MUTED, false);
                summary.setMaxLines(4);
                summary.setEllipsize(TextUtils.TruncateAt.END);
                summary.setPadding(0, inset, 0, 0);
                row.addView(summary);
            }
            row.setOnClickListener(view -> HeadlineReaderDialog.show(getContext(), item));
            LayoutParams params = new LayoutParams(-1, 0, 1);
            params.topMargin = AtlasStyle.dp(this, 10);
            stories.addView(row, params);
        }
        if (restoreFocus) stories.getChildAt(0).requestFocus();
    }

    void setUpdated(String value) { updated.setText(value); }

    void setSources(AtlasPreferences preferences) {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < AtlasPreferences.SOURCE_IDS.length; i++) {
            if (preferences.sourceEnabled(AtlasPreferences.SOURCE_IDS[i])) labels.add(AtlasPreferences.SOURCE_NAMES[i]);
        }
        sources.setText(labels.isEmpty() ? "Fontes desativadas" : String.join(" · ", labels));
    }
}
