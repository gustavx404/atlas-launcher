package tv.atlas.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.UUID;

final class OptionalApps {
    private static final String[][] APPS = {
            {"com.tcl.bi", "Relatórios de uso da TCL"},
            {"com.tcl.waterfall.overseas", "Portal de vídeos da TCL"},
            {"com.tcl.gallery", "Galeria TCL"},
            {"com.google.android.youtube.tvmusic", "YouTube Music"},
            {"com.google.android.play.games", "Google Play Games"},
            {"com.google.android.videos", "Google TV / Filmes"},
            {"com.amazon.amazonvideo.livingroom", "Prime Video"}
    };

    private final Activity activity;
    private final Runnable changed;
    private String request;
    private long expires;
    private TextView status;

    OptionalApps(Activity activity, Runnable changed) {
        this.activity = activity;
        this.changed = changed;
    }

    String pending() {
        return SystemClock.elapsedRealtime() < expires ? request : null;
    }

    void cancel() {
        request = null;
    }

    private ApplicationInfo info(String id) {
        try {
            ApplicationInfo app = activity.getPackageManager().getApplicationInfo(id,
                    PackageManager.MATCH_DISABLED_COMPONENTS);
            return (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0 ? app : null;
        } catch (PackageManager.NameNotFoundException missing) {
            return null;
        }
    }

    void show() {
        Dialog dialog = new Dialog(activity);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = AtlasStyle.dp(panel, 24);
        panel.setPadding(pad, pad, pad, pad);
        panel.setBackground(AtlasStyle.sheet(panel));
        panel.addView(AtlasStyle.text(panel, "Apps opcionais", 24, AtlasStyle.WHITE, true));
        status = AtlasStyle.text(panel, "Requer o auxiliar Atlas no notebook conectado por ADB.",
                14, AtlasStyle.MUTED, false);
        status.setPadding(0, pad / 2, 0, pad / 2);
        status.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(status);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        for (String[] app : APPS) {
            ApplicationInfo current = info(app[0]);
            if (current == null) continue;
            TextView row = AtlasStyle.text(rows, label(app, current.enabled), 16, AtlasStyle.WHITE, true);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(pad, 0, pad, 0);
            AtlasStyle.makeFocusable(row);
            row.setOnClickListener(view -> confirm(app, row));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, AtlasStyle.dp(rows, 50));
            params.bottomMargin = AtlasStyle.dp(rows, 6);
            rows.addView(row, params);
        }
        if (rows.getChildCount() == 0) status.setText("Nenhum app opcional encontrado nesta TV.");
        dialog.setContentView(panel);
        dialog.setOnDismissListener(ignored -> cancel());
        dialog.show();
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        android.util.DisplayMetrics metrics = activity.getResources().getDisplayMetrics();
        dialog.getWindow().setLayout(Math.round(metrics.widthPixels * .7f), Math.round(metrics.heightPixels * .9f));
        if (rows.getChildCount() > 0) rows.getChildAt(0).requestFocus();
    }

    private String label(String[] app, boolean enabled) {
        return app[1] + (enabled ? "   ·   Desativar" : "   ·   Ativar");
    }

    private void confirm(String[] app, TextView row) {
        if (pending() != null) return;
        ApplicationInfo current = info(app[0]);
        if (current == null) return;
        boolean enable = !current.enabled;
        String action = enable ? "Ativar" : "Desativar";
        AlertDialog confirmation = new AlertDialog.Builder(activity)
                .setTitle(action + " " + app[1] + "?")
                .setMessage(app[0] + "\n" + (enable ? "O app poderá voltar a funcionar."
                        : "O app e seus serviços serão interrompidos. Os dados serão mantidos."))
                .setNegativeButton("Cancelar", null)
                .setPositiveButton(action, (ignored, which) -> {
                    String token = UUID.randomUUID().toString();
                    request = token + (enable ? " enable " : " disable-user ") + app[0];
                    expires = SystemClock.elapsedRealtime() + 12000;
                    status.setText("Aguardando confirmação da TV…");
                    Log.i("AtlasOptional", token);
                    check(app, row, enable, request);
                }).show();
        confirmation.getButton(AlertDialog.BUTTON_NEGATIVE).requestFocus();
    }

    private void check(String[] app, TextView row, boolean enable, String expected) {
        if (!expected.equals(request)) return;
        ApplicationInfo current = info(app[0]);
        if (current != null && current.enabled == enable) {
            cancel();
            row.setText(label(app, enable));
            status.setText(app[1] + (enable ? " foi ativado." : " foi desativado."));
            changed.run();
        } else if (pending() == null) {
            cancel();
            status.setText("Sem confirmação. Verifique o auxiliar e a conexão ADB do notebook.");
        } else {
            row.postDelayed(() -> check(app, row, enable, expected), 500);
        }
    }
}
