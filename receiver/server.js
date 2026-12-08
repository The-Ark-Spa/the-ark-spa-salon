'use strict';
const http = require('node:http');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');

const PORT = Number(process.env.PORT || 3000);
const TOKEN = process.env.ARK_GITHUB_TOKEN;
const OWNER = process.env.ARK_PRIVATE_REPO_OWNER || 'The-Ark-Spa';
const REPO = process.env.ARK_PRIVATE_REPO_NAME || 'the-ark-spa-private-data';
const BRANCH = process.env.ARK_PRIVATE_REPO_BRANCH || 'main';
const FILE = 'data/appointments.json';
const CODESPACE_ORIGIN = process.env.CODESPACE_NAME && process.env.GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN ? 'https://'+process.env.CODESPACE_NAME+'-'+PORT+'.'+process.env.GITHUB_CODESPACES_PORT_FORWARDING_DOMAIN : '';
const ALLOWED_ORIGIN = process.env.ARK_ALLOWED_ORIGIN || CODESPACE_ORIGIN || 'http://localhost:'+PORT;
const WEB_ROOT = path.resolve(__dirname, '..');
const WINDOW_MS = 60_000, MAX_REQUESTS = 12, MAX_BODY = 32_768;
const rates = new Map();

function send(res, status, body, origin) {
  res.writeHead(status, {'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store','Access-Control-Allow-Origin':origin || ALLOWED_ORIGIN,'Vary':'Origin'});
  res.end(JSON.stringify(body));
}
function validDate(v){if(!/^\d{4}-\d{2}-\d{2}$/.test(String(v||'')))return false;const d=new Date(v+'T00:00:00Z');return Number.isFinite(d.getTime())&&d.toISOString().slice(0,10)===v;}
function validTime(v){return /^(?:[01]\d|2[0-3]):[0-5]\d$/.test(String(v||''));}
function parseDuration(value){const m=String(value||'').match(/(\d+(?:\.\d+)?)/);return m?Number(m[1]):null;}
function rateLimit(ip){const now=Date.now(),entry=rates.get(ip);if(!entry||now-entry.start>WINDOW_MS){rates.set(ip,{start:now,count:1});return true;}entry.count++;return entry.count<=MAX_REQUESTS;}
async function github(path, options={}) {
  const response=await fetch('https://api.github.com/repos/'+OWNER+'/'+REPO+'/contents/'+path,{
    ...options,headers:{'Accept':'application/vnd.github+json','Authorization':'Bearer '+TOKEN,'X-GitHub-Api-Version':'2022-11-28',...(options.headers||{})}
  });
  const body=await response.json().catch(()=>({}));
  if(!response.ok){const error=new Error(body.message||('GitHub API returned '+response.status));error.status=response.status;throw error;}
  return body;
}
function buildRecord(input){
  if(!input||typeof input!=='object')throw new Error('Invalid booking payload.');
  const name=String(input.name||'').trim().slice(0,100);
  const phone=String(input.phone||'').replace(/[^0-9+() -]/g,'').trim();
  const date=String(input.date||'');
  const time=String(input.time||'');
  const people=Array.isArray(input.people)?input.people.slice(0,4):[];
  if(!/^[6-9]\d{9}$/.test(phone.replace(/\D/g,'')))throw new Error('Enter a valid Indian mobile number.');
  if(!validDate(date)||!validTime(time))throw new Error('Choose a valid appointment date and time.');
  if(people.length<1||people.length>4||people.some(p=>!String(p.service||'').trim()||!String(p.duration||'').trim()))throw new Error('Select a therapy and duration for every person.');
  const total=Number(input.totalAmount);
  if(!Number.isFinite(total)||total<0||total>1_000_000)throw new Error('Invalid quoted total.');
  const services=[...new Set(people.map(p=>String(p.service).trim()))];
  const durations=people.map(p=>String(p.duration).trim());
  return {
    id:crypto.randomUUID(),createdAt:new Date().toISOString(),
    customer:{name:name||'Customer',phone},
    service:{name:services.join(' + '),durationMinutes:durations.every(x=>parseDuration(x)!==null&&parseDuration(x)===parseDuration(durations[0]))?parseDuration(durations[0]):null,quotedPrice:total},
    booking:{date,time,channel:'website'},
    status:'new',guestCount:people.length,people,
    finalPrice:String(input.finalPrice||''),totalAmount:total,
    ownerNotes:''
  };
}
async function persist(record){
  for(let attempt=0;attempt<3;attempt++){
    const current=await github(FILE);
    let document;
    try{document=JSON.parse(Buffer.from(current.content,'base64').toString('utf8'));}catch{throw new Error('Private appointments JSON could not be parsed.');}
    if(!document||document.schemaVersion!==1||!Array.isArray(document.appointments))throw new Error('Private appointments document has an unsupported schema.');
    document.appointments.push(record);document.updatedAt=new Date().toISOString();
    const content=Buffer.from(JSON.stringify(document,null,2)+'\n').toString('base64');
    try{
      const saved=await github(FILE,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({message:'Add test website appointment '+record.id,content,branch:BRANCH,sha:current.sha})});
      if(!saved.content||!saved.content.sha)throw new Error('GitHub did not confirm the private booking commit.');
      return saved.commit&&saved.commit.sha||saved.content.sha;
    }catch(error){if(error.status===409&&attempt<2)continue;throw error;}
  }
  throw new Error('Private appointments changed repeatedly; retry the booking.');
}
const server=http.createServer(async(req,res)=>{
  const origin=req.headers.origin||'';
  if(req.method==='OPTIONS'||(req.method==='POST'&&req.url==='/api/bookings')){
    if(origin!==ALLOWED_ORIGIN){send(res,403,{error:'Origin not allowed.'},ALLOWED_ORIGIN);return;}
    res.setHeader('Access-Control-Allow-Origin',ALLOWED_ORIGIN);
    res.setHeader('Vary','Origin');
  }
  if(req.method==='OPTIONS'){res.writeHead(204,{'Access-Control-Allow-Methods':'POST, GET, OPTIONS','Access-Control-Allow-Headers':'Content-Type','Access-Control-Max-Age':'600'});res.end();return;}
  if(req.method==='GET'&&req.url==='/health'){send(res,200,{ok:true,service:'ark-booking-test-receiver'},ALLOWED_ORIGIN);return;}
  if(req.method==='GET'||req.method==='HEAD'){
    try{
      const pathname=decodeURIComponent(new URL(req.url,'http://localhost').pathname);
      const relative=pathname==='/'?'index.html':pathname.replace(/^\\/+/, '');
      if(relative.split('/').some(part=>!part||part.startsWith('.')||part==='receiver'||part==='node_modules'))throw new Error('Not found.');
      const file=path.resolve(WEB_ROOT,relative);
      if(!file.startsWith(WEB_ROOT+path.sep))throw new Error('Not found.');
      const stat=await fs.promises.stat(file);
      if(!stat.isFile())throw new Error('Not found.');
      const types={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.json':'application/json; charset=utf-8','.svg':'image/svg+xml','.png':'image/png','.jpg':'image/jpeg','.jpeg':'image/jpeg','.webp':'image/webp','.ico':'image/x-icon'};
      res.writeHead(200,{'Content-Type':types[path.extname(file).toLowerCase()]||'application/octet-stream','Cache-Control':'no-store'});
      if(req.method==='HEAD'){res.end();return;}
      fs.createReadStream(file).pipe(res);return;
    }catch{send(res,404,{error:'Not found.'},ALLOWED_ORIGIN);return;}
  }
  if(req.method!=='POST'||req.url!='/api/bookings'){send(res,404,{error:'Not found.'},ALLOWED_ORIGIN);return;}
  if(!TOKEN){send(res,503,{error:'Receiver GitHub token is not configured.'},ALLOWED_ORIGIN);return;}
  if(!rateLimit(req.socket.remoteAddress||'unknown')){send(res,429,{error:'Too many test submissions. Try again shortly.'},ALLOWED_ORIGIN);return;}
  try{
    let raw='';for await(const chunk of req){raw+=chunk;if(raw.length>MAX_BODY)throw new Error('Booking payload is too large.');}
    const record=buildRecord(JSON.parse(raw));
    const commit=await persist(record);
    send(res,201,{persisted:true,id:record.id,commit},ALLOWED_ORIGIN);
  }catch(error){send(res,400,{persisted:false,error:error.message||'Booking could not be saved.'},ALLOWED_ORIGIN);}
});
server.listen(PORT,'0.0.0.0',()=>process.stdout.write('Ark test booking receiver listening on '+PORT+'\n'));
