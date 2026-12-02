import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
const root=process.cwd();
const htmlFiles=['index.html','services.html','gallery.html','offers.html','about.html','contact.html','appointment.html','privacy.html','terms.html','admin.html'];
const jsFiles=['app.js','admin-local-auth.js','admin-login-popup.js','admin-shell-controller.js'];
const failures=[];
for(const file of htmlFiles){
 if(!fs.existsSync(path.join(root,file))){failures.push('Missing '+file);continue;}
 const html=fs.readFileSync(path.join(root,file),'utf8');
 const blocks=[...html.matchAll(/<script(?![^>]*\bsrc=)[^>]*>([\s\S]*?)<\/script>/gi)];
 for(let i=0;i<blocks.length;i++){
  const temp=path.join(root,'.syntax-check-temp.cjs');
  fs.writeFileSync(temp,blocks[i][1]);
  const r=spawnSync(process.execPath,['--check',temp],{encoding:'utf8'});
  if(r.status!==0)failures.push(file+' inline script '+(i+1)+': '+(r.stderr||r.stdout).trim());
 }
}
for(const file of jsFiles){
 if(!fs.existsSync(path.join(root,file))){failures.push('Missing '+file);continue;}
 const r=spawnSync(process.execPath,['--check',path.join(root,file)],{encoding:'utf8'});
 if(r.status!==0)failures.push(file+': '+(r.stderr||r.stdout).trim());
}
for(const file of ['data/site-content.json']){
 try{JSON.parse(fs.readFileSync(path.join(root,file),'utf8'))}catch(e){failures.push(file+': '+e.message)}
}
const scan=htmlFiles.concat(jsFiles,['style.css','admin-v2.css','admin-rebuild.css']).filter(f=>fs.existsSync(path.join(root,f)));
 if(/supabase|cloudflare|workers\.dev|arkApi/i.test(s))failures.push(file+': forbidden external-backend reference found');
 const s=fs.readFileSync(path.join(root,file),'utf8');
 if(/supabase|cloudflare|workers\.dev|arkApi/i.test(s))failures.push(file+': forbidden external-backend reference found');
if(failures.length){console.error(failures.join('\n'));process.exit(1)}
try{fs.unlinkSync(path.join(root,'.syntax-check-temp.cjs'))}catch{}
if(failures.length){console.error(failures.join('\\n'));process.exit(1)}
console.log('PASS: JavaScript syntax, HTML inline scripts, JSON and GitHub-only source scan.');
