const APP_ORIGIN='https://appassets.androidplatform.net';
const RX=['❤️','👍','🤲','😮','😢','😀','😄','😁','😊','🙂','😉','😍','🥰','😘','😎','🤗','🙏','👏','💪','🤝','✌️','🧡','💚','💙','💜','🤍','🌿','🌸','⭐','✨','🔥','🎉','🎊','🌙','☀️','🕌','📖','🕋','🤔','😅','😭','😴','☺️','🌹','🍃','💐','🕊️'];
const LEVELS=["برونزي","فضي","ذهبي","بلاتيني","زمردي","ياقوتي","لؤلؤي","ألماسي","بنفسجي","فردوسي","عقيقي","فيروزي","زبرجدي","سماوي","مرجاني","كهرماني","نيلي","نوراني","كوارتز","توباز","أوبال","جاد","لازوردي","عاجي","نحاسي","فضي نجمي","أرجواني","ليموني","بحري","قرمزي","كحلي","ذهبي عتيق","وردي ملكي","زمردي ملكي","ياسميني","سرمدي","الفردوس الأعلى"];
const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const USER=/^[a-zA-Z0-9_.]{5,24}$/;
const HOUR=3600000;
const DAY=86400000;
const HHMM=/^([01]\d|2[0-3]):[0-5]\d$/;
const LIMIT=170000,UPLOAD_LIMIT=17000000;
const maxRows=20;
const readonly=new Set(['searchMsg','me','home','profile','photos','search','suggest','adminUsers','nameCheck','group','progress','history','moderation','modLog','settings']);
const READ_CREDIT={searchMsg:60,adminBans:25,adminBan:8,profileStories:40,stories:120,story:30,nameCheck:30,hideList:12,me:4,achievements:60,wird:30,tasbih:22,tadabbur:40,tPost:6,home:85,profile:8,search:8,suggest:20,adminUsers:250,group:18,history:260,progress:55,moderation:370,send:450,report:90,word:305,ticket:20,eraseProfile:500};
const WRITE_CREDIT={adminBan:6,edit:6,read:3,pollVote:4,mediaUp:40,storyPin:4,storyArchive:4,storyRemove:8,storyPost:14,storyLike:3,storyDelete:6,story:2,typing:1,hidePhoto:4,unhidePhoto:4,pin:4,wirdSet:4,wirdLog:3,tasbihAdd:2,registerDevice:2,saveProfile:9,refreshLevel:2,create:12,invite:4,join:6,decline:3,role:2,mute:3,unmute:2,saveSettings:3,notifyGroup:2,addPhoto:6,delPhoto:3,saveBanner:6,movePhoto:2,ban:8,editGroup:2,part:4,ticket:6,send:7,react:4,report:9,delete:15,block:12,word:4,resolve:15,eraseProfile:250};

class Fail extends Error{constructor(code,status=400){super(code);this.code=code;this.status=status;}}
const stop=(code,status)=>{throw new Fail(code,status);};
const json=(r,status=200)=>Response.json(r,{status,headers:{'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer'}});
const ok=data=>json({ok:true,data});
const err=(error,status)=>json({ok:false,error},status);
const stmt=(d,q,...v)=>d.prepare(q).bind(...v);
const list=async(d,q,...v)=>(await stmt(d,q,...v).all()).results;
const first=(d,q,...v)=>stmt(d,q,...v).first();
const exec=(d,q,...v)=>stmt(d,q,...v).run();
const id=v=>{if(typeof v!=='string'||!UUID.test(v))stop('bad_input');return v.toLowerCase();};
const clean=(v,max,{option=false,multiline=false}={})=>{if(typeof v!=='string')stop('bad_input');v=v.trim().normalize('NFC');if((!option&&!v)||v.length>max||/[\u202A-\u202E\u2066-\u2069\u200B\u200E\u200F]/u.test(v)||(multiline?/[\u0000-\u0008\u000B-\u001F\u007F]/u:/[\u0000-\u001F\u007F]/u).test(v))stop('bad_input');return v;};
const cleanUser=v=>{if(typeof v!=='string'||!USER.test(v))stop('bad_username');return v;};
const picture=(v,max)=>{if(typeof v!=='string'||v.length>max||!/^data:image\/jpeg;base64,\/9j\/[A-Za-z0-9+/]+={0,2}$/.test(v))stop('bad_image');return v;};
const changes=r=>Number(r.meta?.changes||0);
const dayKey=(offset=0)=>new Date(Date.now()+offset*60000).toISOString().slice(0,10);
const safeUser=r=>r?{id:r.id,username:r.username,name:r.name,photo:r.photo,level:r.level,banner:r.banner||null,seen:Number(r.last_seen||0)}:null;
const userSQL='SELECT id,username,name,photo,level,banner,bio,CASE WHEN EXISTS(SELECT 1 FROM user_settings us WHERE us.user_id=profiles.id AND us.last_seen_vis=0) THEN 0 ELSE last_seen END AS last_seen FROM profiles';
const normalize=s=>String(s).normalize('NFKC').toLowerCase().replace(/[\u064B-\u065F\u0670\u0640\u200C\u200D\uFEFF]/gu,'').replace(/[أإآٱ]/gu,'ا').replace(/ى/gu,'ي');
const words=s=>normalize(s).match(/[\p{L}\p{N}]+/gu)||[];
const phrase=s=>words(s).join(' ');
const memberSQL='SELECT role,slot FROM members WHERE group_id=? AND user_id=?';
async function limitedBody(req){
 if(!(req.headers.get('content-type')||'').toLowerCase().startsWith('application/json'))stop('bad_input',415);
 const declared=req.headers.get('content-length');if(declared!==null&&(!/^\d+$/.test(declared)||+declared>UPLOAD_LIMIT))stop('bad_input',413);
 if(!req.body)stop('bad_input');const rd=req.body.getReader(), dec=new TextDecoder('utf-8',{fatal:true});let total=0,out='';
 try{for(;;){const part=await rd.read();if(part.done)break;total+=part.value.byteLength;if(total>UPLOAD_LIMIT){await rd.cancel();stop('bad_input',413);}out+=dec.decode(part.value,{stream:true});}out+=dec.decode();const v=JSON.parse(out);if(total>LIMIT&&(!v||v.op!=='mediaUp'))stop('bad_input',413);return v;}catch(e){if(e instanceof Fail)throw e;stop('bad_input');}
}
async function verify(req,env){
 const auth=req.headers.get('authorization')||'';
 if(!/^Bearer [a-zA-Z0-9_.-]{20,5000}$/.test(auth))stop('signed_out',401);
 if(!/^https:\/\/[a-z0-9]+\.supabase\.co$/.test(env.AUTH_ORIGIN||'')||!env.AUTH_PUBLISHABLE_KEY)stop('unavailable',503);
 const target=env.AUTH_ORIGIN+'/auth/v1/user';let r;
 try { r=await fetch(target,{headers:{apikey:env.AUTH_PUBLISHABLE_KEY,Authorization:auth},redirect:'manual',signal:AbortSignal.timeout(6000)}); }catch(e){stop('offline',503);}
 if(r.status===400||r.status===401||r.status===403)stop('signed_out',401);if(r.status>=300&&r.status<400)stop('signed_out',401);if(!r.ok)stop('offline',503);
 const u=await r.json();if(typeof u.id!=='string'||!UUID.test(u.id)||u.is_anonymous)stop('signed_out',401);
 const a=(env.MODERATOR_EMAIL||'').trim().toLowerCase();
 const mail=typeof u.email==='string'?u.email.trim().toLowerCase():'';
 return {user:u.id.toLowerCase(), admin:!!(a&&u.email_confirmed_at&&mail===a), email:mail, chOwner:!!u.email_confirmed_at&&mail===CHANNEL_OWNER};
}
async function checkMember(db,g,u){const m=await first(db,memberSQL,g,u);if(!m)stop('not_member',403);return m;}
async function fcmToken(sa){const pem=sa.private_key.replace(/-----[^-]+-----/g,'').replace(/\s+/g,'');
 const der=Uint8Array.from(atob(pem),c=>c.charCodeAt(0));
 const key=await crypto.subtle.importKey('pkcs8',der,{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['sign']);
 const now=Math.floor(Date.now()/1000),hdr=btoa(JSON.stringify({alg:'RS256',typ:'JWT'})).replace(/=+$/,'').replace(/\+/g,'-').replace(/\//g,'_');
 const clm=btoa(JSON.stringify({iss:sa.client_email,scope:'https://www.googleapis.com/auth/firebase.messaging',aud:'https://oauth2.googleapis.com/token',iat:now,exp:now+3600})).replace(/=+$/,'').replace(/\+/g,'-').replace(/\//g,'_');
 const sig=new Uint8Array(await crypto.subtle.sign('RSASSA-PKCS1-v1_5',key,new TextEncoder().encode(hdr+'.'+clm)));
 return hdr+'.'+clm+'.'+btoa(String.fromCharCode(...sig)).replace(/=+$/,'').replace(/\+/g,'-').replace(/\//g,'_');}
async function accessToken(sa){const r=await fetch('https://oauth2.googleapis.com/token',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'grant_type=urn:ietf:params:oauth:grant-type:jwt-bearer&assertion='+await fcmToken(sa)});if(!r.ok)throw new Error('oauth');const j=await r.json();return j.access_token;}
async function pushGroup(env,g,author,text,mid){
 if(!env.FCM_SERVICE_ACCOUNT)return;
 if(mid){const live=await env.DB.prepare('SELECT removed FROM messages WHERE id=?').bind(mid).first();if(!live||live.removed)return;}
 let sa;try{sa=JSON.parse(env.FCM_SERVICE_ACCOUNT);}catch(e){return;}
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const rows=await list(db,`SELECT d.token FROM devices d JOIN members m ON m.user_id=d.user_id AND m.group_id=? WHERE d.user_id<>?
   AND NOT EXISTS(SELECT 1 FROM blocks b WHERE (b.blocker=d.user_id AND b.blocked=?) OR (b.blocker=? AND b.blocked=d.user_id))
   AND NOT EXISTS(SELECT 1 FROM group_notify n WHERE n.group_id=m.group_id AND n.user_id=d.user_id AND n.on_=0) LIMIT 40`,g,author,author,author);
 if(!rows.length)return;
 const name=(await first(db,'SELECT name FROM profiles WHERE id=?',author)||{}).name||'';
 const at=await accessToken(sa);
 await Promise.all(rows.map(r=>fetch('https://fcm.googleapis.com/v1/projects/'+sa.project_id+'/messages:send',{method:'POST',headers:{Authorization:'Bearer '+at,'Content-Type':'application/json'},body:JSON.stringify({message:{token:r.token,notification:{title:name,body:text.slice(0,120)},data:{route:'community',group:g},android:{priority:'high',notification:{channel_id:'rafiq_default',icon:'ic_stat_rafiq'}}}})}).catch(()=>{})));
}
async function pushOne(env,g,author,to,text,extra){
 if(!env.FCM_SERVICE_ACCOUNT||!to||to===author)return 0;
 let sa;try{sa=JSON.parse(env.FCM_SERVICE_ACCOUNT);}catch(e){return 0;}
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const name=(await first(db,'SELECT name FROM profiles WHERE id=?',author)||{}).name||'';
 return await pushUser(env,sa,to,{title:(name||'رفيق'),body:String(text).slice(0,140),data:{route:'community',group:g,...(extra||{})}});
}
async function pushMentions(env,g,author,text,names){
 if(!env.FCM_SERVICE_ACCOUNT||!names.length)return 0;
 let sa;try{sa=JSON.parse(env.FCM_SERVICE_ACCOUNT);}catch(e){return 0;}
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const marks=names.map(()=>'?').join(',');
 const rows=await list(db,`SELECT m.user_id FROM members m JOIN profiles p ON p.id=m.user_id
   WHERE m.group_id=? AND m.user_id<>? AND lower(p.username) IN (${marks})
   AND NOT EXISTS(SELECT 1 FROM blocks b WHERE (b.blocker=m.user_id AND b.blocked=?) OR (b.blocker=? AND b.blocked=m.user_id)) LIMIT 20`,
   g,author,...names,author,author);
 if(!rows.length)return 0;
 const name=(await first(db,'SELECT name FROM profiles WHERE id=?',author)||{}).name||'';
 let sent=0;
 for(const r of rows) sent+=await pushUser(env,sa,r.user_id,{title:(name||'رفيق')+' ذكرك في «ختمة»',body:String(text).slice(0,140),data:{route:'community',group:g,mention:'1'}});
 return sent;
}
async function pushInvite(env,g,to){
 if(!env.FCM_SERVICE_ACCOUNT)return;
 let sa;try{sa=JSON.parse(env.FCM_SERVICE_ACCOUNT);}catch(e){return;}
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const row=await first(db,`SELECT g.name group_name,
   (SELECT p.name FROM members m JOIN profiles p ON p.id=m.user_id WHERE m.group_id=g.id AND m.role='owner') owner_name,
   (SELECT p.username FROM members m JOIN profiles p ON p.id=m.user_id WHERE m.group_id=g.id AND m.role='owner') owner_username
   FROM groups g WHERE g.id=?`,g);
 if(!row)return;
 const who=(row.owner_name||'')+(row.owner_username?' (@'+row.owner_username+')':'');
 await pushUser(env,sa,to,{title:who||'رفيق',body:'عزمك على ختمة «'+(row.group_name||'')+'» - اقبل أو ارفض من التطبيق',data:{route:'community',invite:g}});
}
async function pushUser(env,sa,u,msg){
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const rows=await list(db,'SELECT token FROM devices WHERE user_id=? LIMIT 5',u);
 if(!rows.length)return 0;
 const at=await accessToken(sa);
 await Promise.all(rows.map(r=>fetch('https://fcm.googleapis.com/v1/projects/'+sa.project_id+'/messages:send',{method:'POST',headers:{Authorization:'Bearer '+at,'Content-Type':'application/json'},body:JSON.stringify({message:{token:r.token,notification:{title:msg.title,body:String(msg.body).slice(0,140)},data:msg.data||{},android:{priority:'high',notification:{channel_id:'rafiq_default',icon:'ic_stat_rafiq'}}}})}).catch(()=>{})));
 return rows.length;
}
// Daily wird reminder. Called by the cron trigger; one push per member whose local time matches.
export async function remindWird(env,minute){
 if(!env.FCM_SERVICE_ACCOUNT)return {sent:0,skipped:'no_service_account'};
 let sa;try{sa=JSON.parse(env.FCM_SERVICE_ACCOUNT);}catch(e){return {sent:0,skipped:'bad_service_account'};}
 const m=minute||new Date().toISOString().slice(11,16);
 if(!HHMM.test(m))return {sent:0,skipped:'bad_minute'};
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const rows=await list(db,`SELECT s.user_id,s.group_id,s.target,s.offset_min,g.name FROM wird_settings s JOIN groups g ON g.id=s.group_id
  WHERE s.remind_at=? AND EXISTS(SELECT 1 FROM members m WHERE m.group_id=s.group_id AND m.user_id=s.user_id) LIMIT 200`,m);
 let sent=0;
 for(const r of rows){
  const w=await first(db,'SELECT done FROM wird WHERE group_id=? AND user_id=? AND day=?',r.group_id,r.user_id,dayKey(r.offset_min));
  if(w&&w.done)continue;
  sent+=await pushUser(env,sa,r.user_id,{title:'ورد اليوم',body:'فاضلك ورد النهاردة في «'+r.name+'» — '+r.target+' صفحات.',data:{route:'community',group:r.group_id}});
 }
 return {sent,checked:rows.length};
}
async function tokenHash(t){const d=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(t));return [...new Uint8Array(d)].map(b=>b.toString(16).padStart(2,'0')).join('');}
async function groupSize(db,g){const r=await first(db,'SELECT max_members FROM groups WHERE id=?',g);return r?Math.max(2,Math.min(30,r.max_members)):5;}
async function count(db,g){return (await first(db,'SELECT COUNT(*) n FROM members WHERE group_id=?',g)).n;}
async function blocked(db,a,b){return !!await first(db,'SELECT 1 FROM blocks WHERE (blocker=? AND blocked=?) OR (blocker=? AND blocked=?) LIMIT 1',a,b,b,a);}
async function hiddenFrom(db,viewer){
 const rows=await list(db,'SELECT user_id FROM photo_hide WHERE hidden_from=?',viewer);
 return new Set(rows.map(r=>r.user_id));
}
async function snapshot(db,g,m,viewer){
 const hide=viewer?await hiddenFrom(db,viewer):new Set();const group=await first(db,'SELECT id,name,photo,wall,kind,max_members,dedication_name,dedication_dua FROM groups WHERE id=?',g);
 const members=(await list(db,`SELECT p.id,p.username,p.name,p.photo,p.level,m.slot,m.role,CASE WHEN EXISTS(SELECT 1 FROM user_settings us WHERE us.user_id=p.id AND us.last_seen_vis=0) THEN 0 ELSE p.last_seen END AS seen,
   (SELECT until_at FROM mutes WHERE group_id=m.group_id AND user_id=m.user_id) muted_until
   FROM members m JOIN profiles p ON p.id=m.user_id WHERE m.group_id=? ORDER BY m.slot`,g)).map(x=>hide.has(x.id)?{...x,photo:null,seen:0}:{...x,seen:Number(x.seen||0)});
 const out={...group,role:m.role,member_count:members.length,members};
 if(m.role==='owner'||m.role==='admin')out.log=await modList(db,g);
 return out;}
async function memberMutation(db,g,u,edit,params){const r=await exec(db,`UPDATE groups SET ${edit} WHERE id=? AND owner_id=?`,...params,g,u);if(!changes(r))stop('forbidden',403);}
function notify(env,g,kick=''){return env.ROOMS.get(env.ROOMS.idFromName(g)).fetch('https://room.internal/change',{method:'POST',headers:{'x-group':g,'x-kick':kick}}).catch(()=>{});}
async function findMessage(db,g,mid){const r=await first(db,'SELECT id,author_id,removed FROM messages WHERE group_id=? AND id=?',g,mid);if(!r)stop('not_found',404);return r;}
async function becomeMuted(db,g,u){const r=await first(db,'SELECT until_at FROM mutes WHERE group_id=? AND user_id=?',g,u);return !!(r&&r.until_at>Date.now());}
const PERMANENT=4102444800000;
function canModerate(actorRole,targetRole){
 if(!['owner','admin'].includes(actorRole)||targetRole==='owner')return false;
 return actorRole==='owner'||targetRole==='member';}
async function logMod(db,g,actor,target,action,until=null){
 await exec(db,'INSERT INTO mod_log(group_id,id,actor_id,target_id,action,until_at,at) VALUES(?,?,?,?,?,?,?)',g,crypto.randomUUID(),actor,target,action,until,Date.now());}
async function modList(db,g){
 const rows=await list(db,`SELECT l.id,l.actor_id,l.target_id,l.action,l.until_at,l.at,
   a.name actor_name,t.name target_name FROM mod_log l
   LEFT JOIN profiles a ON a.id=l.actor_id LEFT JOIN profiles t ON t.id=l.target_id
   WHERE l.group_id=? ORDER BY l.at DESC LIMIT 20`,g);
 return rows.map(r=>({id:r.id,actor:r.actor_name||'',target:r.target_name||'',action:r.action,until:r.until_at||0,at:r.at}));}
function b64buf(b64){
 const s=String(b64||'').replace(/^data:[^,]*,/,'');
 const bin=atob(s),out=new Uint8Array(bin.length);
 for(let i=0;i<bin.length;i++)out[i]=bin.charCodeAt(i);
 return out;
}
async function mediaSig(env,key,uid,exp){
 const secret=String(env.MEDIA_SECRET||'rafiq-media');
 const data=new TextEncoder().encode(secret+'|'+key+'|'+uid+'|'+exp);
 const d=await crypto.subtle.digest('SHA-256',data);
 return [...new Uint8Array(d)].map(x=>x.toString(16).padStart(2,'0')).join('').slice(0,32);
}
async function mediaRead(req,env,url){
 const key=url.searchParams.get('k')||'',uid=url.searchParams.get('u')||'';
 const exp=Number(url.searchParams.get('e')||0),sig=url.searchParams.get('s')||'';
 if(!key||!uid||!sig||!exp||exp<Date.now())return err('not_found',404);
 if(!key.startsWith('g/'))return err('not_found',404);
 if(await mediaSig(env,key,uid,exp)!==sig)return err('not_found',404);
 const g=key.split('/')[1];
 const m=await env.DB.prepare('SELECT 1 FROM members WHERE group_id=? AND user_id=?').bind(g,uid).first();
 if(!m)return err('not_found',404);
 const v=await env.MEDIA.get(key,'arrayBuffer');
 if(!v)return err('not_found',404);
 const meta=await env.MEDIA.get(key+':m');
 let type='application/octet-stream';try{type=(JSON.parse(meta||'{}').mime)||type;}catch(e){}
 const h={'Content-Type':type,'Cache-Control':'private, max-age=86400','X-Content-Type-Options':'nosniff','Accept-Ranges':'bytes'};
 const range=/^bytes=(\d*)-(\d*)$/.exec(req.headers.get('range')||''),size=v.byteLength;
 if(range&&(range[1]||range[2])){
  const start=range[1]?Number(range[1]):Math.max(0,size-Number(range[2]));
  const end=range[1]&&range[2]?Math.min(size-1,Number(range[2])):size-1;
  if(start>end||start>=size)return new Response(null,{status:416,headers:{'Content-Range':'bytes */'+size}});
  return new Response(v.slice(start,end+1),{status:206,headers:{...h,'Content-Range':'bytes '+start+'-'+end+'/'+size,'Content-Length':String(end-start+1)}});
 }
 return new Response(v,{headers:h});
}
async function pollPayload(db,g,rows,u){
 const ids=rows.filter(r=>r.kind==='poll').map(r=>r.id);
 if(!ids.length)return {};
 const qm=ids.map(()=>'?').join(',');
 const ps=await list(db,`SELECT id,message_id,question,options,anonymous,multi,quiz,correct,at FROM polls WHERE message_id IN (${qm})`,...ids);
 if(!ps.length)return {};
 const pids=ps.map(x=>x.id),qm2=pids.map(()=>'?').join(',');
 const votes=await list(db,`SELECT poll_id,user_id,idx,at FROM poll_votes WHERE poll_id IN (${qm2})`,...pids);
 const byMsg={};
 for(const p of ps){
  let opts=[];try{opts=JSON.parse(p.options);}catch(e){opts=[];}
  const mine=votes.filter(v=>v.poll_id===p.id&&v.user_id===u).map(v=>v.idx);
  const counted=opts.map((t,i)=>({t,n:votes.filter(v=>v.poll_id===p.id&&v.idx===i).length}));
  const voters=[...new Set(votes.filter(v=>v.poll_id===p.id).map(v=>v.user_id))].length;
  byMsg[p.message_id]={id:p.id,question:p.question,options:counted,anonymous:!!p.anonymous,multi:!!p.multi,quiz:!!p.quiz,
   correct:(p.quiz&&mine.length)?p.correct:null,mine,voters};
 }
 return byMsg;
}
async function searchMessages(db,g,u,a){
 const q=clean(a.q,80,{option:true})||'';
 const KINDS=['text','ayah','dhikr','dua','photo','video','voice','sticker'];
 const kind=a.kind&&KINDS.includes(a.kind)?a.kind:null;
 const days=Math.max(0,Math.min(3650,Number(a.days)||0));
 const who=a.person?String(a.person).toLowerCase():null;
 let sql=`SELECT seq,id,author_id,text,at,kind,media_path,media_kind,media_bytes,media_ms,edited_at FROM messages
  WHERE group_id=? AND removed=0 AND seq>COALESCE((SELECT history_from FROM members WHERE group_id=? AND user_id=?),0)
  AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=? AND blocked=author_id)
  AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=author_id AND blocked=?)`;
 const params=[g,g,u,u,u];
 if(q){sql+=' AND text LIKE ?';params.push('%'+q.replace(/[%_]/g,'')+'%');}
 if(kind){if(['photo','video','voice','sticker'].includes(kind)){sql+=' AND media_kind=?';}else{sql+=' AND kind=?';}params.push(kind);}
 if(days){sql+=' AND at>=?';params.push(Date.now()-days*DAY);}
 if(who){sql+=' AND author_id IN (SELECT id FROM profiles WHERE lower(username)=?)';params.push(who);}
 sql+=' ORDER BY seq DESC LIMIT 40';
 const rows=await list(db,sql,...params);

 const authors={};
 if(rows.length){
  const uids=[...new Set(rows.map(x=>x.author_id))],qm=uids.map(()=>'?').join(',');
  const actors=await list(db,`${userSQL} WHERE id IN (${qm})`,...uids);
  const hideA=await hiddenFrom(db,u);
  for(const x of actors)authors[x.id]=hideA.has(x.id)?{...safeUser(x),photo:null}:safeUser(x);
 }
 return {messages:rows.map(r=>({id:r.id,seq:r.seq,author_id:r.author_id,text:r.text,at:r.at,kind:r.kind||'text',edited:r.edited_at||null,media:media(r)})),authors};
}
const groupLook=(db,g)=>first(db,'SELECT id,name,photo,wall FROM groups WHERE id=?',g);
/* ticks: "got" = this member's app has fetched up to seq, "seen" = opened the chat up to seq */
async function receipts(env,db,ctx,g,u){
 try{
  const top=(await first(db,'SELECT COALESCE(MAX(seq),0) s FROM messages WHERE group_id=?',g)).s;
  const mine=await first(db,'SELECT seen FROM receipts WHERE group_id=? AND user_id=?',g,u);
  if(!mine||mine.seen<top){await exec(db,'INSERT INTO receipts(group_id,user_id,got,seen) VALUES(?,?,?,?) ON CONFLICT(group_id,user_id) DO UPDATE SET got=MAX(got,excluded.got),seen=MAX(seen,excluded.seen)',g,u,top,top);ctx.waitUntil(notify(env,g));}
  const t=await first(db,'SELECT COALESCE(MAX(r.got),0) got,COALESCE(MIN(COALESCE(r.seen,0)),0) seen FROM members m LEFT JOIN receipts r ON r.group_id=m.group_id AND r.user_id=m.user_id WHERE m.group_id=? AND m.user_id<>?',g,u);
  return {got:t.got,seen:t.seen};
 }catch(e){return undefined;} // migration 0029 not applied yet: the chat still works, without ticks
}
async function history(env,db,g,u,a,origin){
 const before=a.before===undefined?Number.MAX_SAFE_INTEGER:a.before;
 if(!Number.isSafeInteger(before)||before<=0)stop('bad_input');
 const hist=await list(db,`SELECT seq,id,author_id,text,at,removed,reply_to,kind,src,media_path,media_kind,media_mime,media_bytes,media_ms,media_w,media_h,media_hd,media_thumb,edited_at FROM messages INDEXED BY messages_group WHERE group_id=? AND seq<? AND seq>COALESCE((SELECT history_from FROM members WHERE group_id=? AND user_id=?),0)
  AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=? AND blocked=author_id)
  AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=author_id AND blocked=?) ORDER BY seq DESC LIMIT ?`,g,before,g,u,u,u,maxRows+1);
 const next=hist.length>maxRows?hist[maxRows-1].seq:null,rows=hist.slice(0,maxRows),authors={};
 if(!rows.length)return {group:await groupLook(db,g),before:null,messages:[],authors,muted:await becomeMuted(db,g,u)};
 const mids=rows.map(x=>x.id),uids=[...new Set(rows.map(x=>x.author_id))],qm=a=>a.map(()=>'?').join(',');
 const actors=await list(db,`${userSQL} WHERE id IN (${qm(uids)})`,...uids);
 const hideA=await hiddenFrom(db,u);
 for(const a of actors)authors[a.id]=hideA.has(a.id)?{...safeUser(a),photo:null}:safeUser(a);
 const reactions=await list(db,`SELECT message_id,emoji,COUNT(*) count,MAX(user_id=?) mine FROM reactions WHERE message_id IN (${qm(mids)})
  AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=? AND blocked=user_id) AND NOT EXISTS(SELECT 1 FROM blocks WHERE blocker=user_id AND blocked=?) GROUP BY message_id,emoji`,u,...mids,u,u);
 const map={};for(const r of reactions)(map[r.message_id]||=[]).push({emoji:r.emoji,count:r.count,mine:!!r.mine});
 const rd=await list(db,'SELECT user_id,last_seq,at FROM reads WHERE group_id=?',g);
 const readerNames={};
 if(rd.length){const rids2=[...new Set(rd.map(x=>x.user_id))],qm2=rids2.map(()=>'?').join(',');
  const pr=await list(db,`SELECT id,name FROM profiles WHERE id IN (${qm2})`,...rids2);
  for(const x of pr)readerNames[x.id]=x.name;}
 const seenOf=id=>rd.filter(x=>x.user_id!==id);
 const rids=[...new Set(rows.map(x=>x.reply_to).filter(Boolean))],quotes={};
 if(rids.length){const qrows=await list(db,`SELECT m.id,m.author_id,m.text,m.removed,p.name FROM messages m LEFT JOIN profiles p ON p.id=m.author_id WHERE m.group_id=? AND m.seq>COALESCE((SELECT history_from FROM members WHERE group_id=? AND user_id=?),0) AND m.id IN (${qm(rids)})`,g,g,u,...rids);
  for(const q of qrows)quotes[q.id]={id:q.id,author:{id:q.author_id,name:q.name||''},text:q.removed?null:q.text};}
 const pollMap=await pollPayload(db,g,rows,u);
 const mediaUrls={};
 for(const r of rows){if(r.media_path&&!mediaUrls[r.media_path]){
  const exp=(Math.floor(Date.now()/86400000)+2)*86400000;
  mediaUrls[r.media_path]=(origin||'')+'/v1/media?k='+encodeURIComponent(r.media_path)+'&u='+encodeURIComponent(u)+'&e='+exp+'&s='+await mediaSig(env,r.media_path,u,exp);
 }}
 return {group:await groupLook(db,g),before:next,authors,muted:await becomeMuted(db,g,u),pins:await list(db,`SELECT p.message_id id,m.text,m.removed,m.kind,p.at,pr.name FROM pins p JOIN messages m ON m.id=p.message_id LEFT JOIN profiles pr ON pr.id=p.by_user WHERE p.group_id=? AND m.seq>COALESCE((SELECT history_from FROM members WHERE group_id=? AND user_id=?),0) ORDER BY p.at DESC LIMIT 3`,g,g,u).then(ps=>ps.filter(x=>!x.removed).map(x=>({id:x.id,text:x.text,kind:x.kind,name:x.name}))),
 messages:rows.reverse().map(r=>({id:r.id,author_id:r.author_id,text:r.removed?null:r.text,at:r.at,kind:r.kind||'text',src:r.src||null,media:!r.removed&&media(r)?{...media(r),url:mediaUrls[r.media_path]||null}:null,edited:r.edited_at||null,seen:rd.filter(x=>x.user_id!==r.author_id&&x.last_seq>=r.seq).length,poll:pollMap[r.id]||null,seenBy:r.author_id===u?rd.filter(x=>x.user_id!==u&&x.last_seq>=r.seq).sort((a,b)=>b.at-a.at).slice(0,10).map(x=>({name:readerNames[x.user_id]||'',at:x.at})):undefined,reactions:r.removed?[]:map[r.id]||[],reply:r.reply_to?(quotes[r.reply_to]||null):null}))};
}
const KHATMA_KINDS=new Set(['family','friends','public','dedication']);
async function wirdState(db,g,u){
 const s=await first(db,'SELECT target,remind_at,offset_min FROM wird_settings WHERE group_id=? AND user_id=?',g,u)||{target:4,remind_at:null,offset_min:0};
 const day=dayKey(s.offset_min);
 const rows=await list(db,'SELECT day,pages,done FROM wird WHERE group_id=? AND user_id=? ORDER BY day DESC LIMIT 120',g,u);
 const today=rows.find(r=>r.day===day)||{pages:0,done:0};
 const hit=new Set(rows.filter(r=>r.done).map(r=>r.day));
 let streak=0,cur=new Date(day+'T00:00:00Z');
 if(!hit.has(day))cur=new Date(cur.getTime()-DAY);
 for(let i=0;i<400;i++){const k=cur.toISOString().slice(0,10);if(!hit.has(k))break;streak++;cur=new Date(cur.getTime()-DAY);}
 return {target:s.target,pages:today.pages,done:!!today.done,remind_at:s.remind_at||null,offset:s.offset_min,streak,
  days:rows.slice(0,30).reverse().map(r=>({day:r.day,pages:r.pages,done:!!r.done})),challenge:{days:Math.min(streak,30),need:30}};
}
async function longestStreak(db,u){
 const rows=await list(db,'SELECT group_id,day FROM wird WHERE user_id=? AND done=1 ORDER BY group_id,day',u);
 let best=0,run=0,prev=null,prevGroup=null;
 for(const r of rows){
  const t=Date.parse(r.day+'T00:00:00Z');
  run=(r.group_id===prevGroup&&prev!==null&&t-prev===DAY)?run+1:1;
  if(run>best)best=run;prev=t;prevGroup=r.group_id;
 }
 return best;
}
const shape={channel:[],chPost:['text','photo','id'],chDel:['id'],chEdit:['name','about','photo','wall'],me:[],home:[],wird:['group'],wirdSet:['group','target','remind','offset'],wirdLog:['group','pages'],tasbih:['group'],tasbihAdd:['group','count'],profile:['person'],saveProfile:['name','username','photo','level','bio'],refreshLevel:['level'],search:['username'],suggest:['username'],adminUsers:[],create:['name','members','kind','dedication','dua'],link:['group','max_uses','hours'],achievements:[],tadabbur:['group'],tPost:['group','text','ref'],registerDevice:['token','platform'],revokeLink:['group','link'],joinLink:['token'],group:['group'],invite:['group','person','history'],join:['group'],decline:['group'],role:['group','person','role'],mute:['group','person','minutes'],saveSettings:['findable','notify'],notifyGroup:['group','on'],unmute:['group','person'],modLog:['group'],settings:[],nameCheck:['username'],photos:['person'],saveBanner:['banner'],addPhoto:['photo'],delPhoto:['id'],movePhoto:['id','dir'],ban:['group','person'],editGroup:['group','name','photo','wall','dedication','dua'],progress:['group'],part:['group','part','state'],history:['group','before','details'],ticket:['group'],send:['group','text','nonce','reply','kind','src','media','poll'],edit:['group','message','text'],read:['group','seq'],pollVote:['group','poll','idx'],mediaUp:['group','kind','mime','data'],searchMsg:['group','q','kind','days','person'],pin:['group','message','pin'],typing:['group'],hidePhoto:['person'],unhidePhoto:['person'],hideList:[],react:['group','message','emoji','set'],report:['group','message'],delete:['group','message'],block:['person','blocked'],moderation:[],word:['word','remove'],resolve:['report','remove'],eraseProfile:[],stories:[],story:['story'],storyLike:['story','like'],storyPost:['photo','caption','privacy','include','exclude','noForward','hours'],storyDelete:['story'],storyRemove:['story'],storyPin:['story','pin'],storyArchive:['story','archived'],profileStories:['person'],adminBans:[],adminBan:['email','device','reason','remove']};
async function peersOf(db,u){
 return list(db,`SELECT DISTINCT p.id,p.name,p.username,p.photo,p.level FROM members m1 JOIN members m2 ON m2.group_id=m1.group_id JOIN profiles p ON p.id=m2.user_id WHERE m1.user_id=? AND m2.user_id<>? ORDER BY p.name LIMIT 200`,u,u);
}
async function storyAudience(db,sid){
 const rows=await list(db,'SELECT user_id,mode FROM story_audience WHERE story_id=?',sid);
 const inc=new Set(),exc=new Set();
 for(const r of rows)(r.mode==='include'?inc:exc).add(r.user_id);
 return {inc,exc};
}
async function storyVisible(db,u,s){
 if(s.user_id===u)return true;
 if(await blocked(db,u,s.user_id))return false;
 if(!await first(db,'SELECT 1 x FROM members m1 JOIN members m2 ON m2.group_id=m1.group_id WHERE m1.user_id=? AND m2.user_id=? LIMIT 1',u,s.user_id))return false;
 const {inc,exc}=await storyAudience(db,s.id);
 if(exc.has(u))return false;
 if(s.privacy==='circle'&&!inc.has(u))return false;
 return true;
}
async function route(env,ctx,op,a,{user:u,admin,chOwner},url){
 // Primary routing gives immediate read-your-writes even if replicas are later enabled.
 const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 let m,other,g,mid,r;
 const now=Date.now(),meRow=await first(db,userSQL+' WHERE id=?',u),me=safeUser(meRow);
 if(meRow&&now-Number(meRow.last_seen||0)>60000){try{await exec(db,'UPDATE profiles SET last_seen=? WHERE id=? AND COALESCE(last_seen,0)<?',now,u,now-60000);me.seen=now;}catch(e){}}
 const group=()=>id(a.group),person=()=>id(a.person),msg=()=>id(a.message);
 if(op==='me')return {me,admin};
 if(op==='saveProfile'){
  const name=clean(a.name,48),username=cleanUser(a.username);
  if(String(username).toLowerCase()==='oliver'&&!chOwner)stop('username_taken',409);
  const pic=a.photo===undefined?me?.photo:picture(a.photo,30000),level=LEVELS[Math.max(LEVELS.indexOf(a.level),LEVELS.indexOf(me?.level),0)];
  if(!pic)stop('photo_required');
  try { await exec(db,`INSERT INTO profiles(id,username,username_norm,name,photo,level,created_at) VALUES(?,?,?,?,?,?,?)
    ON CONFLICT(id) DO UPDATE SET username=excluded.username,username_norm=excluded.username_norm,name=excluded.name,photo=excluded.photo,level=excluded.level`,u,username,username.toLowerCase(),name,pic,level,now);
     if(a.bio!==undefined)await exec(db,'UPDATE profiles SET bio=? WHERE id=?',String(a.bio).slice(0,150),u); }
  catch(e){if(String(e.message).includes('profiles.username_norm'))stop('username_taken',409);throw e;}
  return {me:await first(db,userSQL+' WHERE id=?',u),admin};
 }
 if(!me) { if(op==='home')return {me:null,admin,groups:[],invites:[]};stop('profile_required',409); }
 switch(op){
 case 'refreshLevel':{
  const current=LEVELS.indexOf(me.level),next=LEVELS.indexOf(a.level);if(next<=current)return {me};
  await exec(db,'UPDATE profiles SET level=? WHERE id=? AND level=?',LEVELS[next],u,me.level);return {me:safeUser(await first(db,userSQL+' WHERE id=?',u))};
 }
 case 'home':{
  try{await exec(db,`INSERT INTO receipts(group_id,user_id,got,seen) SELECT m.group_id,m.user_id,COALESCE((SELECT MAX(seq) FROM messages x WHERE x.group_id=m.group_id),0),0 FROM members m WHERE m.user_id=? ON CONFLICT(group_id,user_id) DO UPDATE SET got=MAX(got,excluded.got)`,u);}catch(e){}
  const groups=await list(db,`SELECT g.id,g.name,g.photo,g.max_members,
   (SELECT COUNT(*) FROM members m WHERE m.group_id=g.id) member_count,
   (SELECT m.text FROM messages m WHERE m.group_id=g.id AND m.removed=0 AND m.seq>x.history_from
      AND NOT EXISTS(SELECT 1 FROM blocks b WHERE b.blocker=? AND b.blocked=m.author_id)
      AND NOT EXISTS(SELECT 1 FROM blocks b WHERE b.blocker=m.author_id AND b.blocked=?)
      ORDER BY m.seq DESC LIMIT 1) last_text,
   (SELECT p.name FROM messages m JOIN profiles p ON p.id=m.author_id WHERE m.group_id=g.id AND m.removed=0 AND m.seq>x.history_from ORDER BY m.seq DESC LIMIT 1) last_name,
   (SELECT m.at FROM messages m WHERE m.group_id=g.id AND m.removed=0 AND m.seq>x.history_from ORDER BY m.seq DESC LIMIT 1) last_at,
   (SELECT m.kind FROM messages m WHERE m.group_id=g.id AND m.removed=0 AND m.seq>x.history_from ORDER BY m.seq DESC LIMIT 1) last_kind
  FROM members x JOIN groups g ON x.group_id=g.id WHERE x.user_id=? ORDER BY COALESCE((SELECT MAX(m.at) FROM messages m WHERE m.group_id=g.id),g.created_at) DESC LIMIT 12`,u,u,u);
  const invites=await list(db,`SELECT g.id,g.name,(SELECT p.name FROM members m JOIN profiles p ON p.id=m.user_id WHERE m.group_id=g.id AND m.role='owner') owner_name,(SELECT p.username FROM members m JOIN profiles p ON p.id=m.user_id WHERE m.group_id=g.id AND m.role='owner') owner_username FROM invites i JOIN groups g ON i.group_id=g.id WHERE i.user_id=? AND NOT EXISTS(SELECT 1 FROM blocks b WHERE (b.blocker=? AND b.blocked=g.owner_id) OR (b.blocked=? AND b.blocker=g.owner_id)) ORDER BY i.at DESC LIMIT 20`,u,u,u);
  return {me,admin,groups,invites};
 }
 case 'profile':{
  // photo_hidden tells the viewer whether this member hides their photos from them.
  if(person()!==u){const hid=await hiddenFrom(db,u);if(hid.has(person())){const pr=await first(db,userSQL+' WHERE id=?',person());if(pr)return {me,profile:{...safeUser(pr),photo:null,banner:null,photo_hidden:true,blocked:!!await first(db,'SELECT 1 FROM blocks WHERE blocker=? AND blocked=?',u,person())}};}}
  other=person();if(other===u)return {profile:me,me,admin};
  const ownBlock=!!await first(db,'SELECT 1 FROM blocks WHERE blocker=? AND blocked=?',u,other);
  if(!ownBlock&&await first(db,'SELECT 1 FROM blocks WHERE blocker=? AND blocked=?',other,u))stop('not_found',404);
  const p=safeUser(await first(db,userSQL+' WHERE id=?',other));if(!p)stop('not_found',404);return {profile:{...p,blocked:ownBlock}};
 }
 case 'saveBanner':{
  const b=a.banner===undefined||a.banner===null||a.banner===''?null:picture(a.banner,160000);
  await exec(db,'UPDATE profiles SET banner=? WHERE id=?',b,u);
  return {me:await first(db,userSQL+' WHERE id=?',u)};
 }
 case 'photos':{
  const who=a.person===undefined?u:person();
  const rows=await list(db,'SELECT id,photo FROM profile_photos WHERE user_id=? ORDER BY position LIMIT 6',who);
  const p=await first(db,'SELECT photo FROM profiles WHERE id=?',who);
  return {photos:{id:who,primary:(p&&p.photo)||null,items:rows.map(r=>({id:r.id,photo:r.photo}))}};
 }
 case 'addPhoto':{
  const photo=picture(a.photo,30000);if(!photo)stop('bad_input');
  const n=await first(db,'SELECT COUNT(*) n FROM profile_photos WHERE user_id=?',u);
  if(Number(n.n)>=6)stop('photo_limit',409);
  const pid=crypto.randomUUID();
  await db.batch([
    stmt(db,'INSERT INTO profile_photos(user_id,id,photo,position) VALUES(?,?,?,?)',u,pid,photo,Number(n.n)),
    stmt(db,'UPDATE profiles SET photo=COALESCE(photo,?) WHERE id=?',photo,u)]);
  return {me:await first(db,userSQL+' WHERE id=?',u)};
 }
 case 'delPhoto':{
  const pid=id(a.id);
  const row=await first(db,'SELECT position FROM profile_photos WHERE user_id=? AND id=?',u,pid);
  if(!row)stop('not_found',404);
  await db.batch([
    stmt(db,'DELETE FROM profile_photos WHERE user_id=? AND id=?',u,pid),
    stmt(db,'UPDATE profile_photos SET position=position-1 WHERE user_id=? AND position>?',u,row.position)]);
  const top=await first(db,'SELECT photo FROM profile_photos WHERE user_id=? ORDER BY position LIMIT 1',u);
  await exec(db,'UPDATE profiles SET photo=? WHERE id=?',top?top.photo:null,u);
  return {me:await first(db,userSQL+' WHERE id=?',u)};
 }
 case 'movePhoto':{
  const pid=id(a.id);if(a.dir!==-1&&a.dir!==1)stop('bad_input');
  const row=await first(db,'SELECT position FROM profile_photos WHERE user_id=? AND id=?',u,pid);
  if(!row)stop('not_found',404);
  const to=row.position+a.dir;
  const other=await first(db,'SELECT id FROM profile_photos WHERE user_id=? AND position=?',u,to);
  if(!other)return {};
  await db.batch([
    stmt(db,'UPDATE profile_photos SET position=? WHERE user_id=? AND id=?',to,u,pid),
    stmt(db,'UPDATE profile_photos SET position=? WHERE user_id=? AND id=?',row.position,u,other.id)]);
  const top=await first(db,'SELECT photo FROM profile_photos WHERE user_id=? ORDER BY position LIMIT 1',u);
  if(top)await exec(db,'UPDATE profiles SET photo=? WHERE id=?',top.photo,u);
  return {me:await first(db,userSQL+' WHERE id=?',u)};
 }
 case 'nameCheck':{
  const raw=typeof a.username==='string'?a.username.trim().replace(/^@/,''):'';
  if(!USER.test(raw))return {check:{valid:false,taken:false}};
  const p=await first(db,'SELECT id FROM profiles WHERE username_norm=?',raw.toLowerCase());
  return {check:{valid:true,taken:!!p&&p.id!==u}};
 }
 case 'suggest':{
   const q=String(a.username||'').trim().replace(/^@/,'').toLowerCase();
   if(!/^[a-z0-9_.]{2,24}$/.test(q))return {people:[]};
   const rows=await list(db,`${userSQL} WHERE substr(username_norm,1,?)=? AND id<>?
     AND NOT EXISTS(SELECT 1 FROM user_settings s WHERE s.user_id=profiles.id AND s.findable=0)
     AND NOT EXISTS(SELECT 1 FROM blocks b WHERE (b.blocker=? AND b.blocked=profiles.id) OR (b.blocker=profiles.id AND b.blocked=?))
     ORDER BY username_norm LIMIT 6`,q.length,q,u,u,u);
   const hid=await hiddenFrom(db,u);
   return {people:rows.map(x=>hid.has(x.id)?{...safeUser(x),photo:null}:safeUser(x))};
  }
  case 'adminUsers':{
   if(!admin)stop('forbidden',403);
   const rows=await list(db,'SELECT d.email,d.ip,d.model,d.updated_at,p.username FROM user_devices d LEFT JOIN profiles p ON p.id=d.user_id ORDER BY d.updated_at DESC LIMIT 200');
   return {me,users:rows};
  }
  case 'search':{
  const uname=cleanUser(typeof a.username==='string'?a.username.trim().replace(/^@/,''):a.username);
  const p=safeUser(await first(db,userSQL+' WHERE username_norm=?',uname.toLowerCase()));
  if(!p||p.id===u)return {person:null};
  if(await blocked(db,u,p.id))return {person:null};
  const set=await first(db,'SELECT findable FROM user_settings WHERE user_id=?',p.id);
  return {person:set&&!set.findable?null:p};
 }
 case 'create':{
  const name=clean(a.name,48),size=a.members===undefined?5:Number(a.members),kind=a.kind===undefined?'friends':a.kind;
  if(!Number.isInteger(size)||size<2||size>30)stop('bad_input');if(!KHATMA_KINDS.has(kind))stop('bad_input');
  const ded=a.dedication===undefined?'':clean(a.dedication,60,{option:true}),dua=a.dua===undefined?'':clean(a.dua,300,{option:true,multiline:true});
  if(kind==='dedication'&&!ded)stop('bad_input');
  g=crypto.randomUUID();
  const res=await db.batch([
   stmt(db,`INSERT INTO groups(id,owner_id,name,created_at,max_members,kind,dedication_name,dedication_dua) SELECT ?,?,?,?,?,?,?,? WHERE (SELECT COUNT(*) FROM members WHERE user_id=?)<12`,g,u,name,now,size,kind,ded,dua,u),
   stmt(db,`INSERT INTO members(group_id,user_id,slot,role) SELECT id,?,1,'owner' FROM groups WHERE id=?`,u,g)]);
  if(!changes(res[0]))stop('group_limit',409);return {id:g};
 }
 case 'group':g=group();m=await checkMember(db,g,u);return {me,group:await snapshot(db,g,m,u)};
 case 'invite':{
  g=group();other=person();m=await checkMember(db,g,u);if(m.role!=='owner')stop('forbidden',403);
  if(other===u||!await first(db,'SELECT 1 FROM profiles WHERE id=?',other))stop('not_found',404);
  if(await blocked(db,u,other)||await first(db,'SELECT 1 FROM bans WHERE group_id=? AND user_id=?',g,other))stop('blocked',403);
  if(await first(db,memberSQL,g,other))stop('already_member',409);
  if(await count(db,g)>=await groupSize(db,g))stop('group_full',409);
  r=await exec(db,`INSERT INTO invites(group_id,user_id,at,share_history) SELECT ?,?,?,? WHERE (SELECT COUNT(*) FROM invites WHERE group_id=?)<12 AND (SELECT COUNT(*) FROM invites WHERE user_id=?)<20
    AND EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=? AND role='owner') ON CONFLICT(group_id,user_id) DO UPDATE SET share_history=excluded.share_history`,g,other,now,a.history===false?0:1,g,other,g,u);
  if(!changes(r)&&!await first(db,'SELECT 1 FROM invites WHERE group_id=? AND user_id=?',g,other))stop('rate_limited',429);
  ctx.waitUntil(pushInvite(env,g,other));return {};
 }
 case 'leave':{
  g=group();m=await checkMember(db,g,u);
  const q=[];
  if(m.role==='owner'){
   // المالك يغادر: تنتقل الملكية لمشرف ثم لأقدم خانة؛ ولو كان وحده تُحذف المجموعة
   const next=await first(db,"SELECT user_id FROM members WHERE group_id=? AND user_id<>? ORDER BY role='admin' DESC,slot LIMIT 1",g,u);
   if(!next){await exec(db,'DELETE FROM groups WHERE id=? AND owner_id=?',g,u);ctx.waitUntil(notify(env,g,u));return {left:true};}
   q.push(stmt(db,'UPDATE groups SET owner_id=? WHERE id=? AND owner_id=?',next.user_id,g,u),stmt(db,"UPDATE members SET role='owner' WHERE group_id=? AND user_id=?",g,next.user_id));
  }
  // الأجزاء المكتملة تبقى في تقدّم الختمة، وغير المكتملة تتحرر
  q.push(stmt(db,"DELETE FROM claims WHERE group_id=? AND user_id=? AND status<>'done'",g,u),
   stmt(db,'DELETE FROM invites WHERE group_id=? AND user_id=?',g,u),stmt(db,'DELETE FROM group_notify WHERE group_id=? AND user_id=?',g,u),
   stmt(db,'DELETE FROM members WHERE group_id=? AND user_id=?',g,u));
  await db.batch(q);ctx.waitUntil(notify(env,g,u));return {left:true};
 }
 case 'join':{
  g=group();if(await first(db,memberSQL,g,u))return {};
  const old=await first(db,'SELECT owner_id FROM groups WHERE id=?',g);if(!old)stop('not_found',404);
  if(await blocked(db,u,old.owner_id)||await first(db,'SELECT 1 FROM bans WHERE group_id=? AND user_id=?',g,u))stop('blocked',403);
  if(!await first(db,'SELECT 1 FROM invites WHERE group_id=? AND user_id=?',g,u))stop('not_found',404);
  const size=await groupSize(db,g);
  r=await exec(db,`INSERT INTO members(group_id,user_id,slot,role,history_from)
    SELECT ?,?,s.n,'member',COALESCE((SELECT CASE WHEN i.share_history=0 THEN (SELECT COALESCE(MAX(seq),0) FROM messages WHERE group_id=i.group_id) ELSE 0 END FROM invites i WHERE i.group_id=? AND i.user_id=?),0) FROM (WITH RECURSIVE s(n) AS(SELECT 1 UNION ALL SELECT n+1 FROM s WHERE n<?) SELECT n FROM s) s WHERE NOT EXISTS(SELECT 1 FROM members WHERE group_id=? AND slot=s.n)
    AND EXISTS(SELECT 1 FROM invites WHERE group_id=? AND user_id=?)
    AND (SELECT COUNT(*) FROM members WHERE user_id=?)<12
    AND NOT EXISTS(SELECT 1 FROM bans WHERE group_id=? AND user_id=?)
    AND NOT EXISTS(SELECT 1 FROM blocks WHERE (blocker=? AND blocked=?) OR (blocked=? AND blocker=?))
    ORDER BY s.n LIMIT 1 ON CONFLICT DO NOTHING`,g,u,g,u,size,g,g,u,u,g,u,u,old.owner_id,u,old.owner_id);
  if(!changes(r)){if(await first(db,memberSQL,g,u))return {};if(await count(db,g)>=await groupSize(db,g))stop('group_full',409);stop('group_limit',409);}
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'decline':await exec(db,'DELETE FROM invites WHERE group_id=? AND user_id=?',group(),u);return {};
 case 'role':{
  g=group();other=person();if(other===u||!['member','admin'].includes(a.role))stop('bad_input');
  const actor=await checkMember(db,g,u),target=await first(db,memberSQL,g,other);
  if(!target)stop('not_member',403);if(!canModerate(actor.role,target.role))stop('forbidden',403);
  r=await exec(db,`UPDATE members SET role=? WHERE group_id=? AND user_id=? AND role<>'owner' AND EXISTS(SELECT 1 FROM groups WHERE id=? AND owner_id=?)`,a.role,g,other,g,u);
  if(!changes(r))stop('forbidden',403);
  await logMod(db,g,u,other,a.role==='admin'?'promote':'demote');
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'ban':{
  g=group();other=person();if(u===other)stop('bad_input');m=await checkMember(db,g,u);
  if(!['owner','admin'].includes(m.role))stop('forbidden',403);
  const target=await first(db,memberSQL,g,other);if(!target)stop('not_member',403);if(target.role==='owner')stop('owner',403);
  r=await exec(db,`INSERT INTO bans(group_id,user_id,at) SELECT ?,?,? FROM members m JOIN members t ON t.group_id=m.group_id
    WHERE m.group_id=? AND m.user_id=? AND t.user_id=? AND t.role<>'owner' AND (m.role='owner' OR m.role='admin' AND t.role='member') ON CONFLICT DO NOTHING`,g,other,now,g,u,other);
  if(!changes(r))stop('forbidden',403);
  await logMod(db,g,u,other,'ban');
  ctx.waitUntil(notify(env,g,other));return {};
 }
 case 'mute':{
  g=group();other=person();if(u===other)stop('bad_input');
  const actor=await checkMember(db,g,u),target=await first(db,memberSQL,g,other);
  if(!target)stop('not_member',403);if(!canModerate(actor.role,target.role))stop('forbidden',403);
  const minutes=a.minutes===undefined?60:Number(a.minutes);
  if(!Number.isInteger(minutes)||minutes<0||minutes>525600)stop('bad_input');
  const until=minutes===0?PERMANENT:now+minutes*60000;
  await exec(db,`INSERT INTO mutes(group_id,user_id,until_at) VALUES(?,?,?)
    ON CONFLICT(group_id,user_id) DO UPDATE SET until_at=excluded.until_at`,g,other,until);
  await logMod(db,g,u,other,'mute',until);
  ctx.waitUntil(notify(env,g));return {group:await snapshot(db,g,actor,u)};
 }
 case 'unmute':{
  g=group();other=person();
  const actor=await checkMember(db,g,u),target=await first(db,memberSQL,g,other);
  if(!target)stop('not_member',403);if(!canModerate(actor.role,target.role))stop('forbidden',403);
  await exec(db,'DELETE FROM mutes WHERE group_id=? AND user_id=?',g,other);
  await logMod(db,g,u,other,'unmute');
  ctx.waitUntil(notify(env,g));return {group:await snapshot(db,g,actor,u)};
 }
 case 'modLog':{
  g=group();const actor=await checkMember(db,g,u);
  if(!['owner','admin'].includes(actor.role))stop('forbidden',403);
  return {log:await modList(db,g)};
 }
 case 'settings':{
  const row=await first(db,'SELECT findable,notify_default,last_seen_vis FROM user_settings WHERE user_id=?',u)||{findable:1,notify_default:1,last_seen_vis:1};
  const groups=await list(db,`SELECT g.id,g.name FROM groups g JOIN members m ON m.group_id=g.id WHERE m.user_id=? ORDER BY g.name LIMIT 30`,u);
  const off=await list(db,'SELECT group_id FROM group_notify WHERE user_id=? AND on_=0',u);
  const offSet=new Set(off.map(r=>r.group_id));
  return {settings:{findable:!!row.findable,notify:!!row.notify_default,lastSeen:row.last_seen_vis!==0,
    groups:groups.map(x=>({id:x.id,name:x.name,on:!offSet.has(x.id)}))}};
 }
 case 'saveSettings':{
  if(typeof a.findable!=='boolean'||typeof a.notify!=='boolean')stop('bad_input');
  await exec(db,`INSERT INTO user_settings(user_id,findable,notify_default,updated_at) VALUES(?,?,?,?)
    ON CONFLICT(user_id) DO UPDATE SET findable=excluded.findable,notify_default=excluded.notify_default,updated_at=excluded.updated_at`,u,+a.findable,+a.notify,now);
  if(typeof a.lastSeen==='boolean')await exec(db,'UPDATE user_settings SET last_seen_vis=? WHERE user_id=?',+a.lastSeen,u);
  return {};
 }
 case 'notifyGroup':{
  g=group();await checkMember(db,g,u);if(typeof a.on!=='boolean')stop('bad_input');
  await exec(db,`INSERT INTO group_notify(group_id,user_id,on_) VALUES(?,?,?)
    ON CONFLICT(group_id,user_id) DO UPDATE SET on_=excluded.on_`,g,u,+a.on);
  return {};
 }
 case 'editGroup':{
  g=group();const q=[],p=[];
  if(a.name!==undefined){q.push('name=?');p.push(clean(a.name,48));}
  if(a.photo!==undefined){q.push('photo=?');p.push(picture(a.photo,30000));}
  if(a.wall!==undefined){q.push('wall=?');p.push(a.wall===''?'':picture(a.wall,160000));}
  if(a.dedication!==undefined){q.push('dedication_name=?');p.push(clean(a.dedication,60,{option:true}));}
  if(a.dua!==undefined){q.push('dedication_dua=?');p.push(clean(a.dua,300,{option:true,multiline:true}));}
  if(!q.length)stop('bad_input');await memberMutation(db,g,u,q.join(','),p);ctx.waitUntil(notify(env,g));return {};
 }
 case 'progress':{
  g=group();m=await checkMember(db,g,u);const groupData=await snapshot(db,g,m,u);if(groupData.member_count<groupData.max_members)return {me,group:groupData,progress:null};
  const size=groupData.max_members,claims=new Map((await list(db,'SELECT part,user_id,status FROM claims WHERE group_id=?',g)).map(x=>[x.part,x]));
  const parts=slot=>{const out=[];for(let part=slot;part<=30;part+=size)out.push({part,state:claims.get(part)?.status||'todo',mine:claims.get(part)?.user_id===u});return out;};
  const members=groupData.members.map(p=>({id:p.id,completed:parts(p.slot).filter(x=>x.state==='done').length}));
  const help=[...claims.entries()].filter(([,x])=>x.status==='help').map(([part,x])=>({part,by:x.user_id}));
  return {me,group:groupData,progress:{completed:[...claims.values()].filter(x=>x.status==='done').length,parts:parts(m.slot),members,help}};
 }
 case 'part':{
  g=group();m=await checkMember(db,g,u);const gd=await snapshot(db,g,m,u);
  if(!Number.isInteger(a.part)||a.part<1||a.part>30||!['todo','reading','done','help'].includes(a.state))stop('bad_input');
  if(gd.member_count<gd.max_members)stop('not_started',409);
  const held=await first(db,'SELECT user_id,status FROM claims WHERE group_id=? AND part=?',g,a.part);
  const helping=!!(held&&held.status==='help');
  const mineSlot=(a.part-m.slot)%gd.max_members===0;
  const owned=!!(held&&held.user_id===u);
  if(!mineSlot&&!(owned||(helping&&['reading','done'].includes(a.state))))stop('forbidden',403);
  if(held&&held.user_id&&held.user_id!==u&&a.state!=='todo'&&!helping)stop('forbidden',403);
  if(a.state==='todo')await exec(db,'DELETE FROM claims WHERE group_id=? AND part=? AND (user_id=? OR user_id IS NULL)',g,a.part,u);
  else await exec(db,`INSERT INTO claims(group_id,part,user_id,status,updated_at) SELECT ?,?,?,?,? WHERE EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=? AND slot=?)
    ON CONFLICT(group_id,part) DO UPDATE SET user_id=excluded.user_id,status=excluded.status,updated_at=excluded.updated_at`,g,a.part,u,a.state,now,g,u,m.slot);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'achievements':{
  const partsDone=(await first(db,'SELECT COUNT(*) n FROM claims WHERE user_id=? AND status=?',u,'done')).n;
  const finished=await list(db,`SELECT g.id,g.name,g.created_at,(SELECT MAX(updated_at) FROM claims WHERE group_id=g.id) done_at,(SELECT COUNT(*) FROM members m WHERE m.group_id=g.id) members
    FROM groups g JOIN members me ON me.group_id=g.id AND me.user_id=?
    WHERE (SELECT COUNT(*) FROM claims c2 WHERE c2.group_id=g.id AND c2.status='done')>=30 GROUP BY g.id ORDER BY done_at DESC LIMIT 20`,u);
  const streak=await longestStreak(db,u);
  const badges=[{id:'first_part',label:'أول جزء',earned:partsDone>=1},{id:'first_khatma',label:'أول ختمة',earned:finished.length>=1},{id:'five_khatmas',label:'5 ختمات',earned:finished.length>=5},{id:'wird_7',label:'ورد ٧ أيام متتالية',earned:streak>=7},{id:'wird_30',label:'المحافظة على الورد ٣٠ يومًا',earned:streak>=30}];
  const have=new Set((await list(db,'SELECT badge FROM user_badges WHERE user_id=?',u)).map(x=>x.badge));
  for(const b of badges)if(b.earned&&!have.has(b.id)){await exec(db,'INSERT INTO user_badges(user_id,badge,earned_at) SELECT ?,?,? ON CONFLICT DO NOTHING',u,b.id,now);have.add(b.id);}
  const earnedAt=Object.fromEntries((await list(db,'SELECT badge,earned_at FROM user_badges WHERE user_id=?',u)).map(x=>[x.badge,x.earned_at]));
  return {achievements:{parts:partsDone,khatmas:finished.length,streak,history:finished.map(g=>({id:g.id,name:g.name,members:g.members,completed_at:g.done_at})),badges:badges.map(b=>({...b,at:earnedAt[b.id]||null}))}};
 }
 case 'tadabbur':{
  g=group();await checkMember(db,g,u);
  const rows=await list(db,'SELECT t.id,t.text,t.ref,t.at,t.author_id,p.name,p.photo FROM tadabbur t JOIN profiles p ON p.id=t.author_id WHERE t.group_id=? ORDER BY t.at DESC LIMIT 30',g);
  const hidT=await hiddenFrom(db,u);return {tadabbur:rows.map(r=>({id:r.id,text:r.text,ref:r.ref,at:r.at,author:{id:r.author_id,name:r.name,photo:hidT.has(r.author_id)?null:r.photo}}))};
 }
 case 'tPost':{
  g=group();await checkMember(db,g,u);
  const text=clean(a.text,600,{multiline:true}),ref=a.ref===undefined?'':clean(a.ref,60,{option:true});
  if(await becomeMuted(db,g,u))stop('muted',403);
  r=await exec(db,`INSERT INTO tadabbur(id,group_id,author_id,ref,text,at) SELECT ?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=?)
    AND (SELECT COUNT(*) FROM tadabbur WHERE group_id=? AND author_id=? AND at>?)<20`,crypto.randomUUID(),g,u,ref,text,now,g,u,g,u,now-3600000);
  if(!changes(r))stop('rate_limited',429);ctx.waitUntil(notify(env,g));return {};
 }
 case 'registerDevice':{
  if(typeof a.token!=='string'||a.token.length<60||a.token.length>4096||!/^[A-Za-z0-9_:.-]+$/.test(a.token))stop('bad_input');
  if(!['android','ios'].includes(a.platform))stop('bad_input');
  r=await exec(db,`INSERT INTO devices(user_id,token,platform,updated_at) SELECT ?,?,?,? WHERE (SELECT COUNT(*) FROM devices WHERE user_id=?)<5
    ON CONFLICT(user_id,token) DO UPDATE SET updated_at=excluded.updated_at`,u,a.token,a.platform,now,u);
  if(!changes(r)&&!await first(db,'SELECT 1 FROM devices WHERE user_id=? AND token=?',u,a.token))stop('rate_limited',429);
  return {};
 }
 case 'wird':{
  g=group();await checkMember(db,g,u);return {me,wird:await wirdState(db,g,u)};
 }
 case 'wirdSet':{
  g=group();await checkMember(db,g,u);
  const target=Number(a.target),offset=Number(a.offset),remind=a.remind===undefined||a.remind===null||a.remind===''?null:a.remind;
  if(!Number.isInteger(target)||target<1||target>20)stop('bad_input');
  if(remind!==null&&(typeof remind!=='string'||!HHMM.test(remind)))stop('bad_input');
  if(!Number.isInteger(offset)||offset<-720||offset>840)stop('bad_input');
  await exec(db,`INSERT INTO wird_settings(group_id,user_id,target,remind_at,offset_min,updated_at) VALUES(?,?,?,?,?,?)
   ON CONFLICT(group_id,user_id) DO UPDATE SET target=excluded.target,remind_at=excluded.remind_at,offset_min=excluded.offset_min,updated_at=excluded.updated_at`,g,u,target,remind,offset,now);
  return {wird:await wirdState(db,g,u)};
 }
 case 'wirdLog':{
  g=group();await checkMember(db,g,u);const pages=a.pages===undefined?1:Number(a.pages);
  if(!Number.isInteger(pages)||pages<1||pages>20)stop('bad_input');
  const s=await first(db,'SELECT target,offset_min FROM wird_settings WHERE group_id=? AND user_id=?',g,u)||{target:4,offset_min:0};
  const day=dayKey(s.offset_min);
  await exec(db,`INSERT INTO wird(group_id,user_id,day,pages,done,updated_at) VALUES(?,?,?,?,?,?)
   ON CONFLICT(group_id,user_id,day) DO UPDATE SET pages=MIN(999,wird.pages+excluded.pages),
   done=CASE WHEN MIN(999,wird.pages+excluded.pages)>=? THEN 1 ELSE wird.done END,updated_at=excluded.updated_at`,g,u,day,pages,pages>=s.target?1:0,now,s.target);
  return {wird:await wirdState(db,g,u)};
 }
 case 'tasbih':{
  g=group();await checkMember(db,g,u);const day=dayKey(0);
  const hidS=await hiddenFrom(db,u);
 const rows=await list(db,'SELECT t.user_id,t.count,p.name,p.photo,p.username FROM tasbih t JOIN profiles p ON p.id=t.user_id WHERE t.group_id=? AND t.day=? ORDER BY t.count DESC LIMIT 20',g,day);
  return {me,tasbih:{day,total:rows.reduce((n,r)=>n+Number(r.count),0),mine:Number((rows.find(r=>r.user_id===u)||{count:0}).count),members:rows.map(r=>({id:r.user_id,name:r.name,username:r.username,photo:hidS.has(r.user_id)?null:r.photo,count:Number(r.count)}))}};
 }
 case 'tasbihAdd':{
  g=group();await checkMember(db,g,u);const add=a.count===undefined?1:Number(a.count);
  if(!Number.isInteger(add)||add<1||add>999)stop('bad_input');
  if(await becomeMuted(db,g,u))stop('muted',403);
  const day=dayKey(0);
  await exec(db,`INSERT INTO tasbih(group_id,user_id,day,count,updated_at) VALUES(?,?,?,?,?)
   ON CONFLICT(group_id,user_id,day) DO UPDATE SET count=MIN(1000000,tasbih.count+excluded.count),updated_at=excluded.updated_at`,g,u,day,add,now);
  const t=await first(db,'SELECT COALESCE(SUM(count),0) c FROM tasbih WHERE group_id=? AND day=?',g,day);
  const mine=await first(db,'SELECT count FROM tasbih WHERE group_id=? AND user_id=? AND day=?',g,u,day);
  return {me,tasbih:{day,total:Number(t.c),mine:Number(mine?mine.count:0)}};
 }
 case 'link':{
  g=group();m=await checkMember(db,g,u);if(!['owner','admin'].includes(m.role))stop('forbidden',403);
  const uses=a.max_uses===undefined?5:Number(a.max_uses),hours=a.hours===undefined?72:Number(a.hours);
  if(!Number.isInteger(uses)||uses<1||uses>50||!Number.isInteger(hours)||hours<1||hours>168)stop('bad_input');
  const token=[...crypto.getRandomValues(new Uint8Array(24))].map(b=>b.toString(16).padStart(2,'0')).join('');
  const lid=crypto.randomUUID();
  r=await exec(db,`INSERT INTO invite_links(id,group_id,token_hash,created_by,created_at,expires_at,max_uses) SELECT ?,?,?,?,?,?,?
    WHERE (SELECT COUNT(*) FROM invite_links WHERE group_id=? AND revoked=0 AND expires_at>?)<5`,lid,g,await tokenHash(token),u,now,now+hours*HOUR,uses,g,now);
  if(!changes(r))stop('rate_limited',429);return {link:'rafiq://khatma?invite='+token,expires_at:now+hours*HOUR,max_uses:uses};
 }
 case 'revokeLink':{
  g=group();m=await checkMember(db,g,u);if(!['owner','admin'].includes(m.role))stop('forbidden',403);
  await exec(db,'UPDATE invite_links SET revoked=1 WHERE id=? AND group_id=?',id(a.link),g);return {};
 }
 case 'joinLink':{
  if(typeof a.token!=='string'||!/^[0-9a-f]{48}$/.test(a.token))stop('bad_input');
  const row=await first(db,`SELECT id,group_id,max_uses,uses,expires_at,revoked FROM invite_links WHERE token_hash=?`,await tokenHash(a.token));
  if(!row||row.revoked||row.expires_at<=now||row.uses>=row.max_uses)stop('not_found',404);
  g=row.group_id;if(await first(db,memberSQL,g,u))return {id:g};
  const owner=(await first(db,'SELECT owner_id FROM groups WHERE id=?',g)||{}).owner_id;if(!owner)stop('not_found',404);
  if(await blocked(db,u,owner)||await first(db,'SELECT 1 FROM bans WHERE group_id=? AND user_id=?',g,u))stop('blocked',403);
  const size=await groupSize(db,g);
  const taken=await exec(db,`UPDATE invite_links SET uses=uses+1 WHERE id=? AND revoked=0 AND uses<max_uses AND expires_at>?`,row.id,now);
  if(!changes(taken))stop('not_found',404);
  r=await exec(db,`INSERT INTO members(group_id,user_id,slot,role)
    SELECT ?,?,s.n,'member' FROM (WITH RECURSIVE s(n) AS(SELECT 1 UNION ALL SELECT n+1 FROM s WHERE n<?) SELECT n FROM s) s
    WHERE NOT EXISTS(SELECT 1 FROM members WHERE group_id=? AND slot=s.n) ORDER BY s.n LIMIT 1 ON CONFLICT DO NOTHING`,g,u,size,g);
  if(!changes(r))stop('group_full',409);
  ctx.waitUntil(notify(env,g));return {id:g};
 }
 case 'mediaUp':{
  g=group();await checkMember(db,g,u);
  if(!env.MEDIA)stop('unavailable',503);
  const kind=['photo','video','voice','sticker'].includes(a.kind)?a.kind:null;
  if(!kind)stop('bad_input');
  const buf=b64buf(a.data);
  if(!buf.length||buf.length>20*1024*1024)stop('too_large',413);
  const mime=clean(a.mime,80,{option:true})||'application/octet-stream';
  const path='g/'+g+'/'+crypto.randomUUID();
  await env.MEDIA.put(path,buf,{metadata:{mime}});
  await env.MEDIA.put(path+':m',JSON.stringify({mime}),{expirationTtl:60*60*24*365});
  return {path,mime,bytes:buf.length};
 }
 case 'pollVote':{
  g=group();await checkMember(db,g,u);
  const pid=id(a.poll),idx=Number(a.idx);
  if(!Number.isSafeInteger(idx)||idx<0)stop('bad_input');
  const p=await first(db,'SELECT id,options,multi,quiz FROM polls WHERE id=? AND group_id=?',pid,g);
  if(!p)stop('not_found',404);
  let opts=[];try{opts=JSON.parse(p.options);}catch(e){}
  if(idx>=opts.length)stop('bad_input');
  if(await becomeMuted(db,g,u))stop('muted',403);
  const mine=await list(db,'SELECT idx FROM poll_votes WHERE poll_id=? AND user_id=?',pid,u);
  if(mine.length&&!p.multi)await exec(db,'DELETE FROM poll_votes WHERE poll_id=? AND user_id=?',pid,u);
  else if(!p.multi&&mine.some(x=>x.idx===idx)){await exec(db,'DELETE FROM poll_votes WHERE poll_id=? AND user_id=? AND idx=?',pid,u,idx);ctx.waitUntil(notify(env,g));return {};}
  if(mine.some(x=>x.idx===idx)&&p.multi){await exec(db,'DELETE FROM poll_votes WHERE poll_id=? AND user_id=? AND idx=?',pid,u,idx);ctx.waitUntil(notify(env,g));return {};}
  await exec(db,'INSERT INTO poll_votes(poll_id,user_id,idx,at) VALUES(?,?,?,?) ON CONFLICT DO NOTHING',pid,u,idx,now);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'read':{
  g=group();await checkMember(db,g,u);
  const seq=Number(a.seq);
  if(!Number.isSafeInteger(seq)||seq<1)stop('bad_input');
  await exec(db,`INSERT INTO reads(group_id,user_id,last_seq,at) VALUES(?,?,?,?)
   ON CONFLICT(group_id,user_id) DO UPDATE SET last_seq=MAX(reads.last_seq,excluded.last_seq),at=excluded.at`,g,u,seq,now);
  return {};
 }
 case 'searchMsg':{
  g=group();await checkMember(db,g,u);
  return await searchMessages(db,g,u,a);
 }
 case 'history':{
  g=group();m=await checkMember(db,g,u);
  const payload={history:await history(env,db,g,u,a,url.origin)};
  if(a.before===undefined)payload.history.ticks=await receipts(env,db,ctx,g,u);
  if(a.details!==false){payload.me=me;payload.group=await snapshot(db,g,m,u);}return payload;
 }
 case 'ticket':{
  g=group();await checkMember(db,g,u);
  const t=crypto.randomUUID();
  const res=await db.batch([stmt(db,'DELETE FROM tickets WHERE expires <= ?',now),stmt(db,`INSERT INTO tickets(id,group_id,user_id,expires) SELECT ?,?,?,? WHERE (SELECT COUNT(*) FROM tickets WHERE user_id=? AND group_id=?)<4`,t,g,u,now+20000,u,g)]);
  if(!changes(res[1]))stop('rate_limited',429);return {ticket:t,url:'wss://'+url.host+'/v1/live'};
 }
 case 'send':{
  g=group();await checkMember(db,g,u);
  const rawText=typeof a.text==='string'?a.text:'',nonce=id(a.nonce);
  const text=rawText.trim()?clean(rawText,1000,{multiline:true}):'';
  const old=await first(db,'SELECT id FROM messages WHERE group_id=? AND author_id=? AND nonce=?',g,u,nonce);
  if(old)return {id:old.id};
  const normalized=' '+phrase(text)+' ';
  const banned=phrase(text)&&await first(db,`SELECT 1 FROM words WHERE instr(?, ' '||pattern||' ')>0 LIMIT 1`,normalized);
  if(banned)stop('prohibited',400);if(await becomeMuted(db,g,u))stop('muted',403);
  let reply=null;
  if(a.reply!==undefined&&a.reply!==null&&a.reply!==''){reply=id(a.reply);if(!await first(db,'SELECT 1 FROM messages WHERE group_id=? AND id=?',g,reply))stop('not_found',404);}
  let media=null;
  if(a.media!==undefined&&a.media!==null){
    const m=a.media;
    if(typeof m!=='object')stop('bad_input');
    const mk=['photo','video','voice','sticker'].includes(m.kind)?m.kind:null;
    const mp=clean(m.path,300,{option:true});
    if(!mk||!mp||!mp.startsWith('g/'))stop('bad_input');
    media={kind:mk,path:mp,mime:m.mime?clean(m.mime,80,{option:true}):null,
      bytes:Math.max(0,Math.min(52428800,Number(m.bytes)||0)),
      ms:Math.max(0,Math.min(3600000,Number(m.ms)||0)),
      w:Math.max(0,Math.min(10000,Number(m.w)||0)),h:Math.max(0,Math.min(10000,Number(m.h)||0)),
      hd:m.hd?1:0,thumb:m.thumb?clean(m.thumb,300,{option:true}):null};
  }
  if(!text&&!media)stop('bad_input');
  const kind=a.kind===undefined?'text':a.kind;
  if(!['text','ayah','dhikr','dua','poll'].includes(kind))stop('bad_input');
  const src=(kind==='text'||kind==='poll')?null:clean(a.src,120,{option:true});
  if(kind!=='text'&&kind!=='poll'&&!src)stop('bad_input');
  const message=crypto.randomUUID();
  r=await exec(db,`INSERT INTO messages(id,group_id,author_id,nonce,text,at,reply_to,kind,src,
    media_path,media_kind,media_mime,media_bytes,media_ms,media_w,media_h,media_hd,media_thumb)
    SELECT ?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=?)
    AND NOT EXISTS(SELECT 1 FROM mutes WHERE group_id=? AND user_id=? AND until_at>?)
    AND (SELECT COUNT(*) FROM messages INDEXED BY messages_rate WHERE group_id=? AND author_id=? AND at>=?)<12
    AND NOT EXISTS(SELECT 1 FROM words WHERE instr(?, ' '||pattern||' ')>0) ON CONFLICT DO NOTHING`,message,g,u,nonce,text,now,reply,kind,src,
    media?media.path:null,media?media.kind:null,media?media.mime:null,media?media.bytes:null,media?media.ms:null,
    media?media.w:null,media?media.h:null,media?media.hd:0,media?media.thumb:null,
    g,u,g,u,now,g,u,now-60000,normalized);
  if(!changes(r)){const old=await first(db,'SELECT id FROM messages WHERE group_id=? AND author_id=? AND nonce=?',g,u,nonce);if(old)return {id:old.id};stop('rate_limited',429);}
  if(kind==='poll'){
   const opts=Array.isArray(a.poll&&a.poll.options)?a.poll.options.map(x=>clean(x,120)).filter(Boolean):[];
   if(opts.length<2||opts.length>12)stop('bad_input');
   const quiz=!!(a.poll&&a.poll.quiz),correct=quiz?Number(a.poll.correct):null;
   if(quiz&&!(Number.isInteger(correct)&&correct>=0&&correct<opts.length))stop('bad_input');
   await exec(db,`INSERT INTO polls(id,group_id,message_id,question,options,anonymous,multi,quiz,correct,created_by,at)
    VALUES(?,?,?,?,?,?,?,?,?,?,?)`,crypto.randomUUID(),g,message,text,JSON.stringify(opts),
    a.poll&&a.poll.anonymous?1:0,a.poll&&a.poll.multi?1:0,quiz?1:0,quiz?correct:null,u,now);
  }
  const mentions=(String(text).match(/@[A-Za-z0-9_.]{5,24}/g)||[]).map(x=>x.slice(1).toLowerCase()).slice(0,10);
  ctx.waitUntil(notify(env,g));ctx.waitUntil(pushGroup(env,g,u,text,message));
  if(mentions.length)ctx.waitUntil(pushMentions(env,g,u,text,mentions));
  if(reply){ctx.waitUntil((async()=>{const ra=await first(env.DB,'SELECT author_id FROM messages WHERE id=?',reply);if(ra&&ra.author_id)await pushOne(env,g,u,ra.author_id,text,{reply:'1'});})());}
  return {id:message};
 }
 case 'edit':{
  g=group();mid=msg();await checkMember(db,g,u);
  const q=await findMessage(db,g,mid);
  if(q.removed||q.author_id!==u)stop('forbidden',403);
  if(q.media_path&&!q.text)stop('bad_input');
  const t=clean(a.text,1000,{multiline:true});
  if(!t)stop('bad_input');
  if(phrase(t)&&await first(db,`SELECT 1 FROM words WHERE instr(?, ' '||pattern||' ')>0 LIMIT 1`,' '+phrase(t)+' '))stop('prohibited',400);
  if(await becomeMuted(db,g,u))stop('muted',403);
  await exec(db,`UPDATE messages SET text=?,edited_at=? WHERE group_id=? AND id=? AND author_id=? AND removed=0`,t,now,g,mid,u);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'react':{
  g=group();mid=msg();await checkMember(db,g,u);if(!RX.includes(a.emoji)||typeof a.set!=='boolean')stop('bad_input');
  const q=await findMessage(db,g,mid);if(q.removed||await blocked(db,u,q.author_id))stop('not_found',404);
  if(a.set){if(await becomeMuted(db,g,u))stop('muted',403);await exec(db,`INSERT INTO reactions(message_id,user_id,emoji) SELECT ?,?,?
   WHERE EXISTS(SELECT 1 FROM messages WHERE id=? AND group_id=? AND removed=0) AND EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=?)
   AND NOT EXISTS(SELECT 1 FROM mutes WHERE group_id=? AND user_id=? AND until_at>?)
   ON CONFLICT(message_id,user_id) DO UPDATE SET emoji=excluded.emoji`,mid,u,a.emoji,mid,g,g,u,g,u,now);}
  else await exec(db,`DELETE FROM reactions WHERE message_id=? AND user_id=? AND emoji=?`,mid,u,a.emoji);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'report':{
  g=group();mid=msg();await checkMember(db,g,u);
  const q=await findMessage(db,g,mid);if(q.author_id===u||q.removed)stop('bad_input');
  if(await blocked(db,u,q.author_id))stop('not_found',404);
  const rid=crypto.randomUUID();
  await db.batch([
   stmt(db,`INSERT INTO reports(id,message_id,reporter,target,group_id,at) SELECT ?,?,?,?,?,? WHERE EXISTS(SELECT 1 FROM messages WHERE id=? AND group_id=? AND removed=0)
    AND EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=?) ON CONFLICT DO NOTHING`,rid,mid,u,q.author_id,g,now,mid,g,g,u),
   stmt(db,`INSERT INTO mutes(group_id,user_id,until_at) SELECT ?,?,? WHERE EXISTS(SELECT 1 FROM reports WHERE id=?)
    AND (SELECT COUNT(DISTINCT reporter) FROM reports rr JOIN members mm ON mm.group_id=rr.group_id AND mm.user_id=rr.reporter WHERE rr.group_id=? AND rr.target=? AND rr.at>=? AND rr.resolved=0)>=3
    ON CONFLICT(group_id,user_id) DO UPDATE SET until_at=excluded.until_at WHERE mutes.until_at<=?`,g,q.author_id,now+24*HOUR,rid,g,q.author_id,now-24*HOUR,now)]);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'delete':{
  g=group();mid=msg();m=await checkMember(db,g,u);const q=await findMessage(db,g,mid);
  if(!admin&&q.author_id!==u&&!['owner','admin'].includes(m.role))stop('forbidden',403);
  await db.batch([stmt(db,`UPDATE messages SET removed=1,text='',deleted_by=?,deleted_at=? WHERE group_id=? AND id=? AND EXISTS(SELECT 1 FROM members WHERE group_id=? AND user_id=? AND (role IN('owner','admin') OR messages.author_id=? OR ?=1))`,u,now,g,mid,g,u,u,+admin),stmt(db,`DELETE FROM reactions WHERE message_id=? AND EXISTS(SELECT 1 FROM messages WHERE id=? AND removed=1)`,mid,mid),stmt(db,'DELETE FROM pins WHERE group_id=? AND message_id=?',g,mid)]);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'hidePhoto':{
  const un=cleanUser(a.person);const target=await first(db,'SELECT id FROM profiles WHERE username_norm=?',un.toLowerCase());
  if(!target)stop('no_such_user',404);
  if(target.id===u)stop('bad_input');
  await exec(db,'INSERT INTO photo_hide(user_id,hidden_from,at) SELECT ?,?,? WHERE (SELECT COUNT(*) FROM photo_hide WHERE user_id=?)<200 ON CONFLICT DO NOTHING',u,target.id,now,u);
  const names=await list(db,'SELECT p.username FROM photo_hide h JOIN profiles p ON p.id=h.hidden_from WHERE h.user_id=? ORDER BY h.at DESC LIMIT 200',u);
  return {me,hidden:names.map(x=>x.username)};
 }
 case 'unhidePhoto':{
  const un=cleanUser(a.person);const target=await first(db,'SELECT id FROM profiles WHERE username_norm=?',un.toLowerCase());
  if(!target)stop('no_such_user',404);
  await exec(db,'DELETE FROM photo_hide WHERE user_id=? AND hidden_from=?',u,target.id);
  const names=await list(db,'SELECT p.username FROM photo_hide h JOIN profiles p ON p.id=h.hidden_from WHERE h.user_id=? ORDER BY h.at DESC LIMIT 200',u);
  return {me,hidden:names.map(x=>x.username)};
 }
 case 'blockList':{
   const rows=await list(db,'SELECT p.id,p.username,p.name FROM blocks b JOIN profiles p ON p.id=b.blocked WHERE b.blocker=? LIMIT 200',u);
   return {blocked:rows};
  }
  case 'hideList':{
  const names=await list(db,'SELECT p.username FROM photo_hide h JOIN profiles p ON p.id=h.hidden_from WHERE h.user_id=? ORDER BY h.at DESC LIMIT 200',u);
  return {me,hidden:names.map(x=>x.username)};
 }
 case 'typing':{
  g=group();await checkMember(db,g,u);
  await env.ROOMS.get(env.ROOMS.idFromName(g)).fetch('https://room.internal/typing',{method:'POST',headers:{'x-user':u}}).catch(()=>{});
  return {};
 }
 case 'pin':{
  g=group();mid=msg();m=await checkMember(db,g,u);
  if(typeof a.pin!=='boolean')stop('bad_input');
  const q=await findMessage(db,g,mid),mod=['owner','admin'].includes(m.role)||!!admin;
  if(!mod&&q.author_id!==u)stop('forbidden',403);
  if(a.pin){
   if(q.removed)stop('bad_input');
   if(await becomeMuted(db,g,u))stop('muted',403);
   await exec(db,'DELETE FROM pins WHERE group_id=? AND by_user=?',g,u);
   await exec(db,'INSERT INTO pins(group_id,message_id,by_user,at) SELECT ?,?,?,? WHERE (SELECT COUNT(*) FROM pins WHERE group_id=?)<3 ON CONFLICT(group_id,message_id) DO UPDATE SET by_user=excluded.by_user,at=excluded.at',g,mid,u,now,g);
   if(!await first(db,'SELECT 1 FROM pins WHERE group_id=? AND message_id=?',g,mid))stop('pin_limit',409);
   ctx.waitUntil((async()=>{const txt=await first(db,'SELECT text FROM messages WHERE id=?',mid);const muted=await list(db,'SELECT user_id FROM group_notify WHERE group_id=? AND on_=0',g);for(const r of muted)await pushOne(env,g,u,r.user_id,txt&&txt.text||'رسالة مثبتة',{pin:'1'});})());
  }
  else await exec(db,'DELETE FROM pins WHERE group_id=? AND message_id=? AND (by_user=? OR ?=1)',g,mid,u,mod?1:0);
  ctx.waitUntil(notify(env,g));return {};
 }
 case 'block':{
  other=person();if(u===other||typeof a.blocked!=='boolean')stop('bad_input');
  if(a.blocked){if(!await first(db,'SELECT 1 FROM profiles WHERE id=?',other))stop('not_found',404);
   await db.batch([stmt(db,'INSERT OR IGNORE INTO blocks(blocker,blocked) VALUES(?,?)',u,other),stmt(db,`DELETE FROM invites WHERE (user_id=? AND group_id IN(SELECT id FROM groups WHERE owner_id=?)) OR (user_id=? AND group_id IN(SELECT id FROM groups WHERE owner_id=?))`,u,other,other,u)]);}
  else await exec(db,'DELETE FROM blocks WHERE blocker=? AND blocked=?',u,other);
  const groups=await list(db,'SELECT a.group_id FROM members a JOIN members b ON a.group_id=b.group_id WHERE a.user_id=? AND b.user_id=?',u,other);
  for(const row of groups)ctx.waitUntil(notify(env,row.group_id));return {profile:{...safeUser(await first(db,userSQL+' WHERE id=?',other)),blocked:a.blocked}};
 }
 case 'moderation':{
  if(!admin)stop('forbidden',403);
  const exceptions=await list(db,'SELECT word FROM words ORDER BY word LIMIT 300');
  const reports=await list(db,`SELECT r.id,r.message_id,r.group_id,r.at,g.name group_name,
    rp.name reporter_name,rp.username reporter_username,tp.name target_name,tp.username target_username,
    CASE WHEN m.removed=1 THEN NULL ELSE m.text END text,m.removed
    FROM reports r JOIN messages m ON m.id=r.message_id JOIN groups g ON g.id=r.group_id
    LEFT JOIN profiles rp ON rp.id=r.reporter LEFT JOIN profiles tp ON tp.id=r.target
    WHERE r.resolved=0 ORDER BY r.at DESC LIMIT 40`);
  const liveStories=await list(db,`SELECT s.id,s.user_id,s.created_at,p.name,p.username,
    (SELECT COUNT(*) FROM story_views v WHERE v.story_id=s.id) views,
    (SELECT g.name FROM members m JOIN groups g ON g.id=m.group_id WHERE m.user_id=s.user_id LIMIT 1) group_name
    FROM stories s JOIN profiles p ON p.id=s.user_id WHERE s.removed=0 AND COALESCE(s.expires_at,s.created_at+86400000)>? ORDER BY s.created_at DESC LIMIT 40`,now);
  const openN=await first(db,'SELECT COUNT(*) n FROM reports WHERE resolved=0');
  const doneN=await first(db,'SELECT COUNT(*) n FROM reports WHERE resolved=1 AND at>?',now-604800000);
  const wordN=await first(db,'SELECT COUNT(*) n FROM words');
  return {moderation:{words:exceptions.map(x=>x.word),reports,stories:liveStories.map(x=>({id:x.id,name:x.name,username:x.username,group_name:x.group_name||'',views:Number(x.views||0),at:Number(x.created_at)})),
    counts:{open:Number(openN.n||0),closed:Number(doneN.n||0),words:Number(wordN.n||0)}}};
 }
 case 'word':{
  if(!admin)stop('forbidden',403);const w=clean(a.word,50),p=phrase(w);if(!p||typeof a.remove!=='boolean')stop('bad_input');
  if(a.remove)await exec(db,'DELETE FROM words WHERE word=?',w);
  else {r=await exec(db,'INSERT INTO words(word,pattern) SELECT ?,? WHERE (SELECT COUNT(*) FROM words)<300 ON CONFLICT DO NOTHING',w,p);if(!changes(r)&&!await first(db,'SELECT word FROM words WHERE pattern=?',p))stop('rate_limited',429);}
  return {};
 }
 case 'resolve':{
  if(!admin)stop('forbidden',403);const rid=id(a.report);if(typeof a.remove!=='boolean')stop('bad_input');
  r=await first(db,'SELECT group_id,message_id FROM reports WHERE id=? AND resolved=0',rid);if(!r)stop('not_found',404);
  if(a.remove){await db.batch([stmt(db,"UPDATE messages SET removed=1,text='',deleted_by=?,deleted_at=? WHERE id=?",u,now,r.message_id),stmt(db,'DELETE FROM reactions WHERE message_id=?',r.message_id),stmt(db,'UPDATE reports SET resolved=1 WHERE message_id=?',r.message_id)]);ctx.waitUntil(notify(env,r.group_id));}
  else await exec(db,'UPDATE reports SET resolved=1 WHERE id=?',rid);return {};
 }
 case 'eraseProfile':{
  const groups=await list(db,'SELECT group_id FROM members WHERE user_id=?',u);
  // Explicit community deletion removes authored content and groups owned by the user, without touching their Supabase account.
  await db.batch([
   stmt(db,'DELETE FROM groups WHERE owner_id=?',u),stmt(db,'DELETE FROM reports WHERE reporter=? OR target=?',u,u),
   stmt(db,'DELETE FROM user_devices WHERE user_id=?',u),stmt(db,'DELETE FROM reactions WHERE user_id=?',u),stmt(db,'DELETE FROM messages WHERE author_id=?',u),
   stmt(db,'DELETE FROM invites WHERE user_id=?',u),stmt(db,'DELETE FROM bans WHERE user_id=?',u),
   stmt(db,'DELETE FROM group_notify WHERE user_id=?',u),stmt(db,'DELETE FROM user_settings WHERE user_id=?',u),
   stmt(db,'DELETE FROM profile_photos WHERE user_id=?',u),
   stmt(db,'DELETE FROM mod_log WHERE actor_id=? OR target_id=?',u,u),
   stmt(db,'UPDATE completed SET reader_id=NULL WHERE reader_id=?',u),stmt(db,'DELETE FROM mutes WHERE user_id=?',u),stmt(db,'DELETE FROM tickets WHERE user_id=?',u),
   stmt(db,'DELETE FROM blocks WHERE blocker=? OR blocked=?',u,u),stmt(db,'DELETE FROM poll_votes WHERE user_id=?',u),stmt(db,'DELETE FROM polls WHERE created_by=?',u),stmt(db,'DELETE FROM reads WHERE user_id=?',u),stmt(db,'DELETE FROM members WHERE user_id=?',u),stmt(db,'DELETE FROM profiles WHERE id=?',u)]);
  for(const x of groups)ctx.waitUntil(notify(env,x.group_id,u));return {me:null,groups:[],invites:[]};
 }
 case 'stories':{
  const mineRow=await first(db,'SELECT id,photo,caption,privacy,no_forward,created_at,pinned,archived FROM stories WHERE user_id=? AND removed=0 AND archived=0 AND (pinned=1 OR COALESCE(expires_at,created_at+86400000)>?) ORDER BY created_at DESC LIMIT 1',u,now);
  const mineIds=(await list(db,'SELECT id FROM stories WHERE user_id=? AND removed=0 AND archived=0 AND (pinned=1 OR COALESCE(expires_at,created_at+86400000)>?) ORDER BY created_at DESC LIMIT 13',u,now)).map(r=>r.id).reverse();
  const rows=await list(db,'SELECT id,user_id,privacy,created_at,pinned FROM stories WHERE removed=0 AND archived=0 AND (pinned=1 OR COALESCE(expires_at,created_at+86400000)>?) AND user_id<>? ORDER BY pinned DESC, created_at DESC LIMIT 120',now,u);
  const ids=rows.map(r=>r.id);
  const marks=ids.map(()=>'?').join(',');
  const aud=ids.length?await list(db,`SELECT story_id,user_id,mode FROM story_audience WHERE story_id IN (${marks})`,...ids):[];
  const inc=new Map(),exc=new Map();
  for(const x of aud){const bag=x.mode==='include'?inc:exc;if(!bag.has(x.story_id))bag.set(x.story_id,new Set());bag.get(x.story_id).add(x.user_id);}
  const blockedRows=await list(db,'SELECT blocker,blocked FROM blocks WHERE blocker=? OR blocked=? LIMIT 400',u,u);
  const blk=new Set();for(const b of blockedRows)blk.add(b.blocker===u?b.blocked:b.blocker);
  const peerRows=await peersOf(db,u);
  const byId=new Map(peerRows.map(p=>[p.id,p]));
  const seen=ids.length?new Set((await list(db,`SELECT story_id FROM story_views WHERE viewer_id=? AND story_id IN (${marks})`,u,...ids)).map(r=>r.story_id)):new Set();
  const feed=[];
  for(const r of rows){
    const p=byId.get(r.user_id);if(!p||blk.has(r.user_id))continue;
    const ex=exc.get(r.id);if(ex&&ex.has(u))continue;
    const inl=inc.get(r.id);if(r.privacy==='circle'&&!(inl&&inl.has(u)))continue;
    feed.push({id:r.id,author:p,at:Number(r.created_at),viewed:seen.has(r.id)});
  }
  const mine=mineRow?{id:mineRow.id,photo:mineRow.photo,caption:mineRow.caption||'',privacy:mineRow.privacy,no_forward:!!mineRow.no_forward,at:Number(mineRow.created_at),views:Number((await first(db,'SELECT COUNT(*) n FROM story_views WHERE story_id=?',mineRow.id)).n)}:null;
  const picks=mine?await list(db,'SELECT user_id,mode FROM story_audience WHERE story_id=?',mine.id):[];
  return {me,stories:{hours:true,mine,mineIds,feed,peers:peerRows,include:picks.filter(x=>x.mode==='include').map(x=>x.user_id),exclude:picks.filter(x=>x.mode==='exclude').map(x=>x.user_id)}};
 }
 case 'story':{
  const sid=id(a.story);
  const s=await first(db,'SELECT id,user_id,photo,caption,privacy,no_forward,created_at,removed,pinned,archived,expires_at FROM stories WHERE id=?',sid);
  if(!s||s.removed)stop('not_found',404);
  const isMine=s.user_id===u;
  if(!isMine&&(s.archived||(!s.pinned&&Number(s.expires_at||Number(s.created_at)+DAY)<=now)))stop('not_found',404);
  if(!isMine){
   if(!await storyVisible(db,u,s))stop('not_found',404);
   await exec(db,'INSERT INTO story_views(story_id,viewer_id,at) VALUES(?,?,?) ON CONFLICT(story_id,viewer_id) DO UPDATE SET at=excluded.at',sid,u,now);
  }
  const author=safeUser(await first(db,userSQL+' WHERE id=?',s.user_id));
  const views=Number((await first(db,'SELECT COUNT(*) n FROM story_views WHERE story_id=?',sid)).n);
  let viewers=[],likes=0,liked=false;
  if(isMine){
   const rows=await list(db,'SELECT p.id,p.name,p.username,p.photo,v.liked FROM story_views v JOIN profiles p ON p.id=v.viewer_id WHERE v.story_id=? ORDER BY v.liked DESC, v.at DESC LIMIT 200',sid);
   // The Android bridge drops replies above ~1.1 MB, so avatars stop once the budget is spent.
   let budget=600000;
   viewers=rows.map(r=>{const size=(r.photo||'').length,keep=size<=budget;if(keep)budget-=size;return {id:r.id,name:r.name,username:r.username,photo:keep?r.photo:null,liked:!!r.liked};});
   likes=Number((await first(db,'SELECT COUNT(*) n FROM story_views WHERE story_id=? AND liked=1',sid)).n);
  }else liked=!!(await first(db,'SELECT liked FROM story_views WHERE story_id=? AND viewer_id=?',sid,u))?.liked;
  return {me,story:{id:s.id,author,photo:s.photo,caption:s.caption||'',at:Number(s.created_at),privacy:s.privacy,no_forward:!!s.no_forward,views,mine:isMine,viewers,likes,liked}};
 }
 case 'storyLike':{
  const sid=id(a.story);if(typeof a.like!=='boolean')stop('bad_input');
  const s=await first(db,'SELECT id,user_id,privacy,created_at,removed,pinned,archived,expires_at FROM stories WHERE id=?',sid);
  if(!s||s.removed||s.user_id===u||s.archived||(!s.pinned&&Number(s.expires_at||Number(s.created_at)+DAY)<=now))stop('not_found',404);
  if(!await storyVisible(db,u,s))stop('not_found',404);
  await exec(db,'INSERT INTO story_views(story_id,viewer_id,at,liked) VALUES(?,?,?,?) ON CONFLICT(story_id,viewer_id) DO UPDATE SET liked=excluded.liked',sid,u,now,a.like?1:0);
  return {me,liked:a.like};
 }
 case 'storyPost':{
  const pic=picture(a.photo,160000);
  const caption=a.caption===undefined||a.caption===null?'':clean(a.caption,200,{option:true,multiline:true});
  const privacy=a.privacy==='circle'?'circle':'all';
  const noForward=a.noForward===false?0:1;
  const peerRows=await peersOf(db,u);const allowed=new Set(peerRows.map(r=>r.id));
  const pick=v=>Array.isArray(v)?[...new Set(v.filter(x=>typeof x==='string'&&UUID.test(x)).map(x=>x.toLowerCase()).filter(x=>allowed.has(x)))].slice(0,200):[];
  const inc=pick(a.include),exc=pick(a.exclude).filter(x=>inc.indexOf(x)<0);
  if(privacy==='circle'&&!inc.length)stop('bad_input');
  const hours=[6,12,24,48].includes(a.hours)?a.hours:24;
  const day=new Date(now).toISOString().slice(0,10);
  const recent=await first(db,'SELECT COUNT(*) n FROM stories WHERE user_id=? AND removed=0 AND created_at>?',u,now-DAY);
  if(Number(recent.n)>=10)stop('story_limit',429);
  const sid=crypto.randomUUID();
  await exec(db,'INSERT INTO stories(id,user_id,photo,caption,day,privacy,no_forward,created_at,removed) VALUES(?,?,?,?,?,?,?,?,0)',sid,u,pic,caption,day,privacy,noForward,now);
  const rows=[];
  for(const x of inc)rows.push(stmt(db,'INSERT OR IGNORE INTO story_audience(story_id,user_id,mode) VALUES(?,?,?)',sid,x,'include'));
  for(const x of exc)rows.push(stmt(db,'INSERT OR IGNORE INTO story_audience(story_id,user_id,mode) VALUES(?,?,?)',sid,x,'exclude'));
  if(rows.length)await db.batch(rows);
  await exec(db,'UPDATE stories SET expires_at=? WHERE id=?',now+hours*3600000,sid);
  return {me,story:{id:sid,at:now,privacy,no_forward:!!noForward,views:0}};
 }
 case 'storyRemove':{
  if(!admin)stop('forbidden',403);
  const sid=id(a.story);
  const r=await exec(db,'UPDATE stories SET removed=1 WHERE id=? AND removed=0',sid);
  if(!changes(r))stop('not_found',404);
  return {me};
 }
 case 'storyPin':{
  const sid=id(a.story);
  const row=await first(db,'SELECT pinned,archived FROM stories WHERE id=? AND user_id=? AND removed=0',sid,u);
  if(!row)stop('not_found',404);
  if(a.pin===true&&!row.pinned){
   const n=await first(db,'SELECT COUNT(*) n FROM stories WHERE user_id=? AND pinned=1 AND removed=0',u);
   if(Number(n.n)>=3)stop('pin_limit',409);
  }
  await exec(db,'UPDATE stories SET pinned=?,archived=? WHERE id=? AND user_id=?',a.pin===true?1:0,a.pin===true?0:row.archived,sid,u);
  return {me};
 }
 case 'storyArchive':{
  const sid=id(a.story);
  const row=await first(db,'SELECT pinned FROM stories WHERE id=? AND user_id=? AND removed=0',sid,u);
  if(!row)stop('not_found',404);
  const on=a.archived!==false;
  await exec(db,'UPDATE stories SET archived=?,pinned=? WHERE id=? AND user_id=?',on?1:0,on?0:row.pinned,sid,u);
  return {me};
 }
 case 'profileStories':{
  const who=a.person===undefined||a.person===null?u:person();
  if(who===u){
   const rows=await list(db,'SELECT id,created_at,pinned,archived,photo FROM stories WHERE user_id=? AND removed=0 ORDER BY pinned DESC, created_at DESC LIMIT 60',u);
   return {me,profileStories:{id:u,items:rows.map((r,i)=>({id:r.id,at:Number(r.created_at),pinned:!!r.pinned,archived:!!r.archived,photo:i<6?r.photo:null})),mine:true}};
  }
  if(await blocked(db,u,who))stop('not_found',404);
  if(!await first(db,'SELECT 1 x FROM members m1 JOIN members m2 ON m2.group_id=m1.group_id WHERE m1.user_id=? AND m2.user_id=? LIMIT 1',u,who))stop('not_found',404);
  const rows=await list(db,'SELECT id,created_at,privacy,pinned,photo FROM stories WHERE user_id=? AND removed=0 AND archived=0 AND (pinned=1 OR COALESCE(expires_at,created_at+86400000)>?) ORDER BY pinned DESC, created_at DESC LIMIT 12',who,now);
  const out=[];
  for(const r of rows){
   const {inc,exc}=await storyAudience(db,r.id);
   if(exc.has(u))continue;
   if(r.privacy==='circle'&&!inc.has(u))continue;
   out.push({id:r.id,at:Number(r.created_at),pinned:!!r.pinned,archived:false,photo:out.length<6?r.photo:null});
  }
  return {me,profileStories:{id:who,items:out,mine:false}};
 }
 case 'storyDelete':{
  const sid=id(a.story);
  const r=await exec(db,'UPDATE stories SET removed=1 WHERE id=? AND user_id=?',sid,u);
  if(!changes(r))stop('not_found',404);
  return {me};
 }
 case 'adminBans':{
  if(!admin)stop('forbidden',403);
  const rows=await list(db,'SELECT kind,value,reason,at FROM global_bans ORDER BY at DESC LIMIT 200');
  return {me,bans:rows.map(x=>({kind:x.kind,value:x.value,reason:x.reason||'',at:Number(x.at)}))};
 }
 case 'adminBan':{
  if(!admin)stop('forbidden',403);
  const email=typeof a.email==='string'?a.email.trim().toLowerCase():'';
  const device=typeof a.device==='string'?a.device.trim().toLowerCase():'';
  const reason=a.reason===undefined?'':clean(a.reason,120,{option:true});
  if(!email&&!device)stop('bad_input');
  if(email&&!/^[^@\s]{1,64}@[^@\s]{1,120}\.[a-z]{2,}$/.test(email))stop('bad_input');
  if(device&&!/^[a-z0-9-]{8,64}$/.test(device))stop('bad_input');
  const remove=a.remove===true;
  const rows=[];
  for(const [kind,value] of [['email',email],['device',device]])if(value)rows.push(remove?stmt(db,'DELETE FROM global_bans WHERE kind=? AND value=?',kind,value):stmt(db,'INSERT INTO global_bans(kind,value,reason,at) VALUES(?,?,?,?) ON CONFLICT(kind,value) DO UPDATE SET reason=excluded.reason,at=excluded.at',kind,value,reason,now));
  if(!rows.length)stop('bad_input');
  await db.batch(rows);
  return {me};
 }
 default:stop('bad_input');
 }
}
async function live(req,env){
 if(req.headers.get('Upgrade')?.toLowerCase()!=='websocket'||req.headers.get('Origin')!==APP_ORIGIN)stop('forbidden',403);
 const p=(req.headers.get('Sec-WebSocket-Protocol')||'').split(',').map(x=>x.trim());
 if(p[0]!=='rafiq-v1'||p.length!==2)stop('forbidden',403);
 const t=id(p[1]);const db=env.DB.withSession?env.DB.withSession('first-primary'):env.DB;
 const r=await first(db,`DELETE FROM tickets WHERE id=? AND expires>? RETURNING group_id,user_id`,t,Date.now());
 if(!r)stop('forbidden',403);await checkMember(db,r.group_id,r.user_id);
 return env.ROOMS.get(env.ROOMS.idFromName(r.group_id)).fetch('https://room.internal/connect',{headers:{Upgrade:'websocket','x-group':r.group_id,'x-user':r.user_id}});
}
export class Room {
 constructor(ctx,env){this.ctx=ctx;this.env=env;}
 async fetch(req){
  const url=new URL(req.url);
  if(url.pathname==='/budget'&&req.method==='POST'){
   const op=req.headers.get('x-operation');if(!Object.hasOwn(shape,op))return new Response(null,{status:400});
   const sql=this.ctx.storage.sql;sql.exec('CREATE TABLE IF NOT EXISTS daily (day INTEGER PRIMARY KEY, rd INTEGER NOT NULL, wr INTEGER NOT NULL)');
   const day=Math.floor(Date.now()/86400000),r=READ_CREDIT[op]||35,w=WRITE_CREDIT[op]||0;
   const limit=(x,d,min,max)=>Number.isSafeInteger(+x)&&+x>=min&&+x<=max?+x:d;
   const maxR=limit(this.env.D1_READ_BUDGET,1000000,1000,2000000),maxW=limit(this.env.D1_WRITE_BUDGET,15000,100,30000);
   // Separate reserves permit cleanup and moderation when ordinary traffic hits its share.
   const safety=op==='eraseProfile'||op==='report'||op==='delete'||op==='resolve';
   const current=sql.exec('SELECT rd,wr FROM daily WHERE day=?',day).toArray()[0]||{rd:0,wr:0};
   if(current.rd+r>maxR+(safety?50000:0)||current.wr+w>maxW+(safety?1500:0))return new Response(null,{status:429});
   if(!current.rd&&!current.wr)sql.exec('DELETE FROM daily WHERE day<?',day);
   sql.exec('INSERT INTO daily(day,rd,wr) VALUES(?,?,?) ON CONFLICT(day) DO UPDATE SET rd=rd+excluded.rd,wr=wr+excluded.wr',day,r,w);
   return new Response(null,{status:204});
  }
  const g=id(req.headers.get('x-group'));
  if(url.pathname==='/connect'){
   const u=id(req.headers.get('x-user'));
   if(this.ctx.getWebSockets(u).length>=3||this.ctx.getWebSockets().length>=15)return new Response(null,{status:429});
   if(!await first(this.env.DB,memberSQL,g,u))return new Response(null,{status:403});
   const pair=new WebSocketPair();this.ctx.acceptWebSocket(pair[1],[u]);
   // A change-only channel. No messages, account info or user text ever travel over the socket.
   return new Response(null,{status:101,webSocket:pair[0],headers:{'Sec-WebSocket-Protocol':'rafiq-v1'}});
  }
  if(url.pathname==='/typing'&&req.method==='POST'){
   const who=id(req.headers.get('x-user'));const now=Date.now();
   this.typing=this.typing||new Map();this.typing.set(who,now);
   for(const [k,v] of this.typing)if(now-v>7000)this.typing.delete(k);
   const users=[...this.typing.keys()].slice(0,8);
   for(const s of this.ctx.getWebSockets()){try{s.send(JSON.stringify({t:'typing',u:users}));}catch{}}
   return new Response(null,{status:204});
  }
  if(url.pathname==='/change'&&req.method==='POST'){
   const kick=req.headers.get('x-kick');if(kick&&UUID.test(kick))for(const s of this.ctx.getWebSockets(kick)){try{s.close(1008,'Membership changed');}catch{}}
   for(const s of this.ctx.getWebSockets()){try{s.send('changed');}catch{}}
   return new Response(null,{status:204});
  }
  return new Response(null,{status:404});
 }
 webSocketMessage(ws){try{ws.close(1008,'Read-only connection');}catch{}}
 webSocketClose(ws,code){try{ws.close(code===1000?1000:1001,'Closed');}catch{}}
 webSocketError(ws){try{ws.close(1011,'Transport error');}catch{}}
}
async function isBanned(db,email,device){
 const rows=await list(db,'SELECT 1 x FROM global_bans WHERE (kind=\'email\' AND value=?) OR (kind=\'device\' AND value=?) LIMIT 1',email||'',device||'');
 return rows.length>0;
}

async function logDevice(db,who,req){
 const ip=(req.headers.get('cf-connecting-ip')||'').slice(0,45);
 let model='';try{model=decodeURIComponent(req.headers.get('x-rafiq-model')||'').slice(0,100);}catch(e){}
 const old=await first(db,'SELECT ip,model,updated_at FROM user_devices WHERE user_id=?',who.user),now=Date.now();
 if(old&&old.ip===ip&&old.model===model&&now-Number(old.updated_at)<86400000)return;
 await exec(db,`INSERT INTO user_devices(user_id,email,ip,model,updated_at) VALUES(?,?,?,?,?)
   ON CONFLICT(user_id) DO UPDATE SET email=excluded.email,ip=excluded.ip,model=excluded.model,updated_at=excluded.updated_at`,who.user,who.email||'',ip,model,now);
}

function adminPage(env){
 const origin=String(env.AUTH_ORIGIN||''),key=String(env.AUTH_PUBLISHABLE_KEY||'');
 return `<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>إدارة رفيق</title>
<style>
:root{--g:#1f6b4d;--bg:#f4f6f3;--sf:#fff;--tx:#12281f;--mu:#5d7268;--ln:#dfe6e0}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--tx);font:15px/1.6 system-ui,-apple-system,"Segoe UI",sans-serif}
main{max-width:640px;margin:0 auto;padding:22px 16px 40px}
h1{font-size:20px;margin:0 0 4px}h2{font-size:16px;margin:22px 0 8px}
p.mu{color:var(--mu);margin:0 0 14px;font-size:13px}
.card{background:var(--sf);border:1px solid var(--ln);border-radius:16px;padding:14px;margin:0 0 12px}
label{display:block;font-size:13px;font-weight:600;margin:10px 0 4px}
input{width:100%;padding:10px 12px;border:1px solid var(--ln);border-radius:12px;background:#fbfcfb;font:inherit}
button{margin-top:12px;width:100%;padding:11px;border:0;border-radius:13px;background:var(--g);color:#fff;font:700 14px inherit;cursor:pointer}
button.ghost{background:#eef2ee;color:var(--tx);border:1px solid var(--ln)}
button.danger{background:#b8493f}
.row{display:flex;gap:8px;align-items:center;justify-content:space-between;padding:9px 0;border-bottom:1px solid var(--ln);font-size:14px}
.row:last-child{border-bottom:0}
.row b{font-weight:700}.tag{font-size:11px;color:var(--mu);border:1px solid var(--ln);border-radius:999px;padding:2px 8px}
.row button{width:auto;margin:0;padding:6px 10px;font-size:12px;border-radius:10px;background:#f6e7e6;color:#b8493f;border:0}
#msg{font-size:13px;color:var(--mu);min-height:18px}
</style></head><body><main>
<h1>إدارة رفيق</h1><p class="mu">حظر حساب بالبريد أو بالجهاز. المحظور لا يستطيع استخدام التطبيق.</p>
<div class="card" id="login">
<label for="e">بريد حسابك في التطبيق</label><input id="e" type="email" autocomplete="username">
<label for="p">كلمة المرور</label><input id="p" type="password" autocomplete="current-password">
<button id="go">دخول</button><p id="msg"></p>
</div>
<div id="panel" hidden>
<div class="card">
<label for="be">بريد الشخص (Gmail)</label><input id="be" type="email" placeholder="name@gmail.com">
<label for="bd">أو معرّف الجهاز (اختياري)</label><input id="bd" placeholder="device-id">
<label for="br">السبب (اختياري)</label><input id="br" maxlength="120">
<button class="danger" id="ban">احظر</button>
<button class="ghost" id="unban">أزل الحظر</button>
</div>
<h2>المستخدمون وأجهزتهم</h2><div class="card" id="users"></div>
<h2>المحظورون</h2><div class="card" id="list"></div>
<p id="msg2" class="mu"></p>
</div>
<script>
var ORIGIN=${JSON.stringify(origin)},KEY=${JSON.stringify(key)},tok=sessionStorage.getItem('rm_admin')||'';
function $(id){return document.getElementById(id)}
function say(t,ok){var m=$('msg2');m.textContent=t;m.style.color=ok?'#1f6b4d':'#b8493f'}
async function api(op,args){
 var r=await fetch(location.origin+'/v1/bridge',{method:'POST',headers:{'Content-Type':'application/json','Authorization':'Bearer '+tok},body:JSON.stringify({op:op,args:args||{}})});
 var j=await r.json();if(!j.ok)throw new Error(j.error||'offline');return j.data;
}
async function login(){
 var e=$('e').value.trim(),p=$('p').value;
 if(!e||!p)return;
 var r=await fetch(ORIGIN+'/auth/v1/token?grant_type=password',{method:'POST',headers:{'Content-Type':'application/json','apikey':KEY},body:JSON.stringify({email:e,password:p})});
 var j=await r.json();
 if(!j.access_token){$('msg').textContent='تعذّر الدخول: '+(j.error_description||j.msg||j.error||'خطأ');return;}
 tok=j.access_token;sessionStorage.setItem('rm_admin',tok);show();
}
async function show(){
 $('login').hidden=true;$('panel').hidden=false;await refresh();await users();
}
async function refresh(){
 try{var d=await api('adminBans');var rows=d.bans||[];
  $('list').innerHTML=rows.length?rows.map(function(b){
   return '<div class="row"><div><b>'+b.value+'</b> <span class="tag">'+(b.kind==='email'?'بريد':'جهاز')+'</span><br><span class="mu">'+(b.reason||'')+'</span></div><button data-k="'+b.kind+'" data-v="'+b.value+'">أزل</button></div>';
  }).join(''):'<p class="mu">لا يوجد محظورون.</p>';
  $('list').querySelectorAll('button[data-k]').forEach(function(b){b.onclick=function(){unban(b.dataset.k,b.dataset.v)}});
 }catch(e){say('تعذّر التحميل: '+e.message)}
}
function esc(s){return String(s||'').replace(/[&<>"']/g,function(c){return '&#'+c.charCodeAt(0)+';'})}
async function users(){
 try{var d=await api('adminUsers');$('users').innerHTML=d.users.map(function(x){
  return '<div class="row"><div><b>'+esc(x.username?'@'+x.username:x.email)+'</b><br><span class="mu">'+esc(x.email)+'<br>IP: '+esc(x.ip)+'<br>'+esc(x.model)+'</span></div></div>';
 }).join('')||'<p class="mu">لا يوجد بعد.</p>';}catch(e){say('تعذّر تحميل المستخدمين: '+e.message)}
}
async function ban(){
 var em=$('be').value.trim(),dv=$('bd').value.trim(),rs=$('br').value.trim();
 if(!em&&!dv)return say('اكتب بريدًا أو معرّف جهاز');
 try{await api('adminBan',{email:em||undefined,device:dv||undefined,reason:rs||undefined,remove:false});say('تم الحظر',1);$('be').value=$('bd').value=$('br').value='';refresh();}catch(e){say('فشل: '+e.message)}
}
async function unban(kind,value){
 var a={remove:true};a[kind]=value;
 try{await api('adminBan',a);say('تم إزالة الحظر',1);refresh();}catch(e){say('فشل: '+e.message)}
}
$('go').onclick=function(){login().catch(function(e){$('msg').textContent='تعذّر الدخول: '+e.message})};
if(tok)show();
</script></main></body></html>`;
}

/* official channel: everyone reads (guests too), only the app admin writes */
const CHANNEL_OWNER='ss8904497@gmail.com';
async function channelRead(env){
 const info=await first(env.DB,'SELECT name,about,photo,wall FROM channel WHERE id=1');
 const posts=await list(env.DB,'SELECT id,text,photo,at FROM channel_posts ORDER BY id DESC LIMIT 15');
 return {info,posts:posts.reverse()};
}
async function channelPush(env,title,body){
 if(!env.FCM_SERVICE_ACCOUNT)return;
 const sa=JSON.parse(env.FCM_SERVICE_ACCOUNT),at=await accessToken(sa);
 await fetch('https://fcm.googleapis.com/v1/projects/'+sa.project_id+'/messages:send',{method:'POST',headers:{Authorization:'Bearer '+at,'Content-Type':'application/json'},body:JSON.stringify({message:{topic:'channel',data:{title,body:body.slice(0,120),route:'community',kind:'channel'},android:{priority:'high'}}})});
}
async function channelOp(env,ctx,who,op,a){
 if(op!=='channel'){
  if(!who.chOwner)stop('forbidden',403);
  const img=(x,max)=>x?picture(x,max):'';
  if(op==='chPost'){
   const photo=img(a.photo,60000),text=clean(a.text||'',1500,{multiline:true,option:true});if(!text&&!photo&&!a.id)stop('bad_input');
   if(a.id){await exec(env.DB,'UPDATE channel_posts SET text=? WHERE id=?',text,Number(a.id)||0);if(a.photo!==undefined)await exec(env.DB,'UPDATE channel_posts SET photo=? WHERE id=?',photo,Number(a.id)||0);}
   else{await exec(env.DB,'INSERT INTO channel_posts(text,photo,at) VALUES(?,?,?)',text,photo,Date.now());ctx.waitUntil(channelPush(env,'رفيق المسلم',text||'📷 صورة جديدة').catch(()=>{}));}
  }
  if(op==='chDel')await exec(env.DB,'DELETE FROM channel_posts WHERE id=?',Number(a.id)||0);
  if(op==='chEdit'){const name=clean(a.name,48),about=clean(a.about,600,{option:true,multiline:true});await exec(env.DB,'UPDATE channel SET name=?,about=? WHERE id=1',name,about);if(a.photo!==undefined)await exec(env.DB,'UPDATE channel SET photo=? WHERE id=1',img(a.photo,30000));if(a.wall!==undefined)await exec(env.DB,'UPDATE channel SET wall=? WHERE id=1',img(a.wall,90000));}
 }
 return {...await channelRead(env),owner:!!who.chOwner};
}
export async function handle(req,env,ctx){
 const url=new URL(req.url);
 try{
  if(url.pathname==='/v1/health'&&req.method==='GET')return ok({service:'rafiq-community'});
  if(url.pathname==='/admin'&&req.method==='GET')return new Response(adminPage(env),{headers:{'Content-Type':'text/html; charset=utf-8','Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer'}});
  if(url.pathname==='/v1/channel'&&req.method==='GET')return ok({...await channelRead(env),owner:false});
  if(url.pathname==='/v1/media'&&req.method==='GET')return await mediaRead(req,env,url);
  if(url.pathname==='/v1/live'&&req.method==='GET')return await live(req,env);
  if(url.pathname!=='/v1/bridge'||req.method!=='POST')return err('not_found',404);
  const who=await verify(req,env);
  const dev=(req.headers.get('x-rafiq-device')||'').trim().toLowerCase().slice(0,64);
  if(await isBanned(env.DB,who.email,dev))return err('banned',403);
  const v=await limitedBody(req);
  if(!v||Object.keys(v).length!==2||typeof v.op!=='string'||!Object.hasOwn(shape,v.op)||!v.args||typeof v.args!=='object'||Array.isArray(v.args))stop('bad_input');
  const a=v.args;if(!Object.keys(a).every(k=>shape[v.op].includes(k)||readonly.has(v.op)&&['group','person'].includes(k)))stop('bad_input');
  if(['channel','chPost','chDel','chEdit'].includes(v.op))return ok(await channelOp(env,ctx,who,v.op,a));
  const budget=await env.ROOMS.get(env.ROOMS.idFromName('app-d1-budget')).fetch('https://room.internal/budget',{method:'POST',headers:{'x-operation':v.op}});
  if(budget.status===429)stop('daily_limit',429);if(budget.status!==204)stop('unavailable',503);
  const out=await route(env,ctx,v.op,a,who,url);
   if(v.op==='home'||v.op==='me'){try{await logDevice(env.DB,who,req);}catch(e){}}
   return ok(out);
 }catch(e){if(e instanceof Fail)return err(e.code,e.status);try{console.error('BRIDGE_FAIL',e&&e.message||e);}catch(x){}return err('offline',503);}
}
function media(r){
 if(!r||!r.media_path) return null;
 return {path:r.media_path,kind:r.media_kind||'photo',mime:r.media_mime||null,bytes:r.media_bytes||0,ms:r.media_ms||0,
   w:r.media_w||0,h:r.media_h||0,hd:!!r.media_hd,thumb:r.media_thumb||null};
}
export default {fetch:handle,scheduled(event,env,ctx){ctx.waitUntil(remindWird(env));}};
export {route};
