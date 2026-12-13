package tv.atlas.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;
import java.util.function.Consumer;

/** Uses installed apps' own artwork in a focus-driven Top Shelf and remote-friendly app dock. */
final class HomeDashboardWidget extends LinearLayout {
    private final FrameLayout feature;
    private final LinearLayout dock;
    private final ImageView banner;
    private final TextView title;
    private View firstApp;

    HomeDashboardWidget(Context context, List<AppCatalog.Entry> apps, List<String> pinOrder,
                        boolean reorganizing, Runnable openDrawer,
                        Consumer<AppCatalog.Entry> launchApp, Consumer<AppCatalog.Entry> appActions) {
        super(context);
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(false);

        feature = new FrameLayout(context);
        feature.setClipChildren(false);
        addView(feature, new LayoutParams(-1, 0, 1f));

        banner = new ImageView(context);
        banner.setScaleType(ImageView.ScaleType.CENTER_CROP);
        banner.setVisibility(View.GONE);
        feature.addView(banner, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout copy = new LinearLayout(context);
        copy.setOrientation(VERTICAL);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        copy.setPadding(AtlasStyle.dp(this, 20), AtlasStyle.dp(this, 24),
                AtlasStyle.dp(this, 20), AtlasStyle.dp(this, 24));
        FrameLayout.LayoutParams copyParams = new FrameLayout.LayoutParams(
                AtlasStyle.dp(this, 760), -2, Gravity.LEFT | Gravity.BOTTOM);
        copyParams.bottomMargin = AtlasStyle.dp(this, 24);
        feature.addView(copy, copyParams);

        title = AtlasStyle.text(this, "", 34, AtlasStyle.WHITE, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copy.addView(title);

        dock = new LinearLayout(context);
        dock.setGravity(Gravity.CENTER);
        dock.setClipChildren(false);
        dock.setClipToPadding(false);
        dock.setBackground(AtlasStyle.dockSurface(this));
        int dockWidth = AtlasStyle.dp(this, Math.min(780, 150 + pinOrder.size() * 124));
        LayoutParams dockParams = new LayoutParams(dockWidth, AtlasStyle.dp(this, 132));
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        dockParams.topMargin = AtlasStyle.dp(this, 12);
        addView(dock, dockParams);

        for (String packageName : pinOrder) {
            AppCatalog.Entry app = findApp(apps, packageName);
            if (app != null) addTile(dock, app, false, reorganizing, launchApp, appActions);
        }
        addTile(dock, null, true, false, app -> openDrawer.run(), null);

        AppCatalog.Entry initial = pinOrder.isEmpty() ? null : findApp(apps, pinOrder.get(0));
        showPreview(initial);
    }

    private AppCatalog.Entry findApp(List<AppCatalog.Entry> apps, String packageName) {
        for (AppCatalog.Entry app : apps) if (app.packageName.equals(packageName)) return app;
        return null;
    }

    private void addTile(LinearLayout dock, AppCatalog.Entry app, boolean library, boolean reorganizing,
                         Consumer<AppCatalog.Entry> launch, Consumer<AppCatalog.Entry> actions) {
        String packageName = app == null ? null : app.packageName;
        String label = library ? "Biblioteca" : app.label;
        LinearLayout tile = new LinearLayout(getContext());
        tile.setOrientation(VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(AtlasStyle.dp(this, 8), AtlasStyle.dp(this, 4),
                AtlasStyle.dp(this, 8), AtlasStyle.dp(this, 4));
        tile.setClipChildren(false);
        tile.setFocusable(true);
        tile.setFocusableInTouchMode(true);
        tile.setBackgroundColor(0x00000000);
        FrameLayout tileArtwork = new FrameLayout(getContext());
        tileArtwork.setClipChildren(false);
        tileArtwork.setClipToPadding(false);
        int focusInset = AtlasStyle.dp(this, 4);
        tileArtwork.setPadding(focusInset, focusInset, focusInset, focusInset);
        tile.setContentDescription(library ? "Abrir biblioteca de apps" :
                "Abrir " + label + ". Segure OK para organizar na tela inicial.");
        tile.setTag(packageName);
        tile.setOnClickListener(view -> {
            if (library) launch.accept(null);
            else launch.accept(app);
        });
        if (!library && actions != null) tile.setOnLongClickListener(view -> {
            actions.accept(app);
            return true;
        });
        tile.setOnFocusChangeListener((view, focused) -> {
            tileArtwork.setBackground(focused
                    ? AtlasStyle.appFocusRing(tileArtwork) : new ColorDrawable(0x00000000));
            if (focused) showPreview(library ? null : app);
        });
        int iconSize = AtlasStyle.dp(this, 100);
        tile.addView(tileArtwork, new LayoutParams(iconSize, iconSize));
        if (!library && app != null) {
            Bitmap bitmap = AtlasAppIcon.bitmap(getContext(), app, iconSize);
            tileArtwork.addView(AtlasAppIcon.create(this, app.packageName, label, bitmap, 94),
                    new FrameLayout.LayoutParams(-1, -1));
        } else {
            ImageView add = AtlasStyle.glyph(this, R.drawable.ic_atlas_add);
            add.setColorFilter(AtlasStyle.CYAN);
            int glyphSize = AtlasStyle.dp(this, 42);
            tileArtwork.addView(add, new FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER));
        }

        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(-2, -1);
        tileParams.leftMargin = AtlasStyle.dp(this, 7);
        tileParams.rightMargin = AtlasStyle.dp(this, 7);
        dock.addView(tile, tileParams);
        if (firstApp == null) firstApp = tile;
    }

    private void showPreview(AppCatalog.Entry app) {
        if (app == null) {
            title.setText("Biblioteca");
            banner.setImageDrawable(null);
            banner.setVisibility(View.GONE);
            return;
        }

        title.setText(app.label);
        Drawable artwork = AppCatalog.banner(getContext(), app);
        boolean sharpBanner = artwork != null && artwork.getIntrinsicWidth() >= 960
                && artwork.getIntrinsicHeight() >= 270
                && artwork.getIntrinsicWidth() / (float) artwork.getIntrinsicHeight() >= 2.2f;
        if (sharpBanner) {
            banner.setImageDrawable(artwork);
            banner.setVisibility(View.VISIBLE);
        } else {
            banner.setImageDrawable(null);
            banner.setVisibility(View.GONE);
        }
    }

    void focusFirst() {
        if (firstApp != null) firstApp.requestFocus();
    }

    boolean focusPackage(String packageName) {
        if (packageName == null) return false;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (!(child instanceof LinearLayout)) continue;
            LinearLayout dock = (LinearLayout) child;
            for (int j = 0; j < dock.getChildCount(); j++) {
                View tile = dock.getChildAt(j);
                if (packageName.equals(tile.getTag())) return tile.requestFocus();
            }
        }
        return false;
    }
}
