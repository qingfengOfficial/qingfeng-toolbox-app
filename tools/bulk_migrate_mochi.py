#!/usr/bin/env python3
"""R139 一次性批量迁移剩余页面的旧控件到 mochi-compose 控件（静态 + 编译校验配套）。"""
from pathlib import Path
import re, sys

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java/com/toolbox/allinone"

def find_matching(s, start):
    # start points at '(' or '{'
    open_ch = s[start]; close_ch = {'(': ')', '{': '}', '[': ']'}[open_ch]
    depth = 0; i = start; n = len(s)
    while i < n:
        c = s[i]
        if s.startswith('//', i):
            j = s.find('\n', i); i = n if j < 0 else j + 1; continue
        if s.startswith('/*', i):
            j = s.find('*/', i + 2); i = n if j < 0 else j + 2; continue
        if s.startswith('"""', i):
            j = s.find('"""', i + 3); i = n if j < 0 else j + 3; continue
        if c == '"':
            i += 1
            while i < n:
                if s[i] == '\\': i += 2; continue
                if s[i] == '"': i += 1; break
                i += 1
            continue
        if c == "'":
            i += 1
            while i < n:
                if s[i] == '\\': i += 2; continue
                if s[i] == "'": i += 1; break
                i += 1
            continue
        if c == open_ch: depth += 1
        elif c == close_ch:
            depth -= 1
            if depth == 0: return i
        i += 1
    return -1

def split_top(s):
    out = []; cur = []; dp = db = dk = 0; i = 0; n = len(s)
    while i < n:
        c = s[i]
        if s.startswith('//', i):
            j = s.find('\n', i); j = n if j < 0 else j; cur.append(s[i:j]); i = j; continue
        if s.startswith('/*', i):
            j = s.find('*/', i + 2); j = n - 2 if j < 0 else j; cur.append(s[i:j+2]); i = j + 2; continue
        if s.startswith('"""', i):
            j = s.find('"""', i + 3); j = n - 3 if j < 0 else j; cur.append(s[i:j+3]); i = j + 3; continue
        if c == '"':
            j = i + 1
            while j < n:
                if s[j] == '\\': j += 2; continue
                if s[j] == '"': j += 1; break
                j += 1
            cur.append(s[i:j]); i = j; continue
        if c == "'":
            j = i + 1
            while j < n:
                if s[j] == '\\': j += 2; continue
                if s[j] == "'": j += 1; break
                j += 1
            cur.append(s[i:j]); i = j; continue
        if c == '(': dp += 1
        elif c == ')': dp -= 1
        elif c == '{': db += 1
        elif c == '}': db -= 1
        elif c == '[': dk += 1
        elif c == ']': dk -= 1
        if c == ',' and dp == 0 and db == 0 and dk == 0:
            out.append(''.join(cur).strip()); cur = []; i += 1; continue
        cur.append(c); i += 1
    tail = ''.join(cur).strip()
    if tail: out.append(tail)
    return out

def split_arg(a):
    # find top-level single '=' (not ==, !=, <=, >=, =>)
    dp = db = dk = 0; i = 0; n = len(a); in_str = None
    while i < n:
        c = a[i]
        if in_str:
            if c == '\\': i += 2; continue
            if c == in_str: in_str = None
            i += 1; continue
        if c in '"\'':
            in_str = c; i += 1; continue
        if c == '(': dp += 1
        elif c == ')': dp -= 1
        elif c == '{': db += 1
        elif c == '}': db -= 1
        elif c == '[': dk += 1
        elif c == ']': dk -= 1
        elif c == '=' and dp == 0 and db == 0 and dk == 0:
            prev = a[i-1] if i > 0 else ''
            nxt = a[i+1] if i+1 < n else ''
            if prev not in '<>!=' and nxt != '=' and nxt != '>':
                return a[:i].strip(), a[i+1:].strip()
        i += 1
    return None, a.strip()

def extract_text_expr(v):
    v = v.strip()
    # strip trailing lambda braces
    if v.startswith('{'):
        end = find_matching(v, 0)
        if end < 0: return None
        v = v[1:end].strip()
    m = re.search(r'\bText\s*\(', v)
    if not m:
        return None
    op = m.end() - 1
    cl = find_matching(v, op)
    if cl < 0: return None
    args = split_top(v[op+1:cl])
    if not args: return None
    name, val = split_arg(args[0])
    if name is not None: return None
    return val

def extract_plain_text(v):
    v = v.strip()
    if v in ('null',): return None
    if v.startswith('{'):
        return extract_text_expr(v)
    return v

def parse_args(raw):
    named = {}; pos = []
    for a in split_top(raw):
        k, v = split_arg(a)
        if k is None: pos.append(v)
        else: named[k] = v
    return named, pos

def transform_call(kind, raw, indent=''):
    named, pos = parse_args(raw)
    if kind == 'NativeSurfaceCard':
        if 'onClick' in named or len(pos) > 1: return None
        return 'MochiListCard(' + raw + ')'
    if kind in ('FilterChip', 'AssistChip'):
        # positional support: label, selected, onClick ... not worth; skip
        if pos: return None
        unsupported = set(named) - {'label','selected','onClick','modifier','enabled','leadingIcon'}
        if unsupported: return None
        if 'label' not in named or 'onClick' not in named: return None
        label = extract_text_expr(named['label'])
        if label is None: return None
        parts = [f'label = {label}']
        if kind == 'FilterChip':
            if 'selected' not in named: return None
            parts.append(f"selected = {named['selected']}")
        else:
            parts.append('selected = false')
        parts.append(f"onClick = {named['onClick']}")
        for k in ('modifier','enabled','leadingIcon'):
            if k in named: parts.append(f'{k} = {named[k]}')
        return 'MochiChip(\n' + ''.join(f'{indent}    {p},\n' for p in parts) + f'{indent})'
    if kind == 'OutlinedTextField':
        if len(pos) > 3: return None
        if len(pos) >= 1: named.setdefault('value', pos[0])
        if len(pos) >= 2: named.setdefault('onValueChange', pos[1])
        if len(pos) >= 3: named.setdefault('modifier', pos[2])
        unsupported = set(named) - {'value','onValueChange','modifier','enabled','placeholder','label','leadingIcon','trailingIcon','singleLine','maxLines','minLines','isError','visualTransformation','keyboardOptions','keyboardActions','shape','textStyle','supportingText'}
        if unsupported: return None
        if 'value' not in named or 'onValueChange' not in named: return None
        parts = [f"value = {named['value']}", f"onValueChange = {named['onValueChange']}"]
        if 'modifier' in named: parts.append(f"modifier = {named['modifier']}")
        ph = None
        if 'placeholder' in named: ph = extract_plain_text(named['placeholder'])
        if ph is None and 'label' in named: ph = extract_plain_text(named['label'])
        if ph is not None and ph != '""': parts.append(f'placeholder = {ph}')
        if 'enabled' in named: parts.append(f"enabled = {named['enabled']}")
        sl = named.get('singleLine', 'false')
        parts.append(f'singleLine = {sl}')
        if sl.strip() != 'true' and 'maxLines' in named:
            parts.append(f"maxLines = {named['maxLines']}")
        if 'visualTransformation' in named:
            vt = named['visualTransformation']
            if 'PasswordVisualTransformation' in vt:
                parts.append('secure = true')
            elif 'VisualTransformation.None' in vt:
                pass
            else:
                return None
        if 'isError' in named:
            parts.append(f'error = if ({named["isError"]}) "输入有误" else null')
        if 'supportingText' in named:
            st = extract_plain_text(named['supportingText'])
            if st is None: return None
            parts.append(f'supportingText = {st}')
        if 'leadingIcon' in named: parts.append(f"leading = {named['leadingIcon']}")
        if 'trailingIcon' in named:
            parts.append(f"trailing = {named['trailingIcon']}")
            parts.append('clearButton = false')
        for k_out, k_in in (('keyboardOptions','keyboardOptions'),('keyboardActions','keyboardActions'),('shape','shape'),('textStyle','textStyle')):
            if k_in in named: parts.append(f'{k_out} = {named[k_in]}')
        return 'MochiTextField(\n' + ''.join(f'{indent}    {p},\n' for p in parts) + f'{indent})'
    return None

PAT = re.compile(r'(?:androidx\.compose\.material3\.)?(NativeSurfaceCard|OutlinedTextField|FilterChip|AssistChip)\(')

def add_import(s, imp):
    line = f'import {imp}\n'
    if line in s: return s
    # insert after last import before first non-import
    m = list(re.finditer(r'^import .*$', s, re.M))
    if not m: return s
    idx = m[-1].end()
    return s[:idx] + '\n' + line + s[idx:]

def process_file(p):
    s = p.read_text()
    orig = s
    counts = {'N':0,'O':0,'F':0,'A':0}; skipped = {'N':0,'O':0,'F':0,'A':0}
    changed = {'MochiListCard':False,'MochiChip':False,'MochiTextField':False}
    # process matches right-to-left
    matches = list(PAT.finditer(s))
    for m in reversed(matches):
        kind = m.group(1)
        op = m.end() - 1
        cl = find_matching(s, op)
        if cl < 0: continue
        raw = s[op+1:cl]
        # indent from line start to match
        ls = s.rfind('\n', 0, m.start()) + 1
        indent = re.match(r'[ \t]*', s[ls:m.start()]).group(0)
        rep = transform_call(kind, raw, indent)
        if rep is None:
            skipped[{'NativeSurfaceCard':'N','OutlinedTextField':'O','FilterChip':'F','AssistChip':'A'}[kind]] += 1
            continue
        counts[{'NativeSurfaceCard':'N','OutlinedTextField':'O','FilterChip':'F','AssistChip':'A'}[kind]] += 1
        s = s[:m.start()] + rep + s[cl+1:]
        if kind == 'NativeSurfaceCard': changed['MochiListCard']=True
        elif kind in ('FilterChip','AssistChip'): changed['MochiChip']=True
        else: changed['MochiTextField']=True
    if s == orig: return counts, skipped
    # remove old imports only when no occurrence of old symbol call remains
    for old_imp in ['import com.toolbox.allinone.ui.theme.NativeSurfaceCard\n',
                    'import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip\n',
                    'import com.toolbox.allinone.ui.theme.QfFilterChip\n',
                    'import androidx.compose.material3.OutlinedTextField\n',
                    'import androidx.compose.material3.FilterChip\n',
                    'import androidx.compose.material3.AssistChip\n']:
        sym = old_imp.split('.')[-1].strip().split(' as ')[0].strip()
        # if alias, actual symbol in code is FilterChip
        if ' as FilterChip' in old_imp: sym = 'FilterChip'
        if old_imp in s and not re.search(r'(?<![A-Za-z0-9_])'+re.escape(sym)+r'\(', s.replace(old_imp,'')):
            s = s.replace(old_imp, '')
    if changed['MochiListCard'] and 'MochiListCard(' in s:
        s = add_import(s, 'ui.feice.mochi.list.MochiListCard')
    if changed['MochiChip'] and 'MochiChip(' in s:
        s = add_import(s, 'ui.feice.mochi.basic.MochiChip')
    if changed['MochiTextField'] and 'MochiTextField(' in s:
        s = add_import(s, 'ui.feice.mochi.basic.MochiTextField')
    if s != orig:
        p.write_text(s)
    return counts, skipped

def main():
    total = {'N':0,'O':0,'F':0,'A':0}; skip_total = {'N':0,'O':0,'F':0,'A':0}
    touched = 0; skip_files = []
    for p in sorted(ROOT.rglob('*.kt')):
        c, sk = process_file(p)
        if sum(c.values()):
            touched += 1
            for k in total: total[k] += c[k]
        if sum(sk.values()):
            skip_files.append((str(p.relative_to(ROOT)), sk))
        for k in skip_total: skip_total[k] += sk[k]
    print('touched files:', touched)
    print('replaced:', total)
    print('skipped:', skip_total, 'files:', len(skip_files))
    for f, sk in skip_files[:60]: print('SKIP', f, sk)

if __name__ == '__main__':
    main()
