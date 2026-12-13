package tv.atlas.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;

/** A compact two-column app board that shares the home screen with the news panel. */
final class HomeAppsWidget extends LinearLayout {
    private View firstApp;
    private final int tileHeight;
    private final int artworkSize;

    HomeAppsWidget(Context context, List<AppCatalog.Entry> apps, List<String> pinOrder, boolean reorganizing,
                   Runnable openDrawer,
                   Consumer<AppCatalog.Entry> launchApp, Consumer<AppCatalog.Entry> appActions) {
        super(context);
        int rows = (pinOrder.size() + 2) / 2;
        int available = Math.round(getResources().getDisplayMetrics().heightPixels * .735f);
        tileHeight = (available - AtlasStyle.dp(this, 60)) / rows - AtlasStyle.dp(this, 10);
        artworkSize = Math.min(96, Math.round(tileHeight / getResources().getDisplayMetrics().density * .54f));
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);

        TextView heading = AtlasStyle.text(this, reorganizing ? "Organizando apps" : "Meus apps",
                25, AtlasStyle.WHITE, true);
        LayoutParams headingParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        headingParams.bottomMargin = AtlasStyle.dp(this, 3);
        addView(heading, headingParams);
        TextView organizeHint = AtlasStyle.text(this,
                reorganizing ? "Setas movem · OK salva · Voltar cancela" : "Segure um app para organizar",
                13, reorganizing ? AtlasStyle.CYAN : AtlasStyle.MUTED, false);
        LayoutParams hintParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hintParams.bottomMargin = AtlasStyle.dp(this, 7);
        addView(organizeHint, hintParams);

        GridLayout grid = new GridLayout(context);
        grid.setColumnCount(2);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        grid.setClipChildren(false);
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        for (String packageName : pinOrder) {
            for (AppCatalog.Entry app : apps) {
                if (!app.packageName.equals(packageName)) continue;
                addTile(grid, app.packageName, app.label,
                        AtlasAppIcon.bitmap(context, app, AtlasStyle.dp(this, artworkSize)),
                        () -> launchApp.accept(app), () -> appActions.accept(app));
                break;
            }
        }
        addTile(grid, null, "Biblioteca", null, openDrawer, null);
    }

    private void addTile(GridLayout grid, String packageName, String label, Bitmap bitmap,
                         Runnable action, Runnable longAction) {
        LinearLayout tile = new LinearLayout(getContext());
        tile.setOrientation(VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(AtlasStyle.dp(this, 7), AtlasStyle.dp(this, 8),
                AtlasStyle.dp(this, 7), AtlasStyle.dp(this, 7));
        AtlasStyle.makeFocusable(tile);
        tile.setContentDescription(label.equals("Biblioteca") ? "Abrir biblioteca de apps" :
                "Abrir " + label + ". Segure para organizar na tela inicial.");
        tile.setTag(packageName);
        tile.setOnClickListener(view -> action.run());
        if (longAction != null) tile.setOnLongClickListener(view -> {
            longAction.run();
            return true;
        });
        if (firstApp == null) firstApp = tile;

        int iconSize = AtlasStyle.dp(this, artworkSize);
        tile.addView(AtlasAppIcon.create(this, packageName, label, bitmap, artworkSize),
                new LayoutParams(iconSize, iconSize));

        TextView name = AtlasStyle.text(this, label, 15, AtlasStyle.WHITE, true);
        name.setMaxLines(1);
        name.setGravity(Gravity.CENTER);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LayoutParams nameParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nameParams.topMargin = AtlasStyle.dp(this, 5);
        tile.addView(name, nameParams);

        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        params.width = 0;
        params.height = tileHeight;
        params.setMargins(AtlasStyle.dp(this, 5), AtlasStyle.dp(this, 5),
                AtlasStyle.dp(this, 5), AtlasStyle.dp(this, 5));
        grid.addView(tile, params);
    }

    void focusFirst() {
        if (firstApp != null) firstApp.requestFocus();
    }

    boolean focusPackage(String packageName) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof GridLayout)) continue;
            GridLayout grid = (GridLayout) child;
            for (int j = 0; j < grid.getChildCount(); j++) {
                View tile = grid.getChildAt(j);
                if (packageName.equals(tile.getTag())) return tile.requestFocus();
            }
        }
        return false;
    }
}
