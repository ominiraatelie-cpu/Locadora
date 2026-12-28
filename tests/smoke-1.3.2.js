// Regressão: salvar resenha NÃO pode abrir outro título.
// Causa do bug (1.3.1): abrirDetalhe não limpava atualObjeto; se Ghosts tinha
// sido aberto antes (Biblioteca/internet), recarregarFicha() reabria Ghosts
// ao salvar a resenha de outro título.
const fs=require('fs'), vm=require('vm');
const html=fs.readFileSync('app/assets/index.html','utf8');
const man=fs.readFileSync('app/AndroidManifest.xml','utf8');
function ok(c,m){if(!c){console.error('FALHOU',m);process.exit(1)}console.log('ok',m)}

// --- estático ---
ok(/atualId=id; atualEhRec=ehRec; atualObjeto=null;/.test(html),'abrirDetalhe limpa atualObjeto');
ok(/function salvarResenha\(\)\{[\s\S]*?atualizarResenhaBox\(\);\n\}/.test(html),'salvarResenha nao recarrega a ficha');
ok(!/function salvarResenha\(\)\{[^}]*recarregarFicha/.test(html),'salvarResenha sem recarregarFicha');
ok(!/function apagarResenha\(\)\{[^}]*recarregarFicha/.test(html),'apagarResenha sem recarregarFicha');
ok(parseInt((man.match(/versionCode="(\d+)"/)||[])[1],10)>=7,'versao 1.3.2/7 ou maior');
// 1.3.1 sem regressão
ok(!/position:sticky/.test(html),'sem sticky (1.3.1)');
ok(/\.top\{[^}]*background:#0d0d0f[^}]*position:fixed/.test(html),'cabecalho fixo opaco (1.3.1)');

// --- funcional: simula o fluxo da Suellen ---
const script=html.match(/<script>([\s\S]*)<\/script>/)[1];
const els={};
function el(id){return els[id]||(els[id]={id,innerHTML:'',textContent:'',value:'',
  style:{},classList:{toggle(){},add(){},remove(){},contains:()=>false}});}
const store={};
const sandbox={
  console, Promise, Date, JSON, Math,
  localStorage:{getItem:k=>store[k]??null,setItem:(k,v)=>{store[k]=String(v)}},
  document:{getElementById:el,querySelector:()=>null,
    body:{classList:{toggle(){}},style:{}}},
  fetch:()=>new Promise(()=>{}), // nunca resolve: sem rede no teste
};
sandbox.window={addEventListener(){},scrollTo(x,y){sandbox.window.scrollY=y},scrollY:0,
  LocadoraNative:null};
sandbox.window.window=sandbox.window;
vm.createContext(sandbox);
vm.runInContext(script,sandbox);

const run=code=>vm.runInContext(code,sandbox);
run(`catalogo={gerado_em:'2026-12-28',titulos:[],duvidosos:[],episodios_novos:[],
  recomendacoes:[{id:'mulher-rei',titulo_pt:'A Mulher Rei',tipo:'filme',ano:'2022',
    duracao:'135 min',generos:['Drama'],sinopse:'x',poster_url:'',
    streaming_br:{assinatura:['Netflix'],checado_em:'2026-12-28'}}]};`);
// 1) Ghosts aberto antes pela Biblioteca (objeto "grudado")
run(`atualObjeto={titulo_pt:'Ghosts',tipo:'serie',ano:'2021'}; abrirObjetoAtual(false);`);
ok(el('scr-detalhe').innerHTML.includes('Ghosts'),'ficha Ghosts aberta (antes)');
// 2) Abre A Mulher Rei pelo catálogo/recomendação
run(`abrirDetalhe('mulher-rei',true);`);
ok(el('scr-detalhe').innerHTML.includes('A Mulher Rei'),'ficha A Mulher Rei aberta');
ok(run('atualObjeto')===null,'atualObjeto limpo ao abrir pelo catalogo');
// 3) Escreve e salva a resenha
el('resenhaTexto').value='Perfeito';
const antes=el('scr-detalhe').innerHTML;
run(`salvarResenha();`);
ok(el('scr-detalhe').innerHTML===antes,'salvar resenha nao troca a ficha');
ok(!el('scr-detalhe').innerHTML.includes('>Ghosts<'),'Ghosts nao reabriu');
ok(JSON.parse(store.resenhas)['a mulher rei']==='Perfeito','resenha salva');
ok(el('resenhaInner').innerHTML.includes('Apagar resenha'),'botao apagar aparece na caixinha');
// 4) Apagar resenha também não navega
run(`apagarResenha();`);
ok(el('scr-detalhe').innerHTML===antes,'apagar resenha nao troca a ficha');
ok(!JSON.parse(store.resenhas)['a mulher rei'],'resenha apagada');
// 5) Estado/progresso recarregam a MESMA ficha
run(`definirEstado('A Mulher Rei','assistido');`);
ok(el('scr-detalhe').innerHTML.includes('A Mulher Rei'),'definirEstado mantem a ficha');
ok(!el('scr-detalhe').innerHTML.includes('>Ghosts<'),'definirEstado nao abre Ghosts');
run(`tirarTitulo('A Mulher Rei');`);
ok(el('scr-detalhe').innerHTML.includes('A Mulher Rei'),'tirarTitulo mantem a ficha');
console.log('smoke 1.3.2 OK');
