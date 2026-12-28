// Trailer dentro do app (1.4.0): modal interno com player incorporado
// (youtube-nocookie), ID localizado por busca pública sem chave e
// conferido pelo título do resultado; sem ID confiável não inventa e
// oferece "Abrir no YouTube" como reserva. Fechar/voltar para o vídeo.
const fs=require('fs'), vm=require('vm');
const html=fs.readFileSync('app/assets/index.html','utf8');
const man=fs.readFileSync('app/AndroidManifest.xml','utf8');
const java=fs.readFileSync('app/java/com/locadora/app/MainActivity.java','utf8');
function ok(c,m){if(!c){console.error('FALHOU',m);process.exit(1)}console.log('ok',m)}

// --- estático ---
ok(parseInt((man.match(/versionCode="(\d+)"/)||[])[1],10)>=9,"versao 1.4.0/9 ou maior");
ok(html.includes('id="trailerModal"')&&html.includes('fecharTrailer()'),'modal de trailer no app');
ok(html.includes('youtube-nocookie.com/embed/'),'player incorporado youtube-nocookie');
ok(!/function assistirTrailer\([^)]*\)\{\s*var consulta[^}]*abrirUrl/.test(html),
   'assistirTrailer nao sai mais direto pro YouTube');
ok(html.includes('Abrir no YouTube (se não tocar aqui)'),'reserva Abrir no YouTube');
ok(/handleBack=function\(\)\{\s*if\(fecharTrailer\(\)\) return true;/.test(html),
   'voltar do Android fecha o trailer primeiro');
ok(java.includes('onShowCustomView')&&java.includes('setMediaPlaybackRequiresUserGesture(false)'),
   'WebView: tela cheia do player + autoplay');
ok(java.includes('web.onPause()'),'pausa ao sair do app');
ok(!/position:sticky/.test(html),'sem sticky (1.3.1)');
ok(!/function salvarResenha\(\)\{[^}]*recarregarFicha/.test(html),'resenha sem recarregarFicha (1.3.2)');

// --- funcional ---
const script=html.match(/<script>([\s\S]*)<\/script>/)[1];
const els={};
function el(id){
  if(!els[id]){
    const classes=new Set(id==='trailerModal'?['hidden']:[]);
    els[id]={id,innerHTML:'',textContent:'',value:'',style:{},
      classList:{toggle(c,f){f?classes.add(c):classes.delete(c)},
        add:c=>classes.add(c),remove:c=>classes.delete(c),
        contains:c=>classes.has(c)}};
  }
  return els[id];
}
const store={};
let respostaBusca='';
const abertas=[];
const sandbox={
  console, Promise, Date, JSON, Math, setTimeout,
  localStorage:{getItem:k=>store[k]??null,setItem:(k,v)=>{store[k]=String(v)}},
  document:{getElementById:el,querySelector:()=>null,
    body:{classList:{toggle(){}},style:{}}},
  fetch:url=>Promise.resolve({ok:true,text:()=>Promise.resolve(respostaBusca)}),
};
sandbox.window={addEventListener(){},scrollTo(){},scrollY:0,LocadoraNative:null,
  open:url=>abertas.push(url)};
sandbox.window.window=sandbox.window;
vm.createContext(sandbox);
vm.runInContext(script,sandbox);
const run=code=>vm.runInContext(code,sandbox);
const espera=()=>new Promise(r=>setTimeout(r,30));

// página de resultados simulada: outro filme, vídeo sem "trailer" e o certo
function resultado(id,titulo){
  return '{"videoRenderer":{"videoId":"'+id+'","thumbnail":{"thumbnails":[]},'
    +'"title":{"runs":[{"text":"'+titulo+'"}],"accessibility":{}}}}';
}
respostaBusca='<html><script>var ytInitialData={'
  +resultado('AAAAAAAAAAA','Outro Filme Qualquer | Trailer Oficial')
  +resultado('BBBBBBBBBBB','A Mulher Rei - bastidores da produção')
  +resultado('CCCCCCCCCCC','A Mulher Rei | Trailer Oficial Dublado')
  +'};</script></html>';

(async()=>{
  run(`assistirTrailer('A Mulher Rei','2022')`);
  ok(!el('trailerModal').classList.contains('hidden'),'modal abre dentro do app');
  ok(el('trailerAviso').textContent.includes('Procurando'),'aviso de procura');
  await espera();
  const palco=el('trailerPalco').innerHTML;
  ok(palco.includes('youtube-nocookie.com/embed/CCCCCCCCCCC'),
     'toca o trailer certo incorporado (nao o de outro filme)');
  ok(!palco.includes('AAAAAAAAAAA')&&!palco.includes('BBBBBBBBBBB'),
     'ignora trailer de outro titulo e video sem trailer');
  ok(JSON.parse(store.trailerIds)['a mulher rei']==='CCCCCCCCCCC','ID guardado no aparelho');

  // reserva: abrir no YouTube vai pro video certo
  run(`abrirTrailerNoYoutube()`);
  ok(abertas[0]==='https://www.youtube.com/watch?v=CCCCCCCCCCC','reserva abre o video no YouTube');

  // voltar do Android fecha e para o video
  ok(run(`window.handleBack()`)===true,'voltar fecha o trailer');
  ok(el('trailerModal').classList.contains('hidden'),'modal fechado');
  ok(el('trailerPalco').innerHTML==='','video parado ao fechar (iframe removido)');

  // sem resultado confiavel: nao inventa ID, oferece a busca como reserva
  respostaBusca='<html>sem resultados</html>';
  run(`assistirTrailer('Filme Inexistente XYZ','1999')`);
  await espera();
  ok(el('trailerPalco').innerHTML==='','sem ID confiavel: nenhum video inventado');
  ok(el('trailerAviso').textContent.includes('Abrir no YouTube'),'aviso honesto + reserva');
  run(`abrirTrailerNoYoutube()`);
  ok(abertas[1].startsWith('https://www.youtube.com/results?search_query='),
     'reserva sem ID abre a busca no YouTube');
  run(`fecharTrailer()`);

  // cache: segunda vez toca direto, sem procurar de novo
  respostaBusca='';
  run(`assistirTrailer('A Mulher Rei','2022')`);
  ok(el('trailerPalco').innerHTML.includes('embed/CCCCCCCCCCC'),'cache toca direto');
  run(`fecharTrailer()`);

  console.log('smoke 1.4 OK');
})().catch(e=>{console.error(e);process.exit(1)});
