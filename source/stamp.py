"""업데이트 도장. 비밀 열쇠는 저장소 밖(/home/claude/keys)에만 둔다."""
import os,base64
from cryptography.hazmat.primitives.asymmetric import ec,utils
from cryptography.hazmat.primitives import hashes,serialization as S
P=os.environ.get('HARU_STAMP','/home/claude/keys/todayish_stamp.pem')
if not os.path.exists(P):
    if os.environ.get('HARU_NEW_STAMP')!='1':raise SystemExit('도장 열쇠가 없어요: '+P)
    fd=os.open(P,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600);os.write(fd,ec.generate_private_key(ec.SECP256R1()).private_bytes(S.Encoding.PEM,S.PrivateFormat.PKCS8,S.NoEncryption()));os.close(fd)
K=S.load_pem_private_key(open(P,'rb').read(),None)
PUB=base64.b64encode(K.public_key().public_bytes(S.Encoding.X962,S.PublicFormat.UncompressedPoint)).decode()
def stamp(name,c):
    """첫 줄(<!--haru 번호-->) 다음에 도장 줄을 넣는다. 도장은 파일 이름과 나머지 전체에 찍는다."""
    assert '<!--sig ' not in c;r,s=utils.decode_dss_signature(K.sign((name+'\n'+c).encode(),ec.ECDSA(hashes.SHA256())))
    h,b=c.split('\n',1);return h+'\n<!--sig '+base64.b64encode(r.to_bytes(32,'big')+s.to_bytes(32,'big')).decode()+'-->\n'+b
