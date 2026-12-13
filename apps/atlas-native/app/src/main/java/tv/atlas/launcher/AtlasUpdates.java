package tv.atlas.launcher;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;

final class AtlasUpdates {
    private static final String REPOSITORY = "gustavx404/atlas-launcher";
    private static final String APK = "atlas-native-android11-armv7.apk";
    private static final int MAX_APK_BYTES = 64 * 1024 * 1024;

    static final class Release {
        final long code;
        final String name;
        final String url;
        final String sha256;

        Release(long code, String name, String url, String sha256) {
            this.code = code;
            this.name = name;
            this.url = url;
            this.sha256 = sha256;
        }
    }

    static Release check(Context context) throws Exception {
        JSONObject release;
        HttpsURLConnection api = connect("https://api.github.com/repos/" + REPOSITORY + "/releases/latest");
        try {
            int status = api.getResponseCode();
            if (status == 404) return null;
            if (status != 200) throw new IOException("GitHub HTTP " + status);
            release = new JSONObject(readText(api, 1024 * 1024));
        } finally {
            api.disconnect();
        }

        String tag = release.getString("tag_name");
        if (!tag.matches("v[A-Za-z0-9._-]+")) throw new IOException("Tag inválida");
        String assetRoot = "https://github.com/" + REPOSITORY + "/releases/download/" + tag + "/";
        JSONArray assets = release.getJSONArray("assets");
        boolean hasMetadata = false;
        boolean hasApk = false;
        for (int i = 0; i < assets.length(); i++) {
            String url = assets.getJSONObject(i).optString("browser_download_url");
            hasMetadata |= url.equals(assetRoot + "atlas-update.json");
            hasApk |= url.equals(assetRoot + APK);
        }
        if (!hasMetadata || !hasApk) return null;

        HttpsURLConnection manifest = connect(assetRoot + "atlas-update.json");
        try {
            JSONObject metadata = new JSONObject(readText(manifest, 4096));
            long code = metadata.getLong("versionCode");
            if (code <= installed(context).getLongVersionCode()) return null;
            String digest = metadata.getString("sha256");
            if (!digest.matches("[0-9a-f]{64}")) throw new IOException("Checksum inválido");
            return new Release(code, tag, assetRoot + APK, digest);
        } finally {
            manifest.disconnect();
        }
    }

    static synchronized Uri download(Context context, Release release) throws Exception {
        File directory = new File(context.getCacheDir(), "atlas-updates");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cache indisponível");
        File apk = new File(directory, release.code + ".apk");
        File temporary = File.createTempFile("atlas-", ".apk", directory);
        HttpsURLConnection connection = connect(release.url);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[16384];
                int total = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    total += count;
                    if (total > MAX_APK_BYTES) throw new IOException("APK grande demais");
                    digest.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                }
            }
            StringBuilder actual = new StringBuilder();
            for (byte value : digest.digest()) {
                actual.append(Character.forDigit((value & 0xff) >>> 4, 16));
                actual.append(Character.forDigit(value & 15, 16));
            }
            PackageInfo current = installed(context);
            PackageInfo archive = context.getPackageManager().getPackageArchiveInfo(
                    temporary.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (!release.sha256.contentEquals(actual) || archive == null
                    || !context.getPackageName().equals(archive.packageName)
                    || archive.getLongVersionCode() != release.code
                    || release.code <= current.getLongVersionCode()
                    || !signers(current).equals(signers(archive))
                    || signers(archive).isEmpty()) {
                throw new IOException("APK incompatível ou inválido");
            }
            if (!temporary.renameTo(apk)) throw new IOException("Falha ao salvar APK");
            return Uri.parse("content://" + context.getPackageName() + ".updates/" + apk.getName());
        } finally {
            connection.disconnect();
            temporary.delete();
        }
    }

    private static PackageInfo installed(Context context) throws PackageManager.NameNotFoundException {
        return context.getPackageManager().getPackageInfo(
                context.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
    }

    private static Set<android.content.pm.Signature> signers(PackageInfo info) {
        Set<android.content.pm.Signature> signatures = new HashSet<>();
        if (info.signingInfo != null) {
            java.util.Collections.addAll(signatures, info.signingInfo.getApkContentsSigners());
        }
        return signatures;
    }

    private static HttpsURLConnection connect(String url) throws IOException {
        HttpsURLConnection connection = (HttpsURLConnection) new URL(url).openConnection();
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);
        connection.setRequestProperty("User-Agent", "Atlas-Android-TV");
        return connection;
    }

    private static String readText(HttpsURLConnection connection, int maxBytes) throws IOException {
        try (InputStream input = connection.getInputStream()) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > maxBytes) throw new IOException("Resposta grande demais");
                output.write(buffer, 0, count);
            }
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
