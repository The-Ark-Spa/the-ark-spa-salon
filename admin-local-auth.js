/* Cloudflare Worker-backed Owner authentication for The Ark Admin Panel. */
(function(){
 'use strict';
 const GATEWAY='https://the-ark-github-gateway.the-ark-spa-gateway.workers.dev';
 const OWNER_KEY='ark_owner_gateway_key_session_v1',SESSION='ark_admin_session_v2';
 function validId(id){
  const clean=String(id||'').trim().toLowerCase();
  if(!['admin','admin@thearkspa.com'].includes(clean))throw new Error('Admin ID is not valid.');
  return clean;
 }
 async function verifyOwnerPassword(password){
  if(typeof password!=='string'||password.length<10)throw new Error('Enter the Cloudflare Owner password.');
  let response,body={};
  try{
   response=await fetch(GATEWAY+'/api/admin/appointments',{method:'GET',cache:'no-store',headers:{'X-Ark-Admin-Key':password,'Accept':'application/json'}});
   try{body=await response.json()}catch(e){}
  }catch(e){throw new Error('Could not reach the secure Ark Gateway. Check your connection and try again.');}
  if(!response.ok||body.success===false){
   if(response.status===401||response.status===403)throw new Error('Owner password is incorrect or not accepted by the secure Gateway.');
   throw new Error(body.error||('Owner login could not be verified ('+response.status+').'));
  }
  if(!body.document||!body.sha)throw new Error('Gateway authentication responded, but the private appointments record was incomplete.');
  return true;
 }
 function activateSession(password){
  sessionStorage.setItem(OWNER_KEY,password);
  sessionStorage.setItem(SESSION,'active');
  const user={id:'cloudflare-owner',email:'admin@thearkspa.com'};
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:user}));
  return {user,session:{gateway:true}};
 }
 async function signInWithEmailAndPassword(id,password){
  validId(id);
  await verifyOwnerPassword(password);
  return activateSession(password);
 }
 async function createLocalAdmin(){
  throw new Error('Local password setup is disabled. Use the Cloudflare Owner password supplied for this Admin Panel.');
 }
 async function getCurrentAdmin(){
  return sessionStorage.getItem(SESSION)==='active'&&sessionStorage.getItem(OWNER_KEY)
   ?{id:'cloudflare-owner',email:'admin@thearkspa.com'}:null;
 }
 async function signOut(){
  sessionStorage.removeItem(SESSION);
  sessionStorage.removeItem(OWNER_KEY);
  window.dispatchEvent(new CustomEvent('ark-admin-auth-changed',{detail:null}));
 }
 function onAuthStateChanged(callback){
  let active=true;
  const fn=e=>active&&callback(e.detail||null);
  window.addEventListener('ark-admin-auth-changed',fn);
  getCurrentAdmin().then(u=>active&&callback(u));
  return()=>{active=false;window.removeEventListener('ark-admin-auth-changed',fn)};
 }
 window.adminAuth={setPersistence:async()=>true,signInWithEmailAndPassword,createLocalAdmin,hasSavedCredential:()=>true,getCurrentAdmin,signOut,onAuthStateChanged};
})();