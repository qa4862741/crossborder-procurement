#!/usr/bin/env node
/*
 * Admin console i18n audit (zh / en / tr).
 * Usage: node scripts/check-admin-i18n.mjs
 */
import fs from 'node:fs';
import path from 'node:path';
import vm from 'node:vm';
import { fileURLToPath } from 'node:url';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const adminDir = path.join(root, 'backend', 'src', 'main', 'resources', 'static', 'admin');
const i18nPath = path.join(adminDir, 'i18n.js');
const appPath = path.join(adminDir, 'app.js');
const indexePath = path.join(adminDir, 'index.html');

const sandbox = { window: {} };
vm.runInNewContext(fs.readFileSync(i18nPath, 'utf8'), sandbox, { filename: 'i18n.js' });
const bundle = sandbox.window.AdminI18n || {};
const messages = bundle.messages || {};
const langs = bundle.languages || ['zh', 'en', 'tr'];

let passed = 0;
let failed = 0;
function check(name, ok, detail) {
    if (ok) {
        passed += 1;
        console.log(`PASS ${name}${detail ? ': ' + detail : ''}`);
    } else {
        failed += 1;
        console.log(`FAIL ${name}${detail ? ': ' + detail : ''}`);
    }
}

check('languages are zh/en/tr', JSON.stringify(langs) === JSON.stringify(['zh', 'en', 'tr']), langs.join(', '));
check('html lang mapping', bundle.htmlLang && bundle.htmlLang.zh === 'zh-CN' && bundle.htmlLang.en === 'en' && bundle.htmlLang.tr === 'tr',
    JSON.stringify(bundle.htmlLang));
check('locale mapping', bundle.locale && bundle.locale.zh === 'zh-CN' && bundle.locale.en === 'en-US' && bundle.locale.tr === 'tr-TR',
    JSON.stringify(bundle.locale));

const zhKeys = Object.keys(messages.zh || {});
console.log(`dictionary sizes: zh=${zhKeys.length}, en=${Object.keys(messages.en || {}).length}, tr=${Object.keys(messages.tr || {}).length}`);
for (const lang of langs) {
    const keys = Object.keys(messages[lang] || {});
    const missing = zhKeys.filter((key) => !keys.includes(key));
    const extra = keys.filter((key) => !zhKeys.includes(key));
    check(`${lang} key set matches zh`, missing.length === 0 && extra.length === 0,
        missing.length || extra.length ? `missing=[${missing.join(', ')}] extra=[${extra.join(', ')}]` : `${keys.length} keys`);
}

const placeholderRe = /\{[a-zA-Z0-9_]+\}/g;
let placeholderMismatch = 0;
for (const key of zhKeys) {
    const normalize = (value) => (String(value).match(placeholderRe) || []).sort().join(',');
    const base = normalize(messages.zh[key]);
    for (const lang of ['en', 'tr']) {
        if (normalize(messages[lang][key]) !== base) {
            placeholderMismatch += 1;
            console.log(`  placeholder mismatch ${lang}.${key}: zh=[${base}] ${lang}=[${normalize(messages[lang][key])}]`);
        }
    }
}
check('placeholders identical across locales', placeholderMismatch === 0, `${zhKeys.length} keys checked`);

const cjkRe = /[\u3400-\u9fff]/;
const chineseInTranslations = [];
for (const lang of ['en', 'tr']) {
    for (const key of zhKeys) {
        if (cjkRe.test(messages[lang][key])) chineseInTranslations.push(`${lang}.${key}`);
    }
}
check('no Chinese characters in en/tr values', chineseInTranslations.length === 0,
    chineseInTranslations.length ? chineseInTranslations.slice(0, 10).join(', ') : '0 values');

const appSource = fs.readFileSync(appPath, 'utf8');
const indexSource = fs.readFileSync(indexePath, 'utf8');

const usedKeys = new Set();
const literalCallRe = /\bt\(\s*'([^']+)'/g;
let match;
while ((match = literalCallRe.exec(appSource)) !== null) usedKeys.add(match[1]);
// emptyRow(colspan, 'key') is a small wrapper that resolves the key through t().
const emptyRowRe = /emptyRow\(\s*\d+\s*,\s*'([^']+)'\s*\)/g;
while ((match = emptyRowRe.exec(appSource)) !== null) usedKeys.add(match[1]);
const attrRe = /data-i18n(?:-placeholder|-aria)?="([^"]+)"/g;
let attrCount = 0;
while ((match = attrRe.exec(indexSource)) !== null) {
    usedKeys.add(match[1]);
    attrCount += 1;
}

const dynamicPrefixes = new Set();
const dynamicRe = /\bt\(\s*'([a-zA-Z]+\.)'\s*\+/g;
while ((match = dynamicRe.exec(appSource)) !== null) dynamicPrefixes.add(match[1]);
const enumPrefixRe = /enumLabel\(\s*'([a-zA-Z]+)'/g;
while ((match = enumPrefixRe.exec(appSource)) !== null) dynamicPrefixes.add(match[1] + '.');
// Groups passed as variables to enumLabel/badge are covered by these explicit prefixes.
for (const prefix of ['status.', 'decision.', 'exceptionType.', 'segment.', 'role.', 'qc.', 'inclusion.', 'source.', 'followSource.', 'metric.', 'shipMethod.']) {
    dynamicPrefixes.add(prefix);
}

const missingKeys = [...usedKeys].filter((key) => !zhKeys.includes(key));
check('all keys referenced by app.js/index.html exist in zh', missingKeys.length === 0,
    missingKeys.length ? missingKeys.join(', ') : `${usedKeys.size} keys used (${attrCount} data-i18n attributes)`);

const unusedKeys = zhKeys.filter((key) => !usedKeys.has(key) && ![...dynamicPrefixes].some((prefix) => key.startsWith(prefix)));
console.log(`used keys: ${usedKeys.size}, dictionary keys: ${zhKeys.length}, dynamic prefixes: ${[...dynamicPrefixes].join(' ')}`);
check('no unused dictionary keys', unusedKeys.length === 0, unusedKeys.length ? unusedKeys.slice(0, 20).join(', ') + (unusedKeys.length > 20 ? ' …' : '') : '0 unused');

// Hardcoded Chinese in rendering paths (comments are allowed).
const appNoComments = appSource
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/^\s*\/\/.*$/gm, '');
const chineseLines = appNoComments.split(/\r?\n/).map((line, i) => ({ line, i: i + 1 })).filter((entry) => cjkRe.test(entry.line));
check('no hardcoded Chinese in app.js outside comments', chineseLines.length === 0,
    chineseLines.length ? chineseLines.slice(0, 5).map((e) => `L${e.i}`).join(', ') : '0 lines');

// index.html: every Chinese text node must be inside a data-i18n element (or <title>), and
// Chinese attributes must be controlled by data-i18n-aria / data-i18n-placeholder.
const htmlNoScripts = indexSource.replace(/<script[\s\S]*?<\/script>/gi, '').replace(/<!--[\s\S]*?-->/g, '');
const badTextNodes = [];
const textRe = />([^<]*[\u3400-\u9fff][^<]*)</g;
while ((match = textRe.exec(htmlNoScripts)) !== null) {
    const before = htmlNoScripts.slice(0, match.index + 1);
    const openTag = before.slice(before.lastIndexOf('<'));
    const parent = openTag.match(/^<([a-zA-Z0-9]+)/);
    const tagName = parent ? parent[1].toLowerCase() : '';
    if (tagName === 'title') continue;
    // Language switch labels are native names (中文 / English / Türkçe) by design.
    if (/data-lang=/.test(openTag) && /lang-btn/.test(openTag)) continue;
    if (!/data-i18n=/.test(openTag)) badTextNodes.push(match[1].trim().slice(0, 30));
}
check('index.html Chinese text nodes are all data-i18n tagged', badTextNodes.length === 0,
    badTextNodes.length ? badTextNodes.join(' | ') : '0 untagged');

const badAttrs = [];
const attrHanRe = /<[^>]*>/g;
let tagMatch;
while ((tagMatch = attrHanRe.exec(htmlNoScripts)) !== null) {
    const tag = tagMatch[0];
    const attrHan = /(aria-label|placeholder|title)="([^"]*[\u3400-\u9fff][^"]*)"/g;
    let am;
    while ((am = attrHan.exec(tag)) !== null) {
        const name = am[1];
        let covered = false;
        if (name === 'aria-label') covered = /data-i18n-aria=/.test(tag);
        if (name === 'placeholder') covered = /data-i18n-placeholder=/.test(tag);
        if (name === 'title') covered = /data-i18n-title=/.test(tag);
        if (!covered) badAttrs.push(`${name}="${am[2]}"`);
    }
}
check('index.html Chinese attributes are all data-i18n controlled', badAttrs.length === 0,
    badAttrs.length ? badAttrs.join(' | ') : '0 untagged');

// index.html should keep the default Chinese baseline lang and not pull external frameworks.
const htmlLang = (indexSource.match(/<html[^>]*\blang="([^"]+)"/) || [])[1];
check('index.html baseline lang is zh-CN', htmlLang === 'zh-CN', String(htmlLang));
const external = [...indexSource.matchAll(/<(?:script|link)[^>]*(?:src|href)="(https?:\/\/[^"]+)"/g)].map((m) => m[1]);
check('index.html has no external CSS/JS frameworks', external.length === 0, external.join(', ') || 'only local /admin assets');
check('index.html loads i18n.js before app.js',
    indexSource.indexOf('/admin/i18n.js') > -1 && indexSource.indexOf('/admin/app.js') > indexSource.indexOf('/admin/i18n.js'));

console.log('---');
console.log(`RESULT: ${failed === 0 ? 'all admin i18n checks passed' : failed + ' check(s) failed'} (${passed} passed, ${failed} failed)`);
process.exit(failed === 0 ? 0 : 1);
