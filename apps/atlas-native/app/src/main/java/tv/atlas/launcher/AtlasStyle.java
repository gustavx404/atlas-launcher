package tv.atlas.launcher;

import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.BitmapShader;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class AtlasStyle {
    static final int WHITE = Color.rgb(244, 247, 250);
    static final int MUTED = Color.rgb(199, 211, 228);
    static final int CYAN = Color.rgb(121, 215, 208);
    static final int LAVENDER = Color.rgb(178, 189, 246);

    private AtlasStyle() {}

    static int dp(View view, float value) {
        return Math.round(value * view.getResources().getDisplayMetrics().density);
    }

    /** Lightweight frosted-glass surface; uses the existing shader backdrop and adds no bitmap blur. */
    static GradientDrawable glassPanel(View view, float radius) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0x36c6dcff, 0x44142240});
        shape.setCornerRadius(dp(view, radius));
        shape.setStroke(dp(view, 1), 0x40ffffff);
        return shape;
    }

    static GradientDrawable sheet(View owner) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xf22b405c, 0xf21a203b});
        shape.setCornerRadius(dp(owner, 28));
        shape.setStroke(dp(owner, 1), 0x50ffffff);
        return shape;
    }

    static GradientDrawable dockSurface(View owner) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0x66818a99);
        shape.setCornerRadius(dp(owner, 34));
        shape.setStroke(dp(owner, 1), 0x55ffffff);
        return shape;
    }

    static Bitmap iconBitmap(Drawable drawable, int sizePx) {
        if (drawable == null) return null;
        android.graphics.Rect originalBounds = new android.graphics.Rect(drawable.getBounds());
        drawable = drawable.mutate();
        Bitmap source = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(source);
        int intrinsicWidth = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : sizePx;
        int intrinsicHeight = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : sizePx;
        float artworkSize = sizePx * .94f;
        float scale = Math.min(artworkSize / intrinsicWidth, artworkSize / intrinsicHeight);
        int width = Math.round(intrinsicWidth * scale);
        int height = Math.round(intrinsicHeight * scale);
        int left = (sizePx - width) / 2;
        int top = (sizePx - height) / 2;
        drawable.setBounds(left, top, left + width, top + height);
        drawable.draw(canvas);
        Bitmap rounded = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas roundedCanvas = new Canvas(rounded);
        Paint mask = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        mask.setShader(new BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        RectF artwork = new RectF(left, top, left + width, top + height);
        float radius = Math.min(width, height) * .24f;
        roundedCanvas.drawRoundRect(artwork, radius, radius, mask);
        mask.setShader(null);
        source.recycle();
        drawable.setBounds(originalBounds);
        return rounded;
    }

    static TextView text(View owner, String value, float sizeSp, int color, boolean bold) {
        TextView text = new TextView(owner.getContext());
        text.setText(value);
        text.setTextColor(color);
        text.setTextSize(sizeSp);
        text.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        text.setIncludeFontPadding(false);
        return text;
    }

    static void makeFocusable(View view) {
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        StateListDrawable states = new StateListDrawable();
        states.setEnterFadeDuration(100);
        states.setExitFadeDuration(80);
        states.addState(new int[] {android.R.attr.state_pressed},
                highlight(view, 0xcf176978, 0xd528416e));
        states.addState(new int[] {android.R.attr.state_focused},
                highlight(view, 0x943885a1, 0x99354b87));
        states.addState(new int[] {}, glassPanel(view, 20));
        view.setBackground(states);
    }

    static Drawable appFocusRing(View view) {
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(0x2246a0c8);
        ring.setCornerRadius(dp(view, 23));
        ring.setStroke(dp(view, 2), 0xee91f3ea);
        return ring;
    }

    private static GradientDrawable highlight(View view, int start, int end) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {start, end});
        shape.setCornerRadius(dp(view, 20));
        shape.setStroke(dp(view, 2), 0xee91f3ea);
        return shape;
    }

    static TextView centered(View owner, String value, float sizeSp, int color, boolean bold) {
        TextView text = text(owner, value, sizeSp, color, bold);
        text.setGravity(Gravity.CENTER);
        return text;
    }

    static android.widget.ImageView glyph(View owner, int resource) {
        android.widget.ImageView image = new android.widget.ImageView(owner.getContext());
        image.setImageResource(resource);
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        image.setColorFilter(WHITE);
        image.setFocusable(false);
        return image;
    }
}
