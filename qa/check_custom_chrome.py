#!/usr/bin/env python3
"""Fail if app code directly creates a platform alert / toast. Android-owned permission,
file-selection and notification infrastructure are intentionally not replaced or banned."""
from pathlib import Path
import re, sys
base = Path(__file__).resolve().parents[1] / 'src' / 'main' / 'java'
banned = {
    'stock dialog builder': r'\bnew\s+(?:(?:android\.app|androidx\.appcompat\.app)\.)?AlertDialog\s*\.\s*Builder\s*\(',
    'stock date/time/progress popup': r'\bnew\s+(?:android\.app\.)?(?:DatePickerDialog|TimePickerDialog|ProgressDialog)\s*\(',
    'OS toast used for an app message': r'\b(?:android\.widget\.)?Toast\s*\.\s*makeText\s*\(',
}
issues=[]; files=list(sorted(base.rglob('*.java')))
for file in files:
    raw=file.read_text(encoding='UTF-8')
    # Ignore comments and literals, but preserve line numbers for useful diagnostics.
    raw=re.sub(r'//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', lambda m: ''.join('\n' if c=='\n' else ' ' for c in m.group()),raw)
    for what,pattern in banned.items():
        for match in re.finditer(pattern,raw):
            issues.append(f'{file.name}:{1+raw.count(chr(10),0,match.start())}: {what}')
if not files: sys.exit('No application source to inspect')
if issues: sys.exit('\n'.join(issues))
print(f'Custom modal / temporary-message source audit passed across {len(files)} production Java files.')
