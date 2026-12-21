#!/usr/bin/env python3
"""Audit Android i18n resources for RiPick.

Checks:
  1. values / values-zh / values-tr translated key sets are identical, with an
     explicit allow-list of fixed-English language-selector keys that live only
     in values/ and intentionally fall back to English in every locale.
  2. Every format placeholder is identical across the three locales.
  3. No locale is missing a translation that is still byte-identical to English
     (a curated allow-list covers SKUs, numbers, format-only keys and "Model").
  4. No hardcoded UI copy: layout text/hint/contentDescription literals and Java
     setText/setTitle/setMessage/Toast literals, plus raw CJK in Java sources.
  5. Every @string/... and R.string.... reference resolves in all locales.

Usage: python scripts/check-android-i18n.py
Exit code 0 when all checks pass, 1 otherwise.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
RES = os.path.join(ROOT, 'android', 'app', 'src', 'main', 'res')
JAVA = os.path.join(ROOT, 'android', 'app', 'src', 'main', 'java')

LOCALES = [('en', 'values'), ('zh', 'values-zh'), ('tr', 'values-tr')]

# Keys legitimately identical to English in another locale:
# proper nouns, SKUs/codes, format-only strings and "Model".
SAME_AS_EN_ALLOWED = {
    'app_name', 'register_area_code_hint', 'register_phone_hint', 'sku', 'moq_short',
    'label_model', 'label_model_required', 'price_per_unit', 'quote_version_line',
    'product_version_line', 'version_short', 'version_title_line', 'discount_value',
    'author_with_role', 'hint_email_example',
}

# Language-selector copy is fixed English by product requirement. It is defined
# only in the base values/strings.xml, so every locale falls back to it; these
# keys are therefore deliberately absent from values-zh / values-tr.
FIXED_ENGLISH_KEYS = {
    'language_picker_title', 'language_row_label',
    'language_option_follow_system', 'language_option_en', 'language_option_zh',
    'language_option_tr',
    'language_short_en', 'language_short_zh', 'language_short_tr',
    'language_button_desc',
}

# Keys whose raw Chinese text is expected in non-zh files (none at present).
CJK_ALLOWED_IN_OTHER_LOCALES = set()

# Numeric step markers 01..04 in activity_demand_create.xml are geometry labels,
# not translatable copy.
ALLOWED_LITERAL_TEXTS = {'01', '02', '03', '04'}

UI_METHODS = re.compile(
    r'\.(?:setText|setTitle|setMessage|setHint|setContentDescription)\s*\(\s*"([^"]*)"(?!\s*\.)')
TOAST_LITERAL = re.compile(
    r'Toast\.makeText\s*\([^;]*?,\s*"([^"]*)"')
BUTTON_LITERAL = re.compile(
    r'\.set(?:Positive|Negative|Neutral)Button\s*\(\s*"([^"]*)"')
CJK = re.compile(r'[\u4e00-\u9fff]')
PLACEHOLDER = re.compile(r'%(?:\d+\$)?[sd]')
STRING_REF_XML = re.compile(r'@string/([A-Za-z0-9_]+)')
STRING_REF_JAVA = re.compile(r'R\.string\.([A-Za-z0-9_]+)')
LAYOUT_LITERAL = re.compile(r'android:(?:text|hint|contentDescription)="([^"]*)"')


def is_ui_copy(literal):
    """True for translatable copy; symbols like '-' or '@' and pure numbers pass."""
    return re.search(r'[A-Za-z\u4e00-\u9fff]{2,}', literal) is not None


def fail(errors, msg):
    errors.append(msg)
    print('FAIL ' + msg)


def warn(msg):
    print('WARN ' + msg)


def parse_strings(path):
    tree = ET.parse(path)
    out = {}
    for node in tree.getroot().findall('string'):
        name = node.attrib['name']
        text = ''.join(node.itertext())
        out[name] = text
    return out


def main():
    errors = []
    tables = {}
    for code, folder in LOCALES:
        path = os.path.join(RES, folder, 'strings.xml')
        if not os.path.exists(path):
            fail(errors, 'missing %s' % path)
            continue
        tables[code] = parse_strings(path)
        print('locale %-2s (%s): %d keys' % (code, folder, len(tables[code])))

    base = tables['en']
    keysets = {code: set(tables[code]) for code in tables}
    missing_fixed = sorted(FIXED_ENGLISH_KEYS - keysets['en'])
    if missing_fixed:
        fail(errors, 'fixed-English keys missing from values/: %s' % missing_fixed)
    leaked_fixed = sorted(FIXED_ENGLISH_KEYS & (keysets['zh'] | keysets['tr']))
    if leaked_fixed:
        fail(errors, 'fixed-English keys must not be translated in values-zh/tr: %s' % leaked_fixed)
    if not missing_fixed and not leaked_fixed:
        common = sorted(keysets['en'] - FIXED_ENGLISH_KEYS)
        print('PASS fixed-English keys live only in base values/: %s'
              % ', '.join(sorted(FIXED_ENGLISH_KEYS)))
        print('PASS %d translated keys are shared across en/zh/tr' % len(common))

    for code in ('zh', 'tr'):
        missing = sorted((keysets['en'] - keysets[code]) - FIXED_ENGLISH_KEYS)
        extra = sorted(keysets[code] - keysets['en'])
        if missing or extra:
            fail(errors, '%s key mismatch: missing=%s extra=%s' % (code, missing, extra))
        else:
            print('PASS %s key set matches en apart from fixed-English fallbacks (%d keys)'
                  % (code, len(keysets[code])))

    placeholder_issues = 0
    for key in sorted(keysets['en']):
        base_ph = sorted(PLACEHOLDER.findall(base[key]))
        if not base[key].strip():
            fail(errors, 'empty value for %s in en' % key)
        for code in ('zh', 'tr'):
            if key not in tables[code]:
                # Fixed-English keys only exist in base values/ and fall back as-is.
                if key not in FIXED_ENGLISH_KEYS:
                    fail(errors, 'missing key %s in %s' % (key, code))
                continue
            ph = sorted(PLACEHOLDER.findall(tables[code][key]))
            if ph != base_ph:
                fail(errors, 'placeholder mismatch %s in %s: en=%s %s=%s'
                     % (key, code, base_ph, code, ph))
                placeholder_issues += 1
            if not tables[code][key].strip():
                fail(errors, 'empty value for %s in %s' % (key, code))
    if placeholder_issues == 0:
        print('PASS format placeholders identical across locales')

    identical = 0
    for code in ('zh', 'tr'):
        for key in sorted(keysets['en']):
            if key not in tables[code] or key in SAME_AS_EN_ALLOWED:
                continue
            # Pure format/symbol/number strings carry no prose to translate.
            if not re.search(r'[A-Za-z]{3,}', re.sub(r'%[0-9$]*[sd]', '', base[key])):
                continue
            if tables[code][key] == base[key]:
                fail(errors, 'untranslated %s in %s still equals English: %r'
                     % (key, code, base[key]))
                identical += 1
    if identical == 0:
        print('PASS no unexpected untranslated values identical to English')

    raw_cjk_other = 0
    for code in ('en', 'tr'):
        for key, value in tables[code].items():
            if CJK.search(value) and key not in CJK_ALLOWED_IN_OTHER_LOCALES:
                fail(errors, 'raw CJK in %s value %s: %r' % (code, key, value))
                raw_cjk_other += 1
    if raw_cjk_other == 0:
        print('PASS no stray Chinese in en/tr string values')

    layout_literals = 0
    for dirpath, _, files in os.walk(os.path.join(RES, 'layout')):
        for name in files:
            if not name.endswith('.xml'):
                continue
            path = os.path.join(dirpath, name)
            text = open(path, encoding='utf-8').read()
            for literal in LAYOUT_LITERAL.findall(text):
                literal = literal.strip()
                if not literal or literal.startswith('@') or literal in ALLOWED_LITERAL_TEXTS:
                    continue
                fail(errors, 'hardcoded layout text in %s: %r' % (name, literal))
                layout_literals += 1
    if layout_literals == 0:
        print('PASS no hardcoded layout text/hint/contentDescription')

    java_cjk = 0
    java_ui_literals = 0
    for dirpath, _, files in os.walk(JAVA):
        for name in files:
            if not name.endswith('.java'):
                continue
            path = os.path.join(dirpath, name)
            lines = open(path, encoding='utf-8').read().splitlines()
            for lineno, line in enumerate(lines, 1):
                if CJK.search(line):
                    fail(errors, 'raw CJK in %s:%d: %s' % (name, lineno, line.strip()))
                    java_cjk += 1
                for pattern in (UI_METHODS, BUTTON_LITERAL):
                    for literal in pattern.findall(line):
                        if is_ui_copy(literal):
                            fail(errors, 'hardcoded UI literal %s:%d: %r'
                                 % (name, lineno, literal))
                            java_ui_literals += 1
                for literal in TOAST_LITERAL.findall(line):
                    if is_ui_copy(literal):
                        fail(errors, 'hardcoded toast literal %s:%d: %r'
                             % (name, lineno, literal))
                        java_ui_literals += 1
    if java_cjk == 0:
        print('PASS no raw Chinese characters in Java sources')
    if java_ui_literals == 0:
        print('PASS no hardcoded Java setText/title/message/toast literals')

    unresolved = 0
    referenced = set()
    for dirpath, _, files in os.walk(RES):
        for name in files:
            if not name.endswith('.xml'):
                continue
            text = open(os.path.join(dirpath, name), encoding='utf-8').read()
            referenced.update(STRING_REF_XML.findall(text))
    for dirpath, _, files in os.walk(JAVA):
        for name in files:
            if not name.endswith('.java'):
                continue
            text = open(os.path.join(dirpath, name), encoding='utf-8').read()
            referenced.update(STRING_REF_JAVA.findall(text))
    for key in sorted(referenced):
        if key in FIXED_ENGLISH_KEYS:
            # Fixed-English copy resolves from the base values/ fallback in every locale.
            if key not in tables['en']:
                fail(errors, 'missing fixed-English referenced string %s in en' % key)
                unresolved += 1
            continue
        for code in ('en', 'zh', 'tr'):
            if key not in tables[code]:
                fail(errors, 'missing referenced string %s in %s' % (key, code))
                unresolved += 1
    if unresolved == 0:
        print('PASS all %d referenced string keys resolve in all locales' % len(referenced))

    print('---')
    if errors:
        print('RESULT: %d issue(s) found' % len(errors))
        return 1
    print('RESULT: all i18n checks passed')
    return 0


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    sys.exit(main())
