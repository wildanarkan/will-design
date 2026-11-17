// Development content server for Will Design (catalog.json + GLB models).
//
//   node tools/server/server.mjs [--port 8787] [--throttle-kbps 0]
//   adb reverse tcp:8787 tcp:8787      # phone reaches it as http://127.0.0.1:8787
//
// Implements what the app's downloader relies on: Content-Length, strong ETag, HTTP Range (206) and
// If-Range. --throttle-kbps simulates a slow mobile connection so progress/resume can be observed.
import { createHash } from "node:crypto";
import { createReadStream, existsSync, statSync } from "node:fs";
import { createServer } from "node:http";
import { dirname, extname, join, normalize } from "node:path";
import { fileURLToPath } from "node:url";
import { Transform } from "node:stream";

const args = process.argv.slice(2);
const opt = (name, def) => {
  const i = args.indexOf(`--${name}`);
  return i >= 0 ? Number(args[i + 1]) : def;
};
const PORT = opt("port", 8787);
const THROTTLE = opt("throttle-kbps", 0);
const WWW = join(dirname(fileURLToPath(import.meta.url)), "www");
const TYPES = { ".json": "application/json", ".glb": "model/gltf-binary", ".jpg": "image/jpeg", ".png": "image/png" };

const etagFor = (st) => `"${createHash("sha1").update(`${st.size}-${st.mtimeMs}`).digest("hex").slice(0, 16)}"`;

function throttle(kbps) {
  const bytesPerTick = Math.max(1, Math.round((kbps * 1024) / 10));
  return new Transform({
    transform(chunk, _enc, cb) {
      const parts = [];
      for (let i = 0; i < chunk.length; i += bytesPerTick) parts.push(chunk.subarray(i, i + bytesPerTick));
      const push = () => {
        if (!parts.length) return cb();
        this.push(parts.shift());
        setTimeout(push, 100);
      };
      push();
    },
  });
}

createServer((req, res) => {
  const started = Date.now();
  const url = new URL(req.url, "http://x");
  const path = normalize(join(WWW, decodeURIComponent(url.pathname)));
  const log = (code, extra = "") => console.log(`${new Date().toISOString()} ${req.method} ${url.pathname} ${code} ${extra}`);
  if (!path.startsWith(WWW) || !existsSync(path) || statSync(path).isDirectory()) {
    res.writeHead(404).end();
    return log(404);
  }
  const st = statSync(path);
  const etag = etagFor(st);
  const headers = {
    "Content-Type": TYPES[extname(path)] ?? "application/octet-stream",
    "Accept-Ranges": "bytes",
    ETag: etag,
    "Cache-Control": "no-cache",
  };
  let start = 0;
  let end = st.size - 1;
  let status = 200;
  const range = req.headers.range;
  const ifRange = req.headers["if-range"];
  if (range && (!ifRange || ifRange === etag)) {
    const m = /^bytes=(\d*)-(\d*)$/.exec(range);
    if (m) {
      start = m[1] ? Number(m[1]) : st.size - Number(m[2]);
      end = m[1] && m[2] ? Math.min(Number(m[2]), st.size - 1) : st.size - 1;
      if (start >= st.size || start > end) {
        res.writeHead(416, { "Content-Range": `bytes */${st.size}` }).end();
        return log(416, range);
      }
      status = 206;
      headers["Content-Range"] = `bytes ${start}-${end}/${st.size}`;
    }
  }
  headers["Content-Length"] = end - start + 1;
  res.writeHead(status, headers);
  if (req.method === "HEAD") return res.end(), log(status);
  let stream = createReadStream(path, { start, end });
  if (THROTTLE > 0 && extname(path) === ".glb") stream = stream.pipe(throttle(THROTTLE));
  stream.pipe(res);
  res.on("close", () => log(status, `${range ?? ""} ${res.writableFinished ? "done" : "aborted"} ${Date.now() - started}ms`));
}).listen(PORT, () => console.log(`Content server on http://127.0.0.1:${PORT}  (www: ${WWW}, throttle: ${THROTTLE || "off"} KB/s)`));
