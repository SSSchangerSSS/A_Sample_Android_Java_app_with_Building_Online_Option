(function(){
  'use strict';
  if(window.GameMarket)return;
  var native=window.NativeMarket, supported=!!native&&typeof native.postMessage==='function', seq=0, pending=new Map();
  function fail(code){return {ok:false,code:code};}
  if(supported)native.onmessage=function(msg){try{var r=JSON.parse(msg.data),p=pending.get(r.id);if(r.v!==1||!p)return;clearTimeout(p.timer);pending.delete(r.id);p.resolve(r);}catch(e){}};
  function call(action,data,timeout){if(!supported)return Promise.resolve(fail('UNSUPPORTED'));var id=Date.now()+'-'+(++seq)+'-'+Math.random().toString(36).slice(2);return new Promise(function(resolve){var timer=setTimeout(function(){pending.delete(id);resolve(fail('TIMEOUT'));},timeout||50000);pending.set(id,{resolve:resolve,timer:timer});try{native.postMessage(JSON.stringify(Object.assign({},data||{},{v:1,id:id,action:action})));}catch(e){clearTimeout(timer);pending.delete(id);resolve(fail('BRIDGE_ERROR'));}});}
  window.GameMarket=Object.freeze({supported:supported,hello:function(){return call('hello',{},5000);},openApp:function(){return call('openApp',{},5000);},openDeveloper:function(){return call('openDeveloper',{},5000);},rate:function(){return call('rate',{},5000);},update:function(){return call('update',{},5000);},email:function(){return call('email',{},5000);},connect:function(){return call('connect');},query:function(){return call('query');},restore:function(){return call('query');},purchase:function(sku){return call('purchase',{sku:sku},310000);},consume:function(token){return call('consume',{token:token,delivered:true});}});
})();
