import test from "node:test";
import assert from "node:assert/strict";
import { DatabaseSync } from "node:sqlite";
import { readFileSync } from "node:fs";
import vm from "node:vm";
import worker from "./index.js";

// Local D1 interface adapter. Exercises the real SQL against SQLite.
const sqlite = new DatabaseSync(":memory:");
sqlite.exec(readFileSync(new URL("./schema.sql",import.meta.url),"utf8"));
const db = {
  prepare(sql) {
    const statement=sqlite.prepare(sql);
    let params=[];
    const bound={
      bind(...values){params=values;return bound;},
      async first(){return statement.get(...params)??null;},
      async all(){return {results:statement.all(...params)};},
      async run(){return {meta:{changes:Number(statement.run(...params).changes)}};}
    };
    return bound;
  }
};
const key="test-only-secret-0123456789-abcdefghijk";
const env={BOX_DB:db,BOX_ACCESS_TOKEN:key};
const origin="https://mycloudbox.example.workers.dev";
function req(path,{auth=true,method="GET",json,body,headers={}}={},e=env){
  const h=new Headers(headers);
  if(auth)h.set("Authorization","Bearer "+(auth===true?key:auth));
  if(json!==undefined){h.set("Content-Type","application/json");body=JSON.stringify(json);}
  return worker.fetch(new Request(origin+path,{method,headers:h,body}),e);
}
async function create(json){const r=await req("/v1/items",{method:"POST",json});assert.equal(r.status,201);return (await r.json()).id;}
test("MyCloudBox private API, SQL, file round-trip, limits, and share lifecycle",async t=>{
  await t.test("UI is valid JS; nonce matches; setup and auth fail closed",async()=>{
    const r=await req("/",{auth:false},{});assert.equal(r.status,200);
    const html=await r.text();assert.match(html,/MyCloudBox/);
    const script=html.match(/<script nonce="([a-f0-9]+)">([\s\S]*?)<\/script>/);
    assert.ok(script);assert.ok(r.headers.get("Content-Security-Policy").includes(script[1]));
    new vm.Script(script[2]);
    assert.equal((await req("/health",{auth:false},{})).status,503);
    assert.equal((await req("/health",{auth:false})).status,200);
    assert.equal((await req("/v1/items",{auth:false})).status,401);
    assert.equal((await req("/v1/items",{auth:"wrong-secret-0123456789-abcdefghijk"})).status,401);
    assert.equal((await req("/v1/items",{auth:false,method:"POST",json:{kind:"text"}})).status,401);
  });
  let textId,fileId;
  await t.test("Save Persian text, code, HTTP link, metadata search and preview",async()=>{
    textId=await create({kind:"text",title:"یادداشت پروژه",category:"InWorking",description:"سلام",text:"متن فارسی 🦾\nTest"});
    await create({kind:"code",title:"code",text:"<script>alert(1)</script>"});
    await create({kind:"link",title:"link",text:"https://example.com/a"});
    const invalid=await req("/v1/items",{method:"POST",json:{kind:"link",title:"bad",text:"javascript:alert(1)"}});
    assert.equal(invalid.status,400);
    const list=await (await req("/v1/items?q="+encodeURIComponent("پروژه"))).json();
    assert.equal(list.items.length,1);assert.equal(list.items[0].id,textId);assert.equal(list.items[0].content,undefined);
    assert.equal(list.usage.count,3);
    const d=await (await req("/v1/items/"+textId)).json();assert.equal(d.text,"متن فارسی 🦾\nTest");
    const file=await req("/v1/items/"+textId+"/download");assert.match(file.headers.get("Content-Disposition"),/attachment/);
    assert.equal(await file.text(),d.text);
  });
  await t.test("File bytes round trip, HTML cannot execute as a download, oversized request rejected",async()=>{
    const form=new FormData(),raw=new Uint8Array([0,255,1,7,9,133]);
    form.set("kind","file");form.set("title","فایل");form.set("file",new File([raw],"نمونه.html",{type:"text/html"}));
    const r=await req("/v1/items",{method:"POST",body:form});assert.equal(r.status,201);fileId=(await r.json()).id;
    const d=await (await req("/v1/items/"+fileId)).json();assert.equal(d.text,null);
    const dl=await req("/v1/items/"+fileId+"/download");assert.deepEqual(new Uint8Array(await dl.arrayBuffer()),raw);
    assert.equal(dl.headers.get("Content-Type"),"application/octet-stream");assert.match(dl.headers.get("Content-Disposition"),/attachment/);
    const max=new FormData();max.set("kind","file");max.set("title","max");max.set("file",new File([new Uint8Array(1048576)],"max.bin"));
    const maxRes=await req("/v1/items",{method:"POST",body:max});assert.equal(maxRes.status,201);
    const maxId=(await maxRes.json()).id;
    assert.equal((await (await req("/v1/items/"+maxId+"/download")).arrayBuffer()).byteLength,1048576);
    const big=new FormData();big.set("kind","file");big.set("title","big");big.set("file",new File([new Uint8Array(1048577)],"big"));
    assert.equal((await req("/v1/items",{method:"POST",body:big})).status,413);
    assert.equal((await req("/v1/items",{method:"POST",json:{kind:"text",title:"big",text:"x".repeat(65537)}})).status,413);
  });
  await t.test("Share links are single-item, hashed, expire, rotate, and revoke",async()=>{
    const issue=async()=>{const r=await req("/v1/items/"+fileId+"/share",{method:"POST",json:{hours:1}});assert.equal(r.status,200);return new URL((await r.json()).url).pathname;};
    const p=await issue();
    const stored=sqlite.prepare("SELECT share_hash FROM items WHERE id=?").get(fileId).share_hash;
    assert.notEqual(stored,p.split("/").pop());
    assert.equal((await req(p,{auth:false})).status,200);
    const second=await issue();assert.notEqual(p,second);assert.equal((await req(p,{auth:false})).status,404);
    sqlite.prepare("UPDATE items SET share_until=? WHERE id=?").run(Date.now()-1000,fileId);
    assert.equal((await req(second,{auth:false})).status,404);
    const third=await issue();assert.equal((await req("/v1/items/"+fileId+"/share",{method:"DELETE"})).status,200);
    assert.equal((await req(third,{auth:false})).status,404);
    const fourth=await issue();assert.equal((await req("/v1/items/"+fileId,{method:"DELETE"})).status,200);
    assert.equal((await req(fourth,{auth:false})).status,404);
    assert.equal((await req("/v1/items/"+fileId)).status,404);
  });
  await t.test("Bulk delete validates IDs, requires auth, removes only selected rows and updates usage",async()=>{
    const a=await create({kind:"text",title:"bulk A",text:"1234"});
    const b=await create({kind:"text",title:"bulk B",text:"12345"});
    const keep=await create({kind:"text",title:"bulk keep",text:"unchanged"});
    const link=await req("/v1/items/"+a+"/share",{method:"POST",json:{hours:1}});
    const url=new URL((await link.json()).url).pathname;
    const endpoint="/v1/items/bulk-delete";
    const r=await req(endpoint,{method:"POST",auth:false,json:{ids:[a,b]}});
    assert.equal(r.status,401);
    for(const ids of [[],[a,"' OR 1=1 --"],[123],Array(101).fill(a),null]){
      assert.equal((await req(endpoint,{method:"POST",json:{ids}})).status,400);
      assert.equal((await req("/v1/items/"+a)).status,200);
    }
    const before=(await (await req("/v1/items")).json()).usage;
    const result=await req(endpoint,{method:"POST",json:{ids:[a,b,a]}});
    assert.equal(result.status,200);
    assert.deepEqual(await result.json(),{ok:true,requested:2,deleted:2});
    const after=(await (await req("/v1/items")).json()).usage;
    assert.equal(after.count,before.count-2);
    assert.equal(after.bytes,before.bytes-9);
    assert.equal((await req("/v1/items/"+a)).status,404);
    assert.equal((await req("/v1/items/"+b)).status,404);
    assert.equal((await req(url,{auth:false})).status,404);
    assert.equal((await req("/v1/items/"+keep)).status,200);
    const again=await req(endpoint,{method:"POST",json:{ids:[a,b]}});
    assert.deepEqual(await again.json(),{ok:true,requested:2,deleted:0});
  });
  await t.test("Cleanup button flow: current page selection, cancel, review, confirm, exact payload",async()=>{
    // Lightweight DOM event adapter; exercises actual embedded UI code, not rendered layout.
    class Element {
      constructor(tag="div"){this.tagName=tag;this.children=[];this.handlers={};this.value="";this.checked=false;this.open=false;this.disabled=false;this.hidden=false;this.textContent="";this.classList={toggle(){}};}
      addEventListener(name,fn){(this.handlers[name]??=[]).push(fn);}
      async trigger(name){for(const fn of this.handlers[name]??[])await fn({preventDefault(){}});}
      append(...nodes){this.children.push(...nodes);}
      replaceChildren(...nodes){this.children=nodes;}
      setAttribute(name,value){this[name]=value;}
      reset(){this.value="";}
      showModal(){this.open=true;}
      close(){if(this.open){this.open=false;void this.trigger("close");}}
      focus(){}
    }
    const ids=new Map();
    const get=id=>{if(!ids.has(id))ids.set(id,new Element());return ids.get(id);};
    const posts=[];
    const html=await (await req("/",{auth:false})).text();
    const script=html.match(/<script nonce="[a-f0-9]+">([\s\S]*?)<\/script>/)[1];
    const a=await create({kind:"text",title:"ui-cleanup-A",text:"one"});
    const b=await create({kind:"text",title:"ui-cleanup-B",text:"two"});
    const keep=await create({kind:"text",title:"ui-cleanup-keep",text:"keep"});
    const context=vm.createContext({
      document:{getElementById:get,createElement:tag=>new Element(tag)},
      Headers,URLSearchParams,TextEncoder,navigator:{},confirm:()=>false,
      fetch:async(path,options)=>{
        if(path==="/v1/items/bulk-delete")posts.push(JSON.parse(options.body));
        return worker.fetch(new Request(origin+path,options),env);
      }
    });
    new vm.Script(script).runInContext(context);
    get("key").value=key;get("search").value="ui-cleanup";
    await get("loginForm").trigger("submit");
    assert.equal(get("workspace").hidden,false);
    await get("cleanupToggle").trigger("click");
    assert.equal(get("cleanupPanel").hidden,false);
    get("selectPage").checked=true;await get("selectPage").trigger("change");
    assert.equal(vm.runInContext("selectedIds.size",context),3);
    await get("deleteSelected").trigger("click");
    assert.equal(get("deleteDialog").open,true);assert.equal(get("deleteReview").children.length,3);
    await get("cancelBulkDelete").trigger("click");
    assert.equal(get("deleteDialog").open,false);assert.equal(posts.length,0);
    // Refresh to a different filter, then back. All previous selection clears.
    get("search").value="ui-cleanup-A";
    await vm.runInContext("load(true)",context);
    assert.equal(vm.runInContext("selectedIds.size",context),0);
    get("search").value="ui-cleanup";
    await vm.runInContext("load(true)",context);
    get("selectPage").checked=true;await get("selectPage").trigger("change");
    const visible=Array.from(vm.runInContext("visibleItems",context));
    const keepIndex=visible.findIndex(item=>item.id===keep);
    assert.ok(keepIndex>=0);
    const card=get("list").children[keepIndex];
    const checkbox=card.children.at(-1).children[0];
    checkbox.checked=false;await checkbox.trigger("change");
    assert.equal(vm.runInContext("selectedIds.size",context),2);
    await get("deleteSelected").trigger("click");
    assert.equal(get("deleteReview").children.length,2);
    await get("confirmBulkDelete").trigger("click");
    assert.equal(posts.length,1);assert.deepEqual(new Set(posts[0].ids),new Set([a,b]));
    assert.equal(get("deleteDialog").open,false);
    assert.equal((await req("/v1/items/"+a)).status,404);
    assert.equal((await req("/v1/items/"+b)).status,404);
    assert.equal((await req("/v1/items/"+keep)).status,200);
    assert.equal(vm.runInContext("selectedIds.size",context),0);
  });
  await t.test("Quota checks and parameterized search",async()=>{
    assert.equal((await req("/v1/items?q="+encodeURIComponent("' OR 1=1 --"))).status,200);
    sqlite.prepare("UPDATE items SET size=? WHERE id=?").run(50*1024*1024,textId);
    const r=await req("/v1/items",{method:"POST",json:{kind:"text",title:"quota",text:"not saved"}});
    assert.equal(r.status,409);
  });
});
