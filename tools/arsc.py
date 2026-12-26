import struct
def pool(b,p,rep):
    """Thay chuoi trong string pool tai p -> (pool moi, vi tri sau pool cu, so lan thay)"""
    t2,h2,s2,n,ns,fl,so,sty=struct.unpack_from('<HHIIIIII',b,p); assert t2==1 and ns==0
    offs=struct.unpack_from(f'<{n}I',b,p+h2); utf8=bool(fl&0x100); S=[]
    def ln(q):
        v=b[q]; 
        return (((v&0x7f)<<8)|b[q+1],q+2) if v&0x80 else (v,q+1)
    for o in offs:
        q=p+so+o
        if utf8: _,q=ln(q); L,q=ln(q); S.append(b[q:q+L].decode('utf8'))
        else:
            L=struct.unpack_from('<H',b,q)[0]; q+=2
            if L&0x8000: L=((L&0x7fff)<<16)|struct.unpack_from('<H',b,q)[0]; q+=2
            S.append(b[q:q+2*L].decode('utf-16le'))
    c=sum(s in rep for s in S); print('arsc strings',n,'utf8',utf8,'hits',c); S=[rep.get(s,s) for s in S]
    d=bytearray(); no=[]
    e=lambda v: bytes([0x80|(v>>8),v&255]) if v>127 else bytes([v])
    for s in S:
        no.append(len(d))
        if utf8: r=s.encode('utf8'); d+=e(len(s.encode('utf-16le'))//2)+e(len(r))+r+b'\0'
        else:
            r=s.encode('utf-16le'); L=len(r)//2; d+=(struct.pack('<H',L) if L<0x8000 else struct.pack('<HH',0x8000|(L>>16),L&0xffff))+r+b'\0\0'
    while len(d)%4: d+=b'\0'
    so2=h2+4*n; pool=struct.pack('<HHIIIIII',1,h2,so2+len(d),n,0,fl,so2,0)+struct.pack(f'<{n}I',*no)+d
    return pool,p+s2,c
def patch(b,rep):
    b=bytes(b); t,hs,size=struct.unpack_from('<HHI',b,0); assert t==2 and size==len(b)
    d,n,c=pool(b,hs,rep); out=bytearray(b[:hs]+d+b[n:]); struct.pack_into('<I',out,4,len(out)); return bytes(out),c
if __name__=='__main__':
    from lang import NAME
    r,c=patch(open('apk/resources.arsc','rb').read(),{'抽卡版PVZ':NAME}); assert c==1; open('out/resources.arsc','wb').write(r)
