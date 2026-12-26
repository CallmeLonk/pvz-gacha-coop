import json,re,sys,collections
sys.stdout.reconfigure(encoding='utf8'); sys.path.insert(0,'tools')
from lang import TR
from stat_ import conv,m,x
C=re.compile('[\u3000-\u303f\u3400-\u9fff\uff00-\uffef]')
un=lambda s:s.replace('\\n','\n')
lit={}
for f in('lit_ui','lit_story'):
    for l in open(f'{TR}/{f}.txt',encoding='utf8').read().split('\n'):
        if l: a,b=l.split('|',1); lit[int(a)]=un(b)
phr=[tuple(l.split('=>')) for l in open(f'{TR}/stat_phr.txt',encoding='utf8').read().split('\n') if l]
for i,s in m.items():
    if i in lit or list(x[str(i)])!=['CardClick.idTakeShuzhi']: continue
    out=[]
    for l in conv(s).split('\n'):
        for a,b in phr: l=l.replace(a,b)
        out.append(l)
    lit[i]='\n'.join(out)
KEEP='半夏|空白|小鸡电台|雨行者_阿翔|杰斯顿·钢丝球·威廉姆斯|小林见过夕|平生意|雾岐|拉狗厨师长|阿都ai42|此注销|伞|ねこはしずく|TAICHILEAF-闪耀繁星|耄3tr|豌豆电台'
bad=[(i,t) for i,t in lit.items() if C.search(re.sub(KEEP,'',t))]
print('literals',len(lit),'bad',bad[:20])
# newline / marker sanity
for i,t in lit.items():
    if t.count('\n')!=m[i].count('\n'): print('NL diff',i,repr(m[i][:40]),repr(t[:40]))
A={}
for f in('asset','card'):
    for l in open(f'{TR}/{f}.txt',encoding='utf8').read().split('\n'):
        if l:
            a,b=l.split('=>',1)
            if un(a) in A and A[un(a)]!=un(b): print('DUP',a,b,A[un(a)])
            A[un(a)]=un(b)
rows=[r for r in json.load(open('assets_cjk.json',encoding='utf8')) if r['type']=='MonoBehaviour' and r['cls'] in('CardClick','TextMeshProUGUI','TextMeshPro','tips')]
miss={r['s'] for r in rows if r['s'] not in A and r['s'].strip() not in A}
print('asset uniq',len({r['s'] for r in rows}),'missing',len(miss)); [print('  MISS',json.dumps(s,ensure_ascii=False)) for s in miss]
print('unused',[a[:30] for a in A if a not in {r['s'] for r in rows}])
json.dump({str(k):v for k,v in lit.items()},open(f'{TR}/lit.json','w',encoding='utf8'),ensure_ascii=False)
json.dump(A,open(f'{TR}/asset.json','w',encoding='utf8'),ensure_ascii=False)
