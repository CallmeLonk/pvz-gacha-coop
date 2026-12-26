import UnityPy,sys,json
from UnityPy.helpers.TypeTreeGenerator import TypeTreeGenerator
sys.stdout.reconfigure(encoding='utf8')
def load(p='apk/assets/bin/Data/data.unity3d'):
    env=UnityPy.load(p)
    g=TypeTreeGenerator('2022.3.62f3'); g.load_il2cpp(open('apk/lib/arm64-v8a/libil2cpp.so','rb').read(),open('apk/assets/bin/Data/Managed/Metadata/global-metadata.dat','rb').read())
    orig=g.get_nodes
    g.get_nodes=lambda a,c: orig(a[:-4] if a.endswith('.dll') else a,c)
    env.typetree_generator=g
    return env
