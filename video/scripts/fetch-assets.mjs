// Prepares public/ for the promo: copies brand assets from the app repo and
// downloads the CC0 GLB models listed in the app catalog (SHA-256 verified).
// Everything written here is git-ignored.
import {createHash} from 'node:crypto';
import {createWriteStream, existsSync, mkdirSync, readFileSync, readdirSync, copyFileSync, renameSync, unlinkSync} from 'node:fs';
import {dirname, join, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';
import {Readable} from 'node:stream';
import {pipeline} from 'node:stream/promises';

const here = dirname(fileURLToPath(import.meta.url));
const video = resolve(here, '..');
const repo = resolve(video, '..');
const pub = join(video, 'public');
const assets = join(repo, 'core/data/src/main/assets');

const copy = (from, to) => {
  const dst = join(pub, to);
  mkdirSync(dirname(dst), {recursive: true});
  copyFileSync(join(repo, from), dst);
};

const catalog = JSON.parse(readFileSync(join(assets, 'catalog.json'), 'utf8'));
mkdirSync(pub, {recursive: true});
copyFileSync(join(assets, 'catalog.json'), join(pub, 'catalog.json'));
copy('core/designsystem/src/main/res/font/montserrat.ttf', 'fonts/montserrat.ttf');
copy('render/src/main/assets/env/environment.hdr', 'env/environment.hdr');
for (const s of ['02_catalog_loaded', '13_detail_downloading', '14_detail_cached', '15_viewer_bedroom', '04_viewer_view_mode', '08_add_pin_dialog', '10_editor_pin_added', '11_pin_info_sheet']) {
  copy(`docs/screenshots/${s}.png`, `screens/${s}.png`);
}
for (const d of catalog.designs) {
  copy(`core/data/src/main/assets/${d.heroImage}`, d.heroImage);
}

for (const f of readdirSync(join(assets, 'designs/thumbs'))) {
  copy(`core/data/src/main/assets/designs/thumbs/${f}`, `designs/thumbs/${f}`);
}

const sha256 = (file) => createHash('sha256').update(readFileSync(file)).digest('hex');

const only = process.argv.slice(2);
for (const d of catalog.designs) {
  if (only.length && !only.includes(d.id)) continue;
  const out = join(pub, 'models', `${d.id}.glb`);
  mkdirSync(dirname(out), {recursive: true});
  if (existsSync(out) && sha256(out) === d.model.sha256) {
    console.log(`✓ ${d.id} (cached)`);
    continue;
  }
  console.log(`↓ ${d.id} ${(d.model.sizeBytes / 1e6).toFixed(1)} MB`);
  const res = await fetch(d.model.path);
  if (!res.ok) throw new Error(`${d.model.path}: HTTP ${res.status}`);
  const tmp = `${out}.part`;
  await pipeline(Readable.fromWeb(res.body), createWriteStream(tmp));
  const got = sha256(tmp);
  if (got !== d.model.sha256) {
    unlinkSync(tmp);
    throw new Error(`${d.id}: SHA-256 mismatch (${got})`);
  }
  renameSync(tmp, out);
  console.log(`✓ ${d.id}`);
}

// Original soundtrack + SFX, synthesised locally (no downloads).
await import('./make-audio.mjs');
