package com.locadora.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;

public class MainActivity extends Activity {
    static final String VERSAO_URL =
        "https://raw.githubusercontent.com/ominiraatelie-cpu/Locadora/main/versao.json";
    private WebView web;
    private SharedPreferences prefs;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("locadora", MODE_PRIVATE);
        Notifier.criarCanal(this);
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "LocadoraNative");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        // Reagenda avisos de episódios já conhecidos
        Notifier.reagendar(this);
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("window.handleBack ? window.handleBack() : false",
            new android.webkit.ValueCallback<String>() {
                @Override public void onReceiveValue(String v) {
                    if (!"true".equals(v)) MainActivity.super.onBackPressed();
                }
            });
    }

    private void js(final String code) {
        runOnUiThread(new Runnable() {
            @Override public void run() { web.evaluateJavascript(code, null); }
        });
    }

    private String lerAsset(String nome) {
        try (InputStream in = getAssets().open(nome);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    private static String norm(String t) {
        return Normalizer.normalize(t == null ? "" : t, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    public class Bridge {
        @JavascriptInterface public String catalogoEmbutido() { return lerAsset("catalogo.json"); }
        @JavascriptInterface public String assistidosSemente() { return lerAsset("assistidos.json"); }
        @JavascriptInterface public String getMinhaLista() { return prefs.getString("minha_lista", "[]"); }
        @JavascriptInterface public void setMinhaLista(String json) {
            prefs.edit().putString("minha_lista", json).apply();
        }
        /** Busca uma URL pública (APIs sem chave: TVmaze, Wikipedia, iTunes)
         *  pelo lado Java — sem CORS e com User-Agent próprio. O resultado
         *  volta para window.onFetchResult(id, ok, texto). */
        @JavascriptInterface public void buscarUrl(final String url, final String id) {
            new Thread(new Runnable() { @Override public void run() {
                String texto = ""; boolean ok = false;
                try { texto = baixarTexto(url); ok = true; } catch (Exception e) { texto = ""; }
                js("window.onFetchResult && onFetchResult(" + JSONObject.quote(id)
                   + "," + ok + "," + JSONObject.quote(texto) + ")");
            } }).start();
        }
        @JavascriptInterface public String getAssistidos() { return prefs.getString("assistidos", ""); }
        @JavascriptInterface public void setAssistidos(String json) {
            prefs.edit().putString("assistidos", json).apply();
        }
        @JavascriptInterface public boolean notificacoesLigadas() {
            return prefs.getBoolean("notificacoes", true);
        }
        @JavascriptInterface public void setNotificacoes(boolean ligado) {
            prefs.edit().putBoolean("notificacoes", ligado).apply();
            if (ligado) Notifier.reagendar(MainActivity.this);
            else Notifier.cancelarTudo(MainActivity.this);
        }
        @JavascriptInterface public String versaoApp() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) { return "1.0.0"; }
        }
        @JavascriptInterface public void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                }
            });
        }
        @JavascriptInterface public void abrirUrl(String url) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) { toast("Não consegui abrir o link."); }
        }
        /** Abre a UNITV instalada (detectada pelo nome/pacotes conhecidos).
         *  Não afirma disponibilidade do título: só abre o app pra buscar.
         *  Se não achar, abre busca web pelo título + UNITV. */
        @JavascriptInterface public void procurarNaUnitv(String titulo) {
            String[] pacotes = {"com.unitv2024.unitv", "com.unitvandroidtv.unitv",
                "com.cz.Unitv", "com.global.unitviptv", "com.unitvboxtv24.unitv",
                "com.unitvplus.satt", "com.chinatech.unitv"};
            for (String p : pacotes) {
                Intent i = getPackageManager().getLaunchIntentForPackage(p);
                if (i != null) { startActivity(i); return; }
            }
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> apps = getPackageManager().queryIntentActivities(main, 0);
            for (ResolveInfo ri : apps) {
                String rotulo = norm(String.valueOf(ri.loadLabel(getPackageManager())));
                if (rotulo.contains("unitv")) {
                    Intent i = getPackageManager()
                        .getLaunchIntentForPackage(ri.activityInfo.packageName);
                    if (i != null) { startActivity(i); return; }
                }
            }
            try {
                String q = URLEncoder.encode(titulo + " UNITV", "UTF-8");
                abrirUrl("https://www.google.com/search?q=" + q);
            } catch (Exception e) { toast("Não achei a UNITV instalada."); }
        }
        /** Recebe JSON [{titulo, episodio, data:"AAAA-MM-DD"}] e agenda avisos às 10h. */
        @JavascriptInterface public void agendarEpisodios(String json) {
            prefs.edit().putString("episodios", json).apply();
            Notifier.reagendar(MainActivity.this);
        }
        /** Botão Atualizar (⚙️): consulta versao.json; se houver versão nova
         *  com apk_url, baixa e instala por cima preservando os dados. */
        @JavascriptInterface public void verificarAtualizacao() {
            new Thread(new Runnable() { @Override public void run() {
                try {
                    JSONObject v = new JSONObject(baixarTexto(VERSAO_URL));
                    int codigoNovo = v.optInt("codigo_versao", 0);
                    int codigoAtual = getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionCode;
                    String apkUrl = v.optString("apk_url", "");
                    if (codigoNovo <= codigoAtual || apkUrl.isEmpty() || "null".equals(apkUrl)) {
                        js("window.onUpdateResult && onUpdateResult('atualizado',"
                           + "'Você já está na versão mais nova da Locadora. Catálogo recarregado.')");
                        return;
                    }
                    js("window.onUpdateResult && onUpdateResult('baixando',"
                       + "'Baixando a versão nova…')");
                    File dir = new File(getCacheDir(), "updates");
                    if (!dir.exists()) dir.mkdirs();
                    File apk = new File(dir, "locadora.apk");
                    baixarArquivo(apkUrl, apk);
                    Uri uri = Uri.parse("content://com.locadora.app.fileprovider/updates/locadora.apk");
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(uri, "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                               | Intent.FLAG_ACTIVITY_NEW_TASK);
                    final Intent instalar = i;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                        try { startActivity(instalar); }
                        catch (Exception e) {
                            js("window.onUpdateResult && onUpdateResult('erro',"
                               + "'O Android não deixou abrir o instalador. "
                               + "Permita instalar apps desta fonte e tente de novo.')");
                        }
                        }
                    });
                } catch (Exception e) {
                    js("window.onUpdateResult && onUpdateResult('erro',"
                       + "'Não consegui verificar agora. Confira a internet e tente de novo.')");
                }
            } }).start();
        }
    }

    static String baixarTexto(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Locadora/1.1.0");
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(); String l;
            while ((l = r.readLine()) != null) sb.append(l);
            return sb.toString();
        }
    }

    static void baixarArquivo(String url, File destino) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "Locadora/1.1.0");
        try (InputStream in = c.getInputStream();
             FileOutputStream out = new FileOutputStream(destino)) {
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
