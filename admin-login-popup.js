(function(){
'use strict';
function ready(){
 const modal=document.getElementById('adminLoginModal');
 const form=document.getElementById('adminLoginForm');
 if(!modal||!form)return;
 const id=document.getElementById('adminLoginEmail'),pass=document.getElementById('adminLoginPassword');
 const msg=document.getElementById('adminLoginMsg'),btn=document.getElementById('adminLoginButton');
 window.openAdminLogin=()=>{modal.classList.remove('hidden');modal.style.display='grid';document.body.style.overflow='hidden';setTimeout(()=>id&&id.focus(),80)};
 window.closeAdminLogin=()=>{modal.classList.add('hidden');modal.style.removeProperty('display');document.body.style.removeProperty('overflow');if(msg)msg.textContent='';if(pass)pass.value=''};
 modal.addEventListener('click',e=>{if(e.target===modal)window.closeAdminLogin()});
 form.addEventListener('submit',async e=>{
  e.preventDefault();if(msg)msg.textContent='';if(btn){btn.disabled=true;btn.textContent='Signing in…'}
  try{
   const raw=id.value.trim();
   let serverError=null,serverOK=false;
   try{
    const response=await fetch('https://the-ark-github-gateway.the-ark-spa-gateway.workers.dev/api/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({adminId:raw,password:pass.value})});
    const data=await response.json();
    if(response.ok&&data.success&&data.token){sessionStorage.setItem('ark_server_admin_session_v1',data.token);serverOK=true}
    else serverError=new Error(data.error||'Server Admin login failed.');
   }catch(error){serverError=error}
   if(!serverOK){
    if(!window.adminAuth)throw serverError||new Error('Admin login is not ready. Refresh and try again.');
    const result=await window.adminAuth.signInWithEmailAndPassword(raw,pass.value);
    if(!result||!result.user)throw serverError||new Error('Admin login could not be verified.');
   }
   window.location.href='admin.html';
  }catch(error){if(msg)msg.textContent=error&&error.message?error.message:'Login failed.';if(btn){btn.disabled=false;btn.textContent='Login to Admin'}if(pass)pass.value=''}
 });
 document.addEventListener('keydown',e=>{if(e.key==='Escape'&&!modal.classList.contains('hidden'))window.closeAdminLogin()});
}
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',ready);else ready();
})();