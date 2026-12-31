from playwright.sync_api import sync_playwright as P
import os
page='<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="#fff"/>'
def art(k,ox,oy,ink='#e8501c'):
 return f'''<g transform="translate({ox} {oy}) scale({k})"><rect x="0" y="6" width="44" height="42" rx="9" fill="#fff"/><path d="M12 1v11M32 1v11" stroke="#fff" stroke-width="5" stroke-linecap="round"/><path d="M12 5v7M32 5v7" stroke="{ink}" stroke-width="0"/><path d="M14 24v4M30 24v4" stroke="{ink}" stroke-width="4" stroke-linecap="round"/><path d="M12 34q10 10 20 0" fill="none" stroke="{ink}" stroke-width="4" stroke-linecap="round"/></g>'''
fg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108">{art(1,32,29)}</svg>'
full=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108"><rect width="108" height="108" rx="26" fill="#e8501c"/>{art(1.5,21,17)}</svg>'
note='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><g fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round"><rect x="4" y="5" width="16" height="16" rx="3"/><path d="M8 2.500v4M16 2.500v4M9 12v1M15 12v1M8.500 16q3.500 3 7 0"/></g></svg>'
with P() as p:
 b=p.chromium.launch();g=b.new_page()
 def sh(svg,n,px):
  g.set_viewport_size({'width':px,'height':px});g.set_content(f'<style>*{{margin:0}}svg{{display:block;width:{px}px;height:{px}px}}</style>'+svg);os.makedirs(os.path.dirname(n),exist_ok=True);g.screenshot(path=n,omit_background=True)
 for d,k in(('mdpi',1),('hdpi',1.5),('xhdpi',2),('xxhdpi',3),('xxxhdpi',4)):
  sh(fg,f'res/mipmap-{d}/ic_fg.png',int(108*k));sh(full,f'res/mipmap-{d}/ic_launcher.png',int(48*k));sh(note,f'res/mipmap-{d}/ic_note.png',int(24*k))
 sh(full,'/home/claude/t/icon.png',256)
