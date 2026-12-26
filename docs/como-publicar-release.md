# Como publicar uma Release da Locadora

A integração do GitHub não tem permissão para criar arquivos em `.github/workflows/`
(403). Para ativar a compilação automática:

1. No repositório, crie o arquivo `.github/workflows/build.yml` com o conteúdo abaixo
   (pela interface web do GitHub: Add file → Create new file).
2. Em Settings → Secrets and variables → Actions, crie os secrets
   `KEYSTORE_BASE64` (keystore em base64) e `KEYSTORE_PASSWORD`.
3. Crie uma tag `v1.0.1` (ou a próxima versão) — o workflow compila o APK assinado
   e publica a Release com `locadora.apk`.
4. Atualize `versao.json` (`codigo_versao`, `versao`, `apk_url` apontando para
   `https://github.com/ominiraatelie-cpu/Locadora/releases/download/vX.Y.Z/locadora.apk`).

```yaml
name: Compilar e publicar APK da Locadora
on:
  push:
    tags: ['v*']
  workflow_dispatch:
permissions:
  contents: write
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'
      - name: Instalar plataforma e build-tools
        run: |
          yes | "$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" --licenses >/dev/null || true
          "$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" "platforms;android-34" "build-tools;34.0.0"
      - name: Restaurar keystore (secret)
        env:
          KEYSTORE_BASE64: ${{ secrets.KEYSTORE_BASE64 }}
        run: |
          mkdir -p keystore
          echo "$KEYSTORE_BASE64" | base64 -d > keystore/locadora.keystore
      - name: Compilar APK assinado
        env:
          KEYSTORE_PASSWORD: ${{ secrets.KEYSTORE_PASSWORD }}
          VERSION_NAME: ${{ github.ref_name }}
        run: |
          export VERSION_NAME="${VERSION_NAME#v}"
          ./build.sh
          cp "dist/locadora-${VERSION_NAME}.apk" dist/locadora.apk
      - name: Publicar Release com o APK
        uses: softprops/action-gh-release@v2
        with:
          files: dist/locadora.apk
          name: Locadora ${{ github.ref_name }}
```
