package pl.radek874.forma;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;

/**
 * „Żelazna Forma” na Androida: okno WebView z apką zapisaną w APK (assets), więc działa bez internetu
 * i ma własną ikonę – nie miesza się z Budżetem domowym.
 *
 * Pliki apki są podawane pod adresem https://appassets.androidplatform.net/ (adres zarezerwowany
 * do tego celu), żeby czcionki i reszta działały jak na zwykłej stronie. Dane trzyma w pliku
 * w pamięci aplikacji (most JavaScript „AndroidStore”), który obejmuje też kopia zapasowa Androida.
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "AndroidStore");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!"https".equals(uri.getScheme()) || !HOST.equals(uri.getHost())) return null;
                String path = uri.getPath();
                if (path == null || path.isEmpty() || path.endsWith("/")) path = (path == null ? "/" : path) + "index.html";
                String mime = mimeOf(path);
                try {
                    InputStream in = getAssets().open(path.substring(1));
                    return new WebResourceResponse(mime, mime.startsWith("font/") || mime.startsWith("image/") ? null : "utf-8", in);
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<>(), new ByteArrayInputStream(new byte[0]));
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Apka nie ma linków na zewnątrz; wszystko poza nią po prostu blokujemy.
                return !HOST.equals(request.getUrl().getHost());
            }
        });

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl("https://" + HOST + "/index.html");
        }
    }

    private static String mimeOf(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".html")) return "text/html";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".webmanifest") || p.endsWith(".json")) return "application/json";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".woff2")) return "font/woff2";
        return "application/octet-stream";
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    protected void onPause() {
        // Zapisz od razu niezapisane zmiany, zanim system uśpi apkę.
        web.evaluateJavascript("window.onAndroidPause && window.onAndroidPause()", null);
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    public void onBackPressed() {
        // Najpierw zamknij otwarte okienko w apce, dopiero potem wyjdź.
        web.evaluateJavascript("window.onAndroidBack ? window.onAndroidBack() : false", result -> {
            if (!"true".equals(result)) finish();
        });
    }

    private class Bridge {
        private File fileFor(String key) {
            return new File(getFilesDir(), key.replaceAll("[^A-Za-z0-9_-]", "_") + ".json");
        }

        @JavascriptInterface
        public synchronized String get(String key) {
            File f = fileFor(key);
            if (!f.exists()) return null;
            try {
                return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return null;
            }
        }

        @JavascriptInterface
        public synchronized void set(String key, String value) {
            File f = fileFor(key);
            File tmp = new File(f.getPath() + ".tmp");
            try {
                Files.write(tmp.toPath(), value.getBytes(StandardCharsets.UTF_8));
                Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                tmp.delete();
            }
        }

        @JavascriptInterface
        public synchronized void remove(String key) {
            fileFor(key).delete();
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                v.vibrate(VibrationEffect.createOneShot(Math.max(1, ms), VibrationEffect.DEFAULT_AMPLITUDE));
            }
        }
    }
}
