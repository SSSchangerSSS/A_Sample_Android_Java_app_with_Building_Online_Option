(function(){
  'use strict';
  var ads=window.GameAds, log=document.getElementById('log'), el=id=>document.getElementById(id);
  var run=localStorage.getItem('demoContext')||newRun(), level=1, queue=Promise.resolve(), lastHello=null;
  var formats=[
    {key:'revive',title:'ویدئوی جایزه‌دار • احیا',format:'rewarded',description:'یک احیا؛ فقط پس از رویداد reward_earned.'},
    {key:'double_coins',title:'ویدئوی جایزه‌دار • سکه',format:'rewarded',description:'۱۰۰ سکه آزمایشی پس از callback معتبر.'},
    {key:'level_end',title:'تبلیغ میان‌صفحه‌ای',format:'interstitial',description:'پایان مرحله و ادامه بازی، حتی در صورت نبود تبلیغ.'},
    {key:'menu_banner',title:'بنر 320 × 50',format:'banner',description:'بنر بومی پایین WebView؛ قابلیت آزادسازی دارد.'},
    {key:'menu_native',title:'تبلیغ همسان (تصویر / ویدئو)',format:'native',description:'محتوا را SDK تعیین می‌کند؛ نوع خلاقه قابل تضمین نیست.'},
    {key:'video_preroll',title:'PreRoll / IMA',format:'preroll',description:'تبلیغ پیش از ویدئوی نمونه رسمی؛ بدون جایزه.'}
  ];
  function newRun(){var c='run_'+Date.now()+'_'+Math.random().toString(36).slice(2);localStorage.setItem('demoContext',c);return c;}
  function context(){el('ctx').textContent=run;el('level').textContent=level;}
  function report(e,source){log.textContent=(new Date().toISOString().slice(11,23)+' '+(source||'EVENT')+' '+JSON.stringify(e)+'\n'+log.textContent).slice(0,40000);}
  function showState(k,e){var s=el('state_'+k);if(s)s.textContent=e.code||e.state||e.event||'—';}
  function showHello(h){if(!h.ok){el('bridgeState').textContent='Bridge: '+(h.code||'ERROR');return;}lastHello=h;el('bridgeState').textContent='Bridge: connected | '+h.mode+' | consent: '+h.consent+' | init: '+h.initialized;el('caps').textContent=Object.keys(h.capabilities||{}).map(k=>k+': '+h.capabilities[k]).join(' | ');}
  function bind(button,fn){button.addEventListener('click',async function(){if(button.disabled)return;button.disabled=true;try{var result=await fn();if(result)report(result,'RESULT');}catch(e){report({error:String(e)},'LOCAL');}finally{button.disabled=false;}});}
  function command(k,fn){return async function(){if(!ads)return {ok:false,code:'UNSUPPORTED'};var r=await fn();showState(k,r);return r;};}
  function addButton(parent,label,fn,primary){var b=document.createElement('button');b.textContent=label;if(primary)b.className='primary';parent.appendChild(b);bind(b,fn);}
  formats.forEach(function(f){var a=document.createElement('article'),h=document.createElement('h2'),p=document.createElement('p'),s=document.createElement('span'),row=document.createElement('div');h.textContent=f.title;p.textContent=f.description;s.id='state_'+f.key;s.className='state';s.textContent='IDLE';row.className='row';a.append(h,p,s,row);el('formats').appendChild(a);
    function show(){return ads.show(f.key,run);}
    if(f.format==='preroll')addButton(row,'پخش ویدئو با تبلیغ',command(f.key,()=>ads.playPreRoll(f.key,'intro')),true);
    else {
      addButton(row,'Load',command(f.key,()=>ads.load(f.key)));
      addButton(row,'Show',command(f.key,show));
      addButton(row,f.format==='interstitial'?'پایان مرحله':'Load + Show',command(f.key,async()=>{
        var r; if(f.format==='rewarded')r=await ads.rewarded(f.key,run);else if(f.format==='interstitial'){r=await ads.interstitial(f.key);if(r.code!=='TIMEOUT'&&r.code!=='BUSY'&&r.code!=='NOT_FOREGROUND'){level++;context();}}else if(f.format==='native')r=await ads.native(f.key);else r=await ads.banner(f.key);return r;
      }),true);
      if(f.format==='banner'||f.format==='native'){addButton(row,'Hide',command(f.key,()=>ads.hide(f.key)));addButton(row,'Destroy',command(f.key,()=>ads.destroy(f.key)));}
    }
    addButton(row,'Status',command(f.key,()=>ads.status(f.key)));
  });
  context();
  if(!ads||!ads.supported){el('bridgeState').textContent='UNSUPPORTED — این صفحه باید داخل APK اجرا شود.';el('caps').textContent='No native bridge. No test ads in ordinary browser.';document.querySelectorAll('button').forEach(b=>b.disabled=true);return;}
  // Transaction id and wallet are updated atomically. Closing the ad never credits rewards.
  var dbPromise=new Promise(function(resolve,reject){var req=indexedDB.open('game-demo-ledger',1);req.onupgradeneeded=function(){req.result.createObjectStore('state');req.result.createObjectStore('receipts');};req.onsuccess=function(){resolve(req.result);};req.onerror=function(){reject(req.error);};});
  async function refresh(){var db=await dbPromise;var t=db.transaction('state','readonly');var req=t.objectStore('state').get('wallet');req.onsuccess=function(){var w=req.result||{coins:0,revives:0};el('coins').textContent=w.coins;el('revives').textContent=w.revives;};}
  async function apply(r){var db=await dbPromise;if(!r.rewardTransactionId||!Number.isInteger(r.rewardAmount)||r.rewardAmount<=0)throw Error('Invalid receipt');await new Promise(function(resolve,reject){var t=db.transaction(['state','receipts'],'readwrite');var receipts=t.objectStore('receipts'),state=t.objectStore('state');var check=receipts.get(r.rewardTransactionId);check.onsuccess=function(){if(check.result)return;var req=state.get('wallet');req.onsuccess=function(){var w=req.result||{coins:0,revives:0};if(r.rewardKind==='coins')w.coins+=r.rewardAmount;else if(r.rewardKind==='revive')w.revives+=r.rewardAmount;else {t.abort();return;}state.put(w,'wallet');receipts.put(r,r.rewardTransactionId);};};t.oncomplete=resolve;t.onabort=function(){reject(t.error||Error('Reward transaction aborted'));};t.onerror=function(){reject(t.error);};});await refresh();var ack=await ads.ackReward(r.rewardTransactionId);report(ack,'ACK');return ack;}
  function enqueue(r){queue=queue.then(()=>apply(r)).catch(e=>report({error:String(e)},'STORAGE'));return queue;}
  async function recover(){var p=await ads.getPendingRewards();if(p.ok)for(var r of p.rewards||[])await enqueue(r);return p;}
  ads.onEvent(function(e){report(e);if(e.placement)showState(e.placement,e);if(e.event==='reward_earned')enqueue(e);if(e.event==='foreground')recover().catch(e=>report({error:String(e)},'LOCAL'));if(e.event==='initialized'&&lastHello){lastHello.initialized=true;showHello(lastHello);}if(e.event==='consent_changed'&&lastHello){lastHello.consent=e.consent;showHello(lastHello);}});
  bind(el('allow'),()=>ads.setConsent(true));bind(el('deny'),()=>ads.setConsent(false));bind(el('consent'),()=>ads.getConsent());bind(el('hello'),async()=>{var h=await ads.hello(true);showHello(h);return h;});bind(el('newRun'),()=>{run=newRun();context();});bind(el('recover'),recover);bind(el('clear'),()=>{log.textContent='';});bind(el('selectLog'),()=>{var range=document.createRange();range.selectNodeContents(log);var sel=window.getSelection();sel.removeAllRanges();sel.addRange(range);});bind(el('batch'),()=>ads.loadNativeBatch('menu_native',3));bind(el('appopen'),()=>ads.showAppOpen('app_open'));
  refresh().catch(e=>report({error:String(e)},'STORAGE'));ads.hello().then(showHello);recover().catch(e=>report({error:String(e)},'LOCAL'));
})();
