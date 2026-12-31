"""앱 아이콘(체크 노트) 만들기: 폰 아이콘, 알림 아이콘, 윈도우용 ico."""
from playwright.sync_api import sync_playwright as P
from PIL import Image
import os
os.chdir(os.path.dirname(os.path.abspath(__file__)));os.makedirs('out/i',exist_ok=True)
from icon_ideas import FINAL as B,svg
fg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">{B[1]}</svg>'
note='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><g fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="4.500" y="2.500" width="15" height="19" rx="3"/><path d="M8.500 9.500l2.300 2.300 4.200-4.600M8.500 16.800h7"/></g></svg>'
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
    I[-1].save('out/하루 일과 정리.ico',sizes=[(n,n) for n in S],append_images=I[:-1])
