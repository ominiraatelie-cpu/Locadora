// Smoke test 1.2.0: Já assisti bonito/separado, progresso, filtro, fonte.
// Uso: node tests/smoke-1.2.js
const fs = require('fs'), path = require('path'), vm = require('vm');
const raiz = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(raiz, 'app/assets/index.html'), 'utf8');
new vm.Script(html.match(/<script>([\s\S]*)<\/script>/)[1]); // sintaxe de todo o JS

function norm(s){return (s||'').toString().normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();}
function esc(s){return (s||'').toString();}
function grad(){return '#000';}
// extrai helpers puros do HTML
const trecho = html.match(/var ACENTOS=[\s\S]*?function acharTitulo/)[0]
  .replace(/function acharTitulo$/, '');
eval(trecho);
eval(html.match(/function limitesSerie\(duracao,porTemporada\)\{[\s\S]*?\n\}/)[0]);

const esperado = {
  'tipo irmas':'Tipo Irmãs','ghosts':'Ghosts','ferias frustradas':'Férias Frustradas',
  'os originais':'Os Originais','diarios de um vampiro':'Diários de um Vampiro',
  'loki':'Loki','amarracao do amor':'Amarração do Amor'};
for (const [k,v] of Object.entries(esperado))
  console.assert(tituloBonito(k) === v, 'nome bonito', k, tituloBonito(k));
console.assert(tituloBonito('o gerente da noite') === 'O Gerente da Noite', 'title case');
console.assert(!html.includes('TIPOS_CONHECIDOS'), 'sem mapa de títulos dela no código');

let lim = limitesSerie('2 temporadas • 12 episódios');
console.assert(lim.temporadas === 2 && lim.episodios === 12, 'limites', lim);
lim = limitesSerie('1 temporada · 191 capítulos · ~60 min/ep');
console.assert(lim.temporadas === 1 && lim.episodios === 191, 'capítulos', lim);
lim = limitesSerie('episódios de ~42 min');
console.assert(lim.temporadas === 0 && lim.episodios === 0, 'sem dado não inventa', lim);

// estruturas presentes
for (const marca of ['filtroTudo','filtroFilmes','filtroSeries','definirFiltro',
    'progressoHTML','marcarProgresso','Último assistido: T','grupoAssistidos',
    'fontePequena','fonteNormal','fonteGrande','definirFonte','desmarcarAssistido',
    'definirEstado','estadoDe','botoesEstadoHTML','nav-assistidos','Biblioteca',
    '📺 Assistindo','✅ Séries que já acabei','🎬 Filmes assistidos'])
  console.assert(html.includes(marca), 'faltando no HTML:', marca);
console.log('SMOKE 1.2 OK: nomes bonitos, tipos, limites de série, filtro/progresso/fonte presentes');
