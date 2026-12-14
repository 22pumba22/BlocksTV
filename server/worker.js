// Cloudflare Workers module, D1 binding DB. player_id identifies a single match.
const top = "SELECT player_id,nickname,score,lines,created_at FROM highscores ORDER BY score DESC,lines DESC,created_at ASC,id ASC LIMIT 10";
const insert = `INSERT INTO highscores(player_id,nickname,score,lines,level)
  SELECT ?,?,?,?,? WHERE
  (SELECT count(*) FROM highscores WHERE score > ? OR (score = ? AND lines >= ?)) < 10
  ON CONFLICT(player_id) DO NOTHING`;
const trim = "DELETE FROM highscores WHERE id NOT IN (SELECT id FROM highscores ORDER BY score DESC,lines DESC,created_at ASC,id ASC LIMIT 10)";
const recent = new Map();

function valid(p) {
  if (!p || typeof p.game_id !== "string" ||
      !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(p.game_id) ||
      typeof p.nickname !== "string" || p.nickname.trim() !== p.nickname ||
      !/^[A-Z0-9 ]{1,10}$/.test(p.nickname)) return false;
  const {score, lines, level} = p;
  const minLevel = 1 + [11,17,25,35,37,51,65,79,93].filter(x => lines >= x).length;
  return [score,lines,level].every(Number.isSafeInteger) && lines >= 0 && lines <= 100000 &&
    level >= minLevel && level <= 10 && score >= lines*100 && score <= 300*lines + 2000;
}

export default {
  async fetch(request, env) {
    const reply = (status, data = {}) => Response.json({success:status === 200,...data},
      {status, headers:{"Cache-Control":"no-store"}});
    if (new URL(request.url).pathname !== "/leaderboard") return reply(404);
    try {
      const db = env.DB;
      let rows, rank = 0;
      if (request.method === "GET") {
        rows = (await db.prepare(top).all()).results;
      } else if (request.method === "POST") {
        if (request.headers.get("content-type")?.split(";")[0] !== "application/json") return reply(415);
        if (!(Number(request.headers.get("content-length")) > 0) ||
            Number(request.headers.get("content-length")) > 512) return reply(413);
        const p = await request.json().catch(() => null);
        if (!valid(p)) return reply(400);
        // Best effort, local to this instance. Never write IP addresses to D1.
        const ip = request.headers.get("CF-Connecting-IP");
        if (ip) {
          const now = Date.now();
          if (recent.get(ip) > now) return reply(429);
          if (recent.size >= 2048) recent.delete(recent.keys().next().value);
          recent.set(ip, now+5000);
          setTimeout(() => { if (recent.get(ip) === now+5000) recent.delete(ip); }, 5000);
        }
        const {game_id, nickname, score, lines, level} = p;
        const batch = await db.batch([
          db.prepare(insert).bind(game_id,nickname,score,lines,level,score,score,lines),
          db.prepare(trim), db.prepare(top)
        ]);
        rows = batch[2].results;
        rank = rows.findIndex(row => row.player_id === game_id) + 1;
      } else return reply(405);
      const leaderboard = rows.map(({nickname,score,lines,created_at}) => ({nickname,score,lines,created_at}));
      return reply(200,{leaderboard,rank});
    } catch {
      return reply(503);
    }
  }
};
