/* GitHub-only local admin gate. Browser-local credentials; not server-side authentication. */
(function(){
 'use strict';
 const KEY='ark_admin_pass_v1', SESSION='ark_admin_session_v1', enc=new TextEncoder();
 const isDirectAdminPage=()=>/\/admin\.html$/i.test(window.location.pathname);

 async function digest(password,salt){
  const material=await crypto.subtle.importKey('raw',enc.encode(password),'PBKDF2',false,['deriveBits']);
  const bits=await crypto.subtle.deriveBits({name:'PBKDF2',salt:enc.encode(salt),iterations:210000,hash:'SHA-256'},material,256);
  return [...new Uint8Array(bits)].map(x=>x.toString(16).padStart(2,'0')).join('');
 }
 function readRecord(){
  try{return JSON.parse(localStorage.getItem(KEY)||'null')}catch{return null}
 }
 function validId(id){
  const clean=String(id||'').trim().toLowerCase();
  if(!['admin','admin@thearkspa.com'].includes(clean))throw new Error('Admin ID is not valid.');
  return clean;
 }
 async function establishGatewaySession(password){
  const record=readRecord();if(!record)return;
  const url='https://the-ark-github-gateway.the-ark-spa-gateway.workers.dev';
  const request=async(path,body,token)=>{const headers={'Content-Type':'application/json'};if(token)headers['X-Ark-Admin-Key']=token;const response=await fetch(url+path,{method:'POST',headers,body:JSON.stringify(body)});let data={};try{data=await response.json()}catch{}return{response,data}};
  try{
   let result=await request('/api/local-browser/login',{id:'local-admin',password});
   if(!result.response.ok){
    const serverToken=sessionStorage.getItem('ark_server_admin_session_v1')||'';
    if(serverToken){const enrolled=await request('/api/local-browser/enroll',{id:'local-admin',salt:record.salt,hash:record.hash},serverToken);if(enrolled.response.ok)result=await request('/api/local-browser/login',{id:'local-admin',password});}
   }
   if(result.response.ok&&result.data.token)sessionStorage.setItem('ark_local_browser_gateway_session_v1',result.data.token);
   else sessionStorage.removeItem('ark_local_browser_gateway_session_v1');
  }catch(error){sessionStorage.removeItem('ark_local_browser_gateway_session_v1');console.warn('Local Browser private appointment authorization is not available yet:',error)}
 }
 async function activateSession(password,options){
  sessionStorage.setItem(SESSION,'active');
  if(options&&options.deferGateway===true)window.arkLocalGatewaySessionReady=establishGatewaySession(password);
  else await establishGatewaySession(password);
  const user={id:'local-admin',email:'admin@thearkspa.com'};
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:user}));
  return {user,session:{local:true}};
 }
 async function signInWithEmailAndPassword(id,password,options){
  validId(id);
  if(typeof password!=='string'||password.length<10)throw new Error('Use the Admin password with at least 10 characters.');
  const record=readRecord();
  if(!record||typeof record.salt!=='string'||typeof record.hash!=='string'){
   throw new Error('No Admin password is saved in this browser. Use the Direct Admin URL to create its one-time local login.');
  }
  if(await digest(password,record.salt)!==record.hash)throw new Error('Incorrect Admin password.');
  return activateSession(password,options);
 }
 async function createLocalAdmin(id,password,confirmPassword,options){
  if(!isDirectAdminPage())throw new Error('Admin setup is available only from the Direct Admin URL.');
  validId(id);
  if(typeof password!=='string'||password.length<10)throw new Error('Use a password with at least 10 characters.');
  if(password!==confirmPassword)throw new Error('The passwords do not match.');
  if(readRecord())throw new Error('An Admin password is already saved in this browser. Sign in instead.');
  const salt=Array.from(crypto.getRandomValues(new Uint8Array(16)),x=>x.toString(16).padStart(2,'0')).join('');
  const hash=await digest(password,salt);
  localStorage.setItem(KEY,JSON.stringify({salt,hash,createdAt:new Date().toISOString()}));
  return activateSession(password,options);
 }
 async function getCurrentAdmin(){
  return sessionStorage.getItem(SESSION)==='active'?{id:'local-admin',email:'admin@thearkspa.com'}:null;
 }
 async function signOut(){
  sessionStorage.removeItem(SESSION);
  sessionStorage.removeItem('ark_local_browser_gateway_session_v1');
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:null}));
 }
 function onAuthStateChanged(callback){
  let active=true;
  const fn=e=>active&&callback(e.detail||null);
  window.addEventListener('ark-admin-auth-changed',fn);
  getCurrentAdmin().then(u=>active&&callback(u));
  return()=>{active=false;window.removeEventListener('ark-admin-auth-changed',fn)};
 }
 window.adminAuth={setPersistence:async()=>true,signInWithEmailAndPassword,createLocalAdmin,hasSavedCredential:()=>!!readRecord(),getCurrentAdmin,signOut,onAuthStateChanged};
})();