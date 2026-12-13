// ConciliaYC C01 — reproduce the accepted P04-A static index correction.
// Run only on an isolated public build, never on the local-mode or live site.
import { readFileSync, lstatSync, writeFileSync, realpathSync, readdirSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { join, resolve } from 'node:path';
const dir = resolve(fileURLToPath(new URL('../dist/conciliayc-frontend/browser/', import.meta.url)));
const path = join(dir, 'index.html');
const manifestPath = fileURLToPath(new URL('./public-build.sha256', import.meta.url));
const hash = b => createHash('sha256').update(b).digest('hex').toUpperCase();
const original = '4099C271B341A7851C595A6842F6DF3ED5B9278639EB109A510D5DA1F15603FD';
const expected = 'B76F6D3D78E2E6E4153F3F2E8C2B9376CAD225899C6E474C2335F9EA30B8D569';
const before = `<link rel="stylesheet" href="styles-QRCXT22I.css" media="print" onload="this.media='all'">`;
const after = '<link rel="stylesheet" href="styles-QRCXT22I.css">';
function main() {
  const samePath = (a,b) => process.platform === 'win32' ? a.toLowerCase() === b.toLowerCase() : a === b;
  if (!samePath(realpathSync(dir), dir) || !lstatSync(path).isFile() || lstatSync(path).isSymbolicLink()) throw new Error('Unexpected build path');
  const lines = readFileSync(manifestPath, 'utf8').trim().split(/\r?\n/);
  const entries = new Map();
  for (const line of lines) {
    const m = /^([A-F0-9]{64})  ([A-Za-z0-9_./-]+)$/.exec(line);
    if (!m || m[2].split('/').some(x => !x || x === '.' || x === '..') || entries.has(m[2])) throw new Error('Invalid manifest');
    entries.set(m[2], m[1]);
  }
  if (entries.size !== 19 || entries.get('index.html') !== expected) throw new Error('Manifest identity');
  const seen = new Set();
  function walk(folder, prefix='') {
    for (const name of readdirSync(folder)) {
      const full = join(folder,name), rel = prefix + name, st=lstatSync(full);
      if (st.isSymbolicLink()) throw new Error('Unexpected link');
      if (st.isDirectory()) { walk(full, rel + '/'); continue; }
      if (!st.isFile() || !entries.has(rel)) throw new Error('Unexpected file: '+rel);
      if (rel !== 'index.html' && hash(readFileSync(full)) !== entries.get(rel)) throw new Error('Different build: '+rel);
      seen.add(rel);
    }
  }
  walk(dir);
  if (seen.size !== entries.size) throw new Error('Incomplete build');
  const bytes = readFileSync(path), h = hash(bytes);
  if (h === expected) { console.log('CSP_ALREADY_APPLIED'); return; }
  if (h !== original) throw new Error('Unknown build: review CSP separately; no change');
  const text = new TextDecoder('utf-8', { fatal: true }).decode(bytes);
  if (text.split(before).length !== 2) throw new Error('Expected one exact CSS link');
  const out = Buffer.from(text.replace(before, after), 'utf8');
  if (hash(out) !== expected) throw new Error('Unexpected corrected identity');
  writeFileSync(path, out);
  if (hash(readFileSync(path)) !== expected) throw new Error('Postcheck failed');
  console.log('CSP_EXACT_P04A_MATCH');
}
main();
