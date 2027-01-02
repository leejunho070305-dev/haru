"""앱 아이콘(네 가지 하루) 만들기: 폰 아이콘, 알림 아이콘, 윈도우용 ico."""
from playwright.sync_api import sync_playwright as P
from PIL import Image
import os
os.chdir(os.path.dirname(os.path.abspath(__file__)));os.makedirs('out/i',exist_ok=True)
import re
from icon_final import ART,svg as full
fg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="-128 -128 768 768">{ART}</svg>'
svg=lambda b,n:full(140)
B=None
note='<svg xmlns="http://www.w3.org/2000/svg" viewBox="96 96 320 320">'+re.sub(r'fill="#[0-9a-f]+"','fill="#fff"',ART)+'</svg>'
with P() as p:
    g=p.chromium.launch().new_page()
    def sh(s,n,px):
        os.makedirs(os.path.dirname(n),exist_ok=True)
        g.set_viewport_size({'width':px,'height':px});g.set_content(f'<style>*{{margin:0}}svg{{display:block;width:{px}px;height:{px}px}}</style>'+s);g.screenshot(path=n,omit_background=True)
    for d,k in(('mdpi',1),('hdpi',1.5),('xhdpi',2),('xxhdpi',3),('xxxhdpi',4)):
        sh(fg,f'res/mipmap-{d}/ic_fg.png',int(108*k));sh(svg(B,48),f'res/mipmap-{d}/ic_launcher.png',int(48*k));sh(note,f'res/mipmap-{d}/ic_note.png',int(24*k))
    S=[16,24,32,48,64,128,256]
    for n in S:sh(svg(B,n),f'out/i/{n}.png',n)
    I=[Image.open(f'out/i/{n}.png').convert('RGBA') for n in S]
    I[-1].save('out/Todayish.ico',sizes=[(n,n) for n in S],append_images=I[:-1])
with P() as p: # 웹앱 아이콘(흰 바탕 꽉 채움)
    g=p.chromium.launch().new_page()
    for n in(180,192,512):
        g.set_viewport_size({'width':n,'height':n});g.set_content(f'<style>*{{margin:0}}svg{{display:block;width:{n}px!important;height:{n}px}}</style>'+full(0));g.screenshot(path=f'site/icon-{n}.png');Image.open(f'site/icon-{n}.png').convert('RGB').save(f'site/icon-{n}.png',optimize=True)
