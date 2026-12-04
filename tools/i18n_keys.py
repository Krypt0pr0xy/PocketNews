#!/usr/bin/env python3
"""Lists all UI text keys: tr("…") calls plus enum labels (Category, Leaning, Country, ThemeMode, Blindspot)
and translatable data names. Usage: tools/i18n_keys.py  (prints one key per line)"""
import re, glob, os
root = os.path.join(os.path.dirname(__file__), '..', 'shared', 'src', 'commonMain', 'kotlin')
keys = []
def add(k):
    if k not in keys: keys.append(k)
for f in sorted(glob.glob(root + '/**/*.kt', recursive=True)):
    if os.path.basename(f).startswith('I18n'): continue
    s = open(f, encoding='utf-8').read()
    for m in re.finditer(r'\btr\(\s*"((?:[^"\\]|\\.)*)"', s):
        add(m.group(1).replace('\\"', '"').replace('\\$', '$'))
    if f.endswith('Model.kt') or f.endswith('Store.kt'):
        for m in re.finditer(r'\b[A-Z][A-Z_]+\((?:-?\d+, )?"([^"]+)"(?:, "([^"]*)")?', s):
            add(m.group(1))
            if m.group(2) and not re.match(r'^[A-Z]{0,3}$', m.group(2)): add(m.group(2))
for k in ["Der Franken", "Der Euro", "Der Dollar", "Das Pfund", "Öl (Brent)", "Gold", "Bitcoin", "Top-News", "Dein Tagesbericht"]:
    add(k)
print('\n'.join(keys))
