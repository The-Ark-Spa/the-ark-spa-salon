(function(){
  const DEFAULT={
    phone:'9584885121', whatsapp:'9584885121', address:'Shop no. 30, 2nd Floor, Malhar Mall, Vijay Nagar, Indore',
    businessHours:{days:'Daily',openingTime:'11:00 AM',closingTime:'9:00 PM'},
    bookingMode:'whatsapp', bookingEnabled:true, whatsappBookingEnabled:true, websiteBookingEnabled:false, websiteAppointmentsEnabled:false, appBookingEnabled:false,
    brand:{name:'The Ark Spa & Salon',tagline:'Reducing Stress · Increasing Relaxation',logoUrl:'assets/ark-logo-reference.png',heroImage:'assets/file_00000000ea10820ebfc1debc0d55e022.png?v=hero-exact-20260924-3'},
    hero:{imageUrl:'',customImage:false,desktop:{x:50,y:50,zoom:100,fit:'default'},mobile:{x:72,y:50,zoom:100,fit:'default'},elements:{welcome:{desktop:{x:0,y:0},mobile:{x:0,y:0}},title:{desktop:{x:0,y:0},mobile:{x:0,y:0}},tagline:{desktop:{x:0,y:0},mobile:{x:0,y:0}},desc:{desktop:{x:0,y:0},mobile:{x:0,y:0}},buttons:{desktop:{x:0,y:0},mobile:{x:0,y:155}}}},
    social:{instagram:'',facebook:'',youtube:'',x:'',whatsapp:''},
    footer:{about:'Reducing Stress · Increasing Relaxation',copyright:'© 2026 The Ark Spa & Salon. All Rights Reserved.'},
    menu:[
      {category:'Full Body Massage',name:'Deep Tissue Massage',description:'A strong full body massage releasing deep, muscular soreness and tension.',duration:'60/90 minutes',rate:'₹3499/4499'},
      {category:'Full Body Massage',name:'Swedish Massage',description:'Traditional European full body massage techniques are applied to relax aching muscles, stimulate circulation and eliminate toxins so that you look great and feel even better.',duration:'60/90 minutes',rate:'₹3499/4499'},
      {category:'Full Body Massage',name:'Aromatic Relaxation Massage',description:'This light-pressured massage uses long, soothing strokes and the aroma therapy of essential oils to achieve total calm and relaxation.',duration:'60/90 minutes',rate:'₹3499/4499'},
      {category:'Full Body Massage',name:'Lomi Lomi Massage',description:'This traditional Hawaiian “loving hands” massage uses percussive and wave-like movements with smooth strokes to induce a total state of relaxation. Jasmine oil is used for its aromatherapeutic benefits.',duration:'60/90 minutes',rate:'₹3299/4299'},
      {category:'Full Body Massage',name:'Jet Log Recovery',description:'A rebalancing treatment including a body massage with aromatherapy oil to revive circulation and ease muscle tension, a head massage to re-awaken your senses and a Six Senses herbal tea to reset your internal clock.',duration:'60/90 minutes',rate:'₹3499/4499'},
      {category:'Asian Therapy',name:'Moroccan Hot Oil Massage',description:'Using warmed aromatic jasmine oil from Morocco, this massage will smooth your skin as your mind and body are transformed into a complete state of relaxation, induced by slow, enveloping strokes.',duration:'60/90 minutes',rate:'₹3299/4299'},
      {category:'Asian Therapy',name:'Couples Massage',description:'Couples of all kinds—sisters, friends, partners—enjoy the Aromatic Relaxation or Swedish Tonic Massage together.',duration:'120 minutes',rate:'₹9999'},
      {category:'Asian Therapy',name:'Thai Herbal Massage',description:'This is an original blend of Thai massage using the classic Thai healing herbal packs. While the acupressure works on the meridian lines, the heated herbal compress helps to improve prana flow, ease aches and stimulates circulation.',duration:'90/120 minutes',rate:'₹3999/5999'},
      {category:'Asian Therapy',name:'Thai Herbal Oil Massage',description:'This energising full body oil massage utilises scented herbal poultices that are heated and applied to pressure points on the body. Wild turmeric, lemongrass, cinnamon and tamarind are just some of the herbs that will condition the skin and take your body on an exotic journey of total renewal.',duration:'90/120 minutes',rate:'₹4999/6999'},
      {category:'Asian Therapy',name:'Thai Massage',description:'Using Thai massage techniques, this treatment focuses on pressure points and gentle stretching movements along the body’s energy channels. It is offered fully clothed and without oil to re-awaken the body’s energy flow.',duration:'60/90 minutes',rate:'₹3899/4899'},
      {category:'Asian Therapy',name:'Vietnamese Hot Stone Massage',description:'This traditional oil massage incorporates pressure point techniques with invigorating movements to warm and relax muscle tissue. Heated small suction stones are placed on the back to aid in muscle relaxation, improve circulation and rejuvenate the body.',duration:'120/180 minutes',rate:'₹7999/9999'},
      {category:'Foot Therapy',name:'Foot Acupressure',description:'Reflex points on the feet correspond to every organ in the body. Applying pressure to these points, the autonomic nervous, lymphatic and circulation systems are stimulated to heal and balance the body. Ideal when combined with Indian Head Massage.',duration:'30/60 minutes',rate:'₹1599/2499'},
      {category:'Foot Therapy',name:'Detox Upper Arm',description:'Your hands and arms are treated to an exfoliation and specialised firming mask including a rich concentrate of essential oils which helps to firm, tone and tighten the skin.',duration:'45/60 minutes',rate:'₹1999/2499'},
      {category:'Foot Therapy',name:'Detoxifier Package',description:'Give your body a boost and rid your system of unwanted toxins to enhance energy levels and break dependence on system stimulants. Rejuvenating and enhancing skin vitality.',duration:'3hr 50 minutes',rate:'₹8999'},
      {category:'Foot Therapy',name:'Shiatsu',description:'This time-honoured and invigorating full body massage applies pressure along the meridian lines to release trapped energy and restore natural balance and well being.',duration:'60/90 minutes',rate:'₹3699/4899'},
      {category:'Foot Therapy',name:'Traditional Tibetan Massage',description:'This classical technique of manipulating muscles with aromatic massage oils is both relaxing and invigorating. This massage improves overall wellbeing, while providing tonic for the soul.',duration:'60/90 minutes',rate:'₹3499/4499'},
      {category:'Scrubbed Therapy',name:'Siamese Herbal Scrub',description:'Our Siamese Herbal scrub is a must! Following in the steps of our Ancestors we use Thai herbs alongside traditional techniques, which have been used as a Thai beauty ritual for centuries. Soothe your stresses, release harmful toxins and let the senses of Thailand come to you.',duration:'120/180 minutes',rate:'₹6999/7999'},
      {category:'Scrubbed Therapy',name:'Tamarind Skin Exfoliation',description:'Tamarind provides cleansing and nourishing properties uplifting and reviving the skin whilst exfoliating with natural rice meal to give the skin a radiant glow. Our treatment will help to promote skin resistance to wrinkles and maintain the balance between preventing a build up of dead cells and encouraging cell renewal.',duration:'120/180 minutes',rate:'₹5999/6999'},
      {category:'Scrubbed Therapy',name:'Cinnamon Ginger Scrub',description:'Invigorate your senses with this delightful Cinnamon and ginger scrub. This treatment will help remove dead skin cells, help boost your skin’s protection & healing process, and leave your skin smelling & looking delicious.',duration:'120/180 minutes',rate:'₹5999/6999'},
      {category:'Scrubbed Therapy',name:'Body Polishing & Therapy',description:'A body polish is a popular body treatment that exfoliates and hydrates your skin, leaving it smooth and soft. The best way to think about a body polish is that it is a treatment for the body. In a spa, the body polish is followed by a shower and body lotion. It should not be confused with a massage which targets the muscles.',duration:'60/90 minutes',rate:'₹3599/4599'}
    ],
    gallery:[
      'assets/spa-gallery-01.jpg',
      'assets/spa-gallery-04.jpg',
      'assets/spa-gallery-05.jpg',
      'assets/spa-gallery-06.jpg',
      'assets/spa-gallery-03.jpg'
    ],
    offers:[]
  };

  window.ARK_DEFAULT=DEFAULT;
  window.arkData=JSON.parse(JSON.stringify(DEFAULT));

  function normalizeRateString(rate){
    return String(rate||'').split('/').map(x=>x.trim()).filter(Boolean).map(x=>{
      const m=x.match(/₹?\s*(\d[\d,]*(?:\.\d+)?)/); return m?'₹'+m[1].replace(/,/g,''):x.replace(/,/g,'');
    }).join('/');
  }
  function mergeMenu(saved){
    if(!Array.isArray(saved)) return JSON.parse(JSON.stringify(DEFAULT.menu));
    return saved.filter(s=>s&&typeof s==='object').map((s)=>{
      const d=DEFAULT.menu.find(x=>String(x.name||'').trim()===String(s.name||'').trim())||{};
      const rateMode=String(s.rateMode||'Default');
      const defaultRate=s.defaultRate??(rateMode.toLowerCase()==='manual'?(d.defaultRate??d.rate??s.rate??''):(s.rate??d.rate??''));
      const manualRate=s.manualRate??(rateMode.toLowerCase()==='manual'?(s.rate??''):'');
      const currentRate=rateMode.toLowerCase()==='manual'&&String(manualRate).trim()?manualRate:defaultRate;
      return {
        ...d,...s,
        defaultRate,manualRate,rateMode,
        rate:normalizeRateString(currentRate),
        duration:s.duration??d.duration??'',
        description:s.description??d.description??'',
        category:s.category??d.category??'Other',
        benefits:s.benefits??d.benefits??'',
        active:s.active!==false
      };
    });
  }
  const GALLERY_LIBRARY_MAX=20;
  function galleryDefaultsFrom(saved){
    if(Array.isArray(saved.galleryDefaults)&&saved.galleryDefaults.length) return saved.galleryDefaults.filter(x=>typeof x==='string'&&x.trim()).slice(0,GALLERY_LIBRARY_MAX);
    if(Array.isArray(saved.gallery)&&saved.gallery.length) return saved.gallery.filter(x=>typeof x==='string'&&x.trim()).slice(0,GALLERY_LIBRARY_MAX);
    return JSON.parse(JSON.stringify(DEFAULT.gallery));
  }
  function normalizeGalleryLibrary(saved){
    const defaults=galleryDefaultsFrom(saved);
    const raw=saved.galleryLibrary&&Array.isArray(saved.galleryLibrary.images)?saved.galleryLibrary.images:[];
    const images=[];
    const seen=new Set();
    raw.forEach(item=>{
      const url=typeof item==='string'?item:(item&&typeof item.url==='string'?item.url:'');
      if(!url.trim()||seen.has(url)) return;
      seen.add(url); images.push(url);
    });
    return {version:1,maxImages:GALLERY_LIBRARY_MAX,images:images.slice(0,100),defaults};
  }
  function galleryUrls(lib,active){
    const selected=Array.isArray(active)?active:lib.defaults;
    return selected.filter(url=>typeof url==='string'&&url.trim()).filter((url,index,all)=>all.indexOf(url)===index).slice(0,GALLERY_LIBRARY_MAX);
  }
  function merge(saved){
    saved=saved||{};
    const customLogo=saved.brand&&saved.brand.logoUrl?saved.brand.logoUrl:'';
    const galleryLibrary=normalizeGalleryLibrary(saved);
    const bookingMode=['both','whatsapp','website','whatsapp_app','none','off'].includes(saved.bookingMode)?saved.bookingMode:DEFAULT.bookingMode;
    const whatsappBookingEnabled=typeof saved.whatsappBookingEnabled==='boolean'?saved.whatsappBookingEnabled:['both','whatsapp','whatsapp_app'].includes(bookingMode);
    const websiteAppointmentsEnabled=typeof saved.websiteAppointmentsEnabled==='boolean'?saved.websiteAppointmentsEnabled:(typeof saved.websiteBookingEnabled==='boolean'?saved.websiteBookingEnabled:['both','website','whatsapp_app'].includes(bookingMode));
    const appBookingEnabled=typeof saved.appBookingEnabled==='boolean'?saved.appBookingEnabled:bookingMode==='whatsapp_app';
    return {
      ...DEFAULT,...saved,
      phone:/^\d{10}$/.test(String(saved.phone||''))?String(saved.phone):DEFAULT.phone, whatsapp:/^\d{10}$/.test(String(saved.whatsapp||''))?String(saved.whatsapp):(/^\d{10}$/.test(String(saved.phone||''))?String(saved.phone):DEFAULT.whatsapp),
      address:saved.address||DEFAULT.address,
      businessHours:{...DEFAULT.businessHours,...(saved.businessHours&&typeof saved.businessHours==='object'?saved.businessHours:{})},
      bookingMode, bookingEnabled:whatsappBookingEnabled||websiteAppointmentsEnabled||appBookingEnabled, whatsappBookingEnabled, websiteBookingEnabled:websiteAppointmentsEnabled, websiteAppointmentsEnabled, appBookingEnabled,
      brand:{...DEFAULT.brand,logoUrl:customLogo||DEFAULT.brand.logoUrl},
      hero:(()=>{const h=saved.hero&&typeof saved.hero==='object'?saved.hero:{};const d=h.desktop&&typeof h.desktop==='object'?h.desktop:{};const m=h.mobile&&typeof h.mobile==='object'?h.mobile:{};const e=h.elements&&typeof h.elements==='object'?h.elements:{};const base=JSON.parse(JSON.stringify(DEFAULT.hero));const pick=(src,key,fallback)=>Number.isFinite(Number(src&&src[key]))?Number(src[key]):fallback;const el={};Object.keys(base.elements).forEach(k=>{el[k]={desktop:{x:pick(e[k]&&e[k].desktop,'x',base.elements[k].desktop.x),y:pick(e[k]&&e[k].desktop,'y',base.elements[k].desktop.y),scale:Math.max(.55,Math.min(1.8,pick(e[k]&&e[k].desktop,'scale',1)))},mobile:{x:pick(e[k]&&e[k].mobile,'x',base.elements[k].mobile.x),y:pick(e[k]&&e[k].mobile,'y',base.elements[k].mobile.y),scale:Math.max(.55,Math.min(1.8,pick(e[k]&&e[k].mobile,'scale',1)))}}});return {imageUrl:String(h.imageUrl||''),customImage:!!h.customImage,desktop:{x:pick(d,'x',base.desktop.x),y:pick(d,'y',base.desktop.y),zoom:Math.max(100,Math.min(180,pick(d,'zoom',base.desktop.zoom))),fit:h.customImage?'cover':'default'},mobile:{x:pick(m,'x',base.mobile.x),y:pick(m,'y',base.mobile.y),zoom:Math.max(100,Math.min(180,pick(m,'zoom',base.mobile.zoom))),fit:h.customImage?'cover':'default'},elements:el};})(),
      social:{...DEFAULT.social,...(saved.social||{})},
      footer:{...DEFAULT.footer,...(saved.footer||{})},
      menu:(/admin\.html$/i.test(location.pathname)?mergeMenu(saved.menu):mergeMenu(saved.menu).filter(x=>x.active!==false)),
      galleryDefaults:galleryLibrary.defaults,
      galleryLibrary:{version:1,maxImages:GALLERY_LIBRARY_MAX,images:galleryLibrary.images,defaults:galleryLibrary.defaults},
      gallery:galleryUrls(galleryLibrary,saved.gallery),
      galleryHomePreview:galleryUrls(galleryLibrary,saved.galleryHomePreview||saved.gallery),
      offers:(Array.isArray(saved.offers)?saved.offers:(saved.offers&&typeof saved.offers==='object'?Object.values(saved.offers).filter(Boolean):[]))
    };
  }

  const GH_OWNER='The-Ark-Spa',GH_REPO='the-ark-spa-salon',GH_BRANCH='main',GH_PATH='data/site-content.json',GH_TOKEN_KEY='ark_github_write_token_session_v1',GH_WRITE_VERIFIED_KEY='ark_github_write_verified_session_v1';
  const ghApiUrl='https://api.github.com/repos/'+GH_OWNER+'/'+GH_REPO;
  function ghToken(){try{return sessionStorage.getItem(GH_TOKEN_KEY)||''}catch(e){return ''}}
  function ghDecode64(value){const binary=atob(String(value||'').replace(/\s/g,''));const bytes=Uint8Array.from(binary,c=>c.charCodeAt(0));return new TextDecoder().decode(bytes)}
  function ghEncode64(value){const bytes=new TextEncoder().encode(String(value));let binary='';for(let i=0;i<bytes.length;i+=0x8000)binary+=String.fromCharCode(...bytes.subarray(i,i+0x8000));return btoa(binary)}
  async function ghRequest(url,token,options){let response;const method=String((options||{}).method||'GET').toUpperCase();let stage='GitHub request';if(url==='https://api.github.com/user')stage='GitHub account verification';else if(url===ghApiUrl)stage='Ark repository access check';else if(url.includes('/contents/'))stage=method==='GET'?'website content read':method==='PUT'?'temporary content write test':method==='DELETE'?'temporary test-file cleanup':'website content update';try{response=await fetch(url,{...(options||{}),cache:'no-store',headers:{Accept:'application/vnd.github+json',Authorization:'Bearer '+token,...((options||{}).headers||{})}})}catch(e){throw new Error('GitHub could not be reached. Check your internet connection and try again.')}let body={};try{body=await response.json()}catch(e){}if(!response.ok){if(response.status===401){try{sessionStorage.removeItem(GH_TOKEN_KEY)}catch(e){}try{window.dispatchEvent(new Event('ark:github-auth-lost'))}catch(e){}throw new Error('GitHub token is invalid, expired, or revoked. Reconnect with a valid token.')}if(response.status===403){const required=response.headers&&response.headers.get('X-Accepted-GitHub-Permissions');throw new Error(stage+' failed (403): '+(body.message||'Insufficient permission.')+(required?' Required permission: '+required+'.':'')+' Check that this fine-grained token includes the Ark repository and the required permission.')}if(response.status===409||response.status===422)throw new Error('GitHub content changed during this save. Reload the Admin Panel and try again.');throw new Error(stage+' failed ('+response.status+'): '+(body.message||'GitHub request failed.'))}return body}
  async function ghReadContent(token){return ghRequest(ghApiUrl+'/contents/'+GH_PATH+'?ref='+encodeURIComponent(GH_BRANCH),token)}
  function validateWebsiteContent(data){
    if(!data||typeof data!=='object'||Array.isArray(data))throw new Error('Website content must be a JSON object.');
    ['menu','offers','gallery','brand','hero','bookingMode'].forEach(key=>{if(data[key]===undefined||data[key]===null)throw new Error('Required website field is missing: '+key)});
    ['menu','offers','gallery'].forEach(key=>{if(!Array.isArray(data[key]))throw new Error('Website field must remain an array: '+key)});
    if(!data.brand||typeof data.brand!=='object'||Array.isArray(data.brand))throw new Error('Website brand must be an object.');
    if(!data.hero||typeof data.hero!=='object'||Array.isArray(data.hero))throw new Error('Website hero must be an object.');
    if(!String(data.bookingMode||'').trim())throw new Error('Website booking mode is missing.');
    if(data.businessHours!==undefined){const h=data.businessHours,time=/^(0?[1-9]|1[0-2]):[0-5][0-9] ?([AaPp][Mm])$/;if(!h||typeof h!=='object'||Array.isArray(h)||!String(h.days||'').trim()||String(h.days).length>60||!time.test(String(h.openingTime||''))||!time.test(String(h.closingTime||'')))throw new Error('Business opening and closing times must use a valid 12-hour time such as 11:00 AM.');}
    if(!['whatsapp','website','both','off','none','appointment'].includes(String(data.bookingMode||'')))throw new Error('Booking mode must be WhatsApp, Website, Both or Off.');
    ['bookingEnabled','whatsappBookingEnabled','websiteAppointmentsEnabled','appBookingEnabled'].forEach(key=>{if(data[key]!==undefined&&typeof data[key]!=='boolean')throw new Error('Booking setting '+key+' must be true or false.')});
    if(data.businessHours&&data.businessHours.isOpen!==undefined&&typeof data.businessHours.isOpen!=='boolean')throw new Error('Business open status must be true or false.');
    if(data.email!==undefined&&String(data.email).trim()&&(!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(String(data.email))||String(data.email).length>254))throw new Error('Contact email address is invalid.');
    if(data.mapUrl!==undefined&&String(data.mapUrl).trim()&&!/^https?:\/\//i.test(String(data.mapUrl)))throw new Error('Google Maps link must be an HTTP or HTTPS URL.');
    if(data.websiteContent!==undefined){
      const pages=data.websiteContent;
      if(!pages||typeof pages!=='object'||Array.isArray(pages))throw new Error('Website Content must be an object of page sections.');
      const allowedPages=['home','aboutus','therapies','services','offers','contact','other'];
      Object.entries(pages).forEach(([key,section])=>{
        if(!allowedPages.includes(key)||!section||typeof section!=='object'||Array.isArray(section))throw new Error('Unsupported website content section: '+key);
        ['heading','subheading','description','paragraphs','buttonText','buttonLink','imageUrl'].forEach(field=>{if(section[field]!==undefined&&String(section[field]).length>5000)throw new Error('Website content '+field+' is too long.')});
        if(section.buttonLink&&!/^(https?:\/\/|\/|\.\/|#)/i.test(String(section.buttonLink)))throw new Error('Website content button link is not a safe URL.');
        if(section.imageUrl&&!/^(https?:\/\/|assets\/)/i.test(String(section.imageUrl)))throw new Error('Website content image must be an HTTPS URL or an assets path.');
      });
    }
    if(data.forms!==undefined){
      const forms=data.forms;
      if(!forms||typeof forms!=='object'||Array.isArray(forms))throw new Error('Forms settings must be an object.');
      const form=forms.appointment;
      if(form!==undefined){
        if(!form||typeof form!=='object'||Array.isArray(form))throw new Error('Appointment form settings are invalid.');
        ['title','instructions','submitText','successMessage','errorMessage'].forEach(field=>{if(form[field]!==undefined&&String(form[field]).length>1000)throw new Error('Appointment form '+field+' is too long.')});
        ['labels','placeholders','required','options'].forEach(field=>{if(form[field]!==undefined&&(!form[field]||typeof form[field]!=='object'||Array.isArray(form[field])))throw new Error('Appointment form '+field+' settings are invalid.')});
        if(form.required&&form.required.name!==undefined&&typeof form.required.name!=='boolean')throw new Error('Name required setting must be true or false.');
        if(form.options&&form.options.guestCount!==undefined&&(!Array.isArray(form.options.guestCount)||!form.options.guestCount.length||form.options.guestCount.length>4||form.options.guestCount.some(x=>!['1','2','3','4'].includes(String(x)))))throw new Error('Guest count options must be selected from 1 to 4.');
      }
    }
    if(data.footer!==undefined){
      const footer=data.footer;
      if(!footer||typeof footer!=='object'||Array.isArray(footer))throw new Error('Footer settings must be an object.');
      ['heading','about','contactInfo','linksText','copyright'].forEach(field=>{if(footer[field]!==undefined&&String(footer[field]).length>2000)throw new Error('Footer '+field+' is too long.')});
      String(footer.linksText||'').split(/\r?\n/).filter(Boolean).forEach(line=>{const parts=line.split('|');const href=String(parts[1]||parts[0]||'').trim();if(!/^(https?:\/\/|\/|\.\/|#)/i.test(href))throw new Error('Footer links must use HTTPS or a relative URL.')});
    }
    if(data.gallery.length>20)throw new Error('Gallery supports up to 20 active images.');
    data.menu.forEach((service,index)=>{if(!service||typeof service!=='object'||Array.isArray(service))throw new Error('Menu entry '+(index+1)+' must be a service object.');if(!String(service.name||'').trim())throw new Error('Menu service name is missing.');if(!String(service.category||'').trim())throw new Error('Menu service category is missing.')});
    data.gallery.forEach((image,index)=>{if(typeof image!=='string'||!image.trim())throw new Error('Gallery entry '+(index+1)+' must be a non-empty image path or URL.')});
    ['phone','whatsapp'].forEach(key=>{if(!/^[0-9]{10}$/.test(String(data[key]||'')))throw new Error('Website '+key+' number must contain exactly 10 digits.')});
    data.offers.forEach((offer,index)=>{
      if(!offer||typeof offer!=='object'||Array.isArray(offer))throw new Error('Offer entry '+(index+1)+' must be an object.');
      if(!['percentage','special'].includes(offer.type))throw new Error('Unsupported offer type.');
      const scope=offer.scopeType||'all';
      if(!['all','category','services'].includes(scope))throw new Error('Offer scope must be all, category or services.');
      if(offer.type==='percentage'&&(!Number.isInteger(Number(offer.percent))||Number(offer.percent)<1||Number(offer.percent)>100))throw new Error('Percentage discounts must be whole numbers between 1 and 100.');
      if(offer.type==='special'&&(!Number.isFinite(Number(offer.rate))||Number(offer.rate)<=0))throw new Error('Special offer price must be greater than zero.');
      if(scope==='services'&&(!Array.isArray(offer.serviceNames)||!offer.serviceNames.length))throw new Error('Select at least one service for a services-only offer.');
      if(scope==='category'&&!String(offer.category||'').trim())throw new Error('Select a category for a category-only offer.');
    });
    return data;
  }
  window.arkValidateWebsiteContent=validateWebsiteContent;
  window.arkGetPublicSnapshot=async function(){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before creating a full backup.');
    const file=await ghReadContent(token);
    if(!file||!file.content||!file.sha)throw new Error('Could not read the current public website content for backup.');
    const document=JSON.parse(ghDecode64(file.content));
    validateWebsiteContent(document);
    return {document,sha:file.sha};
  };
  const PRIVATE_GH_REPO='the-ark-spa-private-data',PRIVATE_APPOINTMENTS_PATH='data/appointments.json',PRIVATE_SETTINGS_PATH='data/owner-private-settings.json';
  const privateApiUrl='https://api.github.com/repos/'+GH_OWNER+'/'+PRIVATE_GH_REPO;
  const PRIVATE_APPOINTMENT_STATUSES=['new','confirmed','completed','cancelled','no_show'];
  async function ghReadPrivate(path,token){return ghRequest(privateApiUrl+'/contents/'+path+'?ref='+encodeURIComponent(GH_BRANCH),token)}
  function decodePrivateDocument(file){
    if(!file||!file.content||!file.sha)throw new Error('Private GitHub file response is incomplete.');
    return {document:JSON.parse(ghDecode64(file.content)),sha:file.sha};
  }
  function validatePrivateAppointments(document){
    if(!window.arkPrivateDataContract)throw new Error('Private data validation module is unavailable. Reload the Web Admin.');
    return window.arkPrivateDataContract.validateAppointments(document);
  }
  function validatePrivateSettings(document){
    if(!window.arkPrivateDataContract)throw new Error('Private data validation module is unavailable. Reload the Web Admin.');
    return window.arkPrivateDataContract.validateSettings(document);
  }
  async function ghWritePrivate(path,token,document,sha,message){
    const body={message,content:ghEncode64(JSON.stringify(document,null,2)+'\n'),branch:GH_BRANCH};
    if(sha)body.sha=sha;
    const result=await ghRequest(privateApiUrl+'/contents/'+path,token,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
    if(!result||!result.content||!result.content.sha||!result.commit||!result.commit.sha)throw new Error('GitHub did not confirm the private data update.');
    return {sha:result.content.sha,commit:result.commit.sha};
  }
  async function ghVerifyPrivateWrite(token){
    const checkBranch='ark-private-connection-check-'+Date.now()+'-'+Math.random().toString(36).slice(2,8);
    const base=await ghRequest(privateApiUrl+'/git/ref/heads/'+encodeURIComponent(GH_BRANCH),token);
    if(!base||!base.object||!base.object.sha)throw new Error('Could not read the private repository main branch before the write-permission check.');
    await ghRequest(privateApiUrl+'/git/refs',token,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({ref:'refs/heads/'+checkBranch,sha:base.object.sha})});
    let writeError=null;
    try{
      const path='backups/.ark-private-connection-check-'+Date.now()+'-'+Math.random().toString(36).slice(2,8)+'.txt';
      const created=await ghRequest(privateApiUrl+'/contents/'+path,token,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({message:'Verify Ark Admin private repository write access on temporary branch',content:ghEncode64('Temporary private connection check; branch will be deleted.'),branch:checkBranch})});
      if(!created||!created.content||!created.content.sha)throw new Error('GitHub did not confirm private repository write access.');
    }catch(error){writeError=error}
    try{
      await ghRequest(privateApiUrl+'/git/refs/heads/'+encodeURIComponent(checkBranch),token,{method:'DELETE'});
    }catch(cleanupError){
      throw new Error((writeError?writeError.message+' ':'')+'Temporary private permission-check branch could not be removed: '+cleanupError.message+'. Inspect the private repository branches before retrying.');
    }
    if(writeError)throw writeError;
    return true;
  }
  window.arkPrivateLoadAppointments=async function(){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before opening private appointments.');
    const file=await ghReadPrivate(PRIVATE_APPOINTMENTS_PATH,token),decoded=decodePrivateDocument(file);
    validatePrivateAppointments(decoded.document);
    return {document:decoded.document,sha:decoded.sha};
  };
  window.arkPrivateLoadSettings=async function(){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before loading private owner settings.');
    const file=await ghReadPrivate(PRIVATE_SETTINGS_PATH,token),decoded=decodePrivateDocument(file);
    validatePrivateSettings(decoded.document);
    return {document:decoded.document,sha:decoded.sha};
  };
  window.arkPrivateMutateAppointments=async function(mutator,message,expectedSha){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before changing private appointments.');
    for(let attempt=0;attempt<3;attempt++){
      const current=await ghReadPrivate(PRIVATE_APPOINTMENTS_PATH,token),decoded=decodePrivateDocument(current);
      if(expectedSha&&current.sha!==expectedSha)throw new Error('Private appointments changed in the other Admin interface. Refresh before saving to avoid overwriting newer records.');
      validatePrivateAppointments(decoded.document);
      const next=mutator(JSON.parse(JSON.stringify(decoded.document)));
      validatePrivateAppointments(next);
      try{return await ghWritePrivate(PRIVATE_APPOINTMENTS_PATH,token,next,current.sha,message||'Update private Ark appointments from Web Admin')}
      catch(error){if(!String(error&&error.message||error).includes('GitHub content changed during this save')||attempt===2)throw error}
    }
    throw new Error('Private appointments changed repeatedly. Refresh and try again.');
  };
  window.arkPrivateMutateSettings=async function(mutator,message,expectedSha){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before changing private owner settings.');
    const current=await ghReadPrivate(PRIVATE_SETTINGS_PATH,token);
    if(expectedSha&&current.sha!==expectedSha)throw new Error('Private owner settings changed in the other Admin interface. Refresh before saving to avoid overwriting newer settings.');
    const decoded=decodePrivateDocument(current);
    validatePrivateSettings(decoded.document);
    const next=mutator(JSON.parse(JSON.stringify(decoded.document)));
    next.updatedAt=new Date().toISOString();
    validatePrivateSettings(next);
    return ghWritePrivate(PRIVATE_SETTINGS_PATH,token,next,current.sha,message||'Update private Ark owner settings from Web Admin');
  };
  window.arkPrivateCreateBackup=async function(){
    const token=ghToken();if(!token)throw new Error('Connect GitHub before creating a private backup.');
    const [appointmentsSnapshot,settingsSnapshot]=await Promise.all([
      window.arkPrivateLoadAppointments(),window.arkPrivateLoadSettings()
    ]);
    const [appointmentsVerify,settingsVerify]=await Promise.all([
      ghReadPrivate(PRIVATE_APPOINTMENTS_PATH,token),ghReadPrivate(PRIVATE_SETTINGS_PATH,token)
    ]);
    if(appointmentsVerify.sha!==appointmentsSnapshot.sha||settingsVerify.sha!==settingsSnapshot.sha)throw new Error('Private data changed while the backup was being prepared. Refresh and create the backup again.');
    const createdAt=new Date().toISOString(),safeStamp=createdAt.replace(/[:.]/g,'-');
    const backup={format:'the-ark-spa-private-owner-backup',version:1,createdAt,source:{appointmentsSha:appointmentsSnapshot.sha,settingsSha:settingsSnapshot.sha},appointments:appointmentsSnapshot.document,ownerPrivateSettings:settingsSnapshot.document};
    const path='backups/private-owner-data-'+safeStamp+'.json';
    const result=await ghWritePrivate(path,token,backup,null,'Create versioned private Ark owner-data backup');
    return {path,commit:result.commit,backup};
  };
  async function ghVerifyWrite(token){
    const checkBranch='ark-public-connection-check-'+Date.now()+'-'+Math.random().toString(36).slice(2,8);
    const base=await ghRequest(ghApiUrl+'/git/ref/heads/'+encodeURIComponent(GH_BRANCH),token);
    if(!base||!base.object||!base.object.sha)throw new Error('Could not read the public repository main branch before the write-permission check.');
    await ghRequest(ghApiUrl+'/git/refs',token,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({ref:'refs/heads/'+checkBranch,sha:base.object.sha})});
    let writeError=null;
    try{
      const path='data/.ark-public-connection-check-'+Date.now()+'-'+Math.random().toString(36).slice(2,8)+'.txt';
      const created=await ghRequest(ghApiUrl+'/contents/'+path,token,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({message:'Verify Ark Admin public repository write access on temporary branch',content:ghEncode64('Temporary public connection check; branch will be deleted.'),branch:checkBranch})});
      if(!created||!created.content||!created.content.sha)throw new Error('GitHub did not confirm public repository write access.');
    }catch(error){writeError=error}
    try{
      await ghRequest(ghApiUrl+'/git/refs/heads/'+encodeURIComponent(checkBranch),token,{method:'DELETE'});
    }catch(cleanupError){
      throw new Error((writeError?writeError.message+' ':'')+'Temporary public permission-check branch could not be removed: '+cleanupError.message+'. Inspect repository branches before retrying.');
    }
    if(writeError)throw writeError;
    return true;
  }
  window.arkGitHubConnect=async function(token){token=String(token||'').trim();if(!token)throw new Error('Paste a GitHub fine-grained token first.');const user=await ghRequest('https://api.github.com/user',token);const repoInfo=await ghRequest(ghApiUrl,token);if(repoInfo.permissions&&repoInfo.permissions.push===false)throw new Error('This GitHub account does not have write access to the public Ark repository.');const privateRepoInfo=await ghRequest(privateApiUrl,token);if(privateRepoInfo.permissions&&privateRepoInfo.permissions.push===false)throw new Error('This token has no write access to the private owner-data repository. Add that repository with Contents read/write permission.');await ghReadContent(token);await ghReadPrivate(PRIVATE_APPOINTMENTS_PATH,token);await ghReadPrivate(PRIVATE_SETTINGS_PATH,token);await ghVerifyWrite(token);await ghVerifyPrivateWrite(token);try{sessionStorage.setItem(GH_TOKEN_KEY,token);sessionStorage.setItem(GH_WRITE_VERIFIED_KEY,'1')}catch(e){throw new Error('This browser could not keep the GitHub connection for this session.')}return {login:user.login||'GitHub owner',writeVerified:true}};
  window.arkGitHubDisconnect=function(){try{sessionStorage.removeItem(GH_TOKEN_KEY);sessionStorage.removeItem(GH_WRITE_VERIFIED_KEY)}catch(e){}return true};
  window.arkGitHubStatus=function(){let writeVerified=false;try{writeVerified=sessionStorage.getItem(GH_WRITE_VERIFIED_KEY)==='1'}catch(e){}return {connected:!!ghToken(),writeVerified,storage:'session-only'}};
  window.arkLoad=async function(){const token=ghToken();if(token){try{const file=await ghReadContent(token);const published=JSON.parse(ghDecode64(file.content));window.arkData=merge(published);window.arkStorageSource='github-api';return window.arkData}catch(e){console.warn('GitHub live content read failed; trying the published site copy.',e)}}try{const response=await fetch(new URL('data/site-content.json',document.baseURI),{cache:'no-store'});if(response.ok){const published=await response.json();window.arkData=merge(published);window.arkStorageSource='github-published';return window.arkData}}catch(e){console.warn('Published GitHub content unavailable; using built-in defaults.',e)}window.arkData=merge(window.arkData||{});window.arkStorageSource='built-in-defaults';return window.arkData};
  window.arkSave=async function(patch){const token=ghToken();if(!token)throw new Error('GitHub is disconnected in this browser session. Connect GitHub before saving.');let lastConflict=null;for(let attempt=0;attempt<3;attempt++){const current=await ghReadContent(token);if(!current||!current.content||!current.sha)throw new Error('Could not read the current GitHub content file. Nothing was saved.');let latest;try{latest=JSON.parse(ghDecode64(current.content))}catch(e){throw new Error('The saved GitHub content is not valid JSON. Nothing was changed.')}const next={...latest,...patch};validateWebsiteContent(next);const content=JSON.stringify(next,null,2)+'\n';try{const result=await ghRequest(ghApiUrl+'/contents/'+GH_PATH,token,{method:'PUT',headers:{'Content-Type':'application/json'},body:JSON.stringify({message:'Update Ark website content from Admin Panel',content:ghEncode64(content),sha:current.sha,branch:GH_BRANCH})});if(!result||!result.commit||!result.commit.sha)throw new Error('GitHub did not confirm the save. Please reload and verify before trying again.');window.arkData=merge(next);window.arkStorageSource='github-api';return window.arkData}catch(error){if(!String(error&&error.message||error).includes('GitHub content changed during this save')||attempt===2)throw error;lastConflict=error;await new Promise(resolve=>setTimeout(resolve,250*(attempt+1)));}}throw lastConflict||new Error('GitHub content changed repeatedly. Reload the Admin Panel and try again.')};
    window.escapeHtml=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  window.escapeAttr=s=>escapeHtml(s).replace(/`/g,'&#96;');
  window.formatMoney=n=>'₹'+Number(n||0).toLocaleString('en-IN',{useGrouping:false,maximumFractionDigits:2});
  window.parseRateParts=function(rate){
    if(!rate) return [];
    return String(rate).split('/').map(x=>x.trim()).filter(Boolean).map(x=>{
      const m=x.match(/(\d[\d,]*(?:\.\d+)?)/); if(!m)return null;
      const v=Number(m[1].replace(/,/g,'')); return Number.isFinite(v)?{raw:x,value:v}:null;
    }).filter(Boolean);
  };
  window.discountedRateParts=function(rate,pct){
    const p=parseRateParts(rate); if(!p.length)return null; const d=Math.max(0,Math.min(100,Number(pct)||0));
    return p.map(x=>({...x,discounted:Math.round(x.value*(100-d))/100}));
  };
  window.getActiveOffers=()=>Array.isArray(arkData.offers)?arkData.offers.filter(o=>o&&(o.active===true||o.active==='true'||o.active===1)):[];
  window.offerApplies=function(o,item){
    if(!o||!item)return false;
    if(o.type==='percentage'){
      const scope=o.scopeType||o.scope||'all';
      if(scope==='all'||scope==='all-menu-rates')return true;
      if(scope==='category')return item.category===o.category;
      if(scope==='services')return (o.serviceNames||[]).includes(item.name);
      return false;
    }
    if(o.type==='special'){
      const scope=o.scopeType||o.scope||'all';
      if(scope==='all')return true;
      if(scope==='category')return item.category===o.category;
      if(scope==='services')return (o.serviceNames||[]).includes(item.name);
    }
    return false;
  };
  window.getApplicableOffers=function(name){
    const item=(arkData.menu||[]).find(x=>x.name===name); if(!item)return getActiveOffers();
    return getActiveOffers().filter(o=>offerApplies(o,item));
  };
  window.rateHtml=function(item){
    const rate=item&&item.rate?item.rate:'';
    if(!rate)return '<span class="rate-empty">Rate not supplied</span>';
    return '<span class="rate-normal">'+escapeHtml(rate)+'</span>';
  };
  window.WA_INQUIRY_MESSAGE='Hello The Ark Spa & Salon, I have an inquiry regarding your services.';
  window.WA_BOOKING_MESSAGE='Hello The Ark Spa & Salon, I would like to book an appointment.';
  window.wa=function(message){
    if(arkData.whatsappBookingEnabled===false){alert('WhatsApp Booking is currently turned OFF. Please use another available booking option.');return false;}
    const n=(arkData.whatsapp||DEFAULT.whatsapp).replace(/\D/g,'');
    if(!n){alert('WhatsApp contact number is not configured.');return false;}
    window.open('https://wa.me/91'+n+'?text='+encodeURIComponent(message||window.WA_INQUIRY_MESSAGE),'_blank','noopener');
    return true;
  };
  window.callArk=()=>{location.href='tel:'+(arkData.phone||DEFAULT.phone)};
  window.mapArk=()=>window.open('https://www.google.com/maps/search/?api=1&query='+encodeURIComponent(arkData.address||DEFAULT.address),'_blank','noopener');
  window.socialIcon=function(key){const a='<svg viewBox="0 0 24 24" aria-hidden="true">';const z='</svg>';if(key==='instagram')return a+'<rect x="3" y="3" width="18" height="18" rx="5" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="12" cy="12" r="4" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="17.5" cy="6.5" r="1" fill="currentColor"/>'+z;if(key==='facebook')return a+'<path d="M14 8h3V4h-3c-3.3 0-5 2-5 5v3H6v4h3v5h4v-5h3.2l.8-4H13V9c0-.7.3-1 1-1Z" fill="currentColor"/>'+z;if(key==='youtube')return a+'<path d="M21 8.2a2.7 2.7 0 0 0-1.9-1.9C17.4 6 12 6 12 6s-5.4 0-7.1.3A2.7 2.7 0 0 0 3 8.2 28 28 0 0 0 2.7 12 28 28 0 0 0 3 15.8a2.7 2.7 0 0 0 1.9 1.9C6.6 18 12 18 12 18s5.4 0 7.1-.3a2.7 2.7 0 0 0 1.9-1.9 28 28 0 0 0 .3-3.8 28 28 0 0 0-.3-3.8Z" fill="currentColor"/><path d="m10 9 5 3-5 3V9Z" fill="#073f2d"/>'+z;if(key==='x')return a+'<path d="M5 4h4.2l3.2 4.5L16.2 4H19l-5.4 6.2L19.5 20h-4.2l-3.7-5-4.4 5H4.5l5.8-6.7L5 4Zm3.1 2 7.7 12h1.1L9.2 6H8.1Z" fill="currentColor"/>'+z;return a+'<path d="M12 2a10 10 0 0 0-8.6 15.1L2 22l5-1.3A10 10 0 1 0 12 2Zm0 18a8 8 0 0 1-4-1.1l-.3-.2-2.9.8.8-2.8-.2-.3A8 8 0 1 1 12 20Z" fill="currentColor"/><path d="M9.3 7.5c-.2-.4-.4-.4-.7-.4h-.6c-.2 0-.5.1-.7.3-.2.3-.8.8-.8 2s.8 2.3.9 2.5c.1.2 1.5 2.5 3.7 3.4 1.8.7 2.2.6 2.6.6.4 0 1.3-.5 1.5-1 .2-.5.2-.9.1-1-.1-.1-.3-.2-.7-.4-.4-.2-1.3-.7-1.5-.7-.2-.1-.4-.1-.6.2-.2.4-.5.7-.6.9-.1.2-.3.2-.6.1-.3-.1-1-.4-1.8-1.1-.7-.6-1.1-1.4-1.2-1.6-.1-.2 0-.3.1-.5l.4-.5c.1-.2.1-.3 0-.5l-.5-1.3Z" fill="currentColor"/>'+z};
  window.socialLabel=function(key){return ({instagram:'Instagram',facebook:'Facebook',youtube:'YouTube',x:'X / Twitter'})[key]||key};
  window.validateSocialUrl=function(key,value){try{const u=new URL(String(value||'').trim()); if(!/^https?:$/.test(u.protocol))return false; const h=u.hostname.toLowerCase().replace(/^www\./,''); if(key==='instagram')return h==='instagram.com'||h.endsWith('.instagram.com'); if(key==='facebook')return h==='facebook.com'||h.endsWith('.facebook.com')||h==='fb.com'||h.endsWith('.fb.com'); if(key==='youtube')return h==='youtube.com'||h.endsWith('.youtube.com')||h==='youtu.be'||h.endsWith('.youtu.be'); if(key==='x')return h==='x.com'||h.endsWith('.x.com')||h==='twitter.com'||h.endsWith('.twitter.com'); return false;}catch(e){return false}};
  window.renderSocials=function(container){
    if(!container)return;
    const keys=['instagram','facebook','youtube','x'];
    container.innerHTML=keys.map(k=>{const href=arkData.social&&arkData.social[k]?String(arkData.social[k]).trim():'';const valid=href&&validateSocialUrl(k,href);const icon=socialIcon(k);if(valid)return '<span class="social-icon social-'+k+'" aria-label="'+socialLabel(k)+'" title="'+socialLabel(k)+'">'+icon+'<a class="social-link" href="'+escapeAttr(href)+'" target="_blank" rel="noopener" aria-label="'+socialLabel(k)+'" title="'+socialLabel(k)+'"></a></span>';return '<span class="social-icon social-'+k+' social-inactive" aria-disabled="true" aria-label="'+socialLabel(k)+'" title="'+socialLabel(k)+' — link not added yet">'+icon+'</span>'}).join('');
  };
  window.renderHero=function(){
    const h=arkData.hero||ARK_DEFAULT.hero;
    const url=h.customImage&&h.imageUrl?h.imageUrl:ARK_DEFAULT.brand.heroImage;
    document.querySelectorAll('.hero').forEach(el=>{
      el.setAttribute('data-ark-custom',h.customImage&&h.imageUrl?'1':'0');
      el.style.setProperty('background-image','url("'+String(url).replace(/"/g,'\\\"')+'")','important');
      const isMobile=window.matchMedia('(max-width:760px)').matches;
      const cfg=isMobile?(h.mobile||ARK_DEFAULT.hero.mobile):(h.desktop||ARK_DEFAULT.hero.desktop);
      const zoom=Number(cfg.zoom||100);
      if(h.customImage){
        el.style.setProperty('background-size','auto '+zoom+'%','important');
        el.style.setProperty('background-position',Number(cfg.x||50)+'% '+Number(cfg.y||50)+'%','important');
      }else{
        el.style.removeProperty('background-size');
        el.style.removeProperty('background-position');
      }
      const els=h.elements||ARK_DEFAULT.hero.elements;
      ['welcome','title','tagline','desc','buttons'].forEach(k=>{
        const node=el.querySelector('.hero-'+k); if(!node)return;
        const p=(els[k]&&els[k][isMobile?'mobile':'desktop'])||{x:0,y:0};
        node.style.setProperty('--ark-hero-x',Number(p.x||0)+'px');
        node.style.setProperty('--ark-hero-y',Number(p.y||0)+'px');
        node.style.setProperty('--ark-hero-scale',Number(p.scale||1));
      });
    });
  };
  window.addEventListener('resize',()=>{try{renderHero()}catch(e){}});
  window.renderBrand=function(){
    const fallback=DEFAULT.brand.logoUrl;
    const candidate=String((arkData.brand&&arkData.brand.logoUrl)||fallback).trim()||fallback;
    document.querySelectorAll('[data-brand-logo]').forEach(el=>{
      if(el.dataset.logoPending===candidate)return;
      el.dataset.logoPending=candidate;
      const test=new Image();
      test.onload=()=>{if(el.dataset.logoPending===candidate){el.src=candidate;el.dataset.logoLoaded=candidate;el.onerror=null}};
      test.onerror=()=>{if(el.dataset.logoPending===candidate&&el.dataset.logoLoaded!==fallback){el.src=fallback;el.dataset.logoLoaded=fallback;el.onerror=null}};
      test.src=candidate;
    });
    document.querySelectorAll('[data-brand-name]').forEach(el=>el.textContent='THE ARK');
    document.querySelectorAll('[data-brand-tagline]').forEach(el=>el.textContent=arkData.brand.tagline);
  };
  function applyManagedContent(root,cfg){
    if(!root||!cfg||typeof cfg!=='object')return;
    const setText=(selector,key)=>{const node=root.querySelector(selector);const value=String(cfg[key]||'').trim();if(node&&value)node.textContent=value};
    setText('[data-website-heading]','heading');
    setText('[data-website-subheading]','subheading');
    setText('[data-website-description]','description');
    const paragraphs=String(cfg.paragraphs||'').trim();
    const paragraphNode=root.querySelector('[data-website-paragraphs]');
    if(paragraphNode&&paragraphs){paragraphNode.textContent=paragraphs;paragraphNode.style.whiteSpace='pre-line';}
    const button=root.querySelector('[data-website-button]');
    if(button){
      if(String(cfg.buttonText||'').trim())button.textContent=cfg.buttonText;
      if(String(cfg.buttonLink||'').trim()&&/^(https?:\/\/|\/|\.\/|#)/i.test(cfg.buttonLink)){
        button.removeAttribute('data-call');
        button.removeAttribute('data-wa');
        button.onclick=null;
        button.href=cfg.buttonLink;
      }
    }
    const image=(root.nodeType===1&&root.matches('[data-website-image]'))?root:root.querySelector('[data-website-image]');
    const imageUrl=String(cfg.imageUrl||'').trim();
    if(image&&imageUrl&&(/^(https?:\/\/|assets\/)/i.test(imageUrl))){
      if(image.tagName==='IMG')image.src=imageUrl;
      else {image.style.backgroundImage='url("'+imageUrl.replace(/"/g,'')+'")';image.style.backgroundSize='cover';image.style.backgroundPosition='center';}
    }
  }
  function applyManagedWebsiteContent(){
    const file=(location.pathname.split('/').pop()||'index.html').toLowerCase();
    const pageKey=({ 'index.html':'home','about.html':'aboutus','services.html':'services','offers.html':'offers','contact.html':'contact','gallery.html':'other' })[file];
    const pages=arkData.websiteContent||{};
    if(pageKey)applyManagedContent(document,pages[pageKey]);
    const therapyRoot=document.querySelector('[data-website-section="therapies"]');
    if(therapyRoot)applyManagedContent(therapyRoot,pages.therapies);
  }
  let siteContentListener=null;
  window.applyArkSiteData=function(){
    renderBrand();
    applyManagedWebsiteContent();
    try{renderHero();}catch(e){console.warn('Hero refresh skipped:',e)}
    document.querySelectorAll('[data-phone]').forEach(e=>{e.textContent=arkData.phone;if(e.tagName==='A')e.href='tel:'+arkData.phone});
    document.querySelectorAll('[data-email]').forEach(e=>{e.textContent=arkData.email||'';if(e.tagName==='A'&&arkData.email)e.href='mailto:'+arkData.email});
    document.querySelectorAll('[data-address]').forEach(e=>e.textContent=arkData.address);
    const hours=arkData.businessHours||DEFAULT.businessHours;
    document.querySelectorAll('[data-opening-days]').forEach(e=>e.textContent=hours.days||DEFAULT.businessHours.days);
    document.querySelectorAll('[data-opening-label]').forEach(e=>e.textContent=hours.isOpen===false?'Closed':'Open '+(hours.days||DEFAULT.businessHours.days));
    document.querySelectorAll('[data-opening-hours]').forEach(e=>e.textContent=hours.isOpen===false?(hours.specialHours||'Currently closed'):(hours.openingTime||DEFAULT.businessHours.openingTime)+' – '+(hours.closingTime||DEFAULT.businessHours.closingTime));
    document.querySelectorAll('[data-special-hours]').forEach(e=>{e.textContent=hours.specialHours||'';e.hidden=!String(hours.specialHours||'').trim()});
    document.querySelectorAll('[data-footer-heading]').forEach(e=>e.textContent=arkData.footer.heading||'The Ark Spa & Salon');
    document.querySelectorAll('[data-footer-copyright]').forEach(e=>e.textContent=arkData.footer.copyright||'');
    document.querySelectorAll('[data-footer-contact]').forEach(e=>{e.textContent=arkData.footer.contactInfo||'';e.hidden=!String(arkData.footer.contactInfo||'').trim()});
    document.querySelectorAll('[data-footer-links]').forEach(container=>{
      container.replaceChildren();
      String(arkData.footer.linksText||'').split(/\r?\n/).map(x=>x.trim()).filter(Boolean).forEach(line=>{
        const parts=line.split('|');const label=(parts[0]||'').trim();const href=(parts[1]||parts[0]||'').trim();
        if(!label||!href||!/^(https?:\/\/|\/|\.\/|#)/i.test(href))return;
        const a=document.createElement('a');a.textContent=label;a.href=href;
        if(/^https?:\/\//i.test(href)){a.target='_blank';a.rel='noopener noreferrer';}
        container.appendChild(a);
      });
    });
    document.querySelectorAll('[data-email]').forEach(e=>{const empty=!String(arkData.email||'').trim();if(e.parentElement&&e.parentElement.tagName==='P')e.parentElement.hidden=empty;else e.hidden=empty});
    const mapUrl=String(arkData.mapUrl||'https://maps.app.goo.gl/U3sPNq8YrgPUK1789');
    document.querySelectorAll('[data-map]').forEach(a=>{a.href=mapUrl;a.removeAttribute('onclick')});
    document.querySelectorAll('[data-footer-about]').forEach(e=>e.textContent=arkData.footer.about);
    document.querySelectorAll('[data-socials]').forEach(renderSocials);
    document.querySelectorAll('[data-call]').forEach(a=>a.onclick=e=>{e.preventDefault();callArk()});
    document.querySelectorAll('[data-map]').forEach(a=>a.onclick=e=>{e.preventDefault();mapArk()});
    document.querySelectorAll('[data-wa]').forEach(a=>{a.onclick=e=>{e.preventDefault();wa(a.dataset.wa||'Hello The Ark Spa & Salon, I would like to book an appointment.')}});
    document.querySelectorAll('[data-book]').forEach(a=>a.href='appointment.html');
    try{if(typeof renderMenu==='function')renderMenu();}catch(e){console.warn('Menu refresh skipped:',e)}
    try{if(typeof renderHomeGallery==='function')renderHomeGallery();}catch(e){console.warn('Home gallery refresh skipped:',e)}
    try{if(typeof renderHomeOffers==='function')renderHomeOffers();}catch(e){console.warn('Home offers refresh skipped:',e)}
    window.dispatchEvent(new CustomEvent('arkSiteDataUpdated',{detail:window.arkData}));
  };
  window.initSite=async function(){
    await arkLoad();
    applyArkSiteData();
  };
  window.toggleMobileNav=function(){document.getElementById('mobileDrawer')?.classList.toggle('show')};
  window.closeMobileNav=function(){document.getElementById('mobileDrawer')?.classList.remove('show')};
  window.openBookingChooser=function(){
    const whatsappEnabled=arkData.whatsappBookingEnabled!==false;
    const formEnabled=arkData.websiteAppointmentsEnabled===true||(window.__ARK_OWNER_APP__===true&&arkData.appBookingEnabled===true);
    if(!whatsappEnabled&&!formEnabled){alert('Online booking is currently unavailable. Please call The Ark Spa & Salon.');return;}
    if(whatsappEnabled&&!formEnabled){wa(window.WA_BOOKING_MESSAGE);return;}
    if(formEnabled&&!whatsappEnabled){if(window.__ARK_OWNER_APP__===true){window.dispatchEvent(new CustomEvent('ark:owner-open-appointment-popup',{detail:{url:'appointment.html?ownerAppPopup=1'}}));return;}location.href='appointment.html';return;}
    const m=document.createElement('div');m.className='modal show';m.innerHTML=`<div class="modal-box booking-choice"><button class="close">×</button><div class="choice-logo"><img src="${escapeAttr(arkData.brand.logoUrl||DEFAULT.brand.logoUrl)}" alt="The Ark logo"></div><h3>Book Your Appointment</h3><p>Choose how you would like to book.</p><div class="choice-grid"><button class="choice-card" data-choice="website"><span>📅</span><b>Website Appointment</b></button><button class="choice-card" data-choice="wa"><span>💬</span><b>WhatsApp Appointment</b></button></div></div>`;
    m.querySelector('.close').onclick=()=>m.remove();m.addEventListener('click',e=>{const c=e.target.closest('[data-choice]');if(!c)return;m.remove();if(c.dataset.choice==='website')location.href='appointment.html';else wa(window.WA_BOOKING_MESSAGE)});document.body.appendChild(m);
  };
  window.ARK_DEFAULT=DEFAULT;
})();
