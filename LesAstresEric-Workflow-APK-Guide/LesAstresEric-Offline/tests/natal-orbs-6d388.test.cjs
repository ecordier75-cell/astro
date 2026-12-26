const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const path=require('node:path');
const root=path.join(__dirname,'..');
const read=p=>fs.readFileSync(path.join(root,p),'utf8');
const ctx=vm.createContext({});
const html=read('app/src/main/assets/index.html');
const engine=read('app/src/main/assets/engine.js');
vm.runInContext(read('app/src/main/assets/astronomy.browser.min.js'),ctx);
vm.runInContext(engine+'\n;globalThis.Astro=Astro;',ctx);
// Extract the actual one-line helpers, not a duplicated implementation.
for(const name of ['tightTransits','natalKey343','natalMap343','reactivation343','groups343']){
 const line=html.split('\n').find(l=>l.startsWith('function '+name+'('));
 assert.ok(line,name);
 vm.runInContext(line,ctx);
}
const cases=[['Conjonction',0,8],['Sextile',60,4],['Carré',90,5],['Trigone',120,6],['Opposition',180,8]];
const planets=(a,b,d)=>({[a]:{longitude:0},[b]:{longitude:d}});
for(const [type,angle,max] of cases){
 for(const [a,b,bonus] of [['Mars','Jupiter',0],['Soleil','Mars',2],['Lune','Mars',2],['Soleil','Lune',2]]){
  const sign=angle===180?-1:1;
  for(const [extra,expected] of [[max+bonus,true],[max+bonus+.01,false]]){
   const p=planets(a,b,angle+sign*extra);
   const aspect=ctx.Astro.aspects(p,p).find(v=>v.type===type);
   assert.equal(Boolean(aspect),expected,[type,a,b,extra].join(' '));
  }
 }
}
// Old synastry orbs preserved; no luminary bonus outside the natal theme.
const a={Soleil:{longitude:0}}, b={Mars:{longitude:65}};
assert.ok(ctx.Astro.aspects(a,b,true).some(v=>v.type==='Sextile'));
assert.ok(!ctx.Astro.aspects(a,{Mars:{longitude:65.01}},true).some(v=>v.type==='Sextile'));
// Cross-chart transit tolerance stays 2°, even for luminaries.
assert.ok(ctx.tightTransits(a,{Mars:{longitude:62}}).some(v=>v.type==='Sextile'));
assert.ok(!ctx.tightTransits(a,{Mars:{longitude:62.01}}).some(v=>v.type==='Sextile'));
// Reactivation requires the identical pair and aspect, both directions accepted.
const natal={planets:planets('Soleil','Mars',66)};
const map=ctx.natalMap343(natal);
const same={a:'Soleil',b:'Mars',type:'Sextile',orbe:1};
const reversed={a:'Mars',b:'Soleil',type:'Sextile',orbe:1};
const wrongType={...same,type:'Carré'};
const wrongPair={...same,b:'Jupiter'};
assert.ok(ctx.reactivation343(same,map));
assert.ok(ctx.reactivation343(reversed,map));
assert.ok(!ctx.reactivation343(wrongType,map));
assert.ok(!ctx.reactivation343(wrongPair,map));
assert.ok(!ctx.natalMap343({planets:planets('Mars','Jupiter',64.01)}).size);
const grouped=ctx.groups343([same,reversed,wrongType,wrongPair],map,v=>'<div>'+v.a+' '+v.type+' '+v.b+'</div>');
assert.match(grouped,/Transits importants \(2\)/);
assert.match(grouped,/Autres transits \(2\)/i);
const only=ctx.groups343([same,reversed,wrongType,wrongPair],map,v=>'<div>'+v.type+'</div>',true);
assert.ok(!only.includes('<div>Carré</div>'));
// Real chart, using the same Astronomy library as the Android WebView.
const chart=ctx.Astro.chart({date:'2000-01-01',time:'12:00',offset:'+00:00',lat:48.8566,lon:2.3522,zodiac:'tropical',houses:'placidus'});
assert.equal(Object.keys(chart.planets).length,10);
const natalAspects=ctx.Astro.aspects(chart.planets,chart.planets);
assert.equal(ctx.natalMap343(chart).size,natalAspects.length);
for(const v of natalAspects)assert.ok(ctx.reactivation343({a:v.b,b:v.a,type:v.type},ctx.natalMap343(chart)));
// Check every inline script for JavaScript syntax without running the DOM UI.
for(const m of html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi))new vm.Script(m[1]);
console.log('PASS 6D388 : limites des 5 orbes natals, bonus unique des luminaires, synastrie inchangée, transits 2°, réactivations et syntaxe JS.');
