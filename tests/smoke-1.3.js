// Smoke test 1.3.0: layout novo, resenha, escondidos, trailer,
// inicial sem já assisti, limite de episódio por temporada.
// Uso: node tests/smoke-1.3.js
const fs = require('fs'), path = require('path'), vm = require('vm');
const raiz = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(raiz, 'app/assets/index.html'), 'utf8');
new vm.Script(html.match(/<script>([\s\S]*)<\/script>/)[1]);

function norm(s){return (s||'').toString().normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();}
eval(html.match(/function limitesSerie\(duracao,porTemporada\)\{[\s\S]*?\n\}/)[0]);
eval(html.match(/function maxEpisodio\(lim,temporada\)\{[\s\S]*?\n\}/)[0]);

// Bridgerton: máx E8 em qualquer temporada
let lim = limitesSerie('4 temporadas · 32 episódios · ~60 min/ep', [8,8,8,8]);
console.assert(lim.temporadas===4 && maxEpisodio(lim,4)===8 && maxEpisodio(lim,1)===8, 'Bridgerton E8', lim);
// sem dado por temporada: não inventa limite (total é soma)
lim = limitesSerie('2 temporadas • 12 episódios');
console.assert(maxEpisodio(lim,1)===0, 'sem dado não inventa', lim);
// temporada única: total limita
lim = limitesSerie('1 temporada · 191 capítulos');
console.assert(maxEpisodio(lim,1)===191, 'capítulos', lim);

// layout aprovado
for (const marca of ['>Locadora</div>','Seus filmes e séries dos salvos','heroHTML','continuarHTML',
    'Continuar assistindo','Novidades pra você','Ver ficha','--vinho:#7a1f2b','--gold:#f5b921',
    'aspect-ratio:2/3'])
  console.assert(html.includes(marca), 'layout faltando:', marca);
console.assert(!html.includes('LOCADORA</div>'), 'nome sem caixa alta');
console.assert(!html.includes('class="lights"'), 'sem pontinhos de marquise');

// resenha / escondidos / trailer / inicial
for (const marca of ['resenhaHTML','salvarResenha','apagarResenha','Minha resenha',
    'esconderTitulo','restaurarEscondido','estaEscondido','Não quero assistir',
    'listaEscondidos','assistirTrailer','Assistir trailer (YouTube)','visivelInicio',
    'renderEscondidos'])
  console.assert(html.includes(marca), 'faltando no HTML:', marca);
console.assert(html.includes("estado!=='acabei'&&estado!=='assistido'"), 'inicial sem já assisti');
console.assert(html.includes('localStorage.getItem(\'resenhas\')'), 'resenha só no aparelho');
console.log('SMOKE 1.3 OK: layout, resenha, escondidos, trailer, inicial e limite de episódio');
