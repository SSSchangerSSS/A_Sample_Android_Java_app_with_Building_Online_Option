const assert=require('node:assert/strict'), fs=require('node:fs'), vm=require('node:vm');
const src=fs.readFileSync(require('node:path').join(__dirname,'../bridge/ads.js'),'utf8');
function setup(native){const window={NativeAds:native};window.top=window;vm.runInNewContext(src,{window,console,setTimeout,clearTimeout,Map,Set,Promise,Date,Math,JSON,Object});return window.GameAds;}
(async()=>{
 let offline=setup(undefined);assert.equal(offline.supported,false);assert.equal((await offline.show('revive','run1')).code,'UNSUPPORTED');
 let sent=[];const channel={postMessage(raw){const q=JSON.parse(raw);sent.push(q);queueMicrotask(()=>channel.onmessage({data:JSON.stringify({v:1,id:q.id,event:q.action==='show'?'closed':q.action,terminal:true,ok:true})}));}};
 let ads=setup(channel);assert.equal(ads.supported,true);let events=[];let off=ads.onEvent(e=>events.push(e.event));await ads.rewarded('revive','run1');assert.deepEqual(sent.map(s=>s.action),['hello','load','show']);assert.equal(sent[2].gameContext,'run1');assert.equal(sent[2].placement,'revive');channel.onmessage({data:JSON.stringify({v:1,event:'reward_earned',rewardTransactionId:'tx',terminal:false})});assert(events.includes('reward_earned'));off();let n=events.length;await ads.status('revive');assert.equal(events.length,n);assert.equal((await ads.setConsent('true')).code,'BAD_REQUEST');console.log('JS tests passed: offline, handshake, load/show, receipt event, unsubscribe, consent validation');
})().catch(e=>{console.error(e);process.exitCode=1;});
