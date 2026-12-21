import {test} from 'node:test';
import assert from 'node:assert/strict';
import {DatabaseSync} from 'node:sqlite';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
import vm from 'node:vm';
import worker from './index.js';

// Test adapter for D1 binding on real SQLite. It is not Cloudflare D1/workerd.
class LocalD1 {
 constructor(schema){this.db=new DatabaseSync(':memory:');this.db.exec('PRAGMA foreign_keys=ON;');this.db.exec(readFileSync(new URL(schema,import.meta.url),'utf8'));}
 prepare(query){
  const self=this;
  return {bind(...values){
   const params=values.map(x=>x instanceof ArrayBuffer?new Uint8Array(x):x);
   const stmt=()=>self.db.prepare(query);
   const execute=()=>{const r=stmt().run(...params);return {success:true,meta:{changes:Number(r.changes)}}};
   return {query,async first(){return stmt().get(...params)??null},async all(){return {results:stmt().all(...params)}},async run(){return execute()},execute};
  }};
 }
 async batch(statements){
  this.db.exec('BEGIN IMMEDIATE');
  try{const r=statements.map(x=>x.execute());this.db.exec('COMMIT');return r}
  catch(e){this.db.exec('ROLLBACK');throw e}
 }
}
function setup(){
 const env={BOX_ACCESS_TOKEN:'test-only-not-a-real-secret',BOX_DB:new LocalD1('./schema.sql'),TRANSFER_DB:new LocalD1('./transfer-schema.sql')};
 const call=async(path,method='GET',data,auth=true,extra={})=>{
  const headers=new Headers(extra);
  if(auth)headers.set('Authorization','Bearer '+env.BOX_ACCESS_TOKEN);
  let body;
  if(data!==undefined){if(data instanceof Uint8Array){body=data;headers.set('Content-Type','application/octet-stream')}else{body=JSON.stringify(data);headers.set('Content-Type','application/json')}}
  const r=await worker.fetch(new Request('https://box.example'+path,{method,headers,body}),env);
  const type=r.headers.get('content-type')||'';
  return {status:r.status,headers:r.headers,data:type.includes('application/json')?await r.json():type.includes('application/octet')?new Uint8Array(await r.arrayBuffer()):await r.text()};
 };
 const createProject=()=>call('/api/projects','POST',{id:'demo',name:'نمونه',last_work:'آغاز'});
 const createTransfer=(kind='archive',extra={})=>call('/api/transfers','POST',{kind,project_id:'demo',title:'بسته نمونه',source:'device',report:'گزارش',tests:'تست محلی',base_build:'mycloudbox-1.3.2',proposed_build:'mycloudbox-1.3.3',...extra});
 const upload=(t,path,data)=>call('/api/transfers/'+t.id+'/files?revision='+t.revision+'&path='+encodeURIComponent(path),'POST',data);
 const action=(t,a,extra={})=>call('/api/transfers/'+t.id+'/'+a,'POST',{revision:t.revision,...extra});
 const detail=t=>call('/api/transfers/'+t.id);
 const bytes=s=>new TextEncoder().encode(s);
 return {env,call,createProject,createTransfer,upload,action,detail,bytes};
}
const ok=r=>{assert.ok(r.status>=200&&r.status<300,JSON.stringify(r.data));return r.data};
test('auth, unsafe origin, no secret in HTML, valid embedded client JS, missing binding fails closed',async()=>{
 const {env,call}=setup();
 assert.equal((await call('/api/projects','GET',undefined,false)).status,401);
 assert.equal((await call('/api/transfers','GET',undefined,false)).status,401);
 assert.equal((await call('/api/status','GET',undefined,true,{Origin:'https://other.invalid'})).status,403);
 const r=await call('/admin','GET',undefined,false);assert.equal(r.status,200);assert.ok(!r.data.includes(env.BOX_ACCESS_TOKEN));
 assert.match(r.headers.get('Content-Security-Policy'),/nonce-/);
 const script=r.data.match(/<script nonce="[^"]+">([\s\S]+)<\/script>/)[1];new vm.Script(script);
 delete env.BOX_ACCESS_TOKEN;
 const bad=await worker.fetch(new Request('https://box.example/api/projects',{headers:{Authorization:'Bearer undefined'}}),env);assert.equal(bad.status,401);
 env.BOX_ACCESS_TOKEN='test-only-not-a-real-secret';delete env.TRANSFER_DB;assert.equal((await call('/api/transfers')).status,503);
});
test('schema exact columns, rerun non-destructive, legacy content, two public documents',async()=>{
 const {env,createProject,call}=setup();
 ok(await createProject());
 env.BOX_DB.db.exec(readFileSync(new URL('./schema.sql',import.meta.url),'utf8'));
 assert.deepEqual(env.BOX_DB.db.prepare('PRAGMA table_info(projects)').all().map(r=>r.name),['id','name','description','current_version','last_updated','created_at']);
 assert.deepEqual(env.BOX_DB.db.prepare('PRAGMA table_info(project_versions)').all().map(r=>r.name),['id','project_id','version','content','created_at']);
 assert.deepEqual(env.BOX_DB.db.prepare('PRAGMA table_info(project_requests)').all().map(r=>r.name),['project_id','request_id','request_hash','response_json','created_at']);
 assert.equal((await call('/public/projects/demo/last_work','GET',undefined,false)).data,'آغاز');
 assert.equal((await call('/public/projects/demo/last-work','GET',undefined,false)).data,'آغاز');
 assert.equal((await call('/public/projects/demo/last_work','POST',{},false)).status,405);
 env.BOX_DB.db.exec("INSERT INTO projects(id,name) VALUES('legacy','Legacy'); INSERT INTO project_versions(project_id,version,content) VALUES('legacy',1,'old raw markdown')");
 assert.equal((await call('/public/projects/legacy/Last_Work.md','GET',undefined,false)).data,'old raw markdown');
 assert.equal((await call('/api/projects/legacy')).data.last_work,'old raw markdown');
});
test('v1.3.2 migration is additive, repeatable, and preserves existing project history',async()=>{
 const {createProject,call,env}=setup();ok(await createProject());
 ok(await call('/api/projects/demo/update','POST',{expected_version:1,last_work:'preserve this history'}));
 const before=env.BOX_DB.db.prepare("SELECT id,version,content,created_at FROM project_versions WHERE project_id='demo' ORDER BY version").all();
 const migration=readFileSync(new URL('./migration-v1.3.2.sql',import.meta.url),'utf8');
 env.BOX_DB.db.exec(migration);env.BOX_DB.db.exec(migration);
 const after=env.BOX_DB.db.prepare("SELECT id,version,content,created_at FROM project_versions WHERE project_id='demo' ORDER BY version").all();
 assert.deepEqual(after,before);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_requests').get().n,0);
 assert.equal((await call('/public/projects/demo/last_work','GET',undefined,false)).data,'preserve this history');
});
test('public Last Work and History are character-exact; restore preserves source text and prior history',async()=>{
 const {call,env}=setup();
 const v1=`آغاز\nخط دوم — با فاصله  و نشانه‌ها: %/؟\n`;
 ok(await call('/api/projects','POST',{id:'demo',name:'نمونه',last_work:v1}));
 const v2=`مرحله دوم\n\nمتن دقیق فارسی و English 123\nپایان`;
 ok(await call('/api/projects/demo/update','POST',{expected_version:1,last_work:v2,history_note:'یادداشت نسخه دوم'}));
 const publicLast=(await call('/public/projects/demo/last_work','GET',undefined,false)).data;
 const publicHistory=(await call('/public/projects/demo/history','GET',undefined,false)).data;
 assert.equal(publicLast,v2);
 assert.ok(publicHistory.includes('### Last Work\n\n'+v1));
 assert.ok(publicHistory.endsWith('### Last Work\n\n'+v2));
 assert.equal((await call('/api/projects/demo')).data.last_work,v2);
 const restored=ok(await call('/api/projects/demo/restore','POST',{expected_version:2,version:1}));
 assert.equal(restored.new_version,3);
 assert.equal((await call('/public/projects/demo/last_work','GET',undefined,false)).data,v1);
 const after=(await call('/public/projects/demo/history','GET',undefined,false)).data;
 assert.ok(after.includes('### Last Work\n\n'+v1));
 assert.ok(after.includes('### Last Work\n\n'+v2));
 assert.ok(after.endsWith('### Last Work\n\n'+v1));
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions WHERE project_id=\'demo\'').get().n,3);
});
test('request_id makes update and restore retries idempotent and rejects key reuse',async()=>{
 const {createProject,call,env}=setup();ok(await createProject());
 const payload={expected_version:1,last_work:'یک ذخیره یکتا',history_note:'ثبت آزمایشی',request_id:'retry-save-0001'};
 const first=await call('/api/projects/demo/update','POST',payload);assert.equal(first.status,200);assert.deepEqual(first.data,{success:true,new_version:2});
 // A retry after the response was lost replays the original receipt despite the stale expected_version.
 const retry=await call('/api/projects/demo/update','POST',payload);assert.equal(retry.status,200);assert.deepEqual(retry.data,first.data);
 const changed=await call('/api/projects/demo/update','POST',{...payload,last_work:'متن متفاوت'});assert.equal(changed.status,409);assert.equal(changed.data.error,'IDEMPOTENCY_KEY_REUSED');
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions').get().n,2);
 const restore={expected_version:2,version:1,request_id:'retry-restore-0001'};
 const r1=await call('/api/projects/demo/restore','POST',restore),r2=await call('/api/projects/demo/restore','POST',restore);
 assert.equal(r1.status,200);assert.deepEqual(r2.data,r1.data);assert.equal(r1.data.new_version,3);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions').get().n,3);
});
test('simultaneous identical request_id submissions create one version and replay one receipt',async()=>{
 const {createProject,call,env}=setup();ok(await createProject());
 const body={expected_version:1,last_work:'only once',request_id:'parallel-request-0001'};
 const results=await Promise.all([call('/api/projects/demo/update','POST',body),call('/api/projects/demo/update','POST',body)]);
 assert.deepEqual(results.map(x=>x.status),[200,200]);assert.deepEqual(results[0].data,results[1].data);
 assert.equal(results[0].data.new_version,2);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions').get().n,2);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_requests').get().n,1);
});
test('idempotency receipt failure rolls back both version insert and current-version update',async()=>{
 const {createProject,call,env}=setup();ok(await createProject());
 env.BOX_DB.db.exec("CREATE TRIGGER reject_request_receipt BEFORE INSERT ON project_requests BEGIN SELECT RAISE(ABORT,'receipt rejected'); END;");
 const result=await call('/api/projects/demo/update','POST',{expected_version:1,last_work:'must rollback',request_id:'rollback-request-0001'});
 assert.equal(result.status,500);
 assert.equal(env.BOX_DB.db.prepare("SELECT current_version FROM projects WHERE id='demo'").get().current_version,1);
 assert.equal(env.BOX_DB.db.prepare("SELECT COUNT(*) AS n FROM project_versions WHERE project_id='demo'").get().n,1);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_requests').get().n,0);
});
test('concurrent main saves: one wins, one 409, restore never erases history',async()=>{
 const {createProject,call,env}=setup();ok(await createProject());
 const results=await Promise.all([call('/api/projects/demo/update','POST',{expected_version:1,content:'A',history_note:'note A'}),call('/api/projects/demo/update','POST',{expected_version:1,content:'B',history_note:'note B'})]);
 assert.deepEqual(results.map(x=>x.status).sort(),[200,409]);const conflict=results.find(r=>r.status===409).data;assert.equal(conflict.current_version,2);assert.ok(['A','B'].includes(conflict.server_content));
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions').get().n,2);
 const same=ok(await call('/api/projects/demo/update','POST',{expected_version:2,content:conflict.server_content}));assert.equal(same.unchanged,true);
 const restored=ok(await call('/api/projects/demo/restore','POST',{expected_version:2,version:1}));assert.equal(restored.new_version,3);
 const hist=(await call('/public/projects/demo/history','GET',undefined,false)).data;
 assert.ok(hist.includes('Version 2'));assert.ok(hist.includes(conflict.server_content));assert.ok(hist.endsWith('آغاز'));
 assert.equal((await call('/api/projects/demo/restore','POST',{expected_version:1,version:1})).status,409);
});
test('upload binary, duplicate, traversal, limits, stale revision, seal, partial archive and public isolation',async()=>{
 const {createProject,createTransfer,upload,detail,action,call,bytes,env}=setup();ok(await createProject());
 let t=ok(await createTransfer());
 const binary=new Uint8Array([0,1,2,255,42]);
 let u=ok(await upload(t,'files/archive.zip',binary));const file=u.file;t=ok(await detail(t));
 assert.equal(file.sha256,createHash('sha256').update(binary).digest('hex'));
 assert.deepEqual((await call('/api/transfers/'+t.id+'/files/'+file.id)).data,binary);
 assert.equal((await call('/api/transfers/'+t.id+'/files/'+file.id,'GET',undefined,false)).status,401);
 assert.equal((await upload(t,'../index.js',bytes('x'))).status,400);
 assert.equal((await upload(t,'a\\b',bytes('x'))).status,400);
 assert.equal((await upload(t,'.env',bytes('x'))).status,400);
 assert.equal((await upload(t,'big.bin',new Uint8Array(1500001))).status,413);
 assert.equal(ok(await upload(t,'files/archive.zip',binary)).unchanged,true);
 assert.equal((await upload(t,'files/archive.zip',bytes('different'))).status,409);
 const results=await Promise.all([upload(t,'a.txt',bytes('a')),upload(t,'b.txt',bytes('b'))]);
 assert.deepEqual(results.map(x=>x.status).sort(),[201,409]);t=ok(await detail(t));assert.equal(t.files.length,2);
 assert.equal((await action(t,'approve',{file_ids:[file.id],confirm:true})).status,409);
 t=ok(await action(t,'submit'));assert.equal(t.status,'REVIEW');assert.equal((await upload(t,'new.txt',bytes('x'))).status,409);
 assert.equal((await action(t,'approve',{file_ids:[file.id]})).status,400);
 t=ok(await action(t,'approve',{file_ids:[file.id],confirm:true}));assert.equal(t.status,'APPROVED');
 const m=ok(await call('/api/transfers/'+t.id+'/manifest'));assert.equal(m.files.length,1);assert.equal(m.files[0].sha256,file.sha256);
 assert.equal((await action(t,'transfer',{confirm:true,manifest_hash:'wrong'})).status,409);
 t=ok(await action(t,'transfer',{confirm:true,manifest_hash:t.manifest_hash}));assert.equal(t.status,'ARCHIVED');assert.equal(t.files.length,2);assert.equal(t.events.filter(e=>e.action==='TRANSFER').length,1);
 assert.equal(env.BOX_DB.db.prepare('SELECT COUNT(*) AS n FROM project_versions').get().n,1);
 assert.equal((await call('/public/projects/demo/files/'+file.id,'GET',undefined,false)).status,404);
});
test('worker release requires full package, one ready lock, manual confirmation needs matching build; cancellation preserves files',async()=>{
 const {createTransfer,upload,detail,action,call,bytes}=setup();
 assert.equal((await createTransfer('worker',{base_build:'old'})).status,409);
 async function prepare(){
  let t=ok(await createTransfer('worker'));
  ok(await upload(t,'index.js',bytes("const BUILD_ID='mycloudbox-1.3.2';")));t=ok(await detail(t));
  ok(await upload(t,'schema.sql',bytes('SELECT 1;')));t=ok(await detail(t));t=ok(await action(t,'submit'));
  assert.equal((await action(t,'approve',{confirm:true,file_ids:[t.files[0].id]})).status,400);
  t=ok(await action(t,'approve',{confirm:true,file_ids:t.files.map(f=>f.id)}));return t;
 }
 let a=await prepare(), b=await prepare();
 a=ok(await action(a,'transfer',{confirm:true,manifest_hash:a.manifest_hash}));assert.equal(a.status,'READY');
 assert.equal((await action(b,'transfer',{confirm:true,manifest_hash:b.manifest_hash})).status,409);
 b=ok(await detail(b));assert.equal(b.status,'APPROVED');assert.equal(b.events.filter(e=>e.action==='TRANSFER').length,0);
 assert.equal((await action(a,'deploy-confirm',{confirm:true,manifest_hash:a.manifest_hash})).status,409);
 a=ok(await action(a,'cancel',{confirm:true,reason:'آزمایش'}));assert.equal(a.status,'CANCELLED');assert.equal(a.files.length,2);
 b=ok(await action(b,'transfer',{confirm:true,manifest_hash:b.manifest_hash}));assert.equal(b.status,'READY');
 assert.equal((await call('/api/status')).data.automatic_deploy,false);
});
test('approval cannot race into duplicate audit or state change',async()=>{
 const {createProject,createTransfer,upload,detail,action,bytes}=setup();ok(await createProject());
 let t=ok(await createTransfer());ok(await upload(t,'x.txt',bytes('x')));t=ok(await detail(t));t=ok(await action(t,'submit'));
 const r=await Promise.all([action(t,'approve',{confirm:true,file_ids:[t.files[0].id]}),action(t,'reject',{confirm:true,reason:'test'})]);
 assert.deepEqual(r.map(x=>x.status).sort(),[200,409]);t=ok(await detail(t));assert.equal(t.events.filter(e=>['APPROVE','REJECT'].includes(e.action)).length,1);
});
test('D1 limits: max 12 files, 12 MB package; operation rollback on write failure',async()=>{
 const {createProject,createTransfer,upload,detail,env}=setup();ok(await createProject());let t=ok(await createTransfer());
 for(let i=0;i<12;i++){ok(await upload(t,i+'.txt',new Uint8Array([i])));t=ok(await detail(t))}
 assert.equal((await upload(t,'13.txt',new Uint8Array([2]))).status,409);
 t=ok(await createTransfer());for(let i=0;i<8;i++){ok(await upload(t,i+'.bin',new Uint8Array(1500000)));t=ok(await detail(t))}
 assert.equal((await upload(t,'overflow.bin',new Uint8Array([1]))).status,409);
 const before=t.files.length;assert.equal((await detail(t)).data.files.length,before);
 env.TRANSFER_DB.db.exec("CREATE TRIGGER test_rollback BEFORE INSERT ON transfer_events BEGIN SELECT RAISE(ABORT,'test'); END;");
 t=ok(await detail(t));const r=await upload(t,'empty.bin',new Uint8Array());assert.equal(r.status,500);
 assert.equal((await detail(t)).data.files.length,before);
});
test('manual deployment confirmation observes new code build; stale approved package blocked',async()=>{
 const {env,createTransfer,upload,detail,action,bytes}=setup();
 async function prepare(proposed_build){
  let t=ok(await createTransfer('worker',{proposed_build}));
  ok(await upload(t,'index.js',bytes('example code for '+proposed_build)));t=ok(await detail(t));t=ok(await action(t,'submit'));return ok(await action(t,'approve',{confirm:true,file_ids:t.files.map(f=>f.id)}));
 }
 let a=await prepare('mycloudbox-1.3.3'),b=await prepare('mycloudbox-1.3.4');
 a=ok(await action(a,'transfer',{confirm:true,manifest_hash:a.manifest_hash}));
 // Simulate the owner deploying a new Worker module while retaining both D1 bindings.
 const newSource=readFileSync(new URL('./index.js',import.meta.url),'utf8').replace("const BUILD_ID = 'mycloudbox-1.3.2'","const BUILD_ID = 'mycloudbox-1.3.3'");
 const {default:newWorker}=await import('data:text/javascript;base64,'+Buffer.from(newSource).toString('base64'));
 async function next(t,action){
  const res=await newWorker.fetch(new Request('https://box.example/api/transfers/'+t.id+'/'+action,{method:'POST',headers:{Authorization:'Bearer '+env.BOX_ACCESS_TOKEN,'Content-Type':'application/json'},body:JSON.stringify({revision:t.revision,confirm:true,manifest_hash:t.manifest_hash})}),env);return {status:res.status,data:await res.json()};
 }
 assert.equal((await next(b,'transfer')).status,409);
 const done=ok(await next(a,'deploy-confirm'));assert.equal(done.status,'DEPLOYED');assert.equal(done.events.at(-1).action,'OWNER_CONFIRMED');
 assert.equal((await next(a,'deploy-confirm')).status,409);
});
test('ZIP generated by admin contains exact stored bytes and UTF-8 filenames',async()=>{
 const source=readFileSync(new URL('./index.js',import.meta.url),'utf8');
 const start=source.indexOf(' function zip(files){'),end=source.indexOf(" // File manager state",start);
 const zip=vm.runInNewContext('('+source.slice(start,end).trim()+')',{TextEncoder,Uint8Array,DataView,Blob});
 const content=new Uint8Array([0,255,42,10]);
 const b=new Uint8Array(await zip([{name:'فایل.bin',data:content}]).arrayBuffer());
 const v=new DataView(b.buffer),n=v.getUint16(26,true);
 assert.equal(v.getUint32(0,true),0x04034b50);
 assert.equal(new TextDecoder().decode(b.slice(30,30+n)),'فایل.bin');
 assert.deepEqual(b.slice(30+n,30+n+content.length),content);
 assert.equal(v.getUint32(b.length-22,true),0x06054b50);
 assert.equal(v.getUint16(b.length-12,true),1);
});
test('draft report revision is auditable and becomes immutable after submission',async()=>{
 const {createProject,createTransfer,action,upload,detail,bytes}=setup();ok(await createProject());let t=ok(await createTransfer());
 const old=t; t=ok(await action(t,'edit-report',{title:'updated',report:'new report',tests:'not run'}));
 assert.equal(t.report,'new report');assert.equal(t.events.at(-1).action,'EDIT_REPORT');assert.equal(JSON.parse(t.events.at(-1).details).previous.report,'گزارش');
 assert.equal((await action(old,'edit-report',{title:'stale',report:'bad',tests:'bad'})).status,409);
 ok(await upload(t,'f.txt',bytes('x')));t=ok(await detail(t));t=ok(await action(t,'submit'));
 assert.equal((await action(t,'edit-report',{title:'late',report:'bad',tests:'bad'})).status,409);
});
test('file manager lists both D1 bindings, paginates without duplicates, searches and filters, downloads exact content privately',async()=>{
 const {env,call,createProject,createTransfer,upload,detail,action,bytes}=setup();
 ok(await createProject());
 ok(await call('/api/projects/demo/update','POST',{expected_version:1,last_work:'مرحله دوم',history_note:'تغییر مهم'}));
 ok(await call('/api/projects','POST',{id:'demo2',name:'دوم',last_work:'another project'}));
 let t=ok(await createTransfer()),f=ok(await upload(t,'src/فایل.txt',bytes('اصل فایل'))).file;
 t=ok(await detail(t));t=ok(await upload(t,'src/binary.zip',new Uint8Array([0,255,42]))).file;
 // Restore t to package detail after the second upload.
 const packages=ok(await call('/api/transfers'));t=ok(await detail(packages[0]));
 t=ok(await action(t,'submit'));t=ok(await action(t,'approve',{file_ids:[f.id],confirm:true}));t=ok(await action(t,'transfer',{confirm:true,manifest_hash:t.manifest_hash}));
 const rejected=ok(await createTransfer('archive',{title:'لغو آزمایشی'}));
 ok(await upload(rejected,'lost.js',bytes('retained')));
 const rd=ok(await detail(rejected));ok(await action(rd,'cancel',{confirm:true,reason:'keep file'}));
 assert.equal((await call('/api/files','GET',undefined,false)).status,401);
 let cursor='',items=[];
 do {const page=ok(await call('/api/files?limit=2'+(cursor?'&cursor='+encodeURIComponent(cursor):'')));items.push(...page.items);cursor=page.next_cursor;assert.deepEqual(page.warnings,[])}while(cursor);
 assert.equal(items.length,14);assert.equal(new Set(items.map(x=>x.item_key)).size,items.length);
 const docs=items.filter(x=>x.category==='documents');assert.equal(docs.length,6);
 const versions=items.filter(x=>x.category==='versions');assert.equal(versions.length,3);
 const uploads=items.filter(x=>x.kind==='upload');assert.equal(uploads.length,3);
 assert.equal(uploads.filter(x=>x.approved).length,1);assert.equal(uploads.find(x=>x.filename==='lost.js').status,'CANCELLED');
 assert.equal(items.filter(x=>x.kind==='report').length,2);
 const filtered=ok(await call('/api/files?project=demo&category=uploads&q='+encodeURIComponent('فایل')));assert.equal(filtered.items.length,1);assert.equal(filtered.items[0].file_id,f.id);
 assert.equal((await call('/api/files?limit=51')).status,400);
 assert.equal((await call('/api/files?category=bad')).status,400);
 assert.equal((await call('/api/files?cursor=bad')).status,400);
 assert.equal((await call('/api/files','POST',{})).status,405);
 const selected=items.find(x=>x.file_id===f.id),dl=await call(selected.download_url);
 assert.deepEqual(ok(dl),bytes('اصل فایل'));assert.equal(dl.headers.get('X-Content-SHA256'),f.sha256);
 assert.equal(dl.headers.get('X-Content-Size'),String(f.size));assert.match(dl.headers.get('Content-Disposition'),/^attachment;/);
 assert.equal((await call(selected.download_url,'GET',undefined,false)).status,401);
 assert.equal((await call(selected.download_url.replace('project=demo','project=demo2'))).status,404);
 const history=items.find(x=>x.kind==='history'&&x.project_id==='demo'),h=await call(history.download_url);
 assert.equal(new TextDecoder().decode(ok(h)),(await call('/public/projects/demo/history','GET',undefined,false)).data);
 const last=items.find(x=>x.kind==='last_work'&&x.project_id==='demo');assert.equal(new TextDecoder().decode(ok(await call(last.download_url))),'مرحله دوم');
 const v=versions.find(x=>x.project_id==='demo'&&x.revision===2),snapshot=JSON.parse(new TextDecoder().decode(ok(await call(v.download_url))));
 assert.equal(snapshot.last_work,'مرحله دوم');assert.equal(snapshot.history_note,'تغییر مهم');assert.match(snapshot.raw_content,/MYCLOUDBOX_DOC_V1/);
 const meta=items.find(x=>x.kind==='project_info'&&x.project_id==='demo');assert.equal(JSON.parse(new TextDecoder().decode(ok(await call(meta.download_url)))).current_version,2);
 const report=items.find(x=>x.kind==='report'&&x.transfer_id===packages[0].id);assert.equal(JSON.parse(new TextDecoder().decode(ok(await call(report.download_url)))).status,'ARCHIVED');
 // No download modified project/transfer version.
 assert.equal(env.BOX_DB.db.prepare("SELECT current_version FROM projects WHERE id='demo'").get().current_version,2);
 assert.equal((await detail(packages[0])).data.revision,report.revision);
});
test('file manager detects stale snapshots and corrupt stored bytes; missing transfer binding is explicit',async()=>{
 const {env,call,createProject,createTransfer,upload,detail,bytes}=setup();ok(await createProject());
 let t=ok(await createTransfer());const f=ok(await upload(t,'file.txt',bytes('good'))).file;
 const list=ok(await call('/api/files')).items,doc=list.find(x=>x.kind==='last_work'),rep=list.find(x=>x.kind==='report'),up=list.find(x=>x.kind==='upload');
 ok(await call('/api/projects/demo/update','POST',{expected_version:1,last_work:'changed'}));assert.equal((await call(doc.download_url)).status,409);
 t=ok(await detail(t));ok(await upload(t,'second.txt',bytes('new')));assert.equal((await call(rep.download_url)).status,409);
 env.TRANSFER_DB.db.prepare('UPDATE transfer_files SET data=? WHERE id=?').run(bytes('evil'),f.id);assert.equal((await call(up.download_url)).status,409);
 delete env.TRANSFER_DB;const incomplete=ok(await call('/api/files'));assert.equal(incomplete.warnings.length,1);assert.ok(incomplete.items.every(x=>x.source==='BOX_DB'));
});
test('file manager bounded history across pages keeps exact ordering and rejects oversized export',async()=>{
 const {env,createProject,call}=setup();ok(await createProject());
 for(let i=1;i<=21;i++)ok(await call('/api/projects/demo/update','POST',{expected_version:i,last_work:'work '+i,history_note:'note '+i}));
 const list=ok(await call('/api/files?category=documents'));const h=list.items.find(x=>x.kind==='history');
 const result=await call(h.download_url);assert.equal(new TextDecoder().decode(ok(result)),(await call('/public/projects/demo/history')).data);
 const st=env.BOX_DB.db.prepare('INSERT INTO project_versions(project_id,version,content) VALUES(?,?,?)');
 for(let i=23;i<=402;i++)st.run('demo',i,'old');
 env.BOX_DB.db.prepare("UPDATE projects SET current_version=402 WHERE id='demo'").run();
 const next=ok(await call('/api/files?category=documents')).items.find(x=>x.kind==='history');
 assert.equal((await call(next.download_url)).status,413);
});
test('file manager group-download client creates a complete ZIP with manifest and refuses partial output on hash/stale failures',async()=>{
 const {env,call,createProject,createTransfer,upload,bytes}=setup();ok(await createProject());
 const t=ok(await createTransfer());ok(await upload(t,'nested/blob.bin',new Uint8Array([0,2,255,42])));
 const list=ok(await call('/api/files')).items,chosen=list.filter(x=>['last_work','upload','report'].includes(x.kind));
 const source=readFileSync(new URL('./index.js',import.meta.url),'utf8');
 const start=source.indexOf(' function zip(files){'),boundary=source.indexOf(' // File manager state',start),end=source.indexOf(" on('zip-download'",boundary);
 const zip=vm.runInNewContext('('+source.slice(start,boundary).trim()+')',{TextEncoder,Uint8Array,DataView,Blob});
 const callbacks=new Map(),output=[],nodes=new Map(),notices=[];
 const dollar=id=>{if(!nodes.has(id))nodes.set(id,{});return nodes.get(id)};
 const ctx={URLSearchParams,Map,Set,Uint8Array,TextEncoder,TextDecoder,Blob,Date,JSON,Number,console,
  $:dollar,show:()=>{},txt:(id,value)=>dollar(id).textContent=value,notice:v=>notices.push(v),size:n=>String(n),
  on:(id,fn)=>callbacks.set(id,fn),form:()=>{},zip,saveBlob:(b,n)=>output.push({b,n}),
  hash:async b=>createHash('sha256').update(b).digest('hex'),
  api:async path=>{const r=await worker.fetch(new Request('https://box.example'+path,{headers:{Authorization:'Bearer '+env.BOX_ACCESS_TOKEN}}),env);if(!r.ok)throw Error((await r.json()).error);return r}
 };
 vm.runInNewContext(source.slice(boundary,end)+'\nglobalThis.hooks={set:items=>fmSelected=new Map(items.map(f=>[f.item_key,f])),fmZipNames};',ctx);
 ctx.hooks.set(chosen);
 await callbacks.get('fm-group-download')();assert.equal(output.length,1);
 const result=new Uint8Array(await output[0].b.arrayBuffer()),view=new DataView(result.buffer),files=new Map();let off=0;
 while(view.getUint32(off,true)===0x04034b50){const n=view.getUint16(off+26,true),extra=view.getUint16(off+28,true),length=view.getUint32(off+18,true),name=new TextDecoder().decode(result.slice(off+30,off+30+n)),from=off+30+n+extra;files.set(name,result.slice(from,from+length));off=from+length}
 assert.equal(files.size,chosen.length+1);
 const manifest=JSON.parse(new TextDecoder().decode(files.get('__mycloudbox/download-manifest.json')));
 assert.equal(manifest.file_count,chosen.length);assert.equal(manifest.files.length,chosen.length);
 for(const f of manifest.files)assert.equal(createHash('sha256').update(files.get(f.path)).digest('hex'),f.sha256);
 assert.deepEqual(files.get(chosen.find(x=>x.kind==='upload').zip_path),new Uint8Array([0,2,255,42]));
 assert.equal(new TextDecoder().decode(files.get(chosen.find(x=>x.kind==='last_work').zip_path)),'آغاز');
 assert.throws(()=>ctx.hooks.fmZipNames([{zip_path:'projects/x/../evil'}]),/ZIP/);
 assert.throws(()=>ctx.hooks.fmZipNames([{zip_path:'projects/x/A.txt'},{zip_path:'projects/x/a.txt'}]),/تداخل/);
 ok(await call('/api/projects/demo/update','POST',{expected_version:1,last_work:'new'}));
 await assert.rejects(callbacks.get('fm-group-download')(),/changed/);
 assert.equal(output.length,1);assert.match(dollar('fm-progress-text').textContent,/ZIP ناقص ساخته نشد/);
});
