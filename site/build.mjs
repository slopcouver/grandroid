// Builds the site into public/. Run: node build.mjs   (needs only Node)
import {existsSync,writeFileSync,copyFileSync,readFileSync} from 'node:fs';
import {writeArt} from './src/art.mjs';
import {home,guide,people,page,roomPage,tryPage} from './src/pages.mjs';
const at=p=>new URL(p,import.meta.url).pathname,out=(n,t)=>writeFileSync(at('public/'+n),t);
writeArt(at('public/art'));
const room3d=existsSync(at('public/room.glb'));if(room3d)out('room.html',roomPage());
out('index.html',home());out('guide.html',guide());out('people.html',people());out('try.html',tryPage());
out('research.html',page({path:'/research',title:'Research notes: GranDroid OS',desc:'Questions, method, limits, ethics and sources behind a projector looked after by a relative for one older person.',body:readFileSync(at('src/research.html'),'utf8')}));
for(const f of ['style.css','site.js','try.css','fire.js','try.js'])copyFileSync(at('src/'+f),at('public/'+f));
console.log('Built.');
