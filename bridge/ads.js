/* Generic JavaScript API; works with local games and ordinary browsers (no ads). */
(function () {
  'use strict';
  if (window.top !== window || window.GameAds) return;
  var channel=window.NativeAds, supported=!!channel&&typeof channel.postMessage==='function';
  var pending=new Map(), listeners=new Set(), sequence=0, handshake=null;
  function failure(code){return {ok:false,event:'error',terminal:true,code:code};}
  function receive(message){
    var e;try{e=JSON.parse(message.data);}catch(_){return;}
    if(e.v!==1||typeof e.event!=='string')return;
    listeners.forEach(function(fn){try{fn(e);}catch(err){console.error(err);}});
    if(e.terminal&&pending.has(e.id)){var p=pending.get(e.id);pending.delete(e.id);clearTimeout(p.timer);p.resolve(e);}
  }
  if(supported)channel.onmessage=receive;
  function call(action,payload,timeout){
    if(!supported)return Promise.resolve(failure('UNSUPPORTED'));
    var id='r_'+Date.now()+'_'+(++sequence)+'_'+Math.random().toString(36).slice(2);
    return new Promise(function(resolve){
      var timer=setTimeout(function(){pending.delete(id);resolve(failure('TIMEOUT'));},timeout||30000);
      pending.set(id,{resolve:resolve,timer:timer});
      try{channel.postMessage(JSON.stringify(Object.assign({},payload||{},{v:1,id:id,action:action})));}
      catch(_){clearTimeout(timer);pending.delete(id);resolve(failure('BRIDGE_ERROR'));}
    });
  }
  function hello(refresh){if(refresh===true)handshake=null;if(!handshake)handshake=call('hello',{},5000).then(function(r){if(!r.ok)handshake=null;return r;});return handshake;}
  function cmd(action,payload,timeout){return hello().then(function(h){return h.ok?call(action,payload,timeout):h;});}
  function load(placement){return cmd('load',{placement:placement});}
  function show(placement,gameContext){return cmd('show',{placement:placement,gameContext:gameContext||''},180000);}
  async function loadAndShow(placement,context){var r=await load(placement);return r.ok?show(placement,context):r;}
  window.GameAds=Object.freeze({supported:supported,hello:hello,load:load,show:show,loadAndShow:loadAndShow,
    status:function(placement){return cmd('status',{placement:placement},5000);},
    hide:function(placement){return cmd('hide',{placement:placement},5000);},
    destroy:function(placement){return cmd('destroy',{placement:placement},5000);},
    getConsent:function(){return cmd('getConsent',{},5000);},
    setConsent:function(value){return typeof value==='boolean'?cmd('setConsent',{value:value},5000):Promise.resolve(failure('BAD_REQUEST'));},
    getPendingRewards:function(){return cmd('getPendingRewards',{},5000);},
    ackReward:function(id){return cmd('ackReward',{transactionId:id},5000);},
    rewarded:function(placement,context){return loadAndShow(placement,context);},
    interstitial:function(placement){return loadAndShow(placement);},
    banner:function(placement){return loadAndShow(placement);},
    native:function(placement){return loadAndShow(placement);},
    loadNativeBatch:function(placement,count){return cmd('loadNativeBatch',{placement:placement,count:count});},
    playPreRoll:function(placement,contentKey){return cmd('playPreRoll',{placement:placement,contentKey:contentKey},300000);},
    showAppOpen:function(placement){return cmd('showAppOpen',{placement:placement},180000);},
    onEvent:function(fn){if(typeof fn!=='function')throw new TypeError('listener');listeners.add(fn);return function(){listeners.delete(fn);};}
  });
})();
