/** MyCloudBox v1.3.2 — file manager, D1 only, no automatic deployment. */
const BUILD_ID = 'mycloudbox-1.3.2';
const LIMIT = { file: 1500000, files: 12, total: 12000000, text: 250000, json: 800000 };
const enc = new TextEncoder();
const dec = new TextDecoder();
const bytes = s => enc.encode(s).length;
const now = () => new Date().toISOString();
const uuid = () => crypto.randomUUID();
const security = {'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer','X-Frame-Options':'DENY'};
const json = (data,status=200) => Response.json(data,{status,headers:security});
const response = (body,type='text/plain; charset=utf-8',status=200,extra={}) => new Response(body,{status,headers:{...security,'Content-Type':type,...extra}});
class Problem extends Error {constructor(status,message,data={}){super(message);this.status=status;this.data=data}}
const fail=(s,m,d)=>{throw new Problem(s,m,d)};
const assert=(condition,s,m)=>{if(!condition)fail(s,m)};
const sql=(db,q,...args)=>db.prepare(q).bind(...args);
const one=(db,q,...args)=>sql(db,q,...args).first();
const all=async(db,q,...args)=>(await sql(db,q,...args).all()).results;
const changes=r=>r.meta.changes;
const sha=async data=>Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256',typeof data==='string'?enc.encode(data):data)),x=>x.toString(16).padStart(2,'0')).join('');
async function equalSecret(a,b){
 if(typeof b!=='string'||!b.length||typeof a!=='string'||a.length>4096)return false;
 const [x,y]=await Promise.all([sha(a),sha(b)]);let diff=0;for(let i=0;i<x.length;i++)diff|=x.charCodeAt(i)^y.charCodeAt(i);return diff===0;
}
async function bodyBytes(req,max){
 const length=req.headers.get('Content-Length');if(length!==null&&Number(length)>max)fail(413,'Payload too large');
 if(!req.body)return new Uint8Array();
 const read=req.body.getReader(), chunks=[];let size=0;
 try{for(;;){const {done,value}=await read.read();if(done)break;size+=value.length;if(size>max){await read.cancel();fail(413,'Payload too large')}chunks.push(value)}}
 finally{read.releaseLock()}
 const out=new Uint8Array(size);let offset=0;for(const c of chunks){out.set(c,offset);offset+=c.length}return out;
}
async function input(req){
 assert((req.headers.get('Content-Type')||'').split(';')[0].trim()==='application/json',415,'Expected JSON');
 let b;try{b=JSON.parse(dec.decode(await bodyBytes(req,LIMIT.json)))}catch(e){if(e instanceof Problem)throw e;fail(400,'Invalid JSON')}
 assert(b&&typeof b==='object'&&!Array.isArray(b),400,'Invalid JSON object');return b;
}
function str(v,name,max,empty=true){assert(typeof v==='string'&&bytes(v)<=max&&(empty||v.trim()),400,'Invalid '+name);return v}
function version(v){assert(Number.isSafeInteger(v)&&v>0,400,'Invalid version');return v}
function projectId(id){assert(typeof id==='string'&&/^[a-zA-Z0-9][a-zA-Z0-9_.-]{0,95}$/.test(id)&&id!=='.'&&id!=='..',400,'Invalid project id');return id}
function filePath(p){
 str(p,'path',240,false);
 assert(p===p.normalize('NFC')&&!/[\\:<>|"*?\x00-\x1f\x7f\u202a-\u202e\u2066-\u2069]/.test(p)&&p.split('/').every(x=>x&&x!=='.'&&x!=='..'&&x===x.trim()&&!x.endsWith('.')&&!/^(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\.|$)/i.test(x))&&!p.split('/').some(x=>/^\.env(?:\.|$)|^\.dev\.vars(?:\.|$)|^\.git$/i.test(x))&&!/^__mycloudbox(?:\/|$)/i.test(p),400,'Invalid or reserved file path');
 return p;
}
function buildId(v){return str(v,'build id',96,false).match(/^[A-Za-z0-9_][A-Za-z0-9_.-]*$/)?.[0]||fail(400,'Invalid build id')}
function method(req,...allowed){assert(allowed.includes(req.method),405,'Method not allowed')}
function binding(env,key){assert(env[key],503,'Missing binding: '+key);return env[key]}
// Main storage keeps exact v1.2 columns. Old rows are plain markdown;
// newly saved rows use an envelope. History is synthesized from immutable rows.
const PREFIX='MYCLOUDBOX_DOC_V1\n';
function unpack(content){
 if(typeof content==='string'&&content.startsWith(PREFIX)){try{const d=JSON.parse(content.slice(PREFIX.length));if(typeof d.last_work==='string'&&typeof d.history_note==='string')return d}catch{}}
 return {last_work:content??'',history_note:'',action:'legacy'};
}
function pack(last_work,history_note,action){return PREFIX+JSON.stringify({last_work,history_note,action,write_id:uuid()})}
async function replayRequest(db,id,requestId,requestHash){
 if(!requestId)return null;
 const row=await one(db,'SELECT request_hash,response_json FROM project_requests WHERE project_id=? AND request_id=?',id,requestId);
 if(!row)return null;
 if(row.request_hash!==requestHash)return json({error:'IDEMPOTENCY_KEY_REUSED',message:'request_id was already used for a different request'},409);
 return json(JSON.parse(row.response_json));
}
async function current(db,id){
 const p=await one(db,'SELECT p.*, v.id AS row_id, v.content FROM projects p LEFT JOIN project_versions v ON v.project_id=p.id AND v.version=p.current_version WHERE p.id=? ORDER BY v.id DESC LIMIT 1',id);
 assert(p,404,'Project not found');assert(p.row_id!==null,409,'Project current version is missing; inspect database');return p;
}
function publicLinks(id){const root='/public/projects/'+encodeURIComponent(id)+'/';return {history:root+'history',last_work:root+'last_work'}}
function projectView(p){const {content,row_id,...meta}=p;return {...meta,...unpack(content),content:unpack(content).last_work,links:publicLinks(p.id)}}
function versionConflict(p){return json({error:'CONFLICT',current_version:p.current_version,server_content:unpack(p.content).last_work,server_history_note:unpack(p.content).history_note},409)}
async function history(db,id){
 const rows=await all(db,'SELECT version,content,created_at FROM project_versions WHERE project_id=? ORDER BY version ASC,id ASC',id);
 assert(rows.length,404,'Project not found');
 return '# Project History: '+id+'\n\n'+rows.map(r=>{const d=unpack(r.content);return '## Version '+r.version+' — '+r.created_at+' UTC\n\n'+(d.history_note?d.history_note+'\n\n':'')+'### Last Work\n\n'+d.last_work}).join('\n\n---\n\n');
}
async function mainApi(req,env,parts){
 const db=binding(env,'BOX_DB');
 if(parts.length===2){
  if(req.method==='GET')return json(await all(db,'SELECT * FROM projects ORDER BY last_updated DESC,id'));
  method(req,'POST');const b=await input(req),id=projectId(b.id),name=str(b.name,'name',300,false),desc=str(b.description??'','description',3000);
  const last=str(b.last_work??b.content??('# '+name+'\n\nInitial version.'),'last_work',LIMIT.text),note=str(b.history_note??'','history_note',LIMIT.text);
  try{await db.batch([sql(db,'INSERT INTO projects(id,name,description) VALUES(?,?,?)',id,name,desc),sql(db,'INSERT INTO project_versions(project_id,version,content) VALUES(?,1,?)',id,pack(last,note,'create'))])}
  catch(e){if(await one(db,'SELECT id FROM projects WHERE id=?',id))fail(409,'Project already exists');throw e}
  return json({success:true,id,new_version:1},201);
 }
 const id=projectId(parts[2]), action=parts[3]||'';
 if(!action&&parts.length===3){method(req,'GET');return json(projectView(await current(db,id)))}
 if(action==='versions'&&parts.length===4){method(req,'GET');await current(db,id);return json(await all(db,'SELECT version,created_at FROM project_versions WHERE project_id=? ORDER BY version DESC,id DESC',id))}
 if(action==='versions'&&parts.length===5){method(req,'GET');const v=version(Number(parts[4]));const row=await one(db,'SELECT version,content,created_at FROM project_versions WHERE project_id=? AND version=? ORDER BY id DESC LIMIT 1',id,v);assert(row,404,'Version not found');return json({...row,...unpack(row.content),content:unpack(row.content).last_work})}
 if(action==='history'&&parts.length===4){method(req,'GET');return json({history:await history(db,id)})}
 if(!['update','restore'].includes(action)||parts.length!==4)fail(404,'Not found');
 method(req,'POST');const b=await input(req),expected=version(b.expected_version);
 const requestId=b.request_id===undefined?null:str(b.request_id,'request_id',128,false);
 if(requestId)assert(/^[A-Za-z0-9._:-]{8,128}$/.test(requestId),400,'Invalid request_id');
 const requestHash=await sha(JSON.stringify({action,expected_version:expected,last_work:b.last_work??b.content??null,history_note:b.history_note??'',version:b.version??null}));
 const replay=await replayRequest(db,id,requestId,requestHash);if(replay)return replay;
 const p=await current(db,id);if(p.current_version!==expected)return versionConflict(p);
 const prior=unpack(p.content);let last,note;
 if(action==='restore'){
  const target=version(b.version),row=await one(db,'SELECT content FROM project_versions WHERE project_id=? AND version=? ORDER BY id DESC LIMIT 1',id,target);
  assert(row,404,'Target version not found');last=unpack(row.content).last_work;note='Restored from version '+target+(b.history_note?'\n'+str(b.history_note,'history_note',LIMIT.text-100):'');
 }else{
  last=str(b.last_work??b.content??prior.last_work,'last_work',LIMIT.text);note=str(b.history_note??'','history_note',LIMIT.text);
  if(last===prior.last_work&&(!note||note===prior.history_note)){
   const unchanged={success:true,unchanged:true,new_version:expected};
   if(requestId){const saved=await db.prepare('INSERT INTO project_requests(project_id,request_id,request_hash,response_json) SELECT ?,?,?,? WHERE EXISTS(SELECT 1 FROM projects WHERE id=? AND current_version=?)').bind(id,requestId,requestHash,JSON.stringify(unchanged),id,expected).run();if(changes(saved)!==1){const again=await replayRequest(db,id,requestId,requestHash);if(again)return again;return versionConflict(await current(db,id));}}
   return json(unchanged);
  }
 }
 const next=expected+1, stored=pack(last,note,action),resultBody={success:true,new_version:next};
 // Version creation, project pointer update, and optional idempotency receipt commit atomically.
 const statements=[
  sql(db,'INSERT INTO project_versions(project_id,version,content) SELECT id,current_version+1,? FROM projects WHERE id=? AND current_version=? AND NOT EXISTS(SELECT 1 FROM project_versions WHERE project_id=? AND version=?)',stored,id,expected,id,next),
  sql(db,'UPDATE projects SET current_version=current_version+1,last_updated=CURRENT_TIMESTAMP WHERE id=? AND current_version=? AND EXISTS(SELECT 1 FROM project_versions WHERE project_id=? AND version=? AND content=?)',id,expected,id,next,stored)
 ];
 if(requestId)statements.push(sql(db,'INSERT INTO project_requests(project_id,request_id,request_hash,response_json) SELECT ?,?,?,? WHERE EXISTS(SELECT 1 FROM projects WHERE id=? AND current_version=?)',id,requestId,requestHash,JSON.stringify(resultBody),id,next));
 let result;
 try{result=await db.batch(statements)}catch(e){const again=await replayRequest(db,id,requestId,requestHash);if(again)return again;throw e}
 if(changes(result[0])!==1||changes(result[1])!==1||(requestId&&changes(result[2])!==1)){
  const again=await replayRequest(db,id,requestId,requestHash);if(again)return again;
  return versionConflict(await current(db,id));
 }
 return json(resultBody);
}
async function publicApi(req,env,parts){
 method(req,'GET','HEAD');assert(parts.length===4,404,'Not found');const id=projectId(parts[2]),db=binding(env,'BOX_DB');let content;
 if(['last_work','last-work','Last_Work.md'].includes(parts[3]))content=unpack((await current(db,id)).content).last_work;
 else if(['history','Project_History.md'].includes(parts[3]))content=await history(db,id);
 else fail(404,'Not found');
 return response(req.method==='HEAD'?null:content,'text/markdown; charset=utf-8');
}
// Transfer storage: durable, private, immutable after review.
// No Cloudflare API credentials or calls are used.
const fileColumns='id,path,size,sha256,created_at';
async function transfer(db,id){
 const row=await one(db,'SELECT * FROM transfers WHERE id=?',id);assert(row,404,'Transfer not found');return row;
}
async function transferDetails(db,id){
 const row=await transfer(db,id);
 const files=await all(db,'SELECT '+fileColumns+' FROM transfer_files WHERE transfer_id=? ORDER BY path',id);
 const events=await all(db,'SELECT action,details,created_at FROM transfer_events WHERE transfer_id=? ORDER BY id',id);
 return {...row,selection:JSON.parse(row.selection||'[]'),files,events,active_build:BUILD_ID};
}
const event=(db,id,action,details)=>sql(db,'INSERT INTO transfer_events(transfer_id,action,details) VALUES(?,?,?)',id,action,JSON.stringify(details));
async function transition(db,t,expected,status,action,detail,fields={}){
 assert(t.revision===expected,409,'Transfer changed; refresh');
 const {hash=t.manifest_hash,selection=t.selection}=fields;
 // Audit and state share the same compare-and-swap predicate in one batch.
 let r;
 try{r=await db.batch([
  sql(db,'INSERT INTO transfer_events(transfer_id,action,details) SELECT id,?,? FROM transfers WHERE id=? AND revision=? AND status=?',action,JSON.stringify(detail),t.id,expected,t.status),
  sql(db,'UPDATE transfers SET status=?,revision=revision+1,manifest_hash=?,selection=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND revision=? AND status=?',status,hash,selection,t.id,expected,t.status)
 ])}catch(e){if(status==='READY'&&await one(db,"SELECT id FROM transfers WHERE status='READY' AND kind='worker'"))fail(409,'Another release is waiting for deployment');throw e}
 assert(changes(r[0])===1&&changes(r[1])===1,409,'Transfer changed; refresh');return transferDetails(db,t.id);
}
async function upload(req,db,t,url){
 assert(t.status==='DRAFT',409,'Transfer is sealed');
 const expected=version(Number(url.searchParams.get('revision')));assert(expected===t.revision,409,'Transfer changed; refresh');
 const path=filePath(url.searchParams.get('path')),data=await bodyBytes(req,LIMIT.file),hash=await sha(data),id=uuid();
 const saved=await all(db,'SELECT '+fileColumns+' FROM transfer_files WHERE transfer_id=?',t.id);
 const existing=saved.find(f=>f.path===path);
 if(existing){assert(existing.sha256===hash,409,'Path already exists with different bytes; start a new package');return json({unchanged:true,file:existing,revision:t.revision})}
 const folded=path.toLowerCase();
 assert(!saved.some(f=>{const other=f.path.toLowerCase();return other===folded||other.startsWith(folded+'/')||folded.startsWith(other+'/')}),409,'File path collision');
 const result=await db.batch([
  sql(db,`INSERT INTO transfer_files(id,transfer_id,path,size,sha256,data)
 SELECT ?,id,?,?,?,? FROM transfers WHERE id=? AND status='DRAFT' AND revision=?
 AND (SELECT COUNT(*) FROM transfer_files WHERE transfer_id=?)<?
 AND (SELECT COALESCE(SUM(size),0) FROM transfer_files WHERE transfer_id=?)+?<=?`,id,path,data.length,hash,data.buffer,t.id,expected,t.id,LIMIT.files,t.id,data.length,LIMIT.total),
  sql(db,'UPDATE transfers SET revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND revision=? AND EXISTS(SELECT 1 FROM transfer_files WHERE id=? AND transfer_id=?)',t.id,expected,id,t.id),
  sql(db,'INSERT INTO transfer_events(transfer_id,action,details) SELECT transfer_id,?,? FROM transfer_files WHERE id=? AND transfer_id=?','UPLOAD',JSON.stringify({path,size:data.length,sha256:hash}),id,t.id)
 ]);
 assert(changes(result[0])===1,409,'Transfer changed or file limit reached; refresh');
 return json({file:{id,path,size:data.length,sha256:hash},revision:expected+1},201);
}
async function manifest(db,t,ids){
 const files=await all(db,'SELECT '+fileColumns+' FROM transfer_files WHERE transfer_id=? ORDER BY path',t.id);
 assert(Array.isArray(ids)&&ids.length&&new Set(ids).size===ids.length,400,'Select unique files');
 const selected=files.filter(f=>ids.includes(f.id));
 assert(selected.length===ids.length,400,'Unknown file selection');
 if(t.kind==='worker'){
  assert(selected.length===files.length,400,'Worker release must include all files; build a new validated package for partial changes');
  assert(selected.some(f=>f.path==='index.js'),400,'Worker package needs index.js');
 }
 const value={transfer_id:t.id,project_id:t.project_id,kind:t.kind,title:t.title,source:t.source,base_build:t.base_build,proposed_build:t.proposed_build,report:t.report,tests:t.tests,files:selected.map(({id,path,size,sha256})=>({id,path,size,sha256}))};
 return {manifest:value,hash:await sha(JSON.stringify(value)),ids:selected.map(f=>f.id)};
}
async function transferApi(req,env,parts,url){
 const db=binding(env,'TRANSFER_DB');
 if(parts.length===2){
  if(req.method==='GET')return json(await all(db,'SELECT id,project_id,kind,title,status,source,base_build,proposed_build,revision,created_at,updated_at FROM transfers ORDER BY updated_at DESC,id'));
  method(req,'POST');const b=await input(req),kind=b.kind;
  assert(['archive','worker'].includes(kind),400,'Invalid kind');assert(['device','developer','box'].includes(b.source),400,'Invalid source');
  const pid=kind==='worker'?'mycloudbox':projectId(b.project_id);
  if(kind==='archive')await current(binding(env,'BOX_DB'),pid);
  const base=kind==='worker'?buildId(b.base_build):null, proposed=kind==='worker'?buildId(b.proposed_build):null;
  if(kind==='worker'){assert(base===BUILD_ID,409,'Base build is not active');assert(proposed!==base,400,'Proposed build must differ')}
  const id=uuid(), title=str(b.title,'title',300,false),report=str(b.report??'','report',24000,false),tests=str(b.tests??'','tests',12000,false);
  await db.batch([sql(db,'INSERT INTO transfers(id,project_id,kind,title,source,report,tests,base_build,proposed_build) VALUES(?,?,?,?,?,?,?,?,?)',id,pid,kind,title,b.source,report,tests,base,proposed),event(db,id,'CREATE',{kind,pid,base,proposed})]);
  return json(await transferDetails(db,id),201);
 }
 const id=parts[2];assert(/^[a-f0-9-]{36}$/.test(id),400,'Invalid transfer id');
 const t=await transfer(db,id),action=parts[3]||'';
 if(!action&&parts.length===3){method(req,'GET');return json(await transferDetails(db,id))}
 if(action==='files'){
  if(parts.length===4){method(req,'POST');return upload(req,db,t,url)}
  if(parts.length===5){method(req,'GET');const f=await one(db,'SELECT * FROM transfer_files WHERE transfer_id=? AND id=?',id,parts[4]);assert(f,404,'File not found');return response(f.data instanceof ArrayBuffer?new Uint8Array(f.data):Uint8Array.from(f.data),'application/octet-stream',200,{'Content-Disposition':"attachment; filename*=UTF-8''"+encodeURIComponent(f.path.split('/').pop()).replace(/[!'()*]/g,x=>'%'+x.charCodeAt(0).toString(16)),'X-Content-SHA256':f.sha256})}
 }
 if(action==='manifest'&&parts.length===4){
  method(req,'GET');assert(t.manifest_hash,409,'Package not approved');const m=await manifest(db,t,JSON.parse(t.selection));assert(m.hash===t.manifest_hash,409,'Manifest integrity error');return json({...m.manifest,manifest_hash:m.hash,status:t.status,active_build:BUILD_ID,events:await all(db,'SELECT action,details,created_at FROM transfer_events WHERE transfer_id=? ORDER BY id',id)});
 }
 assert(parts.length===4,404,'Not found');method(req,'POST');
 const b=await input(req),expected=version(b.revision);
 assert(expected===t.revision,409,'Transfer changed; refresh');
 if(action==='edit-report'){
  assert(t.status==='DRAFT',409,'Transfer is sealed');
  const title=str(b.title,'title',300,false),report=str(b.report,'report',24000,false),tests=str(b.tests,'tests',12000,false);
  const r=await db.batch([
   sql(db,"INSERT INTO transfer_events(transfer_id,action,details) SELECT id,?,? FROM transfers WHERE id=? AND revision=? AND status='DRAFT'",'EDIT_REPORT',JSON.stringify({previous:{title:t.title,report:t.report,tests:t.tests},next:{title,report,tests}}),id,expected),
   sql(db,"UPDATE transfers SET title=?,report=?,tests=?,revision=revision+1,updated_at=CURRENT_TIMESTAMP WHERE id=? AND revision=? AND status='DRAFT'",title,report,tests,id,expected)
  ]);
  assert(changes(r[1])===1,409,'Transfer changed; refresh');return json(await transferDetails(db,id));
 }
 if(action==='submit'){
  assert(t.status==='DRAFT',409,'Invalid status');assert(await one(db,'SELECT id FROM transfer_files WHERE transfer_id=? LIMIT 1',id),400,'Upload at least one file');
  return json(await transition(db,t,expected,'REVIEW','SUBMIT',{}));
 }
 if(action==='approve'){
  assert(t.status==='REVIEW',409,'Invalid status');assert(b.confirm===true,400,'Explicit confirmation required');
  if(t.kind==='worker')assert(t.base_build===BUILD_ID,409,'Base build changed; create a merged package');
  const m=await manifest(db,t,b.file_ids);
  return json(await transition(db,t,expected,'APPROVED','APPROVE',{manifest_hash:m.hash,files:m.ids},{hash:m.hash,selection:JSON.stringify(m.ids)}));
 }
 if(action==='transfer'){
  assert(t.status==='APPROVED'&&b.confirm===true,409,'Approval and confirmation required');
  const m=await manifest(db,t,JSON.parse(t.selection));assert(m.hash===t.manifest_hash&&b.manifest_hash===m.hash,409,'Manifest changed');
  if(t.kind==='worker')assert(t.base_build===BUILD_ID,409,'Base build changed; create a merged package');
  return json(await transition(db,t,expected,t.kind==='worker'?'READY':'ARCHIVED','TRANSFER',{manifest_hash:m.hash,files:m.ids}));
 }
 if(action==='deploy-confirm'){
  assert(t.kind==='worker'&&t.status==='READY'&&b.confirm===true,409,'Release is not ready');
  assert(t.proposed_build===BUILD_ID,409,'Proposed build is not active; deploy manually first');
  assert(b.manifest_hash===t.manifest_hash,409,'Manifest mismatch');
  return json(await transition(db,t,expected,'DEPLOYED','OWNER_CONFIRMED',{observed_build:BUILD_ID,manifest_hash:t.manifest_hash,verification:'Build identifier observed; not exact deployed byte verification'}));
 }
 if(action==='reject'||action==='cancel'){
  assert(b.confirm===true,400,'Explicit confirmation required');
  assert(['DRAFT','REVIEW','APPROVED','READY'].includes(t.status),409,'Package already final');
  if(t.status==='READY')assert(t.base_build===BUILD_ID,409,'Active build changed; review manually before cancellation');
  const reason=str(b.reason??'','reason',3000,false);
  return json(await transition(db,t,expected,action==='reject'?'REJECTED':'CANCELLED',action.toUpperCase(),{reason}));
 }
 fail(404,'Not found');
}
// Read-only file manager over the existing two databases.
// Documents are virtual exports; uploads are exact stored bytes.
const FM_LIMIT={page:50,selection:50,download_bytes:25000000,history_pages:40,history_page_rows:10};
const FM_MAIN_SQL=`WITH entries AS (
 SELECT '0:'||p.id||':history' AS item_key,'documents' AS category,'history' AS kind,p.id AS project_id,p.name AS title,'Project_History.md' AS filename,p.last_updated AS updated_at,p.current_version AS revision,NULL AS row_id,NULL AS transfer_id,NULL AS file_id,NULL AS status,NULL AS size,NULL AS sha256,NULL AS selected,NULL AS package_title FROM projects p
 UNION ALL SELECT '0:'||p.id||':last_work','documents','last_work',p.id,p.name,'Last_Work.md',p.last_updated,p.current_version,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL FROM projects p
 UNION ALL SELECT '0:'||p.id||':info','documents','project_info',p.id,p.name,'Project_Info.json',p.last_updated,p.current_version,NULL,NULL,NULL,NULL,NULL,NULL,NULL,NULL FROM projects p
 UNION ALL SELECT '1:'||printf('%020d',v.id),'versions','version',v.project_id,p.name,'Version_'||v.version||'_row_'||v.id||'.json',v.created_at,v.version,CAST(v.id AS TEXT),NULL,NULL,NULL,NULL,NULL,NULL,NULL FROM project_versions v LEFT JOIN projects p ON p.id=v.project_id
 ) SELECT * FROM entries WHERE item_key>? AND (?='' OR category=?) AND (?='' OR instr(lower(COALESCE(project_id,'')||' '||COALESCE(title,'')||' '||filename),lower(?))>0) AND (?='' OR project_id=?) ORDER BY item_key LIMIT ?`;
const FM_TRANSFER_SQL=`WITH entries AS (
 SELECT '2:'||f.id AS item_key,'uploads' AS category,'upload' AS kind,t.project_id AS project_id,t.title AS title,f.path AS filename,f.created_at AS updated_at,t.revision AS revision,NULL AS row_id,t.id AS transfer_id,f.id AS file_id,t.status AS status,f.size AS size,f.sha256 AS sha256,t.selection AS selected,t.title AS package_title FROM transfer_files f JOIN transfers t ON t.id=f.transfer_id
 UNION ALL SELECT '3:'||t.id,'reports','report',t.project_id,t.title,'Transfer_Report.json',t.updated_at,t.revision,NULL,t.id,NULL,t.status,NULL,NULL,NULL,t.title FROM transfers t
 ) SELECT * FROM entries WHERE item_key>? AND (?='' OR category=?) AND (?='' OR instr(lower(COALESCE(project_id,'')||' '||COALESCE(title,'')||' '||filename||' '||COALESCE(status,'')),lower(?))>0) AND (?='' OR project_id=?) ORDER BY item_key LIMIT ?`;
const fmProject=pid=>str(pid,'project id',512,false);
const fmUUID=id=>{assert(typeof id==='string'&&/^[a-f0-9-]{36}$/.test(id),400,'Invalid transfer/file id');return id};
function fmRowId(value){assert(typeof value==='string'&&/^[1-9][0-9]{0,18}$/.test(value),400,'Invalid version row id');return value}
function fmFilename(s){return encodeURIComponent(s).replace(/[!'()*]/g,x=>'%'+x.charCodeAt(0).toString(16))}
async function fmEntry(row){
 const {selected,...item}=row;
 const prefix='projects/project-'+encodeURIComponent(row.project_id)+'-'+(await sha(row.project_id)).slice(0,12)+'/';
 let path=prefix+row.filename;
 if(row.kind==='version')path=prefix+'versions/'+row.filename;
 if(row.kind==='upload'){
  // Historical data may predate path validation. Never construct an unsafe ZIP path.
  let safe;try{safe=filePath(row.filename)}catch{safe='filesafe-'+row.file_id+'.bin'}
  path=prefix+'transfers/'+row.transfer_id+'/files/'+safe;
 }
 if(row.kind==='report')path=prefix+'transfers/'+row.transfer_id+'/Transfer_Report.json';
 const q=new URLSearchParams({kind:row.kind,project:row.project_id,revision:String(row.revision)});
 if(row.row_id)q.set('row',row.row_id);
 if(row.transfer_id)q.set('transfer',row.transfer_id);
 if(row.file_id)q.set('file',row.file_id);
 let approved=null;
 if(row.kind==='upload'){try{approved=Array.isArray(JSON.parse(selected||'[]'))&&JSON.parse(selected||'[]').includes(row.file_id)}catch{approved=false}}
 return {...item,approved,source:['upload','report'].includes(row.kind)?'TRANSFER_DB':'BOX_DB',zip_path:path,download_url:'/api/files/download?'+q.toString()};
}
async function fmList(req,env,url){
 method(req,'GET');
 const q=str(url.searchParams.get('q')??'','search',300),category=url.searchParams.get('category')??'',project=str(url.searchParams.get('project')??'','project',512);
 assert(['','documents','versions','uploads','reports'].includes(category),400,'Invalid category');
 const cursor=str(url.searchParams.get('cursor')??'','cursor',700);
 assert(!cursor||/^[0-3]:/.test(cursor),400,'Invalid cursor');
 const rawLimit=url.searchParams.get('limit'),limit=rawLimit===null?30:Number(rawLimit);
 assert(Number.isSafeInteger(limit)&&limit>0&&limit<=FM_LIMIT.page,400,'Invalid page size');
 let rows=[];const warnings=[];
 if(!env.BOX_DB)warnings.push('BOX_DB is unavailable; project documents and versions are not listed.');
 if(!env.TRANSFER_DB)warnings.push('TRANSFER_DB is unavailable; transfer files and reports are not listed.');
 const collect=async(db,query,n)=>all(db,query,cursor,category,category,q,q,project,project,n);
 if(env.BOX_DB&&['','documents','versions'].includes(category)&&(!cursor||cursor[0]<'2'))rows=await collect(env.BOX_DB,FM_MAIN_SQL,limit+1);
 if(env.TRANSFER_DB&&['','uploads','reports'].includes(category)&&rows.length<=limit){
  rows.push(...await collect(env.TRANSFER_DB,FM_TRANSFER_SQL,limit+1-rows.length));
 }
 const hasMore=rows.length>limit;rows=rows.slice(0,limit);
 return json({items:await Promise.all(rows.map(fmEntry)),next_cursor:hasMore?rows.at(-1).item_key:null,warnings,limits:FM_LIMIT});
}
// Bounded paginated history export. A failure is explicit; never send a partial history.
async function fmHistory(db,id,expected){
 const snapshot=await one(db,'SELECT p.current_version,(SELECT MAX(id) FROM project_versions WHERE project_id=p.id) AS max_row FROM projects p WHERE p.id=?',id);
 assert(snapshot,404,'Project not found');assert(snapshot.current_version===expected,409,'Project changed; refresh file list');
 assert(snapshot.max_row!==null,404,'Project history not found');
 const pieces=['# Project History: '+id+'\n\n'];let total=bytes(pieces[0]),lastVersion=null,lastId=null,seen=0;
 for(let page=0;page<FM_LIMIT.history_pages;page++){
  const rows=lastVersion===null?await all(db,'SELECT id,version,content,created_at FROM project_versions WHERE project_id=? AND id<=? ORDER BY version,id LIMIT ?',id,snapshot.max_row,FM_LIMIT.history_page_rows):
   await all(db,'SELECT id,version,content,created_at FROM project_versions WHERE project_id=? AND id<=? AND (version>? OR (version=? AND id>?)) ORDER BY version,id LIMIT ?',id,snapshot.max_row,lastVersion,lastVersion,lastId,FM_LIMIT.history_page_rows);
  for(const r of rows){const d=unpack(r.content),s=(seen?'\n\n---\n\n':'')+'## Version '+r.version+' — '+r.created_at+' UTC\n\n'+(d.history_note?d.history_note+'\n\n':'')+'### Last Work\n\n'+d.last_work;total+=bytes(s);assert(total<=FM_LIMIT.download_bytes,413,'History exceeds download limit; export individual version files');pieces.push(s);seen++;lastVersion=r.version;lastId=r.id}
  if(rows.length<FM_LIMIT.history_page_rows)return pieces.join('');
 }
 const more=await one(db,'SELECT id FROM project_versions WHERE project_id=? AND id<=? AND (version>? OR (version=? AND id>?)) LIMIT 1',id,snapshot.max_row,lastVersion,lastVersion,lastId);
 assert(!more,413,'History has too many rows for one safe export; download version files in groups');return pieces.join('');
}
function fmExportName(kind,row,id){
 if(kind==='history')return 'Project_History.md';
 if(kind==='last_work')return 'Last_Work.md';
 if(kind==='project_info')return 'Project_Info.json';
 if(kind==='version')return 'Version_'+row.version+'_row_'+id+'.json';
 if(kind==='report')return 'Transfer_Report.json';
 return row.path.split('/').pop()||'file.bin';
}
async function fmDownload(req,env,url){
 method(req,'GET');const q=url.searchParams,kind=q.get('kind'),id=fmProject(q.get('project'));
 assert(['history','last_work','project_info','version','upload','report'].includes(kind),400,'Invalid file kind');
 let raw,name,pinnedHash=null;
 if(kind==='upload'){
  const db=binding(env,'TRANSFER_DB'),tid=fmUUID(q.get('transfer')),fid=fmUUID(q.get('file'));
  const r=await one(db,'SELECT f.path,f.size,f.sha256,f.data FROM transfer_files f JOIN transfers t ON t.id=f.transfer_id WHERE f.id=? AND f.transfer_id=? AND t.project_id=?',fid,tid,id);
  assert(r,404,'File not found');raw=r.data instanceof ArrayBuffer?new Uint8Array(r.data):Uint8Array.from(r.data);
  assert(raw.byteLength===r.size,409,'Stored file size mismatch');pinnedHash=r.sha256;name=fmExportName(kind,r);
 }else if(kind==='report'){
  const db=binding(env,'TRANSFER_DB'),tid=fmUUID(q.get('transfer')),expected=version(Number(q.get('revision')));
  const t=await transferDetails(db,tid);assert(t.project_id===id,404,'Transfer not found');
  assert(t.revision===expected&&(await transfer(db,tid)).revision===expected,409,'Transfer report changed; refresh file list');
  raw=enc.encode(JSON.stringify(t,null,2));name=fmExportName(kind,t);
 }else{
  const db=binding(env,'BOX_DB');
  if(kind==='version'){
   const row=fmRowId(q.get('row')),r=await one(db,'SELECT id,project_id,version,content,created_at FROM project_versions WHERE id=? AND project_id=?',row,id);
   assert(r,404,'Version not found');raw=enc.encode(JSON.stringify({...r,...unpack(r.content),raw_content:r.content},null,2));name=fmExportName(kind,r,row);
  }else if(kind==='history'){
   raw=enc.encode(await fmHistory(db,id,version(Number(q.get('revision')))));name=fmExportName(kind);
  }else{
   const expected=version(Number(q.get('revision')));
   if(kind==='project_info'){
    const p=await one(db,'SELECT * FROM projects WHERE id=?',id);assert(p,404,'Project not found');assert(p.current_version===expected,409,'Project changed; refresh file list');raw=enc.encode(JSON.stringify(p,null,2));
   }else{const p=await current(db,id);assert(p.current_version===expected,409,'Project changed; refresh file list');raw=enc.encode(unpack(p.content).last_work)}
   name=fmExportName(kind);
  }
 }
 assert(raw.byteLength<=FM_LIMIT.download_bytes,413,'File exceeds safe download limit');
 const digest=await sha(raw);if(pinnedHash!==null)assert(digest===pinnedHash,409,'Stored file hash mismatch');
 return response(raw,'application/octet-stream',200,{'Content-Disposition':"attachment; filename*=UTF-8''"+fmFilename(name),'X-Content-SHA256':digest,'X-Content-Size':String(raw.byteLength)});
}
async function fmApi(req,env,parts,url){
 if(parts.length===2)return fmList(req,env,url);
 if(parts.length===3&&parts[2]==='download')return fmDownload(req,env,url);
 fail(404,'Not found');
}

export default {async fetch(req,env){
 try{
  const url=new URL(req.url),p=url.pathname.split('/').slice(1).map(x=>{try{return decodeURIComponent(x)}catch{fail(400,'Invalid URL')}});
  if(url.pathname==='/'||url.pathname==='/admin'){method(req,'GET');return adminPage()}
  if(p[0]==='public'&&p[1]==='projects')return await publicApi(req,env,p);
  if(p[0]!=='api')fail(404,'Not found');
  const origin=req.headers.get('Origin');assert(!origin||origin===url.origin,403,'Cross-origin request denied');
  const auth=req.headers.get('Authorization')||'';assert(await equalSecret(auth.startsWith('Bearer ')?auth.slice(7):'',env.BOX_ACCESS_TOKEN),401,'Unauthorized');
  if(p[1]==='status'&&p.length===2){method(req,'GET');return json({build:BUILD_ID,box:!!env.BOX_DB,transfer:!!env.TRANSFER_DB,limits:LIMIT,file_manager_limits:FM_LIMIT,automatic_deploy:false})}
  if(p[1]==='projects')return await mainApi(req,env,p);
  if(p[1]==='transfers')return await transferApi(req,env,p,url);
  if(p[1]==='files')return await fmApi(req,env,p,url);
  fail(404,'Not found');
 }catch(e){if(e instanceof Problem)return json({error:e.message,...e.data},e.status);console.error('MyCloudBox request failed',e?.name||'Error');return json({error:'Database or server operation failed; refresh and inspect bindings/schema'},500)}
}};

function adminPage(){
 const nonce=uuid().replaceAll('-','');
 const html='<!doctype html><html lang="fa" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MyCloudBox | مدیریت صندوق</title><style nonce="'+nonce+'">'+adminCSS+'</style></head><body>'+adminMarkup+'<script nonce="'+nonce+'">('+adminClient.toString()+')()</script></body></html>';
 return response(html,'text/html; charset=utf-8',200,{'Content-Security-Policy':"default-src 'none'; script-src 'nonce-"+nonce+"'; style-src 'nonce-"+nonce+"'; connect-src 'self'; img-src 'self' data:; base-uri 'none'; form-action 'none'; frame-ancestors 'none'"});
}
const adminCSS=`
:root{color-scheme:light;--nav:#102d38;--ink:#17323a;--muted:#607681;--line:#dce7e8;--accent:#087f75;--surface:#fff;--bg:#eff5f5;--warn:#946000;--danger:#a42d33}*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--ink);font:15px/1.65 system-ui,-apple-system,"Segoe UI",sans-serif}header{background:var(--nav);color:white;padding:18px 22px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}header h1{font-size:22px;line-height:1.3;margin:0;font-weight:750;letter-spacing:.2px}header small{color:#b4d2d3}header button{border-color:#729396;background:transparent;color:white}main{max-width:1120px;margin:auto;padding:20px 16px 70px}.row{display:flex;align-items:center;gap:9px;flex-wrap:wrap}.spread{justify-content:space-between}.panel{background:var(--surface);border:1px solid var(--line);border-radius:16px;padding:20px;margin-top:16px;box-shadow:0 3px 14px #17323a08}.login{max-width:460px;margin:9vh auto}h2,h3{margin:0 0 12px;line-height:1.5}h2{font-size:22px}h3{font-size:17px}p{margin:8px 0}.muted{color:var(--muted);font-size:13px}.nav{display:flex;flex-wrap:wrap;gap:8px;margin:12px 0}.nav button[aria-current=true]{background:var(--nav);color:white;border-color:var(--nav)}button,input,textarea,select{font:inherit}button{border:1px solid var(--line);color:var(--ink);background:#fff;border-radius:10px;padding:9px 14px;cursor:pointer;min-height:44px;font-weight:650}button:hover{border-color:var(--accent)}button.primary{color:#fff;background:var(--accent);border-color:var(--accent)}button.danger{color:var(--danger);border-color:#dfb7ba}button:disabled{opacity:.5;cursor:not-allowed}input,textarea,select{width:100%;border:1px solid #c8d8d9;border-radius:9px;padding:10px 12px;margin:4px 0 12px;background:#fff;color:var(--ink);font-size:16px}textarea{min-height:110px;resize:vertical;white-space:pre-wrap}textarea[readonly]{background:#f5f8f8}label{display:block;font-weight:650}input[type=checkbox]{width:20px;height:20px;margin:0;accent-color:var(--accent)}.fieldgrid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 14px}.list{display:grid;gap:9px}.item{border:1px solid var(--line);border-radius:11px;padding:12px 14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap}.item strong,.wrap{overflow-wrap:anywhere;word-break:normal}.chip{border-radius:8px;background:#e6f4f1;color:#176156;font-size:12px;font-weight:700;padding:4px 9px;white-space:nowrap}.chip.warn{background:#fff1ce;color:#855800}.chip.gray{background:#edf1f2;color:#506874}.status{border-radius:10px;background:#e0f3eb;padding:12px 15px;margin-top:12px;white-space:pre-wrap;overflow-wrap:anywhere}.status.error{background:#fce7e7;color:#9e272b}.notice{border-right:4px solid #d59a2c;background:#fff6e2;padding:12px 14px;border-radius:8px;margin:12px 0}.dangerbox{border-color:#e4b7b7}pre{direction:auto;white-space:pre-wrap;overflow-wrap:anywhere;background:#f4f8f8;border-radius:9px;padding:12px;max-height:360px;overflow:auto;font:13px/1.6 ui-monospace,monospace}.file{align-items:flex-start}.filemeta{flex:1;min-width:0}.filemeta code{font-size:11px;word-break:break-all;display:block;color:var(--muted)}.steps{display:grid;grid-template-columns:repeat(4,1fr);gap:8px;margin:15px 0}.step{border:1px solid var(--line);border-radius:9px;padding:10px;text-align:center;font-size:12px;color:var(--muted)}.step.done{background:#e2f4ee;color:#176156;border-color:#acd9c7}.step.current{border:2px solid var(--accent);color:var(--accent);font-weight:bold}.btnline{display:flex;gap:8px;flex-wrap:wrap;margin-top:12px}a{color:var(--accent);overflow-wrap:anywhere}progress{width:100%;accent-color:var(--accent)}[hidden]{display:none!important}.subtle{background:#f5f8f8}.hash{font-size:11px;direction:ltr;overflow-wrap:anywhere;text-align:left}footer{color:var(--muted);font-size:12px;text-align:center;margin-top:24px}@media(max-width:600px){main{padding:10px 10px 40px}.panel{padding:15px}.fieldgrid{grid-template-columns:1fr}.steps{grid-template-columns:repeat(2,1fr)}.btnline button{flex:1 1 130px}.item{align-items:flex-start}.nav button{flex:1 1 95px;padding:8px 10px}.login{margin:5vh auto}header{padding:14px}.file .row{width:100%}}
`;
const adminMarkup=`
<header><div><h1>MyCloudBox</h1><small>مدیریت پروژه، فایل‌ها و مخزن انتقال</small></div><div class="row"><small id="build"></small><button id="logout" hidden>خروج</button></div></header>
<main><div id="status" class="status" role="status" aria-live="polite" hidden></div>
<section id="login" class="panel login"><h2>ورود مدیر</h2><p class="muted">توکن مدیریت فقط در حافظهٔ این صفحه نگهداری می‌شود.</p><form id="login-form"><label>توکن مدیریت</label><input id="token" type="password" autocomplete="off" required><button class="primary" type="submit">ورود به صندوق</button></form></section>
<div id="app" hidden>
<nav class="nav" aria-label="بخش‌های مدیریت"><button id="projects-tab" aria-current="true">پروژه‌ها</button><button id="files-tab">فایل‌منیجر</button><button id="transfers-tab">مخزن انتقال</button></nav>
<section id="projects-view"><div class="panel"><div class="row spread"><h2>پروژه‌های صندوق</h2><button class="primary" id="new-project">پروژه جدید +</button></div><label for="project-search">جست‌وجو</label><input id="project-search" type="search" placeholder="نام یا شناسه پروژه"><div id="project-list" class="list"></div></div><section id="project-create" class="panel" hidden><h3>ایجاد پروژه</h3><form id="project-form"><label>شناسه (لاتین)</label><input id="p-id" required placeholder="my-project" dir="ltr"><label>نام</label><input id="p-name" required><label>توضیحات</label><textarea id="p-description"></textarea><label>Last Work اولیه</label><textarea id="p-last"></textarea><button class="primary">ایجاد پروژه</button></form></section>
<section id="project-detail" class="panel" hidden><div class="row spread"><h2 id="p-title"></h2><span id="p-version" class="chip"></span></div><p id="p-updated" class="muted"></p><div class="btnline"><button id="copy-history">کپی لینک تاریخچه</button><button id="copy-last">کپی لینک Last Work</button><button id="p-files">فایل‌های این پروژه</button></div><p class="notice">دو سند عمومی هستند؛ متن محرمانه یا توکن در آن‌ها قرار ندهید.</p><label>تاریخچهٔ دائمی</label><textarea id="p-history" readonly rows="6"></textarea><label>گزارش جدید برای افزودن به تاریخچه</label><textarea id="p-note" placeholder="شرح تغییرات ..."></textarea><label>Last Work</label><textarea id="p-editor" rows="8"></textarea><section id="conflict" class="notice" hidden><strong>تعارض نسخه — متن شما حفظ شده است</strong><label>نسخه سرور</label><textarea id="server-content" readonly></textarea><button id="merge">بررسی کردم؛ مبنا را به نسخه سرور تغییر بده</button></section><div class="btnline"><button class="primary" id="save-project">ذخیره نسخه</button><button id="refresh-project">بازخوانی</button></div><h3>نسخه‌های قبلی</h3><div id="versions" class="list"></div><pre id="version-preview" hidden></pre></section></section>
<section id="transfers-view" hidden><div class="panel"><div class="row spread"><h2>مخزن انتقال</h2><button class="primary" id="new-transfer">بسته جدید +</button></div><p class="muted">فایل‌ها خصوصی هستند. انتشاری خودکار انجام نمی‌شود.</p><div class="fieldgrid"><div><label>جست‌وجو</label><input id="transfer-search" type="search" placeholder="نام، پروژه یا شناسه"></div><div><label>وضعیت</label><select id="transfer-filter"><option value="">همه</option><option value="DRAFT">پیش‌نویس</option><option value="REVIEW">در انتظار بررسی</option><option value="APPROVED">تأییدشده</option><option value="READY">منتظر Deploy</option><option value="ARCHIVED">آرشیوشده</option><option value="DEPLOYED">ثبت انتشار</option><option value="CANCELLED">لغوشده</option><option value="REJECTED">ردشده</option></select></div></div><div id="transfer-list" class="list"></div></div>
<section class="panel" id="transfer-create" hidden><h3>ایجاد بسته انتقال</h3><form id="transfer-form"><label>عنوان بسته</label><input id="t-title" required><div class="fieldgrid"><div><label>مقصد</label><select id="t-kind"><option value="archive">آرشیو فایل‌های پروژه</option><option value="worker">انتشار کد MyCloudBox</option></select></div><div><label>مبدأ</label><select id="t-source"><option value="device">دستگاه من</option><option value="developer">کدنویس</option><option value="box">صندوق</option></select></div></div><div id="archive-fields"><label>پروژه مقصد</label><select id="t-project" required></select></div><div id="worker-fields" hidden><label>نسخه مبنا (فعال)</label><input id="t-base" readonly dir="ltr"><label>شناسه نسخه پیشنهادی</label><input id="t-proposed" dir="ltr" placeholder="mycloudbox-1.3.2"><p class="muted">شناسه باید با BUILD_ID در فایل index.js نسخه جدید یکسان باشد.</p></div><label>گزارش تغییرات، وابستگی‌ها و روش بازگشت</label><textarea id="t-report" required></textarea><label>نتیجه تست‌ها یا علت انجام نشدن</label><textarea id="t-tests" required></textarea><button class="primary">ایجاد بسته و آپلود فایل</button></form></section>
<section id="transfer-detail" class="panel" hidden><div class="row spread"><h2 id="t-heading"></h2><span class="chip" id="t-state"></span></div><p id="t-meta" class="muted wrap"></p><div class="steps" id="steps"></div><div id="t-warning" class="notice" hidden></div><h3>گزارش تغییرات</h3><pre id="report"></pre><h3>آزمایش‌ها</h3><pre id="tests"></pre><div class="btnline"><button id="package-report">دریافت گزارش کامل بسته</button><button id="report-edit" hidden>ویرایش گزارش پیش‌نویس</button></div><section id="edit-report-area" hidden><label>عنوان</label><input id="edit-title"><label>گزارش</label><textarea id="edit-report"></textarea><label>نتیجه تست</label><textarea id="edit-tests"></textarea><button id="edit-save" class="primary">ثبت اصلاح گزارش</button></section>
<div id="upload-area" class="panel subtle" hidden><h3>آپلود فایل از دستگاه</h3><p class="muted">حداکثر ۱۲ فایل؛ ۱٫۵ مگابایت برای هر فایل و ۱۲ مگابایت برای بسته. ZIP نیز بدون استخراج پذیرفته می‌شود.</p><label>انتخاب فایل‌ها</label><input id="file-input" type="file" multiple><label>پوشه مقصد اختیاری (مسیر نسبی)</label><input id="file-prefix" dir="ltr" placeholder="src"><div class="btnline"><button id="upload" class="primary">آپلود فایل‌های انتخابی</button><button id="upload-cancel">توقف آپلود</button><button id="copy-source">افزودن از فایل‌های آرشیوی</button><button id="copy-docs">افزودن دو سند پروژه</button></div><div id="copy-area" hidden><label>بسته آرشیوشده مبدأ</label><select id="copy-package"></select><button id="copy-files">کپی فایل‌های تأییدشده به پیش‌نویس</button></div><progress id="progress" value="0" max="1" hidden></progress><p id="upload-status" role="status" class="muted"></p></div>
<div class="row spread"><h3>فهرست فایل‌ها</h3><button id="select-all" hidden>انتخاب همه</button></div><div id="file-list" class="list"></div><section id="preview-area" hidden><h3 id="preview-title"></h3><pre id="file-preview"></pre></section><div class="btnline" id="actions"></div><div id="manifest-area" hidden><h3>گزارش تأیید و انتقال</h3><p class="muted">شناسه اثر انگشت بسته:</p><pre class="hash" id="manifest-hash"></pre><div class="btnline"><button id="manifest-download">دریافت گزارش JSON</button><button id="zip-download" class="primary">دریافت ZIP فایل‌های تأییدشده</button></div></div><h3>سوابق عملیات</h3><div class="list" id="events"></div></section></section>
<section id="files-view" hidden>
 <div class="panel">
  <div class="row spread"><h2>فایل‌منیجر صندوق</h2><button id="fm-refresh">تازه‌سازی فهرست</button></div>
  <p class="muted">همه اسناد پروژه‌ها، نسخه‌ها، فایل‌های مخزن انتقال و گزارش‌ها را می‌توانید انتخاب، مشاهده و دریافت کنید. دانلود و انتخاب باعث تغییر صندوق یا Deploy نمی‌شود.</p>
  <form id="fm-search-form">
   <div class="fieldgrid"><div><label for="fm-search">جست‌وجو در نام فایل، پروژه یا بسته</label><input id="fm-search" type="search" placeholder="نام یا شناسه"></div>
   <div><label for="fm-category">نوع محتوا</label><select id="fm-category"><option value="">همه محتویات</option><option value="documents">اسناد اصلی و اطلاعات پروژه</option><option value="versions">نسخه‌های پروژه</option><option value="uploads">فایل‌های آپلودشده</option><option value="reports">گزارش‌های انتقال</option></select></div>
   <div><label for="fm-project">شناسه دقیق پروژه (اختیاری)</label><input id="fm-project" dir="ltr" placeholder="my-project"></div></div>
   <div class="btnline"><button class="primary" type="submit">جست‌وجو / اعمال فیلتر</button><button type="button" id="fm-reset">حذف فیلترها</button></div>
  </form>
  <p class="notice" id="fm-warning" hidden></p>
  <div class="panel subtle">
   <div class="row spread"><strong id="fm-count" aria-live="polite">۰ فایل انتخاب شده</strong><span id="fm-known-size" class="muted"></span></div>
   <div class="btnline"><button id="fm-select-shown">انتخاب موارد نمایش‌داده‌شده</button><button id="fm-select-all">انتخاب همه نتایج</button><button id="fm-clear">لغو همه انتخاب‌ها</button><button id="fm-group-download" class="primary">دانلود گروهی ZIP</button></div>
   <p class="muted">حداکثر ۵۰ مورد و مجموع ۲۵ مگابایت در هر دانلود گروهی. موارد خارج از فیلتر در انتخاب شما می‌مانند؛ برای شروع مجدد، «لغو همه انتخاب‌ها» را بزنید.</p>
   <progress id="fm-progress" value="0" max="1" hidden></progress><div id="fm-progress-text" role="status" class="muted"></div>
  </div>
  <p id="fm-list-count" class="muted"></p><div id="fm-list" class="list"></div>
  <div class="btnline"><button id="fm-more" hidden>نمایش موارد بیشتر</button></div>
  <section id="fm-preview-area" hidden><div class="row spread"><h3 id="fm-preview-title"></h3><button id="fm-preview-close">بستن پیش‌نمایش</button></div><pre id="fm-preview"></pre></section>
 </div>
</section>
</div><footer>MyCloudBox • D1 • کنترل انتشار با صاحب حساب</footer></main>`;
function adminClient(){
 'use strict';
 const $=id=>document.getElementById(id);
 const show=(id,on=true)=>{$(id).hidden=!on};
 const txt=(id,value)=>{$(id).textContent=value??''};
 const el=(tag,text,cls)=>{const a=document.createElement(tag);if(text!==undefined)a.textContent=text;if(cls)a.className=cls;return a};
 const btn=(label,fn,cls)=>{const b=el('button',label,cls);b.type='button';b.addEventListener('click',()=>run(fn));return b};
 const STATUS={DRAFT:'پیش‌نویس',REVIEW:'در انتظار بررسی',APPROVED:'تأییدشده',READY:'منتظر Deploy مدیر',ARCHIVED:'آرشیوشده',DEPLOYED:'تأیید انتشار',REJECTED:'ردشده',CANCELLED:'لغوشده'};
 const EVENTS={CREATE:'ایجاد بسته',UPLOAD:'آپلود فایل',SUBMIT:'تحویل برای بررسی',APPROVE:'تأیید فایل‌ها',TRANSFER:'انتقال',OWNER_CONFIRMED:'تأیید انتشار توسط مدیر',EDIT_REPORT:'اصلاح گزارش',REJECT:'رد بسته',CANCEL:'لغو بسته'};
 let token='',build='',projects=[],transfers=[],p=null,t=null,conflict=null,uploadStop=false,busy=false;
 const notice=(message,error=false)=>{txt('status',message);$('status').classList.toggle('error',error);show('status');};
 async function api(path,method='GET',data,raw=false){
  const headers={Authorization:'Bearer '+token};let body;
  if(data!==undefined){if(raw){body=data;headers['Content-Type']='application/octet-stream'}else{body=JSON.stringify(data);headers['Content-Type']='application/json'}}
  const r=await fetch(path,{method,headers,body,cache:'no-store'});
  if(!r.ok){const info=await r.json().catch(()=>({error:'HTTP '+r.status}));throw Object.assign(new Error(info.error||'HTTP '+r.status),{status:r.status,data:info})}
  return raw&&method==='GET'?r:r.json();
 }
 async function run(fn){
  if(busy)return;busy=true;
  const buttons=[...document.querySelectorAll('button:not(:disabled)')].filter(b=>b.id!=='upload-cancel');buttons.forEach(b=>b.disabled=true);
  try{await fn()}catch(e){notice('خطا: '+e.message,true)}finally{busy=false;buttons.forEach(b=>b.disabled=false)}
 }
 const on=(id,fn)=>$(id).addEventListener('click',()=>run(fn));
 const form=(id,fn)=>$(id).addEventListener('submit',e=>{e.preventDefault();run(fn)});
 const path=id=>'/api/projects/'+encodeURIComponent(id);
 const tp=id=>'/api/transfers/'+encodeURIComponent(id);
 const size=n=>n<1024?n+' B':(n/1024).toFixed(1)+' KB';
 const time=s=>s?new Date(s.includes('T')?s:s.replace(' ','T')+'Z').toLocaleString('fa-IR'):'';
 const dateBuild=()=>txt('build','نسخه فعال: '+build);
 form('login-form',async()=>{token=$('token').value;$('token').value='';try{const info=await api('/api/status');build=info.build;dateBuild();show('login',false);show('app');show('logout');await loadProjects();if(!info.transfer)notice('مخزن انتقال هنوز Binding ندارد. ابتدا TRANSFER_DB را طبق راهنما وصل کنید.',true)}catch(e){token='';show('login');show('app',false);show('logout',false);throw e}});
 $('logout').addEventListener('click',()=>{if(busy)return;if(confirm('خروج؟ متن ذخیره‌نشده از بین می‌رود.')){token='';location.reload()}});
 function tab(which){for(const x of ['projects','transfers','files']){show(x+'-view',which===x);$(x+'-tab').setAttribute('aria-current',String(which===x))}}
 on('projects-tab',async()=>{tab('projects');await loadProjects()});
 on('transfers-tab',async()=>{tab('transfers');await loadTransfers()});
 async function loadProjects(){projects=await api('/api/projects');renderProjects();const select=$('t-project'),old=select.value;select.replaceChildren();for(const a of projects){const o=el('option',a.name+' — '+a.id);o.value=a.id;select.append(o)}if(projects.some(x=>x.id===old))select.value=old}
 function renderProjects(){const list=$('project-list');list.replaceChildren();const q=$('project-search').value.toLowerCase();for(const a of projects.filter(x=>(x.name+' '+x.id).toLowerCase().includes(q))){const row=el('div',undefined,'item'),d=el('div');d.append(el('strong',a.name),el('div',a.id+' • نسخه '+a.current_version+' • '+time(a.last_updated),'muted'));row.append(d,btn('باز کردن',()=>openProject(a.id)));list.append(row)}if(!list.children.length)list.append(el('p','پروژه‌ای یافت نشد.','muted'))}
 $('project-search').addEventListener('input',renderProjects);
 on('new-project',()=>{show('project-create');$('p-id').focus()});
 form('project-form',async()=>{const id=$('p-id').value.trim();const data={id,name:$('p-name').value.trim(),description:$('p-description').value};if($('p-last').value)data.last_work=$('p-last').value;await api('/api/projects','POST',data);$('project-form').reset();show('project-create',false);await loadProjects();await openProject(id,true);notice('پروژه ایجاد شد. Deploy لازم نیست.')});
 function dirty(){return p&&($('p-editor').value!==p.last_work||$('p-note').value!=='')}
 async function openProject(id,force=false){if(!force&&dirty()&&!confirm('متن ذخیره نشده کنار گذاشته شود؟'))return;
  const [detail,hist,versions]=await Promise.all([api(path(id)),api(path(id)+'/history'),api(path(id)+'/versions')]);p=detail;conflict=null;show('project-detail');txt('p-title',p.name);txt('p-version','نسخه '+p.current_version);txt('p-updated',time(p.last_updated));$('p-editor').value=p.last_work;$('p-history').value=hist.history;$('p-note').value='';show('conflict',false);show('version-preview',false);
  const list=$('versions');list.replaceChildren();for(const v of versions){const row=el('div',undefined,'item');row.append(el('span','نسخه '+v.version+' • '+time(v.created_at)),btn('مشاهده',async()=>{const d=await api(path(id)+'/versions/'+v.version);txt('version-preview',d.last_work);show('version-preview')}),btn('بازیابی',async()=>{if(dirty()&&!confirm('متن ذخیره نشده کنار گذاشته شود؟'))return;if(!confirm('بازیابی نسخه '+v.version+' به عنوان نسخه جدید؟'))return;await saveOrConflict('restore',{version:v.version,expected_version:p.current_version});}));list.append(row)}
 }
 async function saveOrConflict(action,data){try{const r=await api(path(p.id)+'/'+action,'POST',data);await openProject(p.id,true);await loadProjects();notice((r.unchanged?'تغییری ثبت نشد.':'ذخیره شد: نسخه '+r.new_version)+ ' — Deploy لازم نیست.')}catch(e){if(e.status===409&&e.data.current_version){conflict=e.data;show('conflict');$('server-content').value=e.data.server_content;notice('تعارض نسخه؛ متن ویرایش‌شده شما حفظ شده است.',true)}else throw e}}
 on('save-project',()=>saveOrConflict('update',{expected_version:p.current_version,last_work:$('p-editor').value,history_note:$('p-note').value}));
 on('merge',()=>{if(conflict){p.current_version=conflict.current_version;p.last_work=conflict.server_content;txt('p-version','مبنا '+p.current_version);conflict=null;show('conflict',false);notice('مبنای جدید انتخاب شد. پس از ادغام متن، ذخیره را بزنید.')}});
 on('refresh-project',()=>openProject(p.id));
 async function copyLink(link){const value=location.origin+link;try{await navigator.clipboard.writeText(value);notice('لینک کپی شد.')}catch{prompt('لینک عمومی',value)}}
 on('copy-history',()=>copyLink(p.links.history));on('copy-last',()=>copyLink(p.links.last_work));
 on('p-files',async()=>{tab('files');$('fm-search-form').reset();$('fm-project').value=p.id;await fmLoad(true)});
 async function loadTransfers(){transfers=await api('/api/transfers');renderTransfers()}
 function renderTransfers(){const list=$('transfer-list');list.replaceChildren();const q=$('transfer-search').value.toLowerCase(),s=$('transfer-filter').value;for(const a of transfers.filter(x=>(x.title+' '+x.project_id+' '+x.id).toLowerCase().includes(q)&&(!s||x.status===s))){const row=el('div',undefined,'item'),d=el('div');d.append(el('strong',a.title),el('div',a.project_id+' • '+time(a.updated_at),'muted'));row.append(d,el('span',STATUS[a.status],a.status==='READY'?'chip warn':'chip'),btn('مشاهده بسته',()=>openTransfer(a.id)));list.append(row)}if(!list.children.length)list.append(el('p','بسته‌ای یافت نشد.','muted'))}
 $('transfer-search').addEventListener('input',renderTransfers);$('transfer-filter').addEventListener('change',renderTransfers);
 function kindFields(){const worker=$('t-kind').value==='worker';show('worker-fields',worker);show('archive-fields',!worker);$('t-project').required=!worker;$('t-proposed').required=worker;$('t-base').value=build}
 $('t-kind').addEventListener('change',kindFields);
 on('new-transfer',async()=>{await loadProjects();show('transfer-create');kindFields();$('t-title').focus()});
 form('transfer-form',async()=>{const data={kind:$('t-kind').value,source:$('t-source').value,title:$('t-title').value,project_id:$('t-project').value,base_build:build,proposed_build:$('t-proposed').value,report:$('t-report').value,tests:$('t-tests').value};const r=await api('/api/transfers','POST',data);$('transfer-form').reset();show('transfer-create',false);await loadTransfers();await openTransfer(r.id);notice('بسته ایجاد شد. فایل‌ها را انتخاب کنید.')});
 async function openTransfer(id){t=await api(tp(id));build=t.active_build;dateBuild();renderTransfer();$('transfer-detail').scrollIntoView({block:'start',behavior:'smooth'})}
 function renderTransfer(){
  show('transfer-detail');txt('t-heading',t.title);txt('t-state',STATUS[t.status]);txt('t-meta',t.project_id+' • '+t.id+' • '+time(t.updated_at));txt('report',t.report);txt('tests',t.tests);
  show('upload-area',t.status==='DRAFT');show('report-edit',t.status==='DRAFT');show('edit-report-area',false);show('copy-area',false);show('preview-area',false);show('select-all',t.status==='REVIEW');show('manifest-area',!!t.manifest_hash);txt('manifest-hash',t.manifest_hash||'');
  const stages=['DRAFT','REVIEW','APPROVED',t.kind==='worker'?'READY':'ARCHIVED'];const stageNames=['دریافت فایل','بررسی و انتخاب','تأیید','انتقال نهایی'];const stageIndex=t.status==='DEPLOYED'?4:stages.indexOf(t.status);$('steps').replaceChildren();stageNames.forEach((s,i)=>$('steps').append(el('div',s,'step '+(i<stageIndex?'done':i===stageIndex?'current':''))));
  let warning='';
  if(t.kind==='worker')warning='مبنا: '+t.base_build+' | پیشنهادی: '+t.proposed_build+' | فعال: '+build+'. '+(t.base_build!==build&&t.proposed_build!==build?'نسخه مبنا تغییر کرده؛ بسته را ادغام و دوباره آماده کنید.':'Deploy به عهده مدیر است و فایل‌ها خودکار منتشر نمی‌شوند.');
  if(t.status==='ARCHIVED')warning='فایل‌های تأییدشده در آرشیو خصوصی TRANSFER_DB باقی می‌مانند و با شناسه پروژه پیوند دارند. Deploy لازم نیست.';
  show('t-warning',!!warning);txt('t-warning',warning);
  const list=$('file-list');list.replaceChildren();
  for(const f of t.files){const row=el('div',undefined,'item file'),meta=el('div',undefined,'filemeta');const check=el('input');check.type='checkbox';check.dataset.file=f.id;check.checked=t.status==='REVIEW'||t.selection.includes(f.id);check.disabled=t.status!=='REVIEW'||t.kind==='worker';check.setAttribute('aria-label','انتخاب '+f.path);meta.append(el('strong',f.path),el('div',size(f.size)+' • '+time(f.created_at),'muted'),el('code',f.sha256));row.append(check,meta,el('div',undefined,'row'));row.lastChild.append(btn('نمایش',()=>preview(f)),btn('دریافت',()=>downloadFile(f)));list.append(row)}
  if(!t.files.length)list.append(el('p','هنوز فایلی آپلود نشده است.','muted'));
  const actions=$('actions');actions.replaceChildren();const add=(label,fn,c)=>actions.append(btn(label,fn,c));
  if(t.status==='DRAFT')add('تأیید پایان آپلود و تحویل برای بررسی',()=>{if(confirm('فهرست فایل‌ها قفل شود و برای بررسی تحویل داده شود؟'))return act('submit')},'primary');
  if(t.status==='REVIEW')add('تأیید فایل‌های انتخاب‌شده',()=>{const ids=[...list.querySelectorAll('input:checked')].map(e=>e.dataset.file);if(!ids.length)throw Error('حداقل یک فایل انتخاب کنید.');if(confirm(ids.length+' فایل تأیید شوند؟'))return act('approve',{file_ids:ids,confirm:true})},'primary');
  if(t.status==='APPROVED')add(t.kind==='worker'?'انتقال به مرحله انتشار':'انتقال به آرشیو خصوصی',()=>{if(confirm('بسته تأییدشده منتقل شود؟'))return act('transfer',{confirm:true,manifest_hash:t.manifest_hash})},'primary');
  if(t.status==='READY'){add('Deploy نهایی توسط من',()=>{notice('ZIP را دریافت کنید؛ نسخه مبنا و فایل‌ها را بررسی کنید. در داشبورد Cloudflare همان Worker را باز کرده و شخصاً منتشر کنید. سپس بازگشته و شناسه نسخه فعال را بررسی کنید.');window.open('https://dash.cloudflare.com/','_blank','noopener,noreferrer')},'primary');add('بررسی و ثبت نتیجه انتشار',async()=>{const info=await api('/api/status');build=info.build;dateBuild();if(info.build!==t.proposed_build)throw Error('نسخه فعال هنوز '+info.build+' است. Deploy انجام نشده یا BUILD_ID تطبیق ندارد.');if(confirm('شناسه نسخه فعال مطابق است. آیا شخصاً انتشار و آزمون‌های بعد از آن را بررسی کرده‌اید؟'))await act('deploy-confirm',{confirm:true,manifest_hash:t.manifest_hash})})}
  if(['DRAFT','REVIEW','APPROVED','READY'].includes(t.status))add('لغو بسته (حفظ فایل‌ها)',()=>{const reason=prompt('علت لغو را بنویسید:');if(reason&&confirm('بسته بدون حذف فایل لغو شود؟'))return act('cancel',{reason,confirm:true})},'danger');
  if(t.status==='REVIEW')add('رد بسته',()=>{const reason=prompt('علت رد:');if(reason&&confirm('بسته رد شود؟'))return act('reject',{reason,confirm:true})},'danger');
  const events=$('events');events.replaceChildren();for(const e of t.events){const row=el('div',undefined,'item'),d=el('div');d.append(el('strong',EVENTS[e.action]||e.action),el('div',time(e.created_at),'muted'));row.append(d,el('small',e.details,'wrap muted'));events.append(row)}
 }
 async function act(action,extra={}){t=await api(tp(t.id)+'/'+action,'POST',{revision:t.revision,...extra});renderTransfer();await loadTransfers();notice(STATUS[t.status]+(t.status==='READY'?' — Deploy باید به‌صورت دستی انجام شود.':t.status==='ARCHIVED'?' — Deploy لازم نیست.':''))}
 $('upload-cancel').addEventListener('click',()=>{uploadStop=true;txt('upload-status','پس از پایان فایل در حال ارسال، آپلود متوقف می‌شود.')});
 async function uploadItems(items){
  uploadStop=false;show('progress');$('progress').max=items.length;$('progress').value=0;
  let completed=0;try{for(const item of items){if(uploadStop)break;if(item.size>1500000)throw Error('فایل بیش از حد مجاز: '+item.path);txt('upload-status','در حال ارسال '+item.path);const blob=await item.get();const r=await api(tp(t.id)+'/files?revision='+t.revision+'&path='+encodeURIComponent(item.path),'POST',blob,true);t.revision=r.revision;completed++;$('progress').value=completed;txt('upload-status',completed+' از '+items.length+' فایل ذخیره شد.')}}finally{const id=t.id;t=await api(tp(id));renderTransfer();await loadTransfers();txt('upload-status',completed+' فایل از '+items.length+' دریافت شد.');show('progress',false)}
 }
 on('upload',async()=>{const files=[...$('file-input').files];if(!files.length)throw Error('فایلی انتخاب نشده است.');const prefix=$('file-prefix').value.trim().replace(/\/$/,'');await uploadItems(files.map(f=>({path:(prefix?prefix+'/':'')+(f.webkitRelativePath||f.name),size:f.size,get:()=>f})));$('file-input').value='';notice('فایل‌های دریافتی در مخزن Cloudflare ذخیره شدند؛ Deploy لازم نیست.')});
 on('copy-docs',async()=>{if(!projects.length)await loadProjects();const id=prompt('شناسه پروژه مبدأ را وارد کنید:',t.kind==='archive'?t.project_id:'');if(!id)return;const [d,h]=await Promise.all([api(path(id)),api(path(id)+'/history')]);const files=[{path:'Project_History.md',text:h.history},{path:'Last_Work.md',text:d.last_work}];await uploadItems(files.map(f=>{const blob=new Blob([f.text],{type:'text/markdown'});return {path:f.path,size:blob.size,get:()=>blob}}));notice('دو سند از صندوق اصلی به پیش‌نویس کپی شدند.')});
 on('copy-source',async()=>{await loadTransfers();const sel=$('copy-package');sel.replaceChildren();for(const a of transfers.filter(x=>['ARCHIVED','DEPLOYED'].includes(x.status)&&x.id!==t.id)){const o=el('option',a.title+' • '+a.project_id);o.value=a.id;sel.append(o)}show('copy-area');if(!sel.options.length)throw Error('بسته آرشیوشده‌ای وجود ندارد.')});
 on('copy-files',async()=>{const id=$('copy-package').value;if(!id)throw Error('بسته مبدأ مشخص نیست.');const m=await api(tp(id)+'/manifest');await uploadItems(m.files.map(f=>({...f,get:async()=>new Blob([await verifiedFile(id,f)])})));notice('فایل‌های تأییدشده در بسته جدید کپی شدند.')});
 on('select-all',()=>{for(const a of $('file-list').querySelectorAll('input:not(:disabled)'))a.checked=true});
 const hash=async b=>[...new Uint8Array(await crypto.subtle.digest('SHA-256',b))].map(x=>x.toString(16).padStart(2,'0')).join('');
 async function verifiedFile(id,f){const r=await api(tp(id)+'/files/'+f.id,'GET',undefined,true),b=await r.arrayBuffer();if(b.byteLength!==f.size||await hash(b)!==f.sha256)throw Error('خطای اعتبارسنجی فایل '+f.path);return b}
 function saveBlob(blob,name){const u=URL.createObjectURL(blob),a=el('a');a.href=u;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(u),30000)}
 async function downloadFile(f){saveBlob(new Blob([await verifiedFile(t.id,f)]),f.path.split('/').pop())}
 async function preview(f){const b=await verifiedFile(t.id,f);let s;try{s=new TextDecoder('utf-8',{fatal:true}).decode(b);if(s.includes('\0'))throw Error()}catch{s='فایل باینری؛ برای مشاهده کامل، دریافت کنید.'}txt('preview-title',f.path);txt('file-preview',s.length>150000?s.slice(0,150000)+'\n… برای متن کامل فایل را دریافت کنید.':s);show('preview-area')}
 on('package-report',async()=>{const info=await api(tp(t.id));saveBlob(new Blob([JSON.stringify(info,null,2)],{type:'application/json'}),'MyCloudBox-'+t.id+'-complete-report.json')});
 on('report-edit',()=>{$('edit-title').value=t.title;$('edit-report').value=t.report;$('edit-tests').value=t.tests;show('edit-report-area')});
 on('edit-save',()=>act('edit-report',{title:$('edit-title').value,report:$('edit-report').value,tests:$('edit-tests').value}));
 on('manifest-download',async()=>{const m=await api(tp(t.id)+'/manifest');saveBlob(new Blob([JSON.stringify(m,null,2)],{type:'application/json'}),'MyCloudBox-'+t.id+'-report.json')});
 // Standards-compliant ZIP, STORE method; files never extracted or executed.
 function zip(files){
  const chunks=[],central=[];let offset=0,centralSize=0;const te=new TextEncoder();
  const crc=data=>{let c=-1;for(const b of data){c^=b;for(let i=0;i<8;i++)c=(c>>>1)^((c&1)?0xedb88320:0)}return(c^-1)>>>0};
  const header=n=>{const a=new Uint8Array(n),v=new DataView(a.buffer);return [a,(p,x)=>v.setUint16(p,x,true),(p,x)=>v.setUint32(p,x,true)]};
  for(const f of files){const name=te.encode(f.name),data=new Uint8Array(f.data),c=crc(data),[lh,l16,l32]=header(30);l32(0,0x04034b50);l16(4,20);l16(6,0x800);l16(12,33);l32(14,c);l32(18,data.length);l32(22,data.length);l16(26,name.length);
   const[ch,c16,c32]=header(46);c32(0,0x02014b50);c16(4,20);c16(6,20);c16(8,0x800);c16(14,33);c32(16,c);c32(20,data.length);c32(24,data.length);c16(28,name.length);c32(42,offset);chunks.push(lh,name,data);central.push(ch,name);offset+=lh.length+name.length+data.length;centralSize+=ch.length+name.length;
  }const[end,e16,e32]=header(22);e32(0,0x06054b50);e16(8,files.length);e16(10,files.length);e32(12,centralSize);e32(16,offset);return new Blob([...chunks,...central,end],{type:'application/zip'});
 }
 // File manager state: selections survive filters; downloads do not change D1.
 let fmItems=[],fmCursor=null,fmCriteria={},fmSelected=new Map(),fmLimits={page:50,selection:50,download_bytes:25000000};
 const FM_LABEL={history:'تاریخچه پروژه',last_work:'آخرین وضعیت',project_info:'اطلاعات پروژه',version:'نسخه پروژه (JSON)',upload:'فایل آپلودی',report:'گزارش کامل بسته'};
 function fmQuery(cursor=''){
  const q=new URLSearchParams({...fmCriteria,limit:'30'});if(cursor)q.set('cursor',cursor);
  return '/api/files?'+q.toString();
 }
 function fmCapture(){fmCriteria={q:$('fm-search').value.trim(),category:$('fm-category').value,project:$('fm-project').value.trim()}}
 async function fmLoad(reset=true){
  if(reset){fmCapture();fmItems=[];fmCursor=null;show('fm-preview-area',false);renderFM()}
  const r=await api(fmQuery(reset?'':fmCursor||''));fmLimits=r.limits;fmCursor=r.next_cursor;
  const byKey=new Map(fmItems.map(f=>[f.item_key,f]));for(const f of r.items){byKey.set(f.item_key,f);if(fmSelected.has(f.item_key))fmSelected.set(f.item_key,f)}
  fmItems=[...byKey.values()];
  show('fm-warning',r.warnings.length>0);txt('fm-warning',r.warnings.map(x=>x.startsWith('BOX_DB')?'هشدار: اتصال BOX_DB در دسترس نیست؛ فهرست اسناد ناقص است.':'هشدار: اتصال TRANSFER_DB در دسترس نیست؛ فهرست فایل‌ها و گزارش‌های انتقال ناقص است.').join('\n'));
  renderFM();
 }
 function fmCount(){
  const shown=new Set(fmItems.map(x=>x.item_key)),hidden=[...fmSelected.keys()].filter(k=>!shown.has(k)).length;
  txt('fm-count',fmSelected.size+' مورد انتخاب شده'+(hidden?' — '+hidden+' مورد خارج از فهرست فعلی':''));
  const all=[...fmSelected.values()],known=all.reduce((s,f)=>s+(f.size||0),0),unknown=all.filter(f=>f.size===null).length;
  txt('fm-known-size','حجم مشخص: '+size(known)+(unknown?' + '+unknown+' سند با حجم محاسبه‌شونده':''));
 }
 function renderFM(){
  const list=$('fm-list');list.replaceChildren();
  for(const f of fmItems){
   const row=el('div',undefined,'item file'),check=el('input'),meta=el('div',undefined,'filemeta'),actions=el('div',undefined,'row');
   check.type='checkbox';check.checked=fmSelected.has(f.item_key);check.setAttribute('aria-label','انتخاب '+f.filename+' — '+f.project_id);
   check.addEventListener('change',()=>{if(check.checked){if(fmSelected.size>=fmLimits.selection){check.checked=false;notice('حداکثر '+fmLimits.selection+' مورد را انتخاب کنید.',true);return}fmSelected.set(f.item_key,f)}else fmSelected.delete(f.item_key);fmCount()});
   meta.append(el('strong',f.filename),el('div',(FM_LABEL[f.kind]||f.kind)+' • '+f.project_id+' • '+(f.title||''),'muted'),el('div',time(f.updated_at)+' • '+(f.size===null?'حجم هنگام دریافت محاسبه می‌شود':size(f.size))+' • '+f.source,'muted'));
   if(f.status){meta.append(el('span',STATUS[f.status]||f.status,'chip '+(f.status==='READY'?'warn':'gray')));if(f.kind==='upload')meta.append(el('div',f.approved?'انتخاب‌شده در بسته انتقال':'در بسته تأیید نشده — فقط دریافت مدیریتی','muted'))}
   if(f.kind==='version')meta.append(el('div','نسخه '+f.revision,'muted'));
   if(f.sha256)meta.append(el('code','SHA-256: '+f.sha256));
   actions.append(btn('نمایش',()=>fmPreview(f)),btn('دانلود',()=>fmSingle(f),'primary'));
   row.append(check,meta,actions);list.append(row);
  }
  if(!fmItems.length)list.append(el('p','موردی در فهرست یافت نشد.','muted'));
  txt('fm-list-count',fmItems.length+' مورد نمایش داده شده'+(fmCursor?' — موارد بیشتری وجود دارد':''));
  show('fm-more',!!fmCursor);fmCount();
 }
 function fmChoose(items){
  const next=new Map(fmSelected);for(const f of items)next.set(f.item_key,f);
  if(next.size>fmLimits.selection)throw Error('بیش از '+fmLimits.selection+' مورد است. فیلتر را محدود کنید یا در چند گروه دانلود کنید.');
  fmSelected=next;renderFM();
 }
 on('files-tab',async()=>{tab('files');await fmLoad(true)});
 form('fm-search-form',()=>fmLoad(true));on('fm-refresh',()=>fmLoad(true));
 on('fm-reset',()=>{$('fm-search-form').reset();return fmLoad(true)});
 on('fm-more',()=>fmLoad(false));
 on('fm-select-shown',()=>fmChoose(fmItems));
 on('fm-select-all',async()=>{
  // Read all matching pages, up to the selection cap. Do not silently select a partial set.
  let list=[],cursor='';const seen=new Set();
  for(;;){const r=await api(fmQuery(cursor));for(const f of r.items){if(!seen.has(f.item_key)){seen.add(f.item_key);list.push(f)}}
   if(list.length>fmLimits.selection)throw Error('نتایج بیش از '+fmLimits.selection+' مورد است؛ فیلتر را محدود کنید یا چند گروه بسازید.');
   if(r.warnings.length)throw Error('یک مخزن در دسترس نیست، انتخاب کامل ممکن نیست. از انتخاب موارد نمایش‌داده‌شده استفاده کنید.');
   if(!r.next_cursor)break;if(r.next_cursor===cursor)throw Error('خطای صفحه‌بندی؛ فهرست را تازه‌سازی کنید.');cursor=r.next_cursor;
  }
  fmChoose(list);notice('همه '+list.length+' نتیجه مطابق فیلتر به انتخاب اضافه شد.');
 });
 on('fm-clear',()=>{fmSelected.clear();renderFM()});
 on('fm-preview-close',()=>show('fm-preview-area',false));
 async function fmBytes(f,remaining=fmLimits.download_bytes){
  // download_url is generated by our authenticated API; never attach token outside this origin.
  if(typeof f.download_url!=='string'||!f.download_url.startsWith('/api/files/download?'))throw Error('مسیر دریافت نامعتبر است.');
  const r=await api(f.download_url,'GET',undefined,true);
  const declared=r.headers.get('X-Content-Size'),expected=r.headers.get('X-Content-SHA256');
  if(declared===null||!/^[0-9]+$/.test(declared)||!expected||!/^[a-f0-9]{64}$/.test(expected)){if(r.body)await r.body.cancel();throw Error('اطلاعات اعتبارسنجی فایل معتبر نیست.')}
  const n=Number(declared);
  if(!Number.isSafeInteger(n)||n>remaining||n>fmLimits.download_bytes){if(r.body)await r.body.cancel();throw Error('مجموع حجم انتخاب از حد مجاز بیشتر است؛ فایل‌ها را در چند گروه دریافت کنید.')}
  const result=new Uint8Array(n);let offset=0;
  if(r.body){const reader=r.body.getReader();try{for(;;){const {done,value}=await reader.read();if(done)break;if(offset+value.length>n){await reader.cancel();throw Error('حجم دریافت‌شده با گزارش تطبیق ندارد.')}result.set(value,offset);offset+=value.length}}finally{reader.releaseLock()}}
  else if(n!==0)throw Error('محتوای فایل دریافت نشد.');
  if(offset!==n||(f.size!==null&&f.size!==n)||await hash(result)!==expected||(f.sha256&&f.sha256!==expected))throw Error('اعتبارسنجی SHA-256 یا حجم فایل ناموفق است: '+f.filename);
  return {data:result,sha256:expected,size:n};
 }
 async function fmSingle(f){
  const r=await fmBytes(f);saveBlob(new Blob([r.data]),f.zip_path.split('/').pop());notice('فایل دریافت شد و SHA-256 آن بررسی شد. Deploy لازم نیست.');
 }
 async function fmPreview(f){
  const r=await fmBytes(f);let s;
  try{s=new TextDecoder('utf-8',{fatal:true}).decode(r.data);if(s.includes('\0'))throw Error()}catch{s='این محتوا باینری است. برای دسترسی به فایل کامل، دانلود را انتخاب کنید.'}
  txt('fm-preview-title',f.filename);txt('fm-preview',s.length>150000?s.slice(0,150000)+'\n… برای محتوای کامل دانلود کنید.':s);show('fm-preview-area');$('fm-preview-area').scrollIntoView({block:'start',behavior:'smooth'});
 }
 function fmZipNames(files){
  // Reject ambiguous paths on common case-insensitive extraction targets.
  const seen=new Set();
  for(const f of files){const name=f.zip_path;
   if(typeof name!=='string'||!name.startsWith('projects/')||name.includes('\\')||name.split('/').some(x=>!x||x==='.'||x==='..')||/[\x00-\x1f\x7f]/.test(name))throw Error('مسیر ZIP ناامن است.');
   const folded=name.normalize('NFC').toLowerCase();
   if(seen.has(folded)||[...seen].some(x=>x.startsWith(folded+'/')||folded.startsWith(x+'/')))throw Error('دو مسیر دانلود با هم تداخل دارند؛ آنها را جداگانه دریافت کنید.');
   seen.add(folded);
  }
 }
 on('fm-group-download',async()=>{
  const selected=[...fmSelected.values()];if(!selected.length)throw Error('ابتدا فایل‌های مورد نظر را تیک بزنید.');
  if(selected.length>fmLimits.selection)throw Error('تعداد انتخاب بیش از حد مجاز است.');
  if(selected.reduce((n,f)=>n+(f.size||0),0)>fmLimits.download_bytes)throw Error('حجم انتخاب از حد مجاز بیشتر است؛ چند گروه دانلود کنید.');
  fmZipNames(selected);
  const files=[],report=[];let total=0;show('fm-progress');$('fm-progress').max=selected.length;$('fm-progress').value=0;
  try{
   for(const f of selected){
    txt('fm-progress-text','دریافت '+(files.length+1)+' از '+selected.length+': '+f.filename);
    const r=await fmBytes(f,fmLimits.download_bytes-total);total+=r.size;
    files.push({name:f.zip_path,data:r.data});report.push({path:f.zip_path,project_id:f.project_id,source:f.source,kind:f.kind,transfer_id:f.transfer_id,version_row:f.row_id,revision:f.revision,status:f.status,approved:f.approved,size:r.size,sha256:r.sha256});
    $('fm-progress').value=files.length;
   }
   files.push({name:'__mycloudbox/download-manifest.json',data:new TextEncoder().encode(JSON.stringify({format:'MyCloudBox-download-v1',created_at:new Date().toISOString(),file_count:report.length,total_bytes:total,files:report},null,2))});
   saveBlob(zip(files),'MyCloudBox-files-'+new Date().toISOString().slice(0,10)+'.zip');
   txt('fm-progress-text',report.length+' مورد کامل و اعتبارسنجی شد.');notice('ZIP گروهی و گزارش محتویات آماده شد. صندوق تغییری نکرد؛ Deploy لازم نیست.');
  }catch(e){txt('fm-progress-text','دانلود گروهی متوقف شد. ZIP ناقص ساخته نشد؛ انتخاب‌ها حفظ شدند.');throw e}
  finally{show('fm-progress',false)}
 });

 on('zip-download',async()=>{const id=t.id,m=await api(tp(id)+'/manifest'),files=[];for(const f of m.files){notice('بررسی و آماده‌سازی '+f.path);files.push({name:f.path,data:await verifiedFile(id,f)})}files.push({name:'__mycloudbox/report.json',data:new TextEncoder().encode(JSON.stringify(m,null,2))});saveBlob(zip(files),'MyCloudBox-'+id+'.zip');notice('ZIP و گزارش فایل‌های تأییدشده آماده شد.')});
}
