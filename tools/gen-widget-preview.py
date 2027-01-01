#!/usr/bin/env python3
"""Builds tools/widget-preview.js (the HTML replica of every widget, used by the in-app "الأدوات المصغّرة" page)
and renders the PNGs Android shows in the system widget picker (res/drawable-nodpi/wprev_*.png).
Needs: python3 -m pip install playwright && python3 -m playwright install chromium
Run from the project root, after tools/gen-widgets.py:  python3 tools/gen-widget-preview.py"""
import json, os, re, xml.dom.minidom as md

ROOT = os.path.join(os.path.dirname(__file__), "..")
RES = os.path.join(ROOT, "app", "src", "main", "res")
HERE = os.path.dirname(__file__)


def colors():
    d = {}
    for n in md.parse(os.path.join(RES, "values", "widget_colors.xml")).getElementsByTagName("color"):
        d[n.getAttribute("name")] = n.firstChild.data.strip()
    return d


def rgba(h, C):
    if h.startswith("@color/"): h = C[h[7:]]
    h = h.lstrip("#")
    a, r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4, 6)) if len(h) == 8 else (255, *(int(h[i:i + 2], 16) for i in (0, 2, 4)))
    return "rgba(%d,%d,%d,%.3f)" % (r, g, b, a / 255)


def bg_table():
    C, out = colors(), {}
    for th, pre in enumerate(("wbg", "wbgk", "wbgw", "wbgc")):
        out[th] = {}
        for gl in range(3):
            f = os.path.join(RES, "drawable", "%s_soft%s.xml" % (pre, "" if th == 3 else "_%d" % gl))
            g = md.parse(f).getElementsByTagName("gradient")
            st = md.parse(f).getElementsByTagName("stroke")[0]
            out[th][gl] = [rgba(g[0].getAttribute("android:startColor"), C), rgba(g[0].getAttribute("android:endColor"), C),
                           rgba(st.getAttribute("android:color"), C), rgba(g[1].getAttribute("android:startColor"), C)]
    return out


JS_BODY = r'''
var WGCSS=`
.wgp{position:relative;box-sizing:border-box;--u:calc(var(--s,1)*1px);font-size:calc(var(--u)*12);direction:rtl;font-family:var(--font,"IBM Plex Sans Arabic",sans-serif);color:var(--tx);overflow:hidden;flex:none;line-height:1.25;text-align:center;-webkit-user-select:none;user-select:none}
.wgp.s{width:120em;height:120em}.wgp.w{width:280em;height:120em}
.wgp.st-soft{border-radius:28em}.wgp.st-square{border-radius:12em}.wgp.st-circle.s{border-radius:50%}.wgp.st-circle.w{border-radius:120em}
.wgp .bgl,.wgp .shn,.wgp .edg{position:absolute;pointer-events:none;border-radius:inherit}
.wgp .bgl{inset:0;background:radial-gradient(85% 85% at 88% 0%,var(--gl),rgba(244,210,122,0)),linear-gradient(180deg,var(--bt),var(--bb))}
.wgp .shn{inset:1em;background:linear-gradient(180deg,var(--sh),rgba(255,255,255,0))}
.wgp .edg{inset:0;border:1em solid var(--ed)}
.wgp .in{position:absolute;inset:0;padding:10em;display:flex;flex-direction:column;justify-content:center;align-items:center}
.wgp.st-circle.s .in{padding:24em}.wgp.st-circle.w .in{padding:10em 22em}
.wgp .hd{display:flex;align-items:center;gap:5em;align-self:stretch;font-size:10.5em;color:var(--mu);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;min-height:17em;padding:1em 0}
.wgp .hd svg{width:15em;height:15em;flex:none;padding:3em;box-sizing:border-box;border-radius:50%;background:rgba(212,166,42,.18);border:1em solid rgba(244,210,122,.28)}.wgp .hd svg path{fill:var(--ac)}
.wgp .hd.c{justify-content:center}.wgp.s .hd{margin-bottom:2em}
.wgp .big{font-weight:700;color:var(--tx);line-height:1.15}
.wgp .ac{color:var(--ac)}.wgp .mu{color:var(--mu)}
.wgp .chp{display:inline-block;background:linear-gradient(180deg,var(--ch),var(--ch2));border:1em solid var(--cb);border-radius:100em;padding:3em 10em;font-weight:700;font-size:13em;color:var(--tx);direction:ltr}
.wgp .fl{flex:1;overflow:hidden;display:flex;flex-direction:column;justify-content:center;align-items:center;align-self:stretch;min-height:0}
.wgp .row{display:flex;align-items:center;align-self:stretch;min-width:0}
.wgp .wxi{flex:none}.wgp.s .wxi{width:30em;height:30em}.wgp.w .wxi{width:22em;height:22em}
.wgp .tx{align-self:stretch;text-align:start;line-height:1.5;overflow:hidden;display:-webkit-box;-webkit-box-orient:vertical;-webkit-line-clamp:5}
.wgp .pb{display:flex;align-items:center;justify-content:center;border-radius:100em;background:linear-gradient(180deg,rgba(255,255,255,.3),rgba(255,255,255,0) 45%),linear-gradient(180deg,#55D3A4,#15694B);border:1em solid rgba(255,255,255,.5);color:#fff;font-weight:700;align-self:stretch}
.wgp .ctl{display:flex;align-items:center;justify-content:center;gap:10em;align-self:stretch;height:30em}
.wgp .ctl svg{width:22em;height:22em;fill:var(--tx)}.wgp .ctl .pb{width:46em;height:28em;align-self:auto}.wgp .ctl .pb svg{fill:#fff;width:20em;height:20em}
.wgp .pw{display:flex;align-self:stretch;gap:4em}.wgp .pw>div{flex:1;border-radius:14em;padding:3em 0;background:var(--pc)}
.wgp .pw small{display:block;font-size:10.5em;color:var(--mu)}.wgp .pw b{display:block;font-size:12.5em;margin-top:2em;color:var(--tx)}
.wgp hr{align-self:stretch;border:0;height:1em;background:var(--dv);margin:6em 0;flex:none}
`;
function wgIco(n,c){return '<svg viewBox="0 0 24 24" class="'+(c||'')+'">'+WGI[n]+'</svg>';}
function wgThemeVars(th,tx,gl){
  th=th|0;gl=gl==null?1:gl;var b=WGBG[th][th===3?0:gl],dark=tx===2||(tx===0&&th===2);
  return '--bt:'+b[0]+';--bb:'+b[1]+';--ed:'+b[2]+';--sh:'+b[3]+';'+(dark
    ?'--tx:#10201A;--mu:#4A5A53;--ac:#86670F;--ch:rgba(0,0,0,.09);--ch2:rgba(0,0,0,.05);--cb:rgba(0,0,0,.14);--dv:rgba(0,0,0,.2);--pc:rgba(0,0,0,.04);--gl:rgba(212,166,42,.16)'
    :'--tx:#FFFFFF;--mu:#AFCBBC;--ac:#F4D27A;--ch:rgba(255,255,255,.23);--ch2:rgba(255,255,255,.10);--cb:rgba(255,255,255,.28);--dv:rgba(255,255,255,.2);--pc:rgba(255,255,255,.08);--gl:rgba(244,210,122,.11)');
}
var WGD0={pn:"العصر",pt:"3:12 م",pc:"01:23:45",pl:"الصلاة القادمة · القاهرة",nx:[["المغرب","5:48 م"],["العشاء","7:12 م"],["الفجر","4:21 ص"],["الشروق","5:52 ص"]],
  wc:"wx_clear",wt:"24°",wl:"صافٍ",city:"القاهرة",wu:"آخر تحديث 2:30 م",day:"الأربعاء",date:"28 أكتوبر",hj:"16 ربيع الآخر 1448 هـ",
  dk:"سبحان الله وبحمده، سبحان الله العظيم",dks:"صحيح مسلم",qt:"اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ",qr:"سورة البقرة · الآية 255",qh:"تابع القراءة",
  tn:"سبحان الله",tc:12,tg:33,td:48,ls:"سورة الكهف",lr:"مشاري راشد العفاسي"};
/* type: prayer | date | weather | adhkar | tasbeeh | quran | tilawa ; o={th,gl,tx,st,s(scale),d(data overrides)} */
function wgPrev(type,o){
  o=o||{};var d={},k;for(k in WGD0)d[k]=WGD0[k];for(k in (o.d||{}))if(o.d[k]!=null&&o.d[k]!=="")d[k]=o.d[k];
  var st=o.st||"soft",wide=type==="prayer",cls="wgp "+(wide?"w":"s")+" st-"+st,h="",e=function(s){return String(s).replace(/[&<>]/g,function(c){return {"&":"&amp;","<":"&lt;",">":"&gt;"}[c];});};
  if(type==="prayer"){
    h='<div class="row"><div style="flex:1;min-width:0;text-align:start"><div class="hd" style="font-size:10.5em">'+wgIco("ic_wh_mosque")+'<span>'+e(d.pl)+'</span></div><div style="margin-top:2em"><span class="big" style="font-size:22em">'+e(d.pn)+'</span> <span class="ac" style="font-size:14em;margin-inline-start:8em">'+e(d.pt)+'</span></div></div>'
     +'<span class="chp" style="margin:0 6em;font-size:12em;padding:3em 8em;flex:none">'+e(d.pc)+'</span><div style="flex:none"><div style="display:flex;align-items:center;justify-content:center;gap:3em">'+wgIco(d.wc,"wxi")+'<b style="font-size:15em">'+e(d.wt)+'</b></div><div class="mu" style="font-size:9.5em">'+e(d.wl)+'</div></div></div><hr>'
     +'<div class="pw">'+d.nx.map(function(x){return '<div><small>'+e(x[0])+'</small><b>'+e(x[1])+'</b></div>';}).join("")+'</div>';
  }else if(type==="weather"){
    h='<div class="hd">'+wgIco("ic_wh_pin")+'<span class="ac" style="font-weight:700;font-size:12em">'+e(d.city)+'</span></div><div class="row fl" style="flex:none;justify-content:center;gap:2em;margin:1em 0">'+wgIco(d.wc,"wxi")+'<span class="big" style="font-size:27em">'+e(d.wt)+'</span></div><div style="font-size:12em;line-height:1.1">'+e(d.wl)+'</div><div class="mu" style="font-size:8.5em;margin-top:1em;line-height:1.1">'+e(d.wu)+'</div>';
  }else if(type==="date"){
    h='<div class="hd">'+wgIco("ic_wh_cal")+'<span>التاريخ</span></div><div class="fl"><div class="big" style="font-size:25em">'+e(d.day)+'</div><div class="ac" style="font-size:16em;margin-top:1em">'+e(d.date)+'</div><span class="chp" style="font-size:9em;margin-top:5em;direction:rtl;white-space:nowrap;padding:3em 6em">'+e(d.hj)+'</span></div>';
  }else if(type==="adhkar"){
    h='<div class="hd">'+wgIco("ic_wh_spark")+'<span>ذكر الساعة</span></div><div class="fl"><div class="tx" style="font-size:13em">'+e(d.dk)+'</div></div><div class="row" style="margin-top:4em;justify-content:space-between"><span class="mu" style="font-size:8.5em;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;min-width:0;margin-inline-start:6em">'+e(d.dks)+'</span><span class="chp ac" style="font-size:9.5em;direction:rtl;padding:2em 8em;white-space:nowrap">التالي ‹</span></div>';
  }else if(type==="quran"){
    h='<div class="hd"><span style="display:contents">'+wgIco("ic_wh_book")+'</span><span class="ac" style="font-weight:700;font-size:12em">'+e(d.qh)+'</span></div><div class="fl"><div class="tx" style="font-size:13em;line-height:1.7">'+e(d.qt)+'</div></div><div class="mu" style="font-size:9em;align-self:stretch;text-align:start">'+e(d.qr)+'</div>';
  }else if(type==="tasbeeh"){
    h='<div class="row hd" style="justify-content:space-between"><span style="display:flex;align-items:center;gap:4em;min-width:0;overflow:hidden;text-overflow:ellipsis;font-size:9.5em">'+wgIco("ic_wh_beads")+e(d.tn)+'</span><span style="flex:none;margin-inline-start:4em">من '+e(d.tg)+'</span></div><div class="pb fl" style="flex:1;margin:3em 0;font-size:38em">'+e(d.tc)+'</div><div class="row" style="justify-content:space-between;font-size:10.5em"><span class="mu">اليوم: '+e(d.td)+'</span><span class="ac" style="font-weight:700">إعادة</span></div>';
  }else if(type==="tilawa"){
    h='<div class="hd">'+wgIco("ic_wh_head")+'<span>روضة التلاوة</span></div><div class="big" style="font-size:17em;margin-top:1em;white-space:nowrap">'+e(d.ls)+'</div><div class="mu" style="font-size:10.5em;white-space:nowrap">'+e(d.lr)+'</div><div class="ctl" style="margin-top:4em"><svg viewBox="0 0 24 24"><path d="M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z"/></svg><span class="pb"><svg viewBox="0 0 24 24"><path d="M8,5v14l11,-7z"/></svg></span><svg viewBox="0 0 24 24"><path d="M18,18l-8.5,-6L18,6v12zM8,6v12H6V6h2z"/></svg></div>';
  }
  return '<div class="'+cls+'" style="'+wgThemeVars(o.th,o.tx|0,o.gl)+(o.s?';--s:'+o.s:'')+'"><div class="bgl"></div><div class="shn"></div><div class="in">'+h+'</div><div class="edg"></div></div>';
}
'''


def build_js():
    body = re.sub(r"(-?\d+(?:\.\d+)?)em\b", r"calc(var(--u)*\1)", JS_BODY)  # 1em == 1dp x scale; plain em would compound on nested font sizes
    icons = json.load(open(os.path.join(HERE, "widget-icons.json"), encoding="utf-8"))
    js = "var WGI=%s;\nvar WGBG=%s;\n%s" % (json.dumps(icons, ensure_ascii=False), json.dumps(bg_table()), body)
    open(os.path.join(HERE, "widget-preview.js"), "w", encoding="utf-8").write(js)
    return js


def render_pngs(js):
    from playwright.sync_api import sync_playwright
    fonts = "".join('@font-face{font-family:"IBM Plex Sans Arabic";font-weight:%d;src:url("file://%s")}' % (w, os.path.abspath(os.path.join(RES, "font", "rafiq_%s.ttf" % n)))
                    for w, n in ((400, "regular"), (500, "medium"), (600, "semibold"), (700, "bold")))
    out = os.path.join(RES, "drawable-nodpi"); os.makedirs(out, exist_ok=True)
    with sync_playwright() as p:
        b = p.chromium.launch(); pg = b.new_page(viewport={"width": 1000, "height": 500}, device_scale_factor=1)
        pg.set_content('<html><head><meta charset="utf-8"><style>%s body{margin:0;background:transparent}</style></head><body><div id="m"></div></body></html>' % fonts)
        pg.add_script_tag(content=js + "\ndocument.head.insertAdjacentHTML('beforeend','<style>'+WGCSS+'</style>');")
        for t in ("prayer", "date", "weather", "adhkar", "tasbeeh", "quran", "tilawa"):
            pg.evaluate("t=>{document.getElementById('m').innerHTML=wgPrev(t,{th:0,gl:2,tx:0,st:'soft',s:3})}", t)
            pg.wait_for_timeout(250); pg.evaluate("document.fonts.ready")
            pg.locator(".wgp").screenshot(path=os.path.join(out, "wprev_%s.png" % t), omit_background=True)
        b.close()


if __name__ == "__main__":
    render_pngs(build_js()); print("ok")
