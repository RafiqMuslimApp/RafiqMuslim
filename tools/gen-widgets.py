#!/usr/bin/env python3
"""Generates the home-screen widget resources (vector icons + layouts) so every widget shares one design language.
Run from the project root:  python3 tools/gen-widgets.py
Outputs: app/src/main/res/drawable/ic_wh_*.xml, wx_*.xml, layout/widget_*.xml and tools/widget-icons.json (SVG twins used by the in-app gallery)."""
import json, os, re

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

# ------------------------------------------------------------------ icons (24x24 viewport)
CLOUD = "M6.5,19A4,4 0 0 1 6.2,11.03A5.5,5.5 0 0 1 16.9,9.6A4.7,4.7 0 0 1 17.5,19Z"
SUN = "M7,12a5,5 0 1,0 10,0a5,5 0 1,0 -10,0z"
RAYS = "M12,2.2v3 M12,18.8v3 M2.2,12h3 M18.8,12h3 M5.1,5.1l2.1,2.1 M16.8,16.8l2.1,2.1 M5.1,18.9l2.1,-2.1 M16.8,7.2l2.1,-2.1"
GOLD, CLD, CLD_S = "#FFC93C", "#EAF1F5", "#7E95A4"


def circles(pts, r):
    return "".join("M%g,%ga%g,%g 0 1,0 %g,0a%g,%g 0 1,0 -%g,0z" % (x - r, y, r, r, 2 * r, r, r, 2 * r) for x, y in pts)


def P(d, fill=None, stroke=None, sw=1.0, evenodd=False):
    return {"d": d, "fill": fill, "stroke": stroke, "sw": sw, "eo": evenodd}


def G(items, s=1.0, tx=0.0, ty=0.0):
    return {"g": items, "s": s, "tx": tx, "ty": ty}


def cloud(fill=CLD):
    return P(CLOUD, fill, CLD_S, 0.8)


ICONS = {
    # ---- header icons (white, tinted at run time)
    "ic_wh_mosque": [P("M12,2.5c-2.2,1.9 -4,3.9 -4,6.3V10h8V8.8C16,6.4 14.2,4.4 12,2.5z M5,11.5h14V21H5z M10.5,21v-4a1.5,1.5 0 0,1 3,0v4z M2.5,21V9l1.5,-2.2 1.5,2.2V21z M18.5,21V9l1.5,-2.2 1.5,2.2V21z", "#FFFFFF", evenodd=True)],
    "ic_wh_cal": [P("M7,2v2H5a2,2 0 0,0 -2,2v14a2,2 0 0,0 2,2h14a2,2 0 0,0 2,-2V6a2,2 0 0,0 -2,-2h-2V2h-2v2H9V2H7z M5,10h14v10H5z", "#FFFFFF", evenodd=True)],
    "ic_wh_pin": [P("M12,2a7,7 0 0,0 -7,7c0,5.2 7,13 7,13s7,-7.8 7,-13a7,7 0 0,0 -7,-7z M12,11.5a2.5,2.5 0 1,1 0,-5 2.5,2.5 0 0,1 0,5z", "#FFFFFF", evenodd=True)],
    "ic_wh_spark": [P("M12,2l2.2,7.8L22,12l-7.8,2.2L12,22l-2.2,-7.8L2,12l7.8,-2.2z", "#FFFFFF")],
    "ic_wh_book": [P("M4,4.5c2.8,-0.6 5.5,-0.2 7.2,1.1V19.6C9.5,18.4 6.8,18 4,18.6z M20,4.5c-2.8,-0.6 -5.5,-0.2 -7.2,1.1V19.6c1.7,-1.2 4.4,-1.6 7.2,-1z", "#FFFFFF")],
    "ic_wh_beads": [P(circles([(4.5, 15), (7.5, 9.5), (12, 7), (16.5, 9.5), (19.5, 15), (12, 19.5)], 2.2), "#FFFFFF")],
    "ic_wh_head": [P("M12,3a9,9 0 0,0 -9,9v6a3,3 0 0,0 3,3h1v-8H5v-1a7,7 0 0,1 14,0v1h-2v8h1a3,3 0 0,0 3,-3v-6a9,9 0 0,0 -9,-9z", "#FFFFFF")],
    # ---- weather icons (coloured, drawn with their own colours so they look the same on every phone)
    "wx_clear": [P(SUN, GOLD), P(RAYS, None, GOLD, 1.9)],
    "wx_partly": [G([P(SUN, GOLD), P(RAYS, None, GOLD, 1.9)], 0.55, 0.5, 0.5), G([cloud()], 0.85, 3.4, 2.6)],
    "wx_cloud": [cloud()],
    "wx_fog": [G([cloud()], 0.85, 1.8, -0.8), P("M4,18.3h16 M7,21.2h10", None, "#B8C7D1", 1.8)],
    "wx_rain": [G([cloud("#DCE6EC")], 0.85, 1.8, -0.6), P("M8,17.8l-1.1,3.4 M12.4,17.8l-1.1,3.4 M16.8,17.8l-1.1,3.4", None, "#4FA3E8", 1.9)],
    "wx_snow": [G([cloud("#E6EEF3")], 0.85, 1.8, -0.6), P(circles([(8, 19.2), (12, 21.4), (16, 19.2)], 1.3), "#CFE6FF", "#7FA9D6", 0.6)],
    "wx_storm": [G([cloud("#C5D0D8")], 0.85, 1.8, -0.8), P("M13.2,13.2l-3.6,5.2h2.6l-1,4.3 4.6,-6.1h-2.7z", GOLD)],
    "wx_unknown": [cloud("#E7EEF2"), P("M9.9,11.4a2.1,2.1 0 1,1 3.2,1.8c-0.8,0.5 -1.1,0.9 -1.1,1.7", None, "#7E95A4", 1.6), P(circles([(12, 16.9)], 0.95), "#7E95A4")],
}


def _x(items, ind="    "):
    out = []
    for it in items:
        if "g" in it:
            out.append('%s<group android:scaleX="%g" android:scaleY="%g" android:translateX="%g" android:translateY="%g">' % (ind, it["s"], it["s"], it["tx"], it["ty"]))
            out += _x(it["g"], ind + "    ")
            out.append("%s</group>" % ind)
            continue
        a = ['android:pathData="%s"' % it["d"]]
        if it["fill"]: a.append('android:fillColor="%s"' % it["fill"])
        if it["stroke"]: a += ['android:strokeColor="%s"' % it["stroke"], 'android:strokeWidth="%g"' % it["sw"], 'android:strokeLineCap="round"', 'android:strokeLineJoin="round"']
        if it["eo"]: a.append('android:fillType="evenOdd"')
        out.append("%s<path %s/>" % (ind, " ".join(a)))
    return out


def _s(items):
    out = []
    for it in items:
        if "g" in it:
            out.append('<g transform="translate(%g %g) scale(%g)">%s</g>' % (it["tx"], it["ty"], it["s"], "".join(_s(it["g"]))))
            continue
        a = ['d="%s"' % it["d"], 'fill="%s"' % (it["fill"] or "none")]
        if it["stroke"]: a += ['stroke="%s"' % it["stroke"], 'stroke-width="%g"' % it["sw"], 'stroke-linecap="round"', 'stroke-linejoin="round"']
        if it["eo"]: a.append('fill-rule="evenodd"')
        out.append("<path %s/>" % " ".join(a))
    return out


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f: f.write(text)


def gen_icons():
    svg = {}
    for name, items in ICONS.items():
        body = "\n".join(_x(items))
        write(os.path.join(RES, "drawable", name + ".xml"),
              '<?xml version="1.0" encoding="utf-8"?>\n<vector %s android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n%s\n</vector>\n' % (NS, body))
        svg[name] = "".join(_s(items))
    write(os.path.join(os.path.dirname(__file__), "widget-icons.json"), json.dumps(svg, ensure_ascii=False, indent=1))


# ------------------------------------------------------------------ layout helpers
FONT = "@font/rafiq_font"


def A(d):
    return " ".join('android:%s="%s"' % (k, v) for k, v in d.items())


def size(parent, wt, w, h):
    """weighted size along the parent's axis, match_parent across it."""
    if wt is None: return {"layout_width": w or "wrap_content", "layout_height": h or "wrap_content"}
    if parent == "v": return {"layout_width": w or "match_parent", "layout_height": "0dp", "layout_weight": wt}
    return {"layout_width": "0dp", "layout_height": h or "match_parent", "layout_weight": wt}


def tv(id, parent="v", wt=None, color="w_text", mn=7, mx=20, grav="center", bold=False, text=None, ell=False, bg=None, ph=None, mt=None, ms=None, tag="TextView", w=None, h=None, fixed=None, lines=1, ls=None):
    a = {"id": "@+id/" + id, **size(parent, wt, w, h), "fontFamily": FONT, "textColor": "@color/" + color, "includeFontPadding": "false", "maxLines": lines, "gravity": grav}
    if fixed: a["textSize"] = fixed
    else: a.update({"autoSizeTextType": "uniform", "autoSizeMinTextSize": "%gsp" % mn, "autoSizeMaxTextSize": "%gsp" % mx, "autoSizeStepGranularity": "1sp"})
    if bold: a["textStyle"] = "bold"
    if text: a["text"] = text
    if ell: a["ellipsize"] = "end"
    if bg: a["background"] = bg
    if ph: a["paddingStart"] = a["paddingEnd"] = ph
    if mt: a["layout_marginTop"] = mt
    if ms: a["layout_marginStart"] = ms
    if ls: a["lineSpacingMultiplier"] = ls
    return "<%s %s/>" % (tag, A(a))


def iv(id, src=None, parent="v", wt=None, w=None, h=None, ms=None, me=None, pad=None, bg=None):
    a = {"id": "@+id/" + id, **size(parent, wt, w, h), "scaleType": "fitCenter", "importantForAccessibility": "no"}
    if src: a["src"] = "@drawable/" + src
    if ms: a["layout_marginStart"] = ms
    if me: a["layout_marginEnd"] = me
    if pad: a["padding"] = pad
    if bg: a["background"] = bg
    return "<ImageView %s/>" % A(a)


def lin(ori, kids, parent="v", wt=None, grav="center", w=None, h=None, **x):
    a = {**size(parent, wt, w, h), "orientation": "vertical" if ori == "v" else "horizontal", "gravity": grav}
    if wt is None and w is None and h is None: a = {"layout_width": "match_parent", "layout_height": "match_parent", "orientation": a["orientation"], "gravity": grav}
    a.update(x)
    return "<LinearLayout %s>\n%s\n</LinearLayout>" % (A(a), "\n".join(kids))


def hdr(icon, title_id, text=None, wt=1.1, color="w_muted", mx=12, bold=False, grav="start|center_vertical"):
    """Small header row: tinted icon + title (the title view keeps the id the Java code already fills)."""
    return lin("h", [iv("h_icon", icon, parent="h", w="15dp", h="15dp", pad="3dp", bg="@drawable/wicon_bg"), tv(title_id, parent="h", wt=1, color=color, mn=7, mx=mx, grav=grav, bold=bold, text=text, ell=True, ms="5dp")],
               parent="v", wt=wt, grav="center_vertical|start", minHeight="16dp")


def root(inner, pad):
    return ('<?xml version="1.0" encoding="utf-8"?>\n<FrameLayout %s android:id="@+id/wroot" android:layout_width="match_parent" android:layout_height="match_parent" android:layoutDirection="rtl" android:padding="%s">\n%s\n</FrameLayout>\n' % (NS, pad, inner))


def col(kids, pad="match"):
    return '<LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="vertical" android:gravity="center">\n%s\n</LinearLayout>' % "\n".join(kids)


CHIP = "@drawable/wchip"


def L(name, pad, kids):
    write(os.path.join(RES, "layout", name + ".xml"), root(col(kids), pad))


def gen_layouts():
    # ---- prayer, compact (2x2): header / name / time / countdown
    L("widget_prayer_s", "12dp", [
        hdr("ic_wh_mosque", "p_label", wt=1.1, mx=12, grav="center_vertical|start"),
        tv("p_name", wt=3, color="w_text", mn=12, mx=34, bold=True, mt="1dp"),
        tv("p_time", wt=1.5, color="w_gold", mn=9, mx=20),
        tv("p_count", wt=1.6, color="w_text", mn=8, mx=18, bold=True, bg=CHIP, ph="10dp", mt="3dp", tag="Chronometer", w="wrap_content")])

    # ---- prayer, wide (4x2): next prayer + countdown + weather, then the four prayers that follow (fixed sizes, no auto-size, so lines never overlap)
    lbl = lin("h", [iv("h_icon", "ic_wh_mosque", parent="h", w="15dp", h="15dp", me="6dp", pad="3dp", bg="@drawable/wicon_bg"),
                    tv("p_label", w="0dp", h="wrap_content", color="w_muted", fixed="10.5dp", grav="start", ell=True).replace('android:layout_weight', 'android:layout_weight')],
              w="match_parent", h="wrap_content", grav="center_vertical|start")
    lbl = lbl.replace('android:layout_width="0dp" android:layout_height="wrap_content"', 'android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1"', 1)
    names = '<LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:layout_marginTop="2dp" android:orientation="horizontal" android:gravity="center_vertical|start">\n%s\n%s\n</LinearLayout>' % (
        tv("p_name", w="wrap_content", h="wrap_content", color="w_text", fixed="22dp", bold=True, grav="start"),
        tv("p_time", w="wrap_content", h="wrap_content", color="w_gold", fixed="14dp", grav="start", ms="8dp"))
    left = '<LinearLayout android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical" android:gravity="start">\n%s\n%s\n</LinearLayout>' % (lbl, names)
    count = tv("p_count", w="wrap_content", h="wrap_content", color="w_text", fixed="13dp", bold=True, bg=CHIP, ph="10dp", tag="Chronometer", ms="6dp").replace("<Chronometer ", '<Chronometer android:paddingTop="4dp" android:paddingBottom="4dp" android:layout_marginEnd="8dp" ', 1)
    wx = ('<LinearLayout android:id="@+id/p_wx" android:layout_width="wrap_content" android:layout_height="wrap_content" android:orientation="vertical" android:gravity="center_horizontal">\n'
          '<LinearLayout android:layout_width="wrap_content" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical">\n%s\n%s\n</LinearLayout>\n%s\n</LinearLayout>' % (
              iv("p_wicon", "wx_unknown", w="22dp", h="22dp"),
              tv("p_wtemp", w="wrap_content", h="wrap_content", color="w_text", fixed="15dp", bold=True, ms="3dp"),
              tv("p_wlabel", w="wrap_content", h="wrap_content", color="w_muted", fixed="9.5dp")))
    top = '<LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:gravity="center_vertical">\n%s\n%s\n%s\n</LinearLayout>' % (left, count, wx)
    div = '<ImageView android:id="@+id/p_div" android:layout_width="match_parent" android:layout_height="1dp" android:background="@color/w_stroke" android:layout_marginTop="6dp" android:layout_marginBottom="6dp" android:importantForAccessibility="no"/>'
    chips = []
    for i in range(4):
        chips.append('<LinearLayout android:id="@+id/c%d" android:layout_width="0dp" android:layout_height="wrap_content" android:layout_weight="1" android:orientation="vertical" android:gravity="center" android:background="@drawable/wchip_off" android:layout_marginStart="2dp" android:layout_marginEnd="2dp" android:paddingTop="3dp" android:paddingBottom="3dp">\n%s\n%s\n</LinearLayout>' % (
            i, tv("n%d" % i, w="wrap_content", h="wrap_content", color="w_muted", fixed="10.5dp"),
            tv("t%d" % i, w="wrap_content", h="wrap_content", color="w_text", fixed="12.5dp", bold=True, mt="2dp")))
    row = '<LinearLayout android:layout_width="match_parent" android:layout_height="wrap_content" android:orientation="horizontal" android:weightSum="4">\n%s\n</LinearLayout>' % "\n".join(chips)
    write(os.path.join(RES, "layout", "widget_prayer_m.xml"), root('<LinearLayout android:layout_width="match_parent" android:layout_height="match_parent" android:orientation="vertical" android:gravity="center_vertical">\n%s\n%s\n%s\n</LinearLayout>' % (top, div, row), "10dp"))

    # ---- weather
    L("widget_weather_s", "12dp", [
        hdr("ic_wh_pin", "w_city", wt=1.1, color="w_gold", mx=14, bold=True),
        lin("h", [iv("w_icon", "wx_unknown", parent="h", wt=1, pad="2dp"), tv("w_temp", parent="h", wt=2.2, mn=16, mx=56, bold=True)], wt=4, parent="v", grav="center"),
        tv("w_label", wt=1.5, mn=8, mx=18),
        tv("w_upd", wt=0.9, color="w_muted", mn=6, mx=12)])
    city = lin("h", [iv("h_icon", "ic_wh_pin", parent="h", w="15dp", h="15dp", pad="3dp", bg="@drawable/wicon_bg"), tv("w_city", parent="h", wt=1, color="w_gold", mn=7, mx=18, grav="start|center_vertical", bold=True, ell=True, ms="5dp")], wt=1, parent="v", grav="center_vertical|start")
    L("widget_weather_m", "14dp", [lin("h", [
        iv("w_icon", "wx_unknown", parent="h", wt=1.15, pad="2dp"),
        tv("w_temp", parent="h", wt=1.9, mn=18, mx=72, bold=True),
        lin("v", [city, tv("w_label", wt=1.7, mn=8, mx=26, grav="start|center_vertical"), tv("w_upd", wt=0.9, color="w_muted", mn=6, mx=13, grav="start|center_vertical")], parent="h", wt=2.6, grav="center")], grav="center")])
    fix_ms = os.path.join(RES, "layout", "widget_weather_m.xml")
    s = open(fix_ms, encoding="utf-8").read()
    s = s.replace('android:layout_weight="2.6" android:orientation="vertical"', 'android:layout_weight="2.6" android:layout_marginStart="10dp" android:orientation="vertical"')
    write(fix_ms, s)

    # ---- date
    for nm, mx in (("widget_date_s", 46), ("widget_date_m", 52)):
        L(nm, "12dp", [
            hdr("ic_wh_cal", "d_title", text="التاريخ", wt=1, mx=12, grav="center_vertical|start"),
            tv("d_day", wt=2.6, mn=12, mx=mx, bold=True),
            tv("d_date", wt=1.7, color="w_gold", mn=9, mx=26),
            tv("d_hijri", wt=1.6, mn=7, mx=18, bg=CHIP, ph="10dp", mt="4dp", w="wrap_content")])

    # ---- adhkar + quran (same two sizes share one layout body)
    for nm in ("widget_adhkar_s", "widget_adhkar_m"):
        foot = lin("h", [tv("a_src", parent="h", wt=1, color="w_muted", mn=6, mx=13, grav="start|center_vertical", ell=True),
                         tv("a_next", parent="h", color="w_gold", mn=7, mx=16, bold=True, text="التالي ‹", bg=CHIP, ph="10dp", ms="6dp", w="wrap_content")], wt=1.3, parent="v", mt="4dp")
        L(nm, "14dp", [hdr("ic_wh_spark", "h_title", text="ذكر الساعة", wt=1, mx=12), tv("a_text", wt=6, mn=8, mx=30, grav="start|center_vertical", lines=14, ls="1.12"), foot])
    for nm in ("widget_quran_s", "widget_quran_m"):
        L(nm, "14dp", [hdr("ic_wh_book", "q_title", wt=1, color="w_gold", mx=14, bold=True),
                       tv("q_text", wt=6, mn=8, mx=28, grav="start|center_vertical", lines=14, ls="1.15", mt="2dp"),
                       tv("q_ref", wt=1, color="w_muted", mn=6, mx=13, grav="start|center_vertical", ell=True, mt="2dp")])

    # ---- tasbeeh
    top = lin("h", [iv("h_icon", "ic_wh_beads", parent="h", w="15dp", h="15dp", pad="3dp", bg="@drawable/wicon_bg"), tv("t_name", parent="h", wt=1, color="w_muted", mn=7, mx=14, grav="start|center_vertical", ell=True, ms="5dp"),
                    tv("t_target", parent="h", wt=0.6, color="w_muted", mn=7, mx=14, grav="end|center_vertical")], wt=1, parent="v", grav="center_vertical")
    tap = tv("t_tap", wt=3.4, color="w_text", mn=14, mx=60, bold=True, bg="@drawable/wbtn_pill", mt="3dp").replace("@color/w_text", "@color/w_text").replace('android:layout_marginTop="3dp"', 'android:layout_marginTop="3dp" android:layout_marginBottom="3dp"')
    tap = tap.replace('android:textColor="@color/w_text"', 'android:textColor="#FFFFFF"')
    bot = lin("h", [tv("t_today", parent="h", wt=1, color="w_muted", mn=7, mx=14, grav="start|center_vertical"),
                    tv("t_reset", parent="h", wt=0.7, color="w_gold", mn=7, mx=14, grav="end|center_vertical", bold=True, text="إعادة")], wt=1, parent="v", grav="center_vertical")
    L("widget_tasbeeh", "8dp", [top, tap, bot])

    # ---- tilawa (reciter remote)
    btn = lambda i, src, wt, bg, pad, desc: '<ImageButton android:id="@+id/%s" android:layout_width="0dp" android:layout_height="match_parent" android:layout_weight="%s" android:background="%s" android:src="@drawable/%s" android:padding="%s" android:contentDescription="%s" android:scaleType="centerInside"/>' % (i, wt, bg, src, pad, desc)
    ctrl = '<LinearLayout android:layout_width="match_parent" android:layout_height="0dp" android:layout_weight="2.8" android:orientation="horizontal" android:gravity="center" android:layout_marginTop="4dp">\n%s\n%s\n%s\n</LinearLayout>' % (
        btn("l_prev", "ic_w_prev", 1, "@android:color/transparent", "6dp", "السورة السابقة"),
        btn("l_play", "ic_w_play", 1.5, "@drawable/wbtn_pill", "8dp", "تشغيل أو إيقاف مؤقت"),
        btn("l_next", "ic_w_next", 1, "@android:color/transparent", "6dp", "السورة التالية"))
    L("widget_tilawa", "8dp", [hdr("ic_wh_head", "h_title", text="روضة التلاوة", wt=1, mx=12, grav="center_vertical|start"),
                               tv("l_title", wt=1.6, mn=9, mx=26, bold=True), tv("l_sub", wt=1, color="w_muted", mn=7, mx=14), ctrl])


# ------------------------------------------------------------------ picker previews: android:previewImage on every provider
PREV = {"prayer": "wprev_prayer", "date": "wprev_date", "weather": "wprev_weather", "adhkar": "wprev_adhkar", "tasbeeh": "wprev_tasbeeh", "quran": "wprev_quran", "tilawa": "wprev_tilawa"}


def patch_info():
    for k, img in PREV.items():
        p = os.path.join(RES, "xml", "widget_%s_info.xml" % k)
        s = open(p, encoding="utf-8").read()
        s = re.sub(r'\s*android:previewImage="[^"]*"', "", s)
        s = s.replace('android:widgetCategory="home_screen"', 'android:widgetCategory="home_screen"\n    android:previewImage="@drawable/%s"' % img)
        if k == "prayer":  # the wide layout is the richest one, so the widget is offered as 4x2 (still resizable down to 2x1)
            s = re.sub(r'android:minWidth="\d+dp"', 'android:minWidth="250dp"', s)
            s = re.sub(r'android:targetCellWidth="\d"', 'android:targetCellWidth="4"', s)
            s = s.replace('@layout/widget_prayer_s', '@layout/widget_prayer_m')
        open(p, "w", encoding="utf-8").write(s)


if __name__ == "__main__":
    gen_icons(); gen_layouts(); patch_info(); print("ok")
