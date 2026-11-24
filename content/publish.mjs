// Publishes content/build/* into the app and the dev content server.
//
//   node content/publish.mjs [--model-base <url>]
//
// --model-base   Absolute URL prefix for the GLB files (e.g. a GitHub release download URL). Without it,
//                models are referenced as "models/<id>.glb" relative to the app's CONTENT_BASE_URL.
//
// Outputs
//   tools/server/www/models/<id>.glb        files the app downloads
//   tools/server/www/catalog.json           remote catalog (same as bundled)
//   core/data/src/main/assets/catalog.json  catalog bundled in the APK (offline first launch)
//   core/data/src/main/assets/designs/...   hero photos + furniture thumbnails (bundled)
//   content/release/                         flat folder (catalog.json + <id>.glb) to upload to a host
import { createHash } from "node:crypto";
import { copyFileSync, createReadStream, existsSync, mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "..");
const build = join(root, "content", "build");
const www = join(root, "tools", "server", "www");
const assets = join(root, "core", "data", "src", "main", "assets");
const release = join(root, "content", "release");
const baseArg = process.argv.indexOf("--model-base");
const modelBase = baseArg > 0 ? process.argv[baseArg + 1].replace(/\/?$/, "/") : null;

const sha256 = (file) => new Promise((resolve, reject) => {
  const h = createHash("sha256");
  createReadStream(file).on("data", (d) => h.update(d)).on("end", () => resolve(h.digest("hex"))).on("error", reject);
});

const designs = JSON.parse(readFileSync(join(root, "content", "designs.json"), "utf8"));
mkdirSync(join(www, "models"), { recursive: true });
mkdirSync(release, { recursive: true });
mkdirSync(join(assets, "designs", "thumbs"), { recursive: true });

// Model version: bump when a GLB's content changes so devices drop their stale cached copy.
const versionsFile = join(root, "content", "versions.json");
const versions = existsSync(versionsFile) ? JSON.parse(readFileSync(versionsFile, "utf8")) : {};

const out = [];
for (const d of designs) {
  const glb = join(build, `${d.id}.glb`);
  const meta = JSON.parse(readFileSync(join(build, `${d.id}.json`), "utf8"));
  const hash = await sha256(glb);
  const size = statSync(glb).size;
  const prev = versions[d.id];
  const version = !prev ? 1 : prev.sha256 === hash ? prev.version : prev.version + 1;
  versions[d.id] = { version, sha256: hash };

  copyFileSync(glb, join(www, "models", `${d.id}.glb`));
  copyFileSync(glb, join(release, `${d.id}.glb`));
  mkdirSync(join(assets, "designs", d.id), { recursive: true });
  copyFileSync(join(build, `${d.id}_hero.jpg`), join(assets, "designs", d.id, "hero.jpg"));

  const furniture = meta.furniture.map((f) => {
    if (f.thumbnail) copyFileSync(join(build, "thumbs", f.thumbnail), join(assets, "designs", "thumbs", f.thumbnail));
    return {
      name: f.name,
      description: f.description,
      // No retail partner exists for these CC0 assets: the button opens the asset's source page instead of a fake shop.
      productUrl: f.asset ? `https://polyhaven.com/a/${f.asset}` : null,
      thumbnail: f.thumbnail ? `designs/thumbs/${f.thumbnail}` : null,
      position: f.position,
    };
  });

  out.push({
    id: d.id,
    title: d.title,
    category: d.category,
    style: d.style,
    summary: d.summary,
    description: d.description,
    heroImage: `designs/${d.id}/hero.jpg`,
    specs: d.specs,
    model: { path: modelBase ? `${modelBase}${d.id}.glb` : `models/${d.id}.glb`, sizeBytes: size, sha256: hash, version, delivery: "DOWNLOAD" },
    furniture,
    credits: meta.credits,
  });
  console.log(`${d.id}: ${(size / 1048576).toFixed(1)} MB  v${version}  ${hash.slice(0, 12)}…  ${furniture.length} hotspots`);
}

const catalog = JSON.stringify({ schema: 1, designs: out }, null, 2);
writeFileSync(join(www, "catalog.json"), catalog);
writeFileSync(join(assets, "catalog.json"), catalog);
writeFileSync(join(release, "catalog.json"), catalog);
writeFileSync(versionsFile, JSON.stringify(versions, null, 2));

// Attribution (CC0 does not require it, but we credit the source).
const credits = [...new Set(out.flatMap((d) => d.credits))].sort();
writeFileSync(join(root, "ATTRIBUTION.md"), [
  "# Third-party content",
  "",
  "## 3D models, textures and HDRI",
  "All demo interiors are assembled from [Poly Haven](https://polyhaven.com) assets released under **CC0 1.0** (public domain).",
  "The scenes, room shells, bed and hero renders are built by `content/blender/build_scenes.py`.",
  "",
  "Models used: " + credits.map((c) => `[${c}](https://polyhaven.com/a/${c})`).join(", ") + ".",
  "",
  "Environment lighting: [Lythwood Room](https://polyhaven.com/a/lythwood_room) HDRI (CC0).",
  "",
  "## Font",
  "[Montserrat](https://github.com/JulietaUla/Montserrat), SIL Open Font License 1.1 (`core/designsystem/OFL-Montserrat.txt`).",
  "",
].join("\n"));
console.log("catalog.json written (" + out.length + " designs)");
console.log("thumbs:", readdirSync(join(assets, "designs", "thumbs")).length);
