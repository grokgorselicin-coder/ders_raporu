package com.dersraporu.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import android.database.Cursor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

public class MainActivity extends Activity {
    static final String HOST = "appassets.androidplatform.net";
    static final int PICK = 41;
    WebView web;
    ValueCallback<Uri[]> fileCb;
    Uri cameraUri;
    Uri lastDoc;
    String pickMode = null;
    int pickMax = 3;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#1f4fd8"));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (!HOST.equals(u.getHost())) return null;
                String p = u.getPath();
                if (p == null || p.equals("/") || p.isEmpty()) p = "/index.html";
                try {
                    InputStream in = getAssets().open("www" + p);
                    String mime = p.endsWith(".html") ? "text/html" : p.endsWith(".png") ? "image/png" : p.endsWith(".js") ? "application/javascript" : p.endsWith(".json") ? "application/json" : p.endsWith(".css") ? "text/css" : "application/octet-stream";
                    return new WebResourceResponse(mime, "utf-8", in);
                } catch (Exception e) {
                    return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", null, null);
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                String mode = pickMode;
                pickMode = null;
                if ("gallery".equals(mode)) {
                    Intent g;
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        g = new Intent(MediaStore.ACTION_PICK_IMAGES);
                        if (pickMax > 1) g.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, pickMax);
                        g.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    } else {
                        g = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        g.setType("image/*");
                        if (pickMax > 1) g.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    try { cameraUri = null; startActivityForResult(g, PICK); return true; } catch (Exception e) { }
                }
                if ("camera".equals(mode)) {
                    try {
                        ContentValues cv = new ContentValues();
                        cv.put(MediaStore.Images.Media.DISPLAY_NAME, "ders_" + System.currentTimeMillis() + ".jpg");
                        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                        cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Ders Raporu");
                        cameraUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                        Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                        cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                        cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivityForResult(cam, PICK);
                        return true;
                    } catch (Exception e) {
                        if (cameraUri != null) { try { getContentResolver().delete(cameraUri, null, null); } catch (Exception e2) { } }
                        cameraUri = null;
                        Toast.makeText(MainActivity.this, "Kamera açılamadı", Toast.LENGTH_SHORT).show();
                    }
                }
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE)
                    pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                Intent chooser = Intent.createChooser(pick, "Fotoğraf seç");
                cameraUri = null;
                try {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Images.Media.DISPLAY_NAME, "ders_" + System.currentTimeMillis() + ".jpg");
                    cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                    cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Ders Raporu");
                    cameraUri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    if (cameraUri != null) {
                        Intent cam = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                        cam.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                        cam.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        if (cam.resolveActivity(getPackageManager()) != null)
                            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{cam});
                    }
                } catch (Exception e) { cameraUri = null; }
                try {
                    startActivityForResult(chooser, PICK);
                } catch (ActivityNotFoundException e) {
                    fileCb = null;
                    cb.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });
        setContentView(web);
        if (b != null) web.restoreState(b);
        else web.loadUrl("https://" + HOST + "/index.html");
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK || fileCb == null) return;
        Uri[] result = null;
        if (res == RESULT_OK) {
            ArrayList<Uri> list = new ArrayList<>();
            if (data != null && data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    list.add(data.getClipData().getItemAt(i).getUri());
            } else if (data != null && data.getData() != null) {
                list.add(data.getData());
            } else if (cameraUri != null) {
                list.add(cameraUri);
                cameraUri = null;
            }
            if (!list.isEmpty()) result = list.toArray(new Uri[0]);
        }
        if (cameraUri != null) {
            try { getContentResolver().delete(cameraUri, null, null); } catch (Exception e) { }
            cameraUri = null;
        }
        final ValueCallback<Uri[]> cb = fileCb;
        fileCb = null;
        if (result == null) { cb.onReceiveValue(null); return; }
        final Uri[] src = result;
        // Seçilen dosyaların izni yalnızca şu an geçerli olabilir: hemen uygulama önbelleğine kopyala.
        new Thread(new Runnable() { public void run() {
            final Uri[] out = new Uri[src.length];
            for (int i = 0; i < src.length; i++) out[i] = copyToCache(src[i], i);
            runOnUiThread(new Runnable() { public void run() { cb.onReceiveValue(out); } });
        }}).start();
    }

    Uri copyToCache(Uri u, int idx) {
        try {
            File root = new File(getCacheDir(), "picks");
            root.mkdirs();
            long now = System.currentTimeMillis();
            File[] old = root.listFiles();
            if (old != null) for (File d : old) {
                if (now - d.lastModified() > 3600L * 1000) {
                    File[] fs = d.listFiles();
                    if (fs != null) for (File f : fs) f.delete();
                    d.delete();
                }
            }
            String name = null;
            Cursor c = null;
            try {
                c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
                if (c != null && c.moveToFirst()) name = c.getString(0);
            } catch (Exception e) { } finally { if (c != null) c.close(); }
            if (name == null || name.isEmpty()) {
                String mt = getContentResolver().getType(u);
                String ext = "jpg";
                if (mt != null && mt.contains("/")) ext = mt.substring(mt.indexOf('/') + 1);
                name = "foto" + idx + "." + ext;
            }
            name = name.replaceAll("[^A-Za-z0-9._-]", "_");
            File dir = new File(root, now + "_" + idx);
            dir.mkdirs();
            File dst = new File(dir, name);
            InputStream in = getContentResolver().openInputStream(u);
            if (in == null) return u;
            try {
                FileOutputStream os = new FileOutputStream(dst);
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } finally { os.close(); }
            } finally { in.close(); }
            if (dst.length() == 0) return u;
            return Uri.fromFile(dst);
        } catch (Exception e) {
            return u;
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.__back&&window.__back())?'1':'0'", new ValueCallback<String>() {
            public void onReceiveValue(String v) { if (v == null || !v.contains("1")) finish(); }
        });
    }

    class Bridge {
        @JavascriptInterface
        public void setPickMode(String mode, int max) {
            pickMode = mode;
            pickMax = Math.max(1, Math.min(3, max));
        }

        @JavascriptInterface
        public String saveFile(String name, String b64) {
            try {
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                ContentResolver cr = getContentResolver();
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
                cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "err:insert";
                OutputStream os = cr.openOutputStream(uri);
                os.write(bytes);
                os.close();
                lastDoc = uri;
                return "ok";
            } catch (Exception e) {
                return "err:" + e.getMessage();
            }
        }

        @JavascriptInterface
        public void openLast() {
            runOnUiThread(new Runnable() { public void run() {
                if (lastDoc == null) return;
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(lastDoc, "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(i); } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "Word dosyasını açacak uygulama yok", Toast.LENGTH_LONG).show();
                }
            }});
        }

        @JavascriptInterface
        public void shareLast() {
            runOnUiThread(new Runnable() { public void run() {
                if (lastDoc == null) return;
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
                i.putExtra(Intent.EXTRA_STREAM, lastDoc);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(Intent.createChooser(i, "Raporu paylaş")); } catch (Exception e) { }
            }});
        }
    }
}
