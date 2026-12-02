/* GitHub-only local admin gate. Per-browser convenience gate, not server-side authentication. */
(function(){
 'use strict';
 const KEY='ark_admin_pass_v1', SESSION='ark_admin_session_v1', enc=new TextEncoder();

 async function digest(password,salt){
  const material=await crypto.subtle.importKey('raw',enc.encode(password),'PBKDF2',false,['deriveBits']);
  const bits=await crypto.subtle.deriveBits({name:'PBKDF2',salt:enc.encode(salt),iterations:210000,hash:'SHA-256'},material,256);
  return [...new Uint8Array(bits)].map(x=>x.toString(16).padStart(2,'0')).join('');
 }

 async function signInWithEmailAndPassword(id,password){
  const clean=String(id||'').trim().toLowerCase();
  if(!['admin','admin@thearkspa.com'].includes(clean))throw new Error('Admin ID is not valid.');
  if(typeof password!=='string'||password.length<10)throw new Error('Use the Admin password with at least 10 characters.');

  let record=null;
  try{record=JSON.parse(localStorage.getItem(KEY)||'null')}catch{}
  // First-time account creation is deliberately disabled. Existing browser credentials remain usable.
  if(!record||typeof record.salt!=='string'||typeof record.hash!=='string'){
   throw new Error('Owner setup is locked. No new Admin ID or password can be created from this login page. Use the original browser where the Owner password was first saved.');
  }
  if(await digest(password,record.salt)!==record.hash)throw new Error('Incorrect Admin password.');

  sessionStorage.setItem(SESSION,'active');
  const user={id:'local-admin',email:'admin@thearkspa.com'};
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:user}));
  return {user,session:{local:true}};
 }

 async function getCurrentAdmin(){
  return sessionStorage.getItem(SESSION)==='active'?{id:'local-admin',email:'admin@thearkspa.com'}:null;
 }
 async function signOut(){
  sessionStorage.removeItem(SESSION);
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:null}));
 }
 function onAuthStateChanged(callback){
  let active=true;
  const fn=e=>active&&callback(e.detail||null);
  window.addEventListener('ark-admin-auth-changed',fn);
  getCurrentAdmin().then(u=>active&&callback(u));
  return()=>{active=false;window.removeEventListener('ark-admin-auth-changed',fn)};
 }
 window.adminAuth={setPersistence:async()=>true,signInWithEmailAndPassword,getCurrentAdmin,signOut,onAuthStateChanged};
})();
