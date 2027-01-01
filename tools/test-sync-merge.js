const fs=require('fs'),vm=require('vm'),crypto=require('crypto').webcrypto;
const path=require('path');
const code=fs.readFileSync(path.join(__dirname,'../app/src/main/assets/www/sync.js'),'utf8');
const server={};
function makeDevice(name, S, journey, durableState) {
  const ls=new Map(); if(durableState) ls.set('rafiq_sync_state',JSON.stringify(durableState));
  class Storage { getItem(k){return ls.has(k)?ls.get(k):null;} setItem(k,v){ls.set(k,String(v));} removeItem(k){ls.delete(k);} }
  const localStorage=new Storage();
  const listeners=[];
  const RafiqSync={addEventListener(type,fn){if(type==='message')listeners.push(fn);},postMessage(text){const req=JSON.parse(text); setTimeout(()=>{
    let response;
    if(req.op==='pull') response={id:req.id,ok:true,rows:Object.keys(server).sort().map(domain=>({domain,payload:server[domain].payload,version:server[domain].version}))};
    else if(req.op==='push'){
      const cur=server[req.domain]; let result;
      if(req.baseVersion===0){ if(cur) result={out_status:'conflict',out_version:cur.version,out_payload:cur.payload,out_updated_at:new Date().toISOString()}; else {server[req.domain]={version:1,payload:req.payload};result={out_status:'ok',out_version:1,out_payload:null,out_updated_at:new Date().toISOString()};}}
      else if(!cur) result={out_status:'missing',out_version:0,out_payload:null,out_updated_at:null};
      else if(cur.version!==req.baseVersion) result={out_status:'conflict',out_version:cur.version,out_payload:cur.payload,out_updated_at:new Date().toISOString()};
      else {server[req.domain]={version:cur.version+1,payload:req.payload};result={out_status:'ok',out_version:cur.version+1,out_payload:null,out_updated_at:new Date().toISOString()};}
      response={id:req.id,ok:true,result};
    }
    listeners.forEach(fn=>fn({data:JSON.stringify(response)}));
  },0);}};
  const els={}; const body={appendChild(el){if(el.id)els[el.id]=el;}};
  const document={hidden:false,body,head:{appendChild(){}},addEventListener(){},getElementById(id){return els[id]||null;},createElement(){return {id:'',style:{},set textContent(v){this._text=v;},get textContent(){return this._text||''}};}};
  const window={__rmApp:{S:Object.assign({tab:'home'},S),save(){},render(){}},__rmJourney:{get(){return JSON.parse(JSON.stringify(journey||{}));},apply(v){journey=JSON.parse(JSON.stringify(v));}},RafiqSync,localStorage,addEventListener(){},confirm(){return true;}};
  const ctx={window,localStorage,Storage,document,navigator:{onLine:true},crypto,Uint8Array,Promise,JSON,Math,Date,Array,Object,String,Number,Boolean,RegExp,Error,parseInt,console,
    setTimeout(fn,ms){ if(ms===1200) return 0; return setTimeout(fn,ms); },clearTimeout,
  };
  vm.createContext(ctx); vm.runInContext(code,ctx);
  window.__syncAuthChanged(true,'user-1');
  return {name,window,localStorage,ctx,getS(){return window.__rmApp.S;},getJourney(){return journey;},run(){return window.__rmSyncNow();},ls};
}
function assert(cond,msg){if(!cond)throw new Error(msg);}
(async()=>{
  const baseS={userName:'User',theme:'dark',prayers:{'2026-11-17':[true,false]},wlog:{},ach:{},kh:{},rz:{},rm:{},rmq:{},qd:{},wp:{},tasbeeh:{'2026-11-17':5},adh:{'2026-11-17':{morning:2}},sessions:[{id:'s1'}],target:33,dhikr:1,fav:['star-a'],bm:[],bmp:{},fv:[]};
  const d1=makeDevice('d1',JSON.parse(JSON.stringify(baseS)),{name:'Journey',day:2,last:'2026-11-17',cel:1,dt:{'1':'2026-11-17'}});
  await d1.run();
  assert(server.dhikr && server.dhikr.payload.tasbeehByDevice,'device1 dhikr pushed');
  assert(d1.getS().tasbeeh['2026-11-17']===5,'device1 local counter');
  const d2S=JSON.parse(JSON.stringify(baseS)); d2S.tasbeeh={'2026-11-17':7}; d2S.adh={'2026-11-17':{morning:3}}; d2S.sessions=[{id:'s2'}]; d2S.fav=['star-b']; d2S.target=50; d2S.prayers={'2026-11-17':[false,true]}; d2S.wlog={'2026-11-17':9};
  const d2=makeDevice('d2',d2S,{name:'',day:5,last:'2026-11-18',cel:2,dt:{'2':'2026-11-18'}});
  await d2.run();
  assert(d2.getS().tasbeeh['2026-11-17']===12,'independent device counts add');
  assert(server.dhikr.payload.tasbeehByDevice,'server stores per-device contributions');
  const agg=Object.values(server.dhikr.payload.tasbeehByDevice).reduce((sum,v)=>sum+(v['2026-11-17']||0),0);
  assert(agg===12,'server aggregate is 12');
  // A restored backup carries the durable aggregate baseline, so it does not re-add old totals.
  const durable=JSON.parse(d2.localStorage.getItem('rafiq_sync_state'));
  const restore=makeDevice('restore',JSON.parse(JSON.stringify(d2.getS())),d2.getJourney(),durable);
  await restore.run();
  const agg2=Object.values(server.dhikr.payload.tasbeehByDevice).reduce((sum,v)=>sum+(v['2026-11-17']||0),0);
  assert(agg2===12,'restored backup does not duplicate counters');
  // New increments since the backup are added as a new device contribution.
  restore.getS().tasbeeh['2026-11-17']=14;
  await restore.run();
  const agg3=Object.values(server.dhikr.payload.tasbeehByDevice).reduce((sum,v)=>sum+(v['2026-11-17']||0),0);
  assert(agg3===14,'post-backup increments add once');
  // A tombstone from one device removes a favorite from another device on next sync.
  const d2fav=d2.getS(); d2fav.fav=[]; await d2.run();
  await d1.run();
  assert(!d1.getS().fav.includes('star-a'),'favorite tombstone propagated');
  // Boolean prayer completion merges with OR.
  assert(d1.getS().prayers['2026-11-17'][0]===true && d1.getS().prayers['2026-11-17'][1]===true,'prayer boolean OR merge retained');
  assert(d1.getS().wlog['2026-11-17']===9,'progress numeric max merge retained');
  assert(d1.getJourney().day===5,'profile day max retained');
  assert(d1.getS().target===50,'dhikr target follows latest setting');
  d1.getS().target=20; await d1.run(); assert(server.dhikr.payload.target===20,'dhikr target can be reduced by newer preference');
  console.log('SYNC_HARNESS_OK',Object.keys(server).join(','),'dhikr_total',agg3);
})().catch(e=>{console.error(e.stack);process.exit(1);});
