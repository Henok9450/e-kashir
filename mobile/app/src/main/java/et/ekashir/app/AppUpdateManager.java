package et.ekashir.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * Handles automatic update detection and background APK download from the
 * official RideLedger distribution page (https://rideledger-download.onrender.com),
 * with built-in support for Google Play Store distribution in the future.
 */
public class AppUpdateManager {

    public static final String VERSION_CHECK_URL = "https://rideledger-download.onrender.com/version.json";
    // Flip to true (or distribute via Google Play) to route updates to Play Store.
    public static final boolean FORCE_PLAY_STORE_CHANNEL = false;

    public static class UpdateInfo {
        public int versionCode;
        public String versionName;
        public String apkUrl;
        public String sha256;
        public boolean mandatory;
        public String notesEn;
        public String notesAm;
        public String notesOm;
        public boolean isPlayStore;
        public File downloadedApk;
    }

    public interface UpdateCallback {
        void onUpdateReady(UpdateInfo info);
    }

    public static boolean isPlayStoreChannel(Context context) {
        if (FORCE_PLAY_STORE_CHANNEL) return true;
        try {
            String installer = context.getPackageManager().getInstallerPackageName(context.getPackageName());
            return "com.android.vending".equals(installer);
        } catch (Exception ignored) {
            return false;
        }
    }

    public static int getCurrentVersionCode(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) pi.getLongVersionCode();
            }
            return pi.versionCode;
        } catch (Exception e) {
            return 1;
        }
    }

    public static void checkAndDownloadUpdate(final Context context, final UpdateCallback callback) {
        final Context appCtx = context.getApplicationContext();
        final Handler mainHandler = new Handler(Looper.getMainLooper());

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    int localCode = getCurrentVersionCode(appCtx);
                    String jsonStr = fetchString(VERSION_CHECK_URL);
                    if (TextUtils.isEmpty(jsonStr)) return;

                    JSONObject json = new JSONObject(jsonStr);
                    int remoteCode = json.optInt("versionCode", 0);
                    if (remoteCode <= localCode) {
                        return; // Already up to date
                    }

                    final UpdateInfo info = new UpdateInfo();
                    info.versionCode = remoteCode;
                    info.versionName = json.optString("versionName", "1.0");
                    info.apkUrl = json.optString("apkUrl", "https://rideledger-download.onrender.com/rideledger.apk");
                    info.sha256 = json.optString("sha256", "");
                    info.mandatory = json.optBoolean("mandatory", false);
                    info.notesEn = json.optString("releaseNotesEn", "");
                    info.notesAm = json.optString("releaseNotesAm", "");
                    info.notesOm = json.optString("releaseNotesOm", "");
                    info.isPlayStore = isPlayStoreChannel(appCtx);

                    if (info.isPlayStore) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (callback != null) callback.onUpdateReady(info);
                            }
                        });
                        return;
                    }

                    // Direct APK channel: download in background and verify SHA-256
                    File dir = new File(appCtx.getFilesDir(), "updates");
                    if (!dir.exists()) dir.mkdirs();
                    File outFile = new File(dir, "rideledger-update.apk");
                    File tmpFile = new File(dir, "rideledger-update.apk.tmp");

                    // Reuse already-downloaded verified APK if present
                    if (outFile.exists() && verifySha256(outFile, info.sha256)) {
                        info.downloadedApk = outFile;
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                if (callback != null) callback.onUpdateReady(info);
                            }
                        });
                        return;
                    }

                    if (!downloadFile(info.apkUrl, tmpFile)) {
                        if (tmpFile.exists()) tmpFile.delete();
                        return;
                    }

                    if (!TextUtils.isEmpty(info.sha256) && !verifySha256(tmpFile, info.sha256)) {
                        tmpFile.delete();
                        return;
                    }

                    if (outFile.exists()) outFile.delete();
                    if (!tmpFile.renameTo(outFile)) {
                        return;
                    }
                    info.downloadedApk = outFile;

                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (callback != null) callback.onUpdateReady(info);
                        }
                    });
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    public static boolean canInstallPackages(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return context.getPackageManager().canRequestPackageInstalls();
        }
        return true;
    }

    public static void openUnknownSourcesSettings(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + context.getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    public static void launchInstaller(Context context, UpdateInfo info) {
        if (info != null && info.isPlayStore) {
            try {
                Intent marketIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=" + context.getPackageName()));
                marketIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(marketIntent);
            } catch (Exception e) {
                Intent webIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + context.getPackageName()));
                webIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(webIntent);
            }
            return;
        }

        Uri apkUri = ApkUpdateProvider.getApkUri();
        Intent installIntent = new Intent(Intent.ACTION_VIEW);
        installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(installIntent);
    }

    private static String fetchString(String urlStr) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestMethod("GET");
            if (conn.getResponseCode() != 200) return null;
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean downloadFile(String urlStr, File destFile) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(true);
            if (conn.getResponseCode() != 200) return false;
            InputStream in = conn.getInputStream();
            FileOutputStream out = new FileOutputStream(destFile);
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            out.flush();
            out.close();
            in.close();
            return destFile.exists() && destFile.length() > 100000;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static boolean verifySha256(File file, String expectedHex) {
        if (TextUtils.isEmpty(expectedHex)) return true;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            FileInputStream fis = new FileInputStream(file);
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) != -1) {
                md.update(buf, 0, len);
            }
            fis.close();
            byte[] digest = md.digest();
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02X", b));
            }
            return expectedHex.trim().equalsIgnoreCase(hex.toString());
        } catch (Exception e) {
            return false;
        }
    }
}
