const fs=require('fs');const html=fs.readFileSync('app/assets/index.html','utf8');
const java=fs.readFileSync('app/java/com/locadora/app/MainActivity.java','utf8');
const man=fs.readFileSync('app/AndroidManifest.xml','utf8');
function ok(c,m){if(!c){console.error('FALHOU',m);process.exit(1)}console.log('ok',m)}
ok(!/position:sticky/.test(html),'sem sticky (causa do fantasma no scroll)');
ok(/\.top\{[^}]*background:#0d0d0f[^}]*position:fixed[^}]*z-index:50/.test(html),'cabecalho fixo opaco z50');
ok(/\.nav\{[^}]*position:fixed[^}]*background:#101013[^}]*z-index:50/.test(html),'menu fixo opaco z50');
ok(/padding-top:92px/.test(html)&&/ajustarTopo/.test(html),'espaco reservado p/ cabecalho');
ok(/padding-bottom:112px/.test(html),'espaco reservado p/ menu');
ok(/LENGTH_SHORT/.test(java)&&/toastAtual\.cancel/.test(java),'toast curto e cancelavel');
ok(parseInt((man.match(/versionCode="(\d+)"/)||[])[1],10)>=6,'versao 1.3.1/6 ou maior');
console.log('smoke 1.3.1 OK');
