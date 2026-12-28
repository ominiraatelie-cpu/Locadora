// Ficha melhorada (esboço aprovado) + "Quero assistir" (1.4.1).
const fs=require('fs'), vm=require('vm');
const html=fs.readFileSync('app/assets/index.html','utf8');
const man=fs.readFileSync('app/AndroidManifest.xml','utf8');
function ok(c,m){if(!c){console.error('FALHOU',m);process.exit(1)}console.log('ok',m)}
ok(/versionCode="10"/.test(man)&&/versionName="1.4.1"/.test(man),'versao 1.4.1/10');
ok(!/Minha prateleira|minha prateleira|Minha lista/.test(html),'sem nome antigo na interface');
ok(html.includes('<h3>Quero assistir</h3>'),'prateleira Quero assistir no Inicio');
ok(!/class="big"/.test(html),'sem hero com titulo duplicado na ficha');
ok(/\.fichaPoster\{[^}]*aspect-ratio:2\/3/.test(html),'cartaz 2:3 sem corte');
ok(html.includes('<details class="resenhaBox"'),'resenha recolhivel');
ok(!/position:sticky/.test(html),'sem sticky (1.3.1)');
ok(!/function salvarResenha\(\)\{[^}]*recarregarFicha/.test(html),'resenha sem navegar (1.3.2)');
ok(html.includes('youtube-nocookie.com/embed/'),'trailer interno (1.4.0)');

const script=html.match(/<script>([\s\S]*)<\/script>/)[1];
const els={};
function el(id){return els[id]||(els[id]={id,innerHTML:'',textContent:'',value:'',
  style:{},open:false,classList:{toggle(){},add(){},remove(){},contains:()=>false}});}
const store={minhaLista:JSON.stringify([{titulo_pt:'Guardado Antigo',ano:2020,tipo:'filme'}])};
const sandbox={console,Promise,Date,JSON,Math,setTimeout,
  localStorage:{getItem:k=>store[k]??null,setItem:(k,v)=>{store[k]=String(v)}},
  document:{getElementById:el,querySelector:()=>null,
    body:{classList:{toggle(){}},style:{}}},
  fetch:()=>new Promise(()=>{})};
sandbox.window={addEventListener(){},scrollTo(){},scrollY:0,LocadoraNative:null,open(){}};
sandbox.window.window=sandbox.window;
vm.createContext(sandbox); vm.runInContext(script,sandbox);
const run=c=>vm.runInContext(c,sandbox);

run(`catalogo={gerado_em:'2026-12-28',duvidosos:[],episodios_novos:[],recomendacoes:[],
 titulos:[
  {id:'am',titulo_pt:'Amores Materialistas',titulo_original:'Materialists',tipo:'filme',ano:2025,
   duracao:'116 min',generos:['Romance','Drama'],sinopse:'Lucy...',poster_url:'http://x/p.jpg',
   streaming_br:{assinatura:['HBO Max'],aluguel_compra:['Prime Video'],checado_em:'2026-12-26'},
   fontes_reels:[{url:'http://insta/r',username:'precisamosassistir'}]},
  {id:'br',titulo_pt:'Bridgerton',tipo:'serie',ano:2020,duracao:'4 temporadas • 32 episódios',
   episodios_por_temporada:[8,8,8,8],generos:['Romance'],sinopse:'...',poster_url:'',
   streaming_br:{assinatura:['Netflix']}}]};
 renderTudo();`);
ok(el('prateleiras').innerHTML.includes('Quero assistir'),'shelf Quero assistir renderiza dados antigos');
ok(el('prateleiras').innerHTML.includes('Guardado Antigo'),'dados salvos preservados (mesma chave)');

run(`abrirDetalhe('am',false)`);
let ficha=el('scr-detalhe').innerHTML;
ok(ficha.includes('fichaPoster')&&ficha.includes('<h2>Amores Materialistas</h2>'),'ficha: cartaz + titulo ao lado');
ok(!ficha.includes('Isso é filme ou série?'),'tipo conhecido nao pergunta filme/serie');
ok(ficha.includes('ondeBox')&&ficha.includes('HBO Max')&&ficha.includes('Prime Video'),'onde assistir em caixa');
ok(ficha.includes('btn trailerBtn')&&ficha.includes('Assistir trailer'),'trailer em destaque');
ok(ficha.includes('class="acoes"')&&ficha.includes('Procurar na UNITV')&&ficha.includes('Abrir o Reel salvo'),'grade compacta de acoes');
ok(ficha.includes('+ Quero assistir'),'botao Quero assistir');
ok(ficha.includes('✓ Já assisti'),'botao Ja assisti compacto');
ok(ficha.includes('<details class="resenhaBox"'),'resenha recolhivel na ficha');
ok(ficha.includes('Não quero assistir'),'nao quero assistir discreto');

run(`toggleMinhaListaAtual()`);
ok(JSON.parse(store.minhaLista).some(t=>t.titulo_pt==='Amores Materialistas'),'Quero assistir guarda titulo do catalogo');
ok(el('scr-detalhe').innerHTML.includes('Quero assistir ✓'),'botao mostra guardado');
run(`toggleMinhaListaAtual()`);
ok(!JSON.parse(store.minhaLista).some(t=>t.titulo_pt==='Amores Materialistas'),'Quero assistir tira de novo');

run(`abrirDetalhe('br',false)`);
ficha=el('scr-detalhe').innerHTML;
ok(ficha.includes('📺 Assistindo')&&ficha.includes('✅ Já acabei'),'serie: estados compactos');
ok(ficha.includes('Último episódio assistido'),'serie: progresso de episodio');
ok(!ficha.includes('Isso é filme ou série?'),'serie conhecida nao pergunta tipo');

run(`atualObjeto={titulo_pt:'Misterio',tipo:'',ano:'',generos:[],sinopse:'',poster_url:''};
     atualId=null; abrirObjetoAtual(false)`);
ficha=el('scr-detalhe').innerHTML;
ok(ficha.includes('Isso é filme ou série?'),'tipo desconhecido pergunta filme/serie');
console.log('smoke-1.4.1 OK');
