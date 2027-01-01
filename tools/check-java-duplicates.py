#!/usr/bin/env python3
"""
Pre-delivery guard for the Java sources: fails (exit code 1) if it finds

  * a duplicated `case` label (or a second `default`) inside the SAME switch   <- "error: duplicate case label"
  * the same method (name + parameter types) declared twice in the same class  <- "already defined"

Nested switches / nested and anonymous classes are checked separately, so a label repeated in a *different*
switch is fine. Pure Python 3, no dependencies, needs no Android SDK:

    python3 tools/check-java-duplicates.py                # checks app/src/main/java
    python3 tools/check-java-duplicates.py path/to/dir    # or any folder / file

Run it (and, when a JDK is available, tools/check-java-compile.sh) before handing over or releasing any version.
Duplicate fields and local variables are caught by the real compiler (javac: "already defined").
"""
import os, re, sys

TOKEN = re.compile(r'''
    (?P<comment>//[^\n]*|/\*.*?\*/)
  | (?P<tblock>"""(?:\\.|[^\\])*?""")
  | (?P<string>"(?:\\.|[^"\\\n])*")
  | (?P<char>'(?:\\.|[^'\\\n])+')
  | (?P<ident>[A-Za-z_$][A-Za-z0-9_$]*)
  | (?P<number>\d[\w.]*)
  | (?P<op>->|::|.)
''', re.S | re.X)


def tokenize(src):
    toks, line = [], 1
    for m in TOKEN.finditer(src):
        kind, text = m.lastgroup, m.group()
        if kind not in ("comment",) and not text.isspace():
            toks.append((kind, text, line))
        line += text.count("\n")
    return toks


def match_close(toks, i, open_c, close_c):
    depth = 0
    for j in range(i, len(toks)):
        t = toks[j][1]
        if toks[j][0] == "op":
            if t == open_c: depth += 1
            elif t == close_c:
                depth -= 1
                if depth == 0: return j
    return len(toks) - 1


def check_switches(toks, path, problems):
    for i, (k, t, line) in enumerate(toks):
        if k != "ident" or t != "switch" or i + 1 >= len(toks) or toks[i + 1][1] != "(":
            continue
        close = match_close(toks, i + 1, "(", ")")
        if close + 1 >= len(toks) or toks[close + 1][1] != "{":
            continue
        end = match_close(toks, close + 1, "{", "}")
        seen, depth, j = {}, 0, close + 1
        while j <= end:
            kind, text, ln = toks[j]
            if kind == "op" and text in "{(":
                depth += 1
            elif kind == "op" and text in "})":
                depth -= 1
            elif depth == 1 and kind == "ident" and text in ("case", "default"):
                if text == "default":
                    label, nxt = "default", j + 1
                else:  # collect the label(s) up to ':' or '->' at nesting level 0
                    parts, cur, lvl, nxt = [], [], 0, j + 1
                    while nxt <= end:
                        kk, tt, _ = toks[nxt]
                        if kk == "op" and tt in "([{": lvl += 1
                        elif kk == "op" and tt in ")]}": lvl -= 1
                        if lvl == 0 and kk == "op" and tt in (":", "->"): break
                        if lvl == 0 and kk == "op" and tt == ",": parts.append(" ".join(cur)); cur = []
                        else: cur.append(tt)
                        nxt += 1
                    parts.append(" ".join(cur))
                    for p in parts:
                        if p in seen:
                            problems.append("%s:%d: duplicate case label %s in the switch that starts at line %d (first used at line %d)" % (path, ln, p, line, seen[p]))
                        else:
                            seen[p] = ln
                    j = nxt
                    continue
                if label in seen:
                    problems.append("%s:%d: second 'default' in the switch that starts at line %d (first at line %d)" % (path, ln, line, seen[label]))
                else:
                    seen[label] = ln
            j += 1


CLASS_KW = ("class", "interface", "enum", "record")


def split_params(toks, a, b):
    """Parameter TYPES (names, 'final' and annotations dropped) of the tokens between a and b."""
    params, cur, lvl = [], [], 0
    for k, t, _ in toks[a:b]:
        if k == "op" and t in "<([": lvl += 1
        elif k == "op" and t in ">)]": lvl -= 1
        if k == "op" and t == "," and lvl == 0: params.append(cur); cur = []
        else: cur.append(t)
    if cur: params.append(cur)
    out = []
    for p in params:
        p = [x for x in p if x not in ("final", "@")]
        out.append("".join(p[:-1]) if len(p) > 1 else "".join(p))
    return tuple(out)


def check_methods(toks, path, problems):
    # class bodies: for every `class|interface|enum|record Name ... {` collect member methods at depth 1
    for i, (k, t, line) in enumerate(toks):
        if k != "ident" or t not in CLASS_KW or i + 1 >= len(toks) or toks[i + 1][0] != "ident":
            continue
        if i > 0 and toks[i - 1][1] == ".":  # Foo.class
            continue
        j = i + 2
        while j < len(toks) and toks[j][1] != "{": j += 1
        if j >= len(toks): continue
        end, depth, seen = match_close(toks, j, "{", "}"), 0, {}
        stmt_start = j + 1
        m = j
        while m <= end:
            kind, text, ln = toks[m]
            if kind == "op" and text == "{":
                if depth == 1:
                    # a method body if the tokens before '{' look like `name ( ... ) [throws X]`
                    k2 = m - 1
                    while k2 > stmt_start and toks[k2][1] != ")" and toks[k2][1] not in (";", "=", "}", "{"): k2 -= 1
                    if toks[k2][1] == ")":
                        o, lvl = k2, 0
                        while o >= stmt_start:
                            if toks[o][1] == ")": lvl += 1
                            elif toks[o][1] == "(":
                                lvl -= 1
                                if lvl == 0: break
                            o -= 1
                        # `x = new Foo() {` / `new Foo() {` is an anonymous class, not a method declaration
                        is_anon = any(toks[q][1] == "=" for q in range(stmt_start, o)) or (o >= 2 and toks[o - 2][1] == "new")
                        if not is_anon and o > stmt_start and toks[o - 1][0] == "ident" and toks[o - 1][1] not in ("if", "for", "while", "switch", "catch", "synchronized", "new", "return"):
                            sig = (toks[o - 1][1], split_params(toks, o + 1, k2))
                            if sig in seen:
                                problems.append("%s:%d: method %s(%s) is declared twice in the same class (first at line %d)" % (path, toks[o - 1][2], sig[0], ", ".join(sig[1]), seen[sig]))
                            else:
                                seen[sig] = toks[o - 1][2]
                    # skip the whole body, then start a new member
                    m = match_close(toks, m, "{", "}")
                    stmt_start = m + 1
                    m += 1
                    continue
                depth += 1
            elif kind == "op" and text == "}":
                depth -= 1
            elif kind == "op" and text == ";" and depth == 1:
                stmt_start = m + 1
            m += 1


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "java")
    files = [root] if os.path.isfile(root) else sorted(os.path.join(d, f) for d, _, fs in os.walk(root) for f in fs if f.endswith(".java"))
    problems = []
    for f in files:
        toks = tokenize(open(f, encoding="utf-8", errors="replace").read())
        check_switches(toks, os.path.relpath(f), problems)
        check_methods(toks, os.path.relpath(f), problems)
    print("Checked %d Java file(s)." % len(files))
    if problems:
        print("\n".join(problems)); print("FAILED: %d problem(s)." % len(problems)); return 1
    print("OK: no duplicate case labels and no duplicate methods."); return 0


if __name__ == "__main__":
    sys.exit(main())
