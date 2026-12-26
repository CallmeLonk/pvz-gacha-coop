"""Bien dich dual/ thanh out/classes2.dex va doi activity trong AndroidManifest.xml sang DualActivity."""
import os,sys,glob,struct,shutil,subprocess
sys.path.insert(0,'tools')
from sdk import sdk,build_tools
from arsc import pool
bt,exe,bat=build_tools(); os.makedirs('out',exist_ok=True)
jar=sorted(glob.glob(os.path.join(sdk(),'platforms','android-*','android.jar')))
if not jar: sys.exit('Can Android platform (android.jar): cai trong SDK Manager')
shutil.rmtree('out/cls',ignore_errors=True); os.makedirs('out/cls')
from lang import EN
T=dict(ON='2 players: ON',OFF='2 players',READY='Waiting...',SOLO='1 PLAYER',YOURS='This is your card!',THEIRS="The other player's card",SHOP='Your shop',THEIR_SHOP="The other player's shop",DRAW='Your turn to draw a card',WAIT_DRAW='Wait: the other player is drawing') if EN else \
  dict(ON='2 người chơi: BẬT',OFF='2 người chơi',READY='Chờ người kia',SOLO='1 NGƯỜI',YOURS='Thẻ của bạn đó!',THEIRS='Thẻ của người kia',SHOP='Cửa hàng của bạn',THEIR_SHOP='Cửa hàng của người kia',DRAW='Bạn rút thẻ',WAIT_DRAW='Chờ người kia rút thẻ')
os.makedirs('out/gen',exist_ok=True)
open('out/gen/Txt.java','w',encoding='utf8').write('package com.callmelonk.dual; final class Txt { static final String '+', '.join(f'{k} = "{v}"' for k,v in T.items())+'; }')
src=glob.glob('dual/src/**/*.java',recursive=True)+['out/gen/Txt.java']; stub=glob.glob('dual/stub/**/*.java',recursive=True)
subprocess.check_call(['javac','-nowarn','-Xlint:-options','-encoding','utf8','--release','8','-cp',jar[-1],'-d','out/cls']+src+stub)
cls=glob.glob('out/cls/com/callmelonk/**/*.class',recursive=True)
subprocess.check_call([bt+'d8'+bat,'--release','--min-api','26','--lib',jar[-1],'--classpath','out/cls','--output','out']+cls)
os.replace('out/classes.dex','out/classes2.dex')
b=open('apk/AndroidManifest.xml','rb').read(); t,hs,size=struct.unpack_from('<HHI',b,0); assert t==3 and size==len(b)
p,n,c=pool(b,hs,{'com.unity3d.player.UnityPlayerActivity':'com.callmelonk.dual.DualActivity'}); assert c==1,c
o=bytearray(b[:hs]+p+b[n:]); struct.pack_into('<I',o,4,len(o)); open('out/AndroidManifest.xml','wb').write(o); print('dual ok',os.path.getsize('out/classes2.dex'))
