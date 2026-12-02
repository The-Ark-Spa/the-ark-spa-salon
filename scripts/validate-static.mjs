import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';

const root = process.cwd();
const htmlFiles = ['index.html','services.html','gallery.html','offers.html','about.html','contact.html','appointment.html','privacy.html','terms.html','admin.html'];
const jsFiles = ['app.js','admin-local-auth.js','admin-login-popup.js','admin-shell-controller.js'];
const failures = [];

for (const file of htmlFiles) {
  const full = path.join(root, file);
  if (!fs.existsSync(full)) { failures.push('Missing ' + file); continue; }
  const html = fs.readFileSync(full, 'utf8');
  const blocks = [...html.matchAll(/<script(?![^>]*\bsrc=)[^>]*>([\s\S]*?)<\/script>/gi)];
  for (let i = 0; i < blocks.length; i++) {
    const temp = path.join(root, '.syntax-check-temp.cjs');
    fs.writeFileSync(temp, blocks[i][1]);
    const result = spawnSync(process.execPath, ['--check', temp], { encoding: 'utf8' });
    if (result.status !== 0) failures.push(file + ' inline script ' + (i + 1) + ': ' + (result.stderr || result.stdout).trim());
  }
}

for (const file of jsFiles) {
  const full = path.join(root, file);
  if (!fs.existsSync(full)) { failures.push('Missing ' + file); continue; }
  const result = spawnSync(process.execPath, ['--check', full], { encoding: 'utf8' });
  if (result.status !== 0) failures.push(file + ': ' + (result.stderr || result.stdout).trim());
}

try { JSON.parse(fs.readFileSync(path.join(root, 'data/site-content.json'), 'utf8')); }
catch (error) { failures.push('data/site-content.json: ' + error.message); }

const scanFiles = [...htmlFiles, ...jsFiles, 'style.css', 'admin-v2.css', 'admin-rebuild.css'];
for (const file of scanFiles) {
  const full = path.join(root, file);
  if (!fs.existsSync(full)) continue;
  const source = fs.readFileSync(full, 'utf8');
  if (/supabase|cloudflare|workers\.dev|arkApi/i.test(source)) failures.push(file + ': external-backend reference found');
}

try { fs.unlinkSync(path.join(root, '.syntax-check-temp.cjs')); } catch {}
if (failures.length) {
  console.error(failures.join('\n'));
  process.exit(1);
}
console.log('PASS: inline JavaScript, standalone scripts, JSON and GitHub-only source scan.');
