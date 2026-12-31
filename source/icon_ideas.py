from playwright.sync_api import sync_playwright as P
# 108x108, 가운데 66 안쪽이 항상 보이는 영역
A=('#FFF1DC','''<circle cx="54" cy="50" r="13.500" fill="#F2612B"/><g stroke="#F2612B" stroke-width="4.200" stroke-linecap="round"><path d="M54 30.500v-4.500M40.200 36.200l-3.200-3.200M67.800 36.200l3.200-3.200M34.500 49h-3.500M73.500 49h3.500"/></g><path d="M54 63c-7-5.500-16-7-25-6v20c9-1 18 .5 25 6 7-5.500 16-7 25-6V57c-9-1-18 .5-25 6z" fill="#2B2A33"/><path d="M54 63v20" stroke="#FFF1DC" stroke-width="2.600"/>''')
B=('#2F6BFF','''<rect x="33" y="29" width="42" height="50" rx="9" fill="#fff"/><path d="M43 47.500l5 5 9-10" fill="none" stroke="#2F6BFF" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/><path d="M43 66h22" stroke="#B9CDFF" stroke-width="5" stroke-linecap="round"/>''')
C=('#1D2A4D','''<path d="M66.500 66.500A21 21 0 1 1 52 31a17 17 0 0 0 14.500 35.500z" fill="#FFD66B"/><path d="M72 31l1.900 5.100L79 38l-5.100 1.900L72 45l-1.900-5.100L65 38l5.100-1.900z" fill="#fff"/><path d="M34 80h40" stroke="#fff" stroke-width="4.500" stroke-linecap="round" opacity=".9"/>''')
D=('#DDF0E3','''<path d="M36 28h36a6 6 0 0 1 6 6v29L63 79H36a6 6 0 0 1-6-6V34a6 6 0 0 1 6-6z" fill="#1F7A4D"/><path d="M78 63H69a6 6 0 0 0-6 6v10z" fill="#8FD0A9"/><path d="M44 45v4M61 45v4" stroke="#fff" stroke-width="5" stroke-linecap="round"/><path d="M43 57q9.500 8 19 0" fill="none" stroke="#fff" stroke-width="4.600" stroke-linecap="round"/>''')
# 최종: 검정 배경, 흰 노트
FINAL=('#17181C','<rect x="33" y="29" width="42" height="50" rx="9" fill="#fff"/><path d="M43 47.500l5 5 9-10" fill="none" stroke="#17181C" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/><path d="M43 66h22" stroke="#CFD1D6" stroke-width="5" stroke-linecap="round"/>')
def svg(i,px,r=26):
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{px}" height="{px}" viewBox="18 18 72 72"><defs><clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="{r*.72}"/></clipPath></defs><g clip-path="url(#c)"><rect width="108" height="108" fill="{i[0]}"/>{i[1]}</g></svg>'
if __name__=='__main__':
    N=[('1','해와 책',A),('2','체크 노트',B),('3','밤 일기',C),('4','웃는 메모',D)]
    h=''.join(f'<div><div>{svg(i,190).replace("#c)","#c"+n+")").replace(chr(34)+"c"+chr(34),chr(34)+"c"+n+chr(34))}</div><p><b>{n}</b> {t}</p><div class="s">{svg(i,56).replace("#c)","#c"+n+")").replace(chr(34)+"c"+chr(34),chr(34)+"c"+n+chr(34))}</div></div>' for n,t,i in N)
    with P() as p:
        g=p.chromium.launch().new_page(viewport={'width':960,'height':400},device_scale_factor=2)
        g.set_content('<style>@font-face{font-family:P;src:url(file:///x)}body{margin:0;height:400px;display:flex;gap:40px;justify-content:center;align-items:center;background:#fff;font:22px "Noto Sans CJK KR",sans-serif;color:#222;text-align:center}p{margin:16px 0 12px}</style>'+h);g.screenshot(path='out/아이콘 후보.png')
