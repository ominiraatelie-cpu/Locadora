# Como a Locadora se atualiza

O botão **Atualizar** fica na ⚙️ Configurações. Ele faz duas coisas:

1. **Catálogo** — recarrega `catalogo.json` deste repositório (o mesmo que o
   app lê ao abrir). Catálogo novo da semana aparece sem reinstalar nada.
2. **App** — consulta `versao.json`. Se `codigo_versao` for maior que o do
   app instalado, baixa o APK novo, confere e instala **por cima**,
   preservando “já assisti”, Minha lista, progresso de episódios e o tamanho
   da letra. O Android sempre pede um toque em “Instalar” pra confirmar;
   na primeira vez, também pede pra permitir que a Locadora instale apps
   (“Permitir desta fonte”).

## Por que o APK vai em base64

A integração do GitHub usada aqui só publica arquivos de texto e não tem
permissão pra criar workflow/Release. Então o APK assinado é publicado como
texto base64 em `atualizacoes/locadora-<versao>.apk.b64` e o app decodifica
no aparelho. Antes de instalar, o app confere o **tamanho** e o **SHA-256**
publicados em `versao.json`; se não bater, não instala nada e avisa.

## Publicar uma versão nova

1. Subir `versionCode`/`versionName` em `app/AndroidManifest.xml` e o padrão
   em `build.sh`; compilar com `./build.sh` (mesma keystore de sempre —
   ela nunca entra no repositório).
2. Gerar o base64: `base64 -w 76 dist/locadora-<versao>.apk > atualizacoes/locadora-<versao>.apk.b64`
3. Atualizar `versao.json`: `versao`, `codigo_versao`, `apk_b64_url`
   (raw.githubusercontent do arquivo novo), `sha256` e `tamanho` do APK.
   Manter `apk_url: null` (campo antigo, só compatibilidade).
4. Publicar código + `.b64` + `versao.json` no mesmo commit (ou o `.b64`
   antes do `versao.json`, nunca o contrário — senão o app tenta baixar um
   arquivo que ainda não existe).
5. Conferir baixando o `.b64` publicado, decodificando e comparando o
   SHA-256 com o APK local.

> A versão 1.2.0 foi a primeira com esse mecanismo: quem estava na 1.1.x
> instalou a 1.2.0 por cima uma última vez pelo arquivo; da 1.2.0 em diante,
> o Atualizar baixa e instala sozinho.
