import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';

const root = process.cwd();
const htmlFiles = ['index.html','services.html','gallery.html','offers.html','about.html','contact.html','appointment.html','privacy.html','terms.html','admin.html'];
const jsFiles = ['app.js','admin-local-auth.js','admin-login-popup.js','admin-shell-controller.js'];
const cssFiles = ['style.css','admin-v2.css','admin-rebuild.css'];
const failures = [];
const existsLocal = (reference, owner) => {
  if (!reference || reference.includes('${') || /^(?:[a-z]+:|\/\/|#)/i.test(reference)) return;
  let clean = reference.split(/[?#]/, 1)[0];
  try { clean = decodeURIComponent(clean); } catch {}
  if (!clean) return;
  const resolved = path.resolve(root, path.dirname(owner), clean);
  if (!resolved.startsWith(root + path.sep) && resolved !== root) {
    failures.push(owner + ': path escapes site root: ' + reference);
  } else if (!fs.existsSync(resolved)) {
    failures.push(owner + ': missing local reference: ' + reference);
  }
};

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
  for (const match of html.matchAll(/\b(?:src|href)=["']([^"']+)["']/gi)) {
    existsLocal(match[1], file);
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

for (const file of cssFiles) {
  const full = path.join(root, file);
  if (!fs.existsSync(full)) { failures.push('Missing ' + file); continue; }
  const css = fs.readFileSync(full, 'utf8');
  for (const match of css.matchAll(/url\(\s*(['"]?)(.*?)\1\s*\)/gi)) {
    existsLocal(match[2], file);
  }
}

const scanFiles = [...htmlFiles, ...jsFiles, ...cssFiles];
for (const file of scanFiles) {
  const full = path.join(root, file);
  if (!fs.existsSync(full)) continue;
  const source = fs.readFileSync(full, 'utf8');
  if (/supabase|cloudflare|workers\.dev|arkApi/i.test(source)) failures.push(file + ': external-backend reference found');
}

const authSource = fs.readFileSync(path.join(root, 'admin-local-auth.js'), 'utf8');
if (/prompt\\s*\\(/.test(authSource) || /if\\s*\\(!record\\)[\\s\\S]{0,500}localStorage\\.setItem/.test(authSource)) {
  failures.push('Admin first-time account creation must remain disabled');
}
if (!authSource.includes('Owner setup is locked') || !authSource.includes('Incorrect Admin password')) {
  failures.push('Admin setup lock or existing-password verification is missing');
}

const admin = fs.readFileSync(path.join(root, 'admin.html'), 'utf8');
const controller = fs.readFileSync(path.join(root, 'admin-shell-controller.js'), 'utf8');
if (!admin.includes('id="restoreBackupFile"') || !admin.includes('id="restoreBackupBtn"') || !admin.includes('function restoreSiteBackup')) {
  failures.push('Admin backup restore UI or handler is missing');
}
if (!controller.includes('restoreBackupBtn')) failures.push('Admin backup restore control is not wired');
const siteData = JSON.parse(fs.readFileSync(path.join(root, 'data/site-content.json'), 'utf8'));
if (siteData.bookingMode !== 'whatsapp' || siteData.websiteAppointmentsEnabled !== false) {
  failures.push('Booking policy mismatch: WhatsApp must be ON and website appointments OFF');
}
if (!Array.isArray(siteData.gallery) || siteData.gallery.length === 0) {
  failures.push('Site gallery is missing');
} else {
  for (const image of siteData.gallery) {
    if (/^https?:\/\//i.test(image)) failures.push('Gallery image is not repository-local: ' + image);
    else if (!fs.existsSync(path.resolve(root, image))) failures.push('Missing gallery image asset: ' + image);
  }
}
for (const file of ['index.html','app.js','data/site-content.json']) {
  const source = fs.readFileSync(path.join(root, file), 'utf8');
  if (/images\.unsplash\.com/i.test(source)) failures.push(file + ': remote Unsplash image reference remains');
}
for (const file of ['index.html','app.js','data/site-content.json']) {
  const source = fs.readFileSync(path.join(root, file), 'utf8');
  for (const match of source.matchAll(/assets\/[A-Za-z0-9._-]+\.(?:jpg|jpeg|png|webp|svg)/gi)) {
    if (!fs.existsSync(path.join(root, match[0]))) failures.push(file + ': missing referenced asset: ' + match[0]);
  }
}

try { fs.unlinkSync(path.join(root, '.syntax-check-temp.cjs')); } catch {}
if (failures.length) {
  console.error(failures.join('\n'));
  process.exit(1);
}
console.log('PASS: scripts, inline JavaScript, JSON, local references, Admin restore wiring, booking policy and GitHub-only source scan.');
