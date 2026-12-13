package tv.atlas.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

final class UpdatesPanel {
    private static final long CHECK_INTERVAL = 60 * 60 * 1000L;
    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView updatesTab;
    private final TextView notificationsTab;
    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (SystemClock.elapsedRealtime() >= nextCheck) check();
            handler.postDelayed(this, CHECK_INTERVAL);
        }
    };

    private long nextCheck;
    private boolean busy;
    private boolean active;
    private AtlasUpdates.Release available;
    private AtlasUpdates.Release pendingInstall;
    private Uri downloaded;
    private String status = "Pronto para verificar versões.";
    private Dialog dialog;
    private TextView detail;
    private TextView primary;
    private TextView secondary;
    private boolean notifications;

    UpdatesPanel(Activity activity, LinearLayout toolbar) {
        this.activity = activity;
        updatesTab = toolbarButton(toolbar, "Atualizações", () -> show(false));
        notificationsTab = toolbarButton(toolbar, "Notificações", () -> show(true));
    }

    void resume() {
        active = true;
        handler.removeCallbacks(poll);
        if (pendingInstall != null) {
            AtlasUpdates.Release release = pendingInstall;
            pendingInstall = null;
            if (activity.getPackageManager().canRequestPackageInstalls()) download(release);
        }
        if (downloaded != null) launchInstaller();
        poll.run();
    }

    void pause() {
        active = false;
        handler.removeCallbacks(poll);
    }

    private void check() {
        if (busy) return;
        busy = true;
        status = "Verificando releases do Atlas…";
        render();
        new Thread(() -> {
            try {
                AtlasUpdates.Release release = AtlasUpdates.check(activity.getApplicationContext());
                handler.post(() -> {
                    available = release;
                    nextCheck = SystemClock.elapsedRealtime() + CHECK_INTERVAL;
                    finish(release == null ? "O Atlas está atualizado." : "Versão " + release.name + " disponível.");
                });
            } catch (Exception error) {
                Log.w("AtlasUpdates", "Falha na consulta", error);
                handler.post(() -> finish("Falha ao verificar. Confira a conexão e tente novamente."));
            }
        }, "atlas-update-check").start();
    }

    private void install() {
        if (available == null || busy) return;
        if (activity.getPackageManager().canRequestPackageInstalls()) {
            download(available);
            return;
        }
        try {
            pendingInstall = available;
            status = "Autorize o Atlas a instalar apps nas configurações da TV.";
            render();
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName())));
        } catch (Exception error) {
            pendingInstall = null;
            finish("A configuração de instalação está indisponível nesta TV.");
        }
    }

    private void download(AtlasUpdates.Release release) {
        if (busy) return;
        busy = true;
        status = "Baixando e verificando o APK…";
        render();
        new Thread(() -> {
            try {
                Uri uri = AtlasUpdates.download(activity.getApplicationContext(), release);
                handler.post(() -> {
                    downloaded = uri;
                    finish("APK verificado. Confirme a instalação no Android.");
                    if (active) launchInstaller();
                });
            } catch (Exception error) {
                Log.w("AtlasUpdates", "Falha no download ou validação", error);
                handler.post(() -> finish("Falha ao baixar ou validar o APK. Tente novamente."));
            }
        }, "atlas-update-download").start();
    }

    private void launchInstaller() {
        if (activity.isDestroyed() || activity.isFinishing()) return;
        Uri uri = downloaded;
        downloaded = null;
        try {
            Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE, uri);
            intent.setClipData(ClipData.newRawUri("Atlas", uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (Exception error) {
            finish("O instalador de pacotes está indisponível nesta TV.");
        }
    }

    private void finish(String message) {
        busy = false;
        status = message;
        render();
    }

    private void show(boolean showNotifications) {
        notifications = showNotifications;
        dialog = new Dialog(activity);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        int padding = AtlasStyle.dp(panel, 24);
        panel.setPadding(padding, padding, padding, padding);
        panel.setBackground(AtlasStyle.glassPanel(panel, 24));
        TextView title = AtlasStyle.text(panel, notifications ? "Notificações do Atlas" : "Atualizações do Atlas",
                24, AtlasStyle.WHITE, true);
        panel.addView(title);
        detail = AtlasStyle.text(panel, "", 17, AtlasStyle.WHITE, false);
        detail.setPadding(0, padding, 0, padding);
        detail.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(detail);
        primary = panelButton(panel, "", () -> {
            if (notifications) {
                dialog.dismiss();
                show(false);
            } else if (available != null) {
                install();
            } else {
                check();
            }
        });
        secondary = panelButton(panel, "Verificar novamente", this::check);
        TextView close = panelButton(panel, "Fechar", () -> dialog.dismiss());
        dialog.setContentView(panel);
        dialog.setOnDismissListener(closed -> {
            if (dialog == closed) detail = null;
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(AtlasStyle.dp(panel, 480), -2);
        }
        render();
        if (primary.getVisibility() == View.VISIBLE && !busy) primary.requestFocus();
        else close.requestFocus();
    }

    private void render() {
        if (activity.isDestroyed()) return;
        boolean hasUpdate = available != null;
        updatesTab.setText(hasUpdate ? "Atualizações ↑" : "Atualizações");
        notificationsTab.setText(hasUpdate ? "Notificações · 1" : "Notificações");
        if (detail == null) return;
        if (notifications) {
            detail.setText(hasUpdate ? "Nova versão do Atlas disponível\n" + available.name
                    : "Nenhuma notificação nova.");
        } else {
            detail.setText(status);
        }
        primary.setText(notifications ? "Abrir atualizações"
                : hasUpdate ? "Baixar e instalar" : "Verificar agora");
        primary.setVisibility(notifications && !hasUpdate ? View.GONE : View.VISIBLE);
        primary.setEnabled(!busy);
        secondary.setVisibility(!notifications && hasUpdate ? View.VISIBLE : View.GONE);
        secondary.setEnabled(!busy);
    }

    private TextView toolbarButton(LinearLayout parent, String label, Runnable action) {
        TextView button = AtlasStyle.centered(parent, label, 14, AtlasStyle.WHITE, true);
        button.setPadding(AtlasStyle.dp(button, 14), 0, AtlasStyle.dp(button, 14), 0);
        AtlasStyle.makeFocusable(button);
        button.setOnClickListener(ignored -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, AtlasStyle.dp(button, 44));
        params.rightMargin = AtlasStyle.dp(button, 8);
        parent.addView(button, params);
        return button;
    }

    private TextView panelButton(LinearLayout parent, String label, Runnable action) {
        TextView button = AtlasStyle.text(parent, label, 16, AtlasStyle.WHITE, true);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(AtlasStyle.dp(button, 14), 0, AtlasStyle.dp(button, 14), 0);
        AtlasStyle.makeFocusable(button);
        button.setOnClickListener(ignored -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, AtlasStyle.dp(button, 48));
        params.topMargin = AtlasStyle.dp(button, 6);
        parent.addView(button, params);
        return button;
    }
}
