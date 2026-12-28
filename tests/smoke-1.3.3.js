// Regressão: filme e série misturados na Biblioteca.
// Causa (1.3.2): título fora do catálogo sem tipo conhecido caía no estado
// padrão "assistido" e o agrupamento mandava pra "Filmes assistidos";
// o enriquecimento só aceitava título exato (série com nome original em
// inglês não casava) e marcava "tentou" pra sempre.
const fs=require('fs'), vm=require('vm');
const html=fs.readFileSync('app/assets/index.html','utf8');
const man=fs.readFileSync('app/AndroidManifest.xml','utf8');
function ok(c,m){if(!c){console.error('FALHOU',m);process.exit(1)}console.log('ok',m)}

// --- estático ---
ok(parseInt((man.match(/versionCode="(\d+)"/)||[])[1],10)>=8,'versao 1.3.3/8 ou maior');
ok(!/position:sticky/.test(html),'sem sticky (1.3.1)');
ok(/\.top\{[^}]*background:#0d0d0f[^}]*position:fixed/.test(html),'cabecalho fixo opaco (1.3.1)');
ok(!/function salvarResenha\(\)\{[^}]*recarregarFicha/.test(html),'salvarResenha sem recarregarFicha (1.3.2)');
ok(/tentouV>=2/.test(html),'enriquecimento retenta falha antiga');
ok(/É filme/.test(html)&&/É série/.test(html),'botoes de correcao manual de tipo');

// --- funcional ---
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
  fetch:()=>new Promise(()=>{}), // sem rede: enriquecimento fica pendente
};
sandbox.window={addEventListener(){},scrollTo(x,y){sandbox.window.scrollY=y},scrollY:0,
  LocadoraNative:null};
sandbox.window.window=sandbox.window;
vm.createContext(sandbox);
vm.runInContext(script,sandbox);
const run=code=>vm.runInContext(code,sandbox);

run(`catalogo={gerado_em:'2026-12-28',duvidosos:[],episodios_novos:[],
  titulos:[
    {id:'amarracao',titulo_pt:'Amarração do Amor',tipo:'filme',ano:'2021',poster_url:''},
    {id:'bridgerton',titulo_pt:'Bridgerton',tipo:'serie',ano:'2020',poster_url:'',
     duracao:'4 temporadas • 32 episódios',episodios_por_temporada:[8,8,8,8]}],
  recomendacoes:[{id:'mulher-rei',titulo_pt:'A Mulher Rei',tipo:'filme',ano:'2022',
    duracao:'135 min',generos:['Drama'],sinopse:'x',poster_url:'',
    streaming_br:{assinatura:['Netflix'],checado_em:'2026-12-28'}}]};`);
// biblioteca dela: séries e filmes fora do catálogo + marcados do catálogo
store.assistidos=JSON.stringify(['os originais','diarios de um vampiro','ghosts','loki',
  'tipo irmas','ferias frustradas','amarracao do amor','bridgerton']);
store.estados=JSON.stringify({bridgerton:'assistindo'});
store.progresso=JSON.stringify({bridgerton:{t:4,e:8}});
store.metaBiblioteca=JSON.stringify({'os originais':{tentou:true}}); // falha antiga

run(`verAssistidos();`);
let bib=el('listaAssistidos').innerHTML;
ok(bib.includes('Assistindo (1)')&&bib.includes('Bridgerton'),'assistindo: Bridgerton');
ok(bib.includes('Filmes assistidos (1)'),'filmes: so o filme conhecido do catalogo');
ok(!bib.includes('Séries que já acabei'),'nenhuma serie classificada ainda');
ok(bib.includes('Outros — é filme ou série? (6)'),'desconhecidos em Outros, nao em Filmes');
const filmesSecao=bib.split('Filmes assistidos')[1].split('Outros')[0];
ok(!filmesSecao.includes('Os Originais')&&!filmesSecao.includes('Diários'),
  'series nao aparecem em Filmes assistidos');
ok(bib.includes('É série')&&bib.includes('É filme'),'botoes de correcao nas linhas desconhecidas');

// correção manual classifica e persiste
run(`definirTipoManual('Os Originais','serie');`);
run(`definirTipoManual('Diários de um Vampiro','serie');`);
run(`definirTipoManual('Ghosts','serie');`);
run(`definirTipoManual('Loki','serie');`);
run(`definirTipoManual('Tipo Irmãs','filme');`);
run(`definirTipoManual('Férias Frustradas','filme');`);
bib=el('listaAssistidos').innerHTML;
ok(bib.includes('Séries que já acabei (4)'),'series acabadas: 4');
ok(bib.includes('Filmes assistidos (3)'),'filmes assistidos: 3');
ok(!bib.includes('Outros'),'nada sobrando em Outros');
ok(JSON.parse(store.tiposManuais)['os originais']==='serie','tipo manual persistido no aparelho');
const acabeiSecao=bib.split('Séries que já acabei')[1].split('Filmes assistidos')[0];
ok(acabeiSecao.includes('Os Originais')&&acabeiSecao.includes('Diários de um Vampiro')
  &&acabeiSecao.includes('Ghosts')&&acabeiSecao.includes('Loki'),'series na secao certa');
const filmeSecao2=bib.split('Filmes assistidos')[1];
ok(filmeSecao2.includes('Tipo Irmãs')&&filmeSecao2.includes('Férias Frustradas')
  &&filmeSecao2.includes('Amarração do Amor'),'filmes na secao certa');

// estado incompatível é ajustado ao corrigir o tipo
store.estados=JSON.stringify({bridgerton:'assistindo',loki:'assistido'});
run(`definirTipoManual('Loki','serie');`);
ok(JSON.parse(store.estados).loki==='acabei','assistido vira acabei ao virar serie');

// escolherMeta: exato, frase em PT na sinopse, e sem casamento = null
ok(run(`escolherMeta([{titulo_pt:'The Originals',titulo_original:'The Originals',tipo:'serie',
  sinopse_idioma:'pt',sinopse:'The Originals (Os Originais, no Brasil) é uma série.'}],
  'os originais').tipo`)==='serie','frase PT na sinopse classifica a serie');
ok(run(`escolherMeta([{titulo_pt:'Ghosts',titulo_original:'Ghosts',tipo:'serie',
  sinopse_idioma:'en',sinopse:'x'}],'ghosts').tipo`)==='serie','titulo exato classifica');
ok(run(`escolherMeta([{titulo_pt:'Outra Coisa',titulo_original:'Outra Coisa',tipo:'filme',
  sinopse_idioma:'pt',sinopse:'Um filme qualquer.'}],'tipo irmas')`)===null,
  'sem casamento confiavel nao inventa tipo');

// ficha tem correção de tipo e continua no mesmo título ao corrigir
run(`abrirDetalhe('mulher-rei',true);`);
ok(!el('scr-detalhe').innerHTML.includes('Isso é filme ou série?'),'tipo conhecido nao pergunta na ficha (1.4.1)');
run(`definirTipoManual('A Mulher Rei','filme');`);
ok(el('scr-detalhe').innerHTML.includes('A Mulher Rei'),'corrigir tipo mantem a ficha');
el('resenhaTexto').value='Perfeito';
const antes=el('scr-detalhe').innerHTML;
run(`salvarResenha();`);
ok(el('scr-detalhe').innerHTML===antes,'salvar resenha nao troca a ficha (1.3.2)');

console.log('smoke 1.3.3 OK');
