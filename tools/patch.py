import sys,os,json,struct,glob; sys.path.insert(0,'tools')
from tt import load
from lang import TR,NEW,EN
from PIL import Image,ImageFont
import numpy as np
A=json.load(open(f'{TR}/asset.json',encoding='utf8'))
def T(s):
    if s in A: return A[s]
    k=s.strip()
    if k in A: return s.replace(k,A[k])
    if k and set(k)=={'喵'}: return ' '.join(['meow' if EN else 'meo']*min(len(k),40)).capitalize()+'...'
    return None
cjk=lambda s:any('\u3000'<=c<='\u9fff' or '\uff00'<=c<='\uffef' for c in s)
env=load();F=env.file.files
FT=ImageFont.truetype('vn700.ttf',100)
def width(s):  # em
    import re
    s=re.sub('<[^>]*>','',s); return max((FT.getlength(l)/100 for l in s.split('\n')),default=0)
def owidth(s):
    return max((sum(1 if ord(c)>0x2e7f else .55 for c in l) for l in s.split('\n')),default=0)
TW=json.load(open(f'{TR}/layout.json',encoding='utf8')) if os.path.exists(f'{TR}/layout.json') else {}
rows=json.load(open('assets_cjk.json',encoding='utf8'))
by={}
for r in rows:
    if r['type']=='MonoBehaviour' and r['cls'] in('CardClick','TextMeshProUGUI','TextMeshPro','tips'): by.setdefault((r['file'],r['pid']),[]).append(r)
print('objs',len(by)); nstr=0; lay=0
for (fn,pid),rs in by.items():
    o=F[fn].objects[pid]; raw=bytes(o.get_raw_data()); out=bytearray(raw)
    for r in sorted(rs,key=lambda r:-r['off']):
        off=r['off']; l=struct.unpack_from('<i',raw,off)[0]; s=raw[off+4:off+4+l].decode('utf8'); assert s==r['s']
        t=T(s); assert t is not None,s
        e=t.encode('utf8'); out[off:off+4+(l+3)//4*4]=struct.pack('<i',len(e))+e+b'\0'*(-len(e)%4); nstr+=1
    o.set_raw_data(bytes(out))
# layout
for fn,f in F.items():
    if not hasattr(f,'objects'): continue
    for pid,o in f.objects.items():
        if o.type.name!='MonoBehaviour': continue
        try:c=o.parse_monobehaviour_head().m_Script.deref_parse_as_object().m_ClassName
        except Exception: continue
        key=f'{fn}/{pid}'
        if c not in('TextMeshPro','TextMeshProUGUI'): continue
        if (fn,pid) not in by and key not in TW: continue
        orig=by[(fn,pid)][0]['s'] if (fn,pid) in by else ''
        t=o.read_typetree(); u=1 if c.endswith('UGUI') else .1
        ex=TW.get(key,{})
        go=f.objects[t['m_GameObject']['m_PathID']].read(); W=H=None
        for cp in go.m_Component:
            co=f.objects[cp.component.path_id]
            if co.type.name=='RectTransform':
                r=co.read()
                if r.m_AnchorMin.x==r.m_AnchorMax.x and r.m_AnchorMin.y==r.m_AnchorMax.y: W,H=r.m_SizeDelta.x,r.m_SizeDelta.y
        if W is None or t['m_enableAutoSizing']: print('skip layout',key,repr(orig[:20])); continue
        m=t['m_margin']; fs=t['m_fontSize']*u
        w=W-m['x']-m['z']; h=H-m['y']-m['w']
        nl=max(1,len(orig.rstrip('\n').split('\n')))
        ow=min(owidth(orig)*fs*1.12, 1e9); 
        # number of lines the original needed
        import math
        lines=sum(max(1,math.ceil(owidth(l)*fs/max(w,fs))) for l in (orig.rstrip('\n').split('\n')))
        nw=max(w,fs*1.1) if lines>nl or ow<=w else w
        nh=max(h,lines*fs*1.27+fs*.1)
        one=orig.strip(); al=t['m_HorizontalAlignment']
        if one and '\n' not in one and len(one)<=14 and not ex.get('wrap') and go.m_Name not in('bbbbb','ccccc','ddddd','介绍文本') and one!='向僵尸射出豌豆':
            nh=max(h,fs*1.37); t['m_enableWordWrapping']=0
            if len(one)<=8 and not any(ch.isdigit() for ch in one) or ex.get('center'):
                span=owidth(one)*fs; nw=ex.get('w',span*(1.7 if len(one)<=2 else 1.25))
                # centre of the original lettering, measured from the box centre
                cx=(m['x']-m['z'])/2+(-(w-span)/2 if al&1 else (w-span)/2 if al&4 else 0)
                cx+=ex.get('dx',0)
                m['x']=W/2+cx-nw/2; m['z']=W/2-cx-nw/2; w=nw; t['m_HorizontalAlignment']=2
            else: nw=max(w,ow)
        nw=ex.get('w',nw); nh=ex.get('h',nh)
        dw=nw-w; dh=nh-h
        al=t['m_HorizontalAlignment']; va=t['m_VerticalAlignment']
        if al&1: m['z']-=dw
        elif al&4: m['x']-=dw
        else: m['x']-=dw/2; m['z']-=dw/2
        if va==256: m['w']-=dh
        elif va==1024: m['y']-=dh
        else: m['y']-=dh/2; m['w']-=dh/2
        if 'rect' in ex:   # [tam x, tam y, rong, cao] theo toa do canvas cha: dat han khung chu, canh giua
            q=r.m_LocalScale; cx,cy,bw,bh=ex['rect']; ox=(cx-r.m_AnchoredPosition.x)/q.x; oy=(cy-r.m_AnchoredPosition.y)/q.y; bw/=q.x; bh/=q.y
            m['x']=W/2+ox-bw/2; m['z']=W/2-ox-bw/2; m['y']=H/2-oy-bh/2; m['w']=H/2+oy-bh/2
            t['m_HorizontalAlignment']=2; t['m_VerticalAlignment']=512; t['m_enableWordWrapping']=1
        t['m_text']=T(t['m_text']) or t['m_text']; t['m_enableAutoSizing']=1; t['m_fontSizeMax']=ex.get('max',t['m_fontSize']); t['m_fontSizeMin']=round(t['m_fontSize']*.4,2)
        if ex.get('nowrap'): t['m_enableWordWrapping']=0
        o.save_typetree(t); lay+=1
print('strings',nstr,'layout',lay)
# fonts
FONT={('sharedassets0.assets',71):600,('sharedassets1.assets',1590):700,('sharedassets1.assets',1591):600,('sharedassets1.assets',1592):600,('sharedassets1.assets',1593):800}
for (fn,pid),w in FONT.items():
    o=F[fn].objects[pid]; t=o.read_typetree(); d=open(f'vn{w}.ttf','rb').read()
    t['m_FontData']=list(d) if isinstance(t['m_FontData'],list) and t['m_FontData'] and isinstance(t['m_FontData'][0],int) else d
    o.save_typetree(t); print('font',t['m_Name'],o.read_typetree()['m_FontNames'])
ress={}
def res(n):
    if n not in ress: ress[n]=bytearray(F[n].bytes)
    return ress[n]
for fn,pids in {'sharedassets0.assets':(129,130,131),'sharedassets1.assets':(18832,18833,18834,18835,18836,18837,18838)}.items():
    for pid in pids:
        o=F[fn].objects[pid]; t=o.read_typetree(); w,h=t['m_AtlasWidth'],t['m_AtlasHeight']
        for k in('m_GlyphTable','m_CharacterTable','m_UsedGlyphRects','m_glyphInfoList'): t[k]=[]
        t['m_FreeGlyphRects']=[{'m_X':0,'m_Y':0,'m_Width':w-1,'m_Height':h-1}]
        t['m_FontFeatureTable']['m_GlyphPairAdjustmentRecords']=[]
        fi=t['m_FaceInfo']; a=fi['m_AscentLine'];de=fi['m_DescentLine']
        fi.update(m_FamilyName='Be Vietnam Pro VH',m_UnitsPerEM=1000,m_LineHeight=108.0,m_AscentLine=88.0,m_DescentLine=-21.0,m_CapLine=66.6,m_MeanLine=47.7,m_SuperscriptOffset=88.0,m_SubscriptOffset=-21.0,m_StrikethroughOffset=19.1,m_TabWidth=24.0)
        o.save_typetree(t)
        to=F[fn].objects[t['m_AtlasTextures'][0]['m_PathID']]; tx=to.read(); sd=tx.m_StreamData
        assert (tx.m_Width,tx.m_Height)==(w,h),(tx.m_Width,w)
        if sd and sd.size:
            n=sd.path.split('/')[-1]; b=res(n); assert sd.size==w*h; b[sd.offset:sd.offset+sd.size]=bytes(sd.size); print('atlas',t['m_Name'],n,w,h)
        else:
            tx.image_data=bytes(len(tx.image_data)); tx.save(); print('atlas inline',t['m_Name'])
# images
from UnityPy.export.Texture2DConverter import image_to_texture2d
texs=[(f,q,o,o.read()) for f,x in F.items() if hasattr(x,'objects') for q,o in x.objects.items() if o.type.name=='Texture2D']
jobs=[]
for p in sorted(glob.glob(f'{NEW}/*.png')):
    fn,pid=os.path.basename(p)[:-4].rsplit('@',1); base=F[fn].objects[int(pid)].read(); raw0=bytes(base.get_image_data())
    for f2,q2,o2,t2 in texs:
        if t2.m_Name==base.m_Name and (t2.m_Width,t2.m_Height)==(base.m_Width,base.m_Height):
            same=bytes(t2.get_image_data())==raw0
            if (f2,q2)!=(fn,int(pid)): print('twin',p,f2,q2,same)
            if same: jobs.append((p,f2,q2))
for p,fn,pid in jobs:
    tx=F[fn].objects[pid].read()
    im=Image.open(p).convert('RGBA'); assert im.size==(tx.m_Width,tx.m_Height),(p,im.size)
    sd=tx.m_StreamData; data=b''; 
    for i in range(tx.m_MipCount):
        q=im.resize((max(1,im.width>>i),max(1,im.height>>i)),Image.LANCZOS) if i else im
        d,f2=image_to_texture2d(q,tx.m_TextureFormat); assert int(f2)==int(tx.m_TextureFormat); data+=bytes(d)
    assert len(data)==sd.size,(p,len(data),sd.size,tx.m_MipCount)
    b=res(sd.path.split('/')[-1]); b[sd.offset:sd.offset+sd.size]=data; print('img',p)
N={(f,q) for _,f,q in jobs}; nq=0
for n,f in list(F.items()):
    if not hasattr(f,'objects'): continue
    for pid,o in f.objects.items():
        if o.type.name!='Sprite': continue
        t=o.read_typetree(); rd=t['m_RD']; tx=rd['texture']; fn=n if tx['m_FileID']==0 else os.path.basename(f.externals[tx['m_FileID']-1].path)
        if (fn,tx['m_PathID']) not in N or t['m_Name'] in('SelectorScreen_BG_Right','options_menuback'): continue
        r=t['m_Rect']; T2=F[fn].objects[tx['m_PathID']].read(); w,h=r['width'],r['height']
        if t['m_PixelsToUnits']<=0: continue
        q=rd['textureRect']; full=q['width']>=w-1 and q['height']>=h-1
        if rd['m_VertexData']['m_VertexCount']<=4 and full: continue  # already shows the whole image
        if fn=='sharedassets0.assets' and tx['m_PathID'] in(7,8): continue
        ppu=t['m_PixelsToUnits']; px,py=t['m_Pivot']['x']*w,t['m_Pivot']['y']*h; W2,H2=T2.m_Width,T2.m_Height
        c=[(0,0),(0,h),(w,0),(w,h)]
        pos=b''.join(struct.pack('<3f',(x-px)/ppu,(y-py)/ppu,0) for x,y in c); uv=b''.join(struct.pack('<2f',(r['x']+x)/W2,(r['y']+y)/H2) for x,y in c)
        rd['m_VertexData']['m_VertexCount']=4; rd['m_VertexData']['m_DataSize']=pos+bytes(32); rd['m_IndexBuffer']=type(rd['m_IndexBuffer'])(struct.pack('<6H',0,1,2,2,1,3))
        sm=rd['m_SubMeshes'][0]; sm['indexCount']=6; sm['vertexCount']=4; rd['textureRect']=dict(r); rd['textureRectOffset']={'x':0.0,'y':0.0}
        o.save_typetree(t); nq+=1
print('quads',nq)
from UnityPy.streams import EndianBinaryReader
for n,b in ress.items():
    old=F[n]; nw=EndianBinaryReader(bytes(b)); 
    for k in('flags','name'):
        if hasattr(old,k): setattr(nw,k,getattr(old,k))
    F[n]=nw
os.makedirs('out',exist_ok=True)
env.file.mark_changed() if hasattr(env.file,'mark_changed') else None
open('out/data.unity3d','wb').write(env.file.save(packer='lz4')); print('saved',os.path.getsize('out/data.unity3d'))
