#!/usr/bin/env python3
"""Copies tools/widget-preview.js into app/src/main/assets/www/index.html between the WGPREV markers (first run: before the live-data block)."""
import os
H = os.path.dirname(__file__)
P = os.path.join(H, "..", "app", "src", "main", "assets", "www", "index.html")
s = open(P, encoding="utf-8").read(); js = open(os.path.join(H, "widget-preview.js"), encoding="utf-8").read()
B, E, NEXT = "/*WGPREV-BEGIN*/", "/*WGPREV-END*/", "\n/* ===== معاينة شكل كل أداة داخل التطبيق"
if B in s:
    i, j = s.index(B), s.index(E) + len(E)
else:
    i, j = s.index("var WGI="), s.index(NEXT)
s = s[:i] + B + "\n" + js + "\n" + E + s[j:]
open(P, "w", encoding="utf-8").write(s); print("injected")
