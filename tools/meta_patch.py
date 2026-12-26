import struct,json,sys
from lang import TR
def patch(src,dst):
    b=bytearray(open(src,'rb').read()); h=list(struct.unpack_from('<8i',b,0))
    assert h[0]&0xffffffff==0xFAB11BAF and h[1]==31
    so,ss,do,ds=h[2:6]; assert (so,ss,do,ds)==(256,69048,69304,273492),h
    tr={int(k):v for k,v in json.load(open(f'{TR}/lit.json',encoding='utf8')).items()}
    org=dict(json.load(open('meta_cjk.json',encoding='utf8')))
    out=bytearray(); n=ss//8; ent=[]
    for i in range(n):
        l,x=struct.unpack_from('<II',b,so+8*i); r=bytes(b[do+x:do+x+l])
        if i in tr:
            assert r.decode('utf8')==org[i]; r=tr[i].encode('utf8')
        ent.append((len(r),len(out))); out+=r
    while len(out)%4: out+=b'\0'
    while len(b)%4: b+=b'\0'
    nd=len(b); b+=out
    for i,e in enumerate(ent): struct.pack_into('<II',b,so+8*i,*e)
    struct.pack_into('<ii',b,16,nd,len(out))
    open(dst,'wb').write(b); print('meta',n,len(tr),nd,len(out),len(b))
if __name__=='__main__': patch('apk/assets/bin/Data/Managed/Metadata/global-metadata.dat','out/global-metadata.dat')
