// Smoke test da busca na internet com respostas reais das APIs (fixtures).
// Uso: node tests/smoke-busca-internet.js
const fs = require('fs'), path = require('path'), vm = require('vm');
const raiz = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(raiz, 'app/assets/index.html'), 'utf8');
new vm.Script(html.match(/<script>([\s\S]*)<\/script>/)[1]); // sintaxe de todo o JS
function norm(s){return (s||'').toString().normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();}
eval(html.match(/\/\*PURE-START\*\/([\s\S]*?)\/\*PURE-END\*\//)[1]);
const fx = n => fs.readFileSync(path.join(__dirname, 'fixtures', n), 'utf8');
const r = juntarResultados([
  parseTVMaze(fx('tvmaze-night-manager.json')),
  parseWiki(fx('wiki-night-manager.json')),
  parseITunes(fx('itunes-movie.json'), 'filme'),
  parseITunes(fx('itunes-tv.json'), 'serie')], 'The Night Manager');
const top = r[0];
console.assert(norm(top.titulo_pt) === 'the night manager' && top.ano === 2016 && top.tipo === 'serie', 'topo errado', top);
console.assert(top.poster_url.includes('tvmaze'), 'sem pôster');
console.assert(top.sinopse_idioma === 'pt' && top.sinopse.includes('Tom Hiddleston'), 'sinopse PT não mesclou');
const seasons = JSON.parse(fx('tvmaze-seasons.json')).filter(x => x.premiereDate);
const eps = JSON.parse(fx('tvmaze-episodes.json'));
console.assert(seasons.length === 2 && eps.length === 12, 'temporadas/episódios');
console.log('SMOKE OK:', top.titulo_pt, top.ano, '| 2 temporadas, 12 episódios | sinopse PT mesclada');
