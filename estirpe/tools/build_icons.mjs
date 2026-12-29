// Convierte los iconos de game-icons.net (CC BY 3.0) usados por el juego en PNG blancos de 128 px.
import fs from 'fs'; import path from 'path'; import {createRequire} from 'module';
const nm=process.argv[2]; const req=createRequire(path.join(nm,'x.js'));
const {Resvg}=req('@resvg/resvg-js'); const set=JSON.parse(fs.readFileSync(path.join(nm,'@iconify-json/game-icons/icons.json')));
Object.setPrototypeOf(set.icons,null); if(set.aliases)Object.setPrototypeOf(set.aliases,null);
const root=path.join(path.dirname(new URL(import.meta.url).pathname),'..'); const want=new Set();
const walk=d=>{for(const f of fs.readdirSync(d,{withFileTypes:true})){const p=path.join(d,f.name); if(f.isDirectory())walk(p); else if(f.name.endsWith('.gd')){const s=fs.readFileSync(p,'utf8');
  for(const m of s.matchAll(/icon="([a-z0-9-]+)"/g))want.add(m[1]); for(const m of s.matchAll(/Ico\.\w+\("([a-z0-9-]+)"/g))want.add(m[1]); for(const m of s.matchAll(/&"([a-z0-9-]+)"/g))want.add(m[1]);
  for(const m of s.matchAll(/"([a-z0-9-]{3,})"/g))if(set.icons[m[1]]||set.aliases?.[m[1]])want.add(m[1]);
  if(f.name==='events_db.gd')for(const m of s.matchAll(/^\["\w+",\d+,\d+,\d+,"\w*","([a-z0-9-]+)"/gm))want.add(m[1]);
  if(f.name==='chron.gd')for(const m of s.matchAll(/", "([a-z0-9-]+)"\]/g))want.add(m[1]);
  if(f.name==='db.gd')for(const m of s.matchAll(/^\t\["\w+",\d+,"[^"]*","([a-z0-9-]+)"/gm))want.add(m[1]);}}};
walk(path.join(root,'src'));
for(const l of fs.readFileSync(path.join(root,'tools/icons_extra.txt'),'utf8').split('\n'))if(!l.startsWith('#'))for(const w of l.trim().split(/\s+/))if(w)want.add(w);
const miss=[]; const out=path.join(root,'assets/icons'); const keep=new Set();
for(const n of want){let i=set.icons[n]; if(!i&&set.aliases?.[n])i=set.icons[set.aliases[n].parent]; if(!i){miss.push(n);continue}
  keep.add(n+'.png'); const f=path.join(out,n+'.png'); if(fs.existsSync(f))continue;
  const svg=`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" width="128" height="128">${i.body.replaceAll('currentColor','#ffffff')}</svg>`;
  fs.writeFileSync(f,new Resvg(svg).render().asPng());}
for(const f of fs.readdirSync(out)){const b=f.replace(/\.import$/,''); if(!keep.has(b))fs.unlinkSync(path.join(out,f));}
console.log('iconos',keep.size,'faltan',miss.length);
for(const m of miss){const k=m.split('-').sort((a,b)=>b.length-a.length)[0]; console.log(m,'->',Object.keys(set.icons).filter(x=>x.includes(k)).slice(0,14).join(' '));}
