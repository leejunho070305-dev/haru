"""앱 아이콘(웃는 달력) 만들기: 폰 아이콘, 알림 아이콘, 윈도우용 ico."""
from playwright.sync_api import sync_playwright as P
from PIL import Image
import os
os.chdir(os.path.dirname(os.path.abspath(__file__)));os.makedirs('out/i',exist_ok=True)
from icon_final import D,CAL,svg as full
fg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="-128 -128 768 768">{D}{CAL.replace("SS","1.0")}</svg>'
svg=lambda b,n:full(1,1.1).replace('viewBox="0 0 512 512"','viewBox="0 0 512 512"').replace(D,D+'<clipPath id="rr"><rect width="512" height="512" rx="140"/></clipPath><g clip-path="url(#rr)">').replace('</svg>','</g></svg>')
B=None
note='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><g fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4.500" width="18" height="17" rx="4.500"/><path d="M8 2.500v3.500M16 2.500v3.500M9 15.500q3 2.800 6 0M9.200 11v.6M14.800 11v.6"/></g></svg>'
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
