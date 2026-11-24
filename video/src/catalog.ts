// The app catalog is the single source of truth for titles, styles and specs.
import raw from '../../core/data/src/main/assets/catalog.json';

export type Spec = {icon: string; label: string; value: string};
export type Design = {
  id: string;
  title: string;
  style: string;
  summary: string;
  heroImage: string;
  specs: Spec[];
  model: {path: string; sizeBytes: number};
};

export const designs = (raw as {designs: Design[]}).designs;

export const design = (id: string): Design => {
  const d = designs.find((x) => x.id === id);
  if (!d) throw new Error(`Design ${id} not in catalog.json`);
  return d;
};

export const spec = (d: Design, icon: string): Spec => {
  const s = d.specs.find((x) => x.icon === icon);
  if (!s) throw new Error(`${d.id} has no ${icon} spec`);
  return s;
};

/** Local copy of the GLB, downloaded by `npm run fetch-assets`. */
export const modelFile = (d: Design) => `models/${d.id}.glb`;
