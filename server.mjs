import http from "node:http";
import { readFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.dirname(fileURLToPath(import.meta.url));
const port = Number(process.env.PORT || 3000);
const host = process.env.HOST || "0.0.0.0";
const apiKey = process.env.AI_API_KEY;
const apiUrl = process.env.AI_API_URL || "https://api.openai.com/v1/chat/completions";
const model = process.env.AI_MODEL || "gpt-4o-mini";
const mime = { ".html": "text/html; charset=utf-8", ".css": "text/css; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".svg": "image/svg+xml", ".webmanifest": "application/manifest+json; charset=utf-8" };
const server = http.createServer(async (req, res) => {
  res.setHeader("X-Content-Type-Options", "nosniff");
  res.setHeader("Referrer-Policy", "no-referrer");
  if (req.url === "/api/chat" && req.method === "POST") {
    if (!apiKey) { res.writeHead(503, { "content-type": "application/json" }); return res.end(JSON.stringify({ error: "AI is not configured yet. Set AI_API_KEY on the server." })); }
    let raw = ""; for await (const chunk of req) { raw += chunk; if (raw.length > 20000) { res.writeHead(413); return res.end(); } }
    try {
      const { messages } = JSON.parse(raw);
      if (!Array.isArray(messages) || messages.length === 0 || messages.length > 30) throw new Error("Invalid conversation");
      const response = await fetch(apiUrl, { method: "POST", headers: { "Authorization": `Bearer ${apiKey}`, "Content-Type": "application/json" }, body: JSON.stringify({ model, messages: [{ role: "system", content: "You are JARVIS, a helpful, composed personal AI assistant inspired by the fictional Iron Man assistant. Be clear, capable, and honest about what you can and cannot do. Reply in the same language the user uses, including Tamil or Tanglish when appropriate. Never claim to control devices or perform actions unless a tool explicitly confirms it." }, ...messages] }), signal: AbortSignal.timeout(60000) });
      const data = await response.json();
      if (!response.ok) throw new Error(data?.error?.message || `AI provider returned ${response.status}`);
      res.writeHead(200, { "content-type": "application/json" }); res.end(JSON.stringify({ reply: data.choices?.[0]?.message?.content || "I couldn't form a response." }));
    } catch (error) { res.writeHead(400, { "content-type": "application/json" }); res.end(JSON.stringify({ error: error.message || "Request failed" })); }
    return;
  }
  const pathname = req.url === "/" ? "/index.html" : decodeURIComponent(req.url.split("?")[0]);
  const file = path.resolve(root, "public", "." + pathname);
  if (!file.startsWith(path.resolve(root, "public") + path.sep)) { res.writeHead(403); return res.end("Forbidden"); }
  try { const body = await readFile(file); res.writeHead(200, { "content-type": mime[path.extname(file)] || "application/octet-stream" }); res.end(body); }
  catch { res.writeHead(404); res.end("Not found"); }
});
server.listen(port, host, () => console.log(`JARVIS listening on http://${host}:${port}`));
