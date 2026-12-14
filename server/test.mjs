import worker from "./worker.js";
import { DatabaseSync } from "node:sqlite";
import assert from "node:assert/strict";
const sql = new DatabaseSync(":memory:");
sql.exec("CREATE TABLE highscores(id INTEGER PRIMARY KEY AUTOINCREMENT, player_id TEXT NOT NULL UNIQUE, nickname TEXT NOT NULL, score INTEGER NOT NULL, lines INTEGER NOT NULL, level INTEGER NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP)");
const DB = {
  prepare(query) {
    const stmt = sql.prepare(query);
    let params = [];
    return {
      bind(...args) { params=args; return this; },
      all() { return {results:stmt.all(...params)}; }
    };
  },
  batch(stmts) { return stmts.map(stmt=>stmt.all()); }
};
async function call(data,status=200) {
  const body = JSON.stringify(data);
  const req = new Request("https://example.org/leaderboard",data ? {method:"POST",body,
    headers:{"content-type":"application/json","content-length":String(body.length)}} : {});
  const res = await worker.fetch(req,{DB});
  assert.equal(res.status,status);
  return res.json();
}
const score = (n,lines=0)=>({nickname:"A",game_id:crypto.randomUUID(),score:n,lines,level:1});
assert.deepEqual((await call()).leaderboard,[]);
await call(score(-1),400);
await call({...score(100),nickname:"TOO LONG NAME"},400);
await call(score(1,2),400);
for(let n=100;n<110;n++) assert.equal((await call(score(n))).rank,1);
assert.equal((await call(score(100))).rank,0);
const p=score(100,1);
assert.equal((await call(p)).rank,10);
assert.equal((await call(p)).rank,10);
assert.equal((await call(score(100,1))).rank,0);
assert.equal((await call(score(120))).rank,1);
const result=await call();
assert.equal(result.leaderboard.length,10);
assert.equal(result.leaderboard[9].score,101);
assert.equal(JSON.stringify(result).includes("player_id"),false);
assert.equal(sql.prepare("SELECT count(*) n FROM highscores").get().n,10);
console.log("Top 10 OK");
