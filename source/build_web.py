"""화면 코드 만들기. index.html + shim.js -> 저장소에 올릴 app.html, pc.html 과 기기에 넣을 파일."""
import re,os,sys,time
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import stamp
D=os.path.dirname(os.path.abspath(__file__));SRC=os.environ.get('HARU_INDEX',D+'/index.html');NAME='Todayish'
rd=lambda p:open(p,encoding='utf-8').read()
def wr(p,s):
    os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w',encoding='utf-8').write(s)
VER=int(os.environ.get('HARU_VER',time.time()))
VN=rd(D+'/VERSION').strip();assert re.fullmatch(r'\d+(\.\d+){1,2}',VN)
s=rd(SRC)
s=re.sub(r'<title>.*?</title>',f'<title>{NAME}</title>',s,count=1);s=re.sub(r'<meta name="claude:search"[^>]*>\n?','',s,count=1)
a='<script>{\nconst $=';assert s.count(a)==1;s=s.replace(a,'<script>\n'+'self.TODAYISH="'+VN+'";\n'+rd(D+'/shim.js').replace('__NEED__',str(int(rd(D+'/NEED_APK'))))+'\n</script>\n'+a)
m=re.sub(r'<link rel="stylesheet" href="https://[^>]*>\n?','',s);assert 'https://cdn' not in m
m=m.replace('<style>\n:root{','<style>\n@font-face{font-family:"Pretendard Variable";src:url(pretendard.woff2) format("woff2");font-weight:45 920;font-display:swap}@font-face{font-family:Gaegu;src:url(gaegu.woff2) format("woff2");font-display:swap}\n:root{',1)
def dev(c,name):
    b=rd(D+'/boot.js').replace('__VER__',str(VER)).replace('__FILE__',name).replace('__PUB__',stamp.PUB).replace('__APK__',re.search(r'versionCode="(\d+)"',rd(D+'/AndroidManifest.xml'))[1]);h=re.search(r'<title>',c);assert h
    return '<!doctype html>\n'+c[:h.start()].replace('<!doctype html>','').replace('<!DOCTYPE html>','').lstrip()+'<script>\n'+b+'</script>\n'+c[h.start():]
for name,c,out in(('app.html',m,D+'/assets/index.html'),('pc.html',s,D+'/out/pc.html')):
    u=stamp.stamp(name,f'<!--haru {VER}-->\n{c.rstrip()}\n<!--end {VER}-->\n');wr(D+'/web/'+name,u);wr(D+'/site/'+name,u)
    wr(out,dev(c,name))
# 주소로 여는 웹앱
import json
art=re.search(r'id="ob1"[^>]*>(.*?)</svg>',m,re.S).group(1)
CSS="""<style>body{-webkit-user-select:none;user-select:none;-webkit-touch-callout:none}input,textarea,#aitx,[contenteditable]{-webkit-user-select:text;user-select:text}#hmsc{word-break:keep-all;position:fixed;inset:0;z-index:120;overflow:auto;background:#ffce54;color:#1d294b}#hmsc .hmw{text-align:left;color:#1d294b;opacity:1;max-width:440px;margin:0 auto;min-height:100%;box-sizing:border-box;padding:18px 24px calc(16px + env(safe-area-inset-bottom,0px));display:flex;flex-direction:column}#hmsc .il{width:100%;max-width:270px;align-self:center;overflow:visible;margin:0 0 10px}@media(max-height:720px){#hmsc .il{max-width:175px;margin-bottom:4px}#hmsc .hmw{padding-top:8px}}#hmsc h2{font-size:27px;line-height:1.3;letter-spacing:-.03em;font-weight:800;margin:0 0 14px;color:inherit}#hmsc ol{list-style:none;margin:0;padding:0;display:grid;gap:8px}#hmsc li{display:flex;gap:12px;background:#fff;border-radius:18px;padding:13px 14px;font-size:16px;line-height:1.5}#hmsc li i{flex:none;width:26px;height:26px;border-radius:50%;background:#1d294b;color:#fff;font-style:normal;font-weight:700;font-size:14.5px;display:grid;place-items:center}#hmsc li svg{width:22px;height:22px;vertical-align:-5px;fill:none;stroke:#0a6fe8;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}#hmsc p{font-size:14.5px;line-height:1.5;color:#5a4a1c;margin:12px 2px 0}#hmsc .hgo{display:grid;place-items:center;min-height:56px;margin-top:14px;border-radius:18px;background:#1d294b;color:#fff;font-size:17px;font-weight:800;text-decoration:none}#hmsc .hcp{margin-top:4px}#hmsc .hno{margin-top:auto}#hmsc button{min-height:48px;border:0;background:none;color:#5a4a1c;font-size:15.5px;font-weight:600}</style>"""
HEAD='<meta name="theme-color" content="#ffce54"><meta name="robots" content="noindex"><meta name="apple-mobile-web-app-capable" content="yes"><meta name="mobile-web-app-capable" content="yes"><meta name="apple-mobile-web-app-status-bar-style" content="default"><meta name="apple-mobile-web-app-title" content="Todayish"><link rel="manifest" href="manifest.webmanifest"><link rel="apple-touch-icon" href="icon-180.png">'
c=m.replace('<meta name="viewport" content="width=device-width,initial-scale=1">','<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,viewport-fit=cover">'+HEAD,1);assert HEAD in c
c=c.replace('<title>','<script>\n'+rd(D+'/boot_web.js').replace('__VER__',str(VER)).replace('__ART__',art)+'</script>\n<title>',1)
c=c.replace(HEAD,HEAD+CSS,1)
wr(D+'/site/index.html',f'<!--haru {VER}-->\n{c.rstrip()}\n<!--end {VER}-->\n')
wr(D+'/site/sw.js',rd(D+'/sw.js'));wr(D+'/site/.nojekyll','')
wr(D+'/site/manifest.webmanifest',json.dumps({'name':'Todayish','short_name':'Todayish','lang':'ko','start_url':'./','scope':'./','id':'./','display':'standalone','background_color':'#ffce54','theme_color':'#ffce54','icons':[{'src':'icon-192.png','sizes':'192x192','type':'image/png'},{'src':'icon-512.png','sizes':'512x512','type':'image/png','purpose':'any maskable'}]},ensure_ascii=False))
import shutil
if os.path.exists(D+'/out/Todayish.apk'):shutil.copy(D+'/out/Todayish.apk',D+'/site/Todayish.apk')
for f in('pretendard.woff2','gaegu.woff2'):shutil.copy(D+'/assets/'+f,D+'/site/'+f)
print(VER,len(s),len(m),len(c))
