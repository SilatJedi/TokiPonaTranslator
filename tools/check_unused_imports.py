#!/usr/bin/env python3
"""Find or remove unused Kotlin imports.

    python3 tools/check_unused_imports.py --check $(git ls-files '*.kt')   # report; exit 1 if any (CI)
    python3 tools/check_unused_imports.py <files>                          # remove them in place

An import counts as used if its simple name (or alias) appears in code or in a KDoc [link];
a mention in a comment or a string does not count. Operator imports that Kotlin calls
implicitly (getValue/setValue for `by`, etc.) count as used when that syntax appears."""
import re, sys
# operator functions Kotlin calls without naming them: import name -> syntax that uses it
IMPLICIT = {
    'getValue': r'\bby\b', 'setValue': r'\bby\b', 'provideDelegate': r'\bby\b',
    'iterator': r'\bfor\s*\(', 'contains': r'\bin\b', 'invoke': r'\w\s*\(',
    'plus': r'\+', 'minus': r'-', 'times': r'\*', 'div': r'/', 'rangeTo': r'\.\.', 'compareTo': r'[<>]',
    'get': r'\w\[', 'set': r'\w\[[^\]]*\]\s*=', 'unaryMinus': r'-', 'not': r'!',
}
check = '--check' in sys.argv
found = 0
for p in [a for a in sys.argv[1:] if a.endswith('.kt')]:
    src = open(p).read(); lines = src.split('\n')
    body = '\n'.join(l for l in lines if not l.startswith('import '))
    # drop line comments and non-KDoc text so a word in a comment doesn't count, but keep [Links]
    code = re.sub(r'//[^\n]*', '', body)
    code = re.sub(r'/\*.*?\*/', lambda m: ' '.join(re.findall(r'\[[\w.]+\]', m.group(0))), code, flags=re.S)
    code = re.sub(r'"(?:[^"\\\n]|\\.)*"', lambda m: ' '.join(re.findall(r'\$\{[^}]*\}|\$\w+', m.group(0))), code)
    keep = []
    for l in lines:
        m = re.match(r'import ([\w.]+)(?: as (\w+))?\s*$', l)
        if m and not m.group(1).endswith('*'):
            name = m.group(2) or m.group(1).rsplit('.', 1)[1]
            implicit = IMPLICIT.get(name)
            if implicit and re.search(implicit, code):
                keep.append(l); continue
            if not re.search(r'(?<![\w])' + re.escape(name) + r'(?!\w)', code):
                print(f'{p}: unused {l[7:]}'); found += 1
                if not check: continue
        keep.append(l)
    if not check:
        out = re.sub(r'(\nimport [^\n]+)\n\n\n+', r'\1\n\n', '\n'.join(keep))
        out = re.sub(r'^(package [^\n]+\n)\n\n+', r'\1\n', out)
        if out != src: open(p, 'w').write(out)
sys.exit(1 if check and found else 0)
