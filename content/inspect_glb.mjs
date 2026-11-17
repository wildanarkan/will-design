// Prints a GLB's structure: meshes, triangles, images (MIME, bytes, pixel size) and estimated GPU texture memory.
// Usage: node content/inspect_glb.mjs <file.glb> [...]
import { readFileSync } from "node:fs";

function imageSize(buf, mime) {
  if (mime === "image/png") return [buf.readUInt32BE(16), buf.readUInt32BE(20)];
  if (mime === "image/jpeg") {
    let i = 2;
    while (i < buf.length) {
      const marker = buf.readUInt16BE(i);
      const len = buf.readUInt16BE(i + 2);
      if (marker >= 0xffc0 && marker <= 0xffc3) return [buf.readUInt16BE(i + 7), buf.readUInt16BE(i + 5)];
      i += 2 + len;
    }
  }
  return [0, 0];
}

for (const file of process.argv.slice(2)) {
  const b = readFileSync(file);
  if (b.readUInt32LE(0) !== 0x46546c67) throw new Error(`${file}: not a GLB`);
  const jsonLen = b.readUInt32LE(12);
  const gltf = JSON.parse(b.subarray(20, 20 + jsonLen).toString("utf8"));
  const binStart = 20 + jsonLen + 8;
  let tris = 0;
  for (const m of gltf.meshes ?? []) for (const p of m.primitives) {
    const acc = gltf.accessors[p.indices ?? p.attributes.POSITION];
    tris += Math.floor(acc.count / 3);
  }
  let imgBytes = 0, gpu = 0;
  const mimes = {};
  const rows = [];
  for (const img of gltf.images ?? []) {
    const bv = gltf.bufferViews[img.bufferView];
    const data = b.subarray(binStart + (bv.byteOffset ?? 0), binStart + (bv.byteOffset ?? 0) + bv.byteLength);
    const [w, h] = imageSize(data, img.mimeType);
    imgBytes += bv.byteLength;
    gpu += w * h * 4 * 4 / 3; // RGBA8 + full mip chain
    mimes[img.mimeType] = (mimes[img.mimeType] ?? 0) + 1;
    rows.push(`${img.name ?? "?"} ${img.mimeType} ${w}x${h} ${(bv.byteLength / 1048576).toFixed(2)}MB`);
  }
  const mb = (n) => (n / 1048576).toFixed(1) + " MB";
  console.log(`${file}\n  size ${mb(b.length)} | meshes ${gltf.meshes?.length ?? 0} | triangles ${tris.toLocaleString()} | materials ${gltf.materials?.length ?? 0}`);
  console.log(`  images ${gltf.images?.length ?? 0} ${JSON.stringify(mimes)} = ${mb(imgBytes)} on disk, ~${mb(gpu)} GPU when decoded`);
  if (process.env.VERBOSE) rows.forEach((r) => console.log("   ", r));
}
