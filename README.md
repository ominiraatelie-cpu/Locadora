# Locadora

App Android (APK) com os filmes e séries dos Reels salvos no Instagram da Suellen:
prateleiras por gênero, ficha com pôster/sinopse/onde assistir no Brasil, recomendações
("Pra você"), lista de duvidosos, botão "Procurar na UNITV", "já assisti" persistente,
avisos de episódios novos e atualização por cima do app instalado (⚙️ → Atualizar).

## Backend (este repositório)
- `catalogo.json` — catálogo que o app lê ao abrir; atualizado semanalmente com salvos novos.
  Inclui `episodios_novos` (datas dos próximos episódios) e `notificacoes`.
- `versao.json` — versão atual, consultada pelo botão Atualizar (⚙️).
- `atualizacoes/locadora-<versao>.apk.b64` — APK assinado em base64; o app baixa,
  confere tamanho/SHA-256 e instala por cima. Fluxo completo em `docs/atualizacao.md`.

## Código-fonte
- `app/` — AndroidManifest, Java (Activity + WebView, sem AndroidX), assets (HTML/CSS/JS
  da interface + catálogo embutido) e recursos. Ícones gerados por `tools-src/gerar-icones.py`.
- `build.sh` — compila sem Gradle: aapt2 + javac + d8 + zipalign + apksigner.
  Requer JDK 17 e Android SDK (platform 34, build-tools 34). A keystore de assinatura
  fica fora do repositório (localmente em `keystore/`, no CI via secrets
  `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`).
