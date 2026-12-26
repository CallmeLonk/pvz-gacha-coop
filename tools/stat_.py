import json,re,sys
from lang import TR,EN
sys.stdout.reconfigure(encoding='utf8')
m=dict(json.load(open('meta_cjk.json',encoding='utf8')));x=json.load(open('xref.json',encoding='utf8'))
done={int(l.split('|')[0]) for f in('lit_ui','lit_story') for l in open(f'{TR}/{f}.txt',encoding='utf8') if l.strip()}
C=re.compile('[\u3000-\u9fff\uff00-\uffef]')
R=[(r'(?m)^花费：','Giá: '),(r'(?m)^冷却：','Hồi: '),(r'(?m)^射速：','Tốc bắn: '),(r'(?m)^攻速：','Tốc đánh: '),(r'(?m)^伤害：','Sát thương: '),(r'(?m)^补充：','Ghi chú: '),(r'(?m)^血量：','Máu: '),(r'(?m)^权重：','Trọng số: '),(r'(?m)^额外效果：','Hiệu ứng: '),(r'(?m)^射程：','Tầm: '),(r'(?m)^一次生产：','Sản lượng: '),(r'(?m)^生产速度：','Chu kỳ: '),(r'(?m)^种植类型：水地$','Trồng: dưới nước'),(r'(?m)^单次反伤伤害：','Phản sát thương: ')]
E=['Cost: ','Recharge: ','Fire rate: ','Attack rate: ','Damage: ','Notes: ','HP: ','Weight: ','Effect: ','Range: ','Sun made: ','Interval: ','Planted: on water','Damage reflected: ']
if EN: R=[(a,b) for (a,_),b in zip(R,E,strict=True)]
SEC,FIRST,MUSH,BODY,ARM=('s',' (first one in 3s)','Mushroom, costs 75 more sun by day','body','armor') if EN else (' giây',' (lần đầu 3 giây)','Nấm, ban ngày tốn thêm 75 nắng','thân','giáp')
def conv(s):
    for a,b in R: s=re.sub(a,b,s)
    s=re.sub(r'([\d.]+)秒',r'\1'+SEC,s)
    s=s.replace('（首次生产3'+SEC+'）',FIRST).replace('蘑菇，白天阳光增加75',MUSH)
    s=re.sub('本体([\\d]+)',BODY+r' \1',s); s=re.sub(r'\+一类(\d+)',' + '+ARM+r' 1: \1',s); s=re.sub(r'\+二类(\d+)',' + '+ARM+r' 2: \1',s)
    return s
if __name__=='__main__':
    seen=set()
    for i,s in m.items():
        if i in done or list(x[str(i)])!=['CardClick.idTakeShuzhi']: continue
        for l in conv(s).split('\n'):
            if C.search(l) and l not in seen: seen.add(l); print(l)
    print('---- left:',[ (i,s[:12]) for i,s in m.items() if i not in done and list(x[str(i)])!=['CardClick.idTakeShuzhi'] and not re.match('音频/|效果/|植物预设体|子弹/',s)])
