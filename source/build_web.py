"""화면 코드 만들기. index.html + shim.js -> 저장소에 올릴 app.html, pc.html 과 기기에 넣을 파일."""
import re,os,sys,time
D=os.path.dirname(os.path.abspath(__file__));SRC=os.environ.get('HARU_INDEX',D+'/index.html');NAME='Todayish'
rd=lambda p:open(p,encoding='utf-8').read()
def wr(p,s):
    os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w',encoding='utf-8').write(s)
VER=int(os.environ.get('HARU_VER',time.time()))
s=rd(SRC)
s=re.sub(r'<title>.*?</title>',f'<title>{NAME}</title>',s,count=1);s=re.sub(r'<meta name="claude:search"[^>]*>\n?','',s,count=1)
a='<script>{\nconst $=';assert s.count(a)==1;s=s.replace(a,'<script>\n'+rd(D+'/shim.js')+'\n</script>\n'+a)
m=re.sub(r'<link rel="stylesheet" href="https://[^>]*>\n?','',s);assert 'https://cdn' not in m
m=m.replace('<style>\n:root{','<style>\n@font-face{font-family:"Pretendard Variable";src:url(pretendard.woff2) format("woff2");font-weight:45 920;font-display:swap}@font-face{font-family:Gaegu;src:url(gaegu.woff2) format("woff2");font-display:swap}\n:root{',1)
def dev(c,name):
    b=rd(D+'/boot.js').replace('__VER__',str(VER)).replace('__FILE__',name);h=re.search(r'<title>',c);assert h
    return '<!doctype html>\n'+c[:h.start()].replace('<!doctype html>','').replace('<!DOCTYPE html>','').lstrip()+'<script>\n'+b+'</script>\n'+c[h.start():]
for name,c,out in(('app.html',m,D+'/assets/index.html'),('pc.html',s,D+'/out/pc.html')):
    wr(D+'/web/'+name,f'<!--haru {VER}-->\n{c.rstrip()}\n<!--end {VER}-->\n')
    wr(out,dev(c,name))
print(VER,len(s),len(m))
