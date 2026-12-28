package com.locadora.app;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.provider.Settings;
import android.util.Base64;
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
import android.webkit.WebChromeClient;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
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
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.List;

public class MainActivity extends Activity {
    static final String VERSAO_URL =
        "https://raw.githubusercontent.com/ominiraatelie-cpu/Locadora/main/versao.json";
    private WebView web;
    private FrameLayout raiz;
    private View telaCheia;
    private WebChromeClient.CustomViewCallback telaCheiaCallback;
    private Toast toastAtual;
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
        web.setBackgroundColor(0xFF0D0D0F);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        // Trailer incorporado: tocar sem exigir outro toque e permitir
        // tela cheia do player dentro do app.
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback cb) {
                if (telaCheia != null) { cb.onCustomViewHidden(); return; }
                telaCheia = view; telaCheiaCallback = cb;
                web.setVisibility(View.GONE);
                raiz.addView(view, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            }
            @Override public void onHideCustomView() { sairTelaCheia(); }
        });
        web.addJavascriptInterface(new Bridge(), "LocadoraNative");
        raiz = new FrameLayout(this);
        raiz.setBackgroundColor(0xFF0D0D0F);
        raiz.addView(web, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(raiz);
        web.loadUrl("file:///android_asset/index.html");
        // Reagenda avisos de episódios já conhecidos
        Notifier.reagendar(this);
    }

    private void sairTelaCheia() {
        if (telaCheia == null) return;
        raiz.removeView(telaCheia);
        telaCheia = null;
        web.setVisibility(View.VISIBLE);
        if (telaCheiaCallback != null) {
            telaCheiaCallback.onCustomViewHidden();
            telaCheiaCallback = null;
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (web != null) web.onPause(); // pausa trailer ao sair do app
    }

    @Override protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override public void onBackPressed() {
        if (telaCheia != null) { sairTelaCheia(); return; }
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
        @JavascriptInterface public String getProgresso() {
            return prefs.getString("progresso", "{}");
        }
        @JavascriptInterface public void setProgresso(String json) {
            prefs.edit().putString("progresso", json).apply();
        }
        @JavascriptInterface public String getEstados() {
            return prefs.getString("estados", "{}");
        }
        @JavascriptInterface public void setEstados(String json) {
            prefs.edit().putString("estados", json).apply();
        }
        @JavascriptInterface public String getFonte() {
            return prefs.getString("tamanho_letra", "normal");
        }
        @JavascriptInterface public void setFonte(String valor) {
            if ("pequena".equals(valor) || "normal".equals(valor) || "grande".equals(valor))
                prefs.edit().putString("tamanho_letra", valor).apply();
        }
        @JavascriptInterface public String versaoApp() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) { return "1.0.0"; }
        }
        @JavascriptInterface public void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (toastAtual != null) toastAtual.cancel();
                    toastAtual = Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT);
                    toastAtual.show();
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
        /** Botão Atualizar (⚙️): consulta versao.json no GitHub; se houver
         *  versão nova, baixa o APK publicado como texto base64
         *  (atualizacoes/locadora-<versao>.apk.b64), confere tamanho e
         *  SHA-256 e instala por cima via PackageInstaller, preservando
         *  os dados. Sem versão nova, diz que já está atualizado. */
        @JavascriptInterface public void verificarAtualizacao() {
            new Thread(new Runnable() { @Override public void run() {
                try {
                    JSONObject v = new JSONObject(
                        baixarTexto(VERSAO_URL + "?t=" + System.currentTimeMillis()));
                    int codigoNovo = v.optInt("codigo_versao", 0);
                    int codigoAtual = getPackageManager()
                        .getPackageInfo(getPackageName(), 0).versionCode;
                    String versaoNova = v.optString("versao", "");
                    if (codigoNovo <= codigoAtual) {
                        resultadoAtualizacao("atualizado",
                            "Você já está na versão mais nova da Locadora"
                            + (versaoNova.isEmpty() ? "" : " (" + versaoNova + ")")
                            + ". Catálogo recarregado ✨");
                        return;
                    }
                    String b64Url = v.optString("apk_b64_url", "");
                    String apkUrl = v.optString("apk_url", "");
                    if ((b64Url.isEmpty() || "null".equals(b64Url))
                            && (apkUrl.isEmpty() || "null".equals(apkUrl))) {
                        resultadoAtualizacao("erro",
                            "Tem versão nova (" + versaoNova + "), mas ela ainda não foi "
                            + "publicada pra baixar. Tente de novo mais tarde.");
                        return;
                    }
                    // Android 8+: instalar pela Locadora precisa de permissão própria
                    if (!getPackageManager().canRequestPackageInstalls()) {
                        resultadoAtualizacao("permissao",
                            "Pra atualizar sozinha, a Locadora precisa da sua permissão: "
                            + "na tela que abriu, ligue “Permitir desta fonte” e depois "
                            + "toque em Atualizar de novo.");
                        runOnUiThread(new Runnable() { @Override public void run() {
                            try {
                                startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName())));
                            } catch (Exception e) {
                                toast("Abra Ajustes → Apps → Locadora → Instalar apps "
                                    + "desconhecidos e permita.");
                            }
                        } });
                        return;
                    }
                    resultadoAtualizacao("baixando",
                        "Baixando a versão " + versaoNova + "…");
                    byte[] apkBytes;
                    if (!b64Url.isEmpty() && !"null".equals(b64Url)) {
                        String texto = baixarTexto(b64Url)
                            .replaceAll("\\s+", "");
                        apkBytes = Base64.decode(texto, Base64.DEFAULT);
                    } else {
                        File dir = new File(getCacheDir(), "updates");
                        if (!dir.exists()) dir.mkdirs();
                        File tmp = new File(dir, "locadora.apk");
                        baixarArquivo(apkUrl, tmp);
                        apkBytes = java.nio.file.Files.readAllBytes(tmp.toPath());
                    }
                    resultadoAtualizacao("conferindo", "Conferindo o arquivo baixado…");
                    long tamanhoEsperado = v.optLong("tamanho", 0);
                    String shaEsperado = v.optString("sha256", "").toLowerCase();
                    if ((tamanhoEsperado > 0 && apkBytes.length != tamanhoEsperado)
                            || (!shaEsperado.isEmpty()
                                && !sha256Hex(apkBytes).equals(shaEsperado))) {
                        resultadoAtualizacao("erro",
                            "O arquivo da atualização veio incompleto ou diferente do "
                            + "publicado, então não instalei nada. Confira a internet "
                            + "e toque em Atualizar de novo.");
                        return;
                    }
                    resultadoAtualizacao("instalando",
                        "Pronto pra instalar a versão " + versaoNova
                        + " — o Android vai pedir um toque em “Instalar”.");
                    instalarApk(apkBytes);
                } catch (Exception e) {
                    resultadoAtualizacao("erro",
                        "Não consegui verificar agora. Confira a internet e tente de novo.");
                }
            } }).start();
        }
        private void resultadoAtualizacao(String status, String msg) {
            js("window.onUpdateResult && onUpdateResult(" + JSONObject.quote(status)
               + "," + JSONObject.quote(msg) + ")");
        }
        /** Instala o APK por cima do app atual (mesma assinatura = dados
         *  preservados). O Android mostra a confirmação; o resultado cai
         *  no InstallReceiver. */
        private void instalarApk(byte[] apkBytes) throws Exception {
            PackageInstaller instalador = getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(getPackageName());
            params.setSize(apkBytes.length);
            int sessionId = instalador.createSession(params);
            PackageInstaller.Session sessao = instalador.openSession(sessionId);
            try {
                java.io.OutputStream out = sessao.openWrite("locadora.apk", 0, apkBytes.length);
                out.write(apkBytes);
                sessao.fsync(out);
                out.close();
                Intent retorno = new Intent(MainActivity.this, InstallReceiver.class);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT;
                if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
                PendingIntent pendente = PendingIntent.getBroadcast(
                    MainActivity.this, sessionId, retorno, flags);
                sessao.commit(pendente.getIntentSender());
            } finally {
                sessao.close();
            }
        }
        private String sha256Hex(byte[] dados) throws Exception {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(dados);
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        }
    }

    static String baixarTexto(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 "
                + "Mobile Safari/537.36 Locadora/1.4.0");
        c.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9");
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
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 "
                + "Mobile Safari/537.36 Locadora/1.4.0");
        c.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9");
        try (InputStream in = c.getInputStream();
             FileOutputStream out = new FileOutputStream(destino)) {
            byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
