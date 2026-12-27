/**
 * ADZKHA PRO REMOTE CAMERA - WebRTC Signaling Server (Reference Production Template)
 * Run behind a TLS reverse proxy (Nginx / Caddy) serving wss:// and https://
 */
const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = Number(process.env.PORT || 8443);
const AUTH_SECRET = process.env.SIGNALING_SHARED_SECRET || "";

const rooms = new Map(); // sessionId -> Set<ws>

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ status: "ok", activeRooms: rooms.size }));
    return;
  }
  res.writeHead(404);
  res.end("Not found");
});

const wss = new WebSocketServer({ server, path: "/ws" });

wss.on("connection", (ws, req) => {
  const url = new URL(req.url, `http://localhost:${PORT}`);
  const sessionId = url.searchParams.get("sessionId");
  const token = req.headers["x-signaling-token"] || "";

  if (!sessionId || sessionId.length > 128) {
    ws.close(1008, "Invalid sessionId");
    return;
  }
  if (AUTH_SECRET && token !== AUTH_SECRET) {
    ws.close(1008, "Unauthorized");
    return;
  }

  if (!rooms.has(sessionId)) rooms.set(sessionId, new Set());
  rooms.get(sessionId).add(ws);

  ws.on("message", (raw) => {
    const peers = rooms.get(sessionId);
    if (!peers) return;
    if (raw.length > 65536) return;
    for (const peer of peers) {
      if (peer !== ws && peer.readyState === 1) {
        peer.send(raw.toString());
      }
    }
  });

  ws.on("close", () => {
    const peers = rooms.get(sessionId);
    if (!peers) return;
    peers.delete(ws);
    if (peers.size === 0) rooms.delete(sessionId);
  });
});

server.listen(PORT, () => {
  console.log(`Adzkha signaling server listening on :${PORT}`);
});
