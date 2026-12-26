import sys; sys.path.insert(0,'tools')
from lang import APK
import zipfile,sys,os,subprocess,glob
R={'assets/bin/Data/data.unity3d':'out/data.unity3d','assets/bin/Data/Managed/Metadata/global-metadata.dat':'out/global-metadata.dat'}
if os.path.exists('out/AndroidManifest.xml'): R['AndroidManifest.xml']='out/AndroidManifest.xml'
if os.path.exists('out/resources.arsc'): R['resources.arsc']='out/resources.arsc'
import hashlib,uuid
open('out/guid','w').write(str(uuid.UUID(hashlib.md5(b''.join(open(v,'rb').read() for v in R.values())).hexdigest()))); R['assets/bin/Data/unity_app_guid']='out/guid'
zi=zipfile.ZipFile('orig.apk'); zo=zipfile.ZipFile('out/u.apk','w')
for i in zi.infolist():
    if i.filename.startswith('META-INF/') and i.filename.endswith(('.SF','.RSA','.MF')): continue
    d=open(R[i.filename],'rb').read() if i.filename in R else zi.read(i.filename)
    j=zipfile.ZipInfo(i.filename,(1981,1,1,1,1,2)); j.compress_type=i.compress_type; j.external_attr=i.external_attr
    zo.writestr(j,d,compresslevel=6)
if os.path.exists('out/classes2.dex'): zo.write('out/classes2.dex','classes2.dex',zipfile.ZIP_DEFLATED)
if os.path.exists('out/libduo.so'): zo.write('out/libduo.so','lib/arm64-v8a/libduo.so',zipfile.ZIP_DEFLATED)
zo.close()
sys.path.insert(0,'tools')
from sdk import build_tools
bt,exe,bat=build_tools()
assert os.path.exists('vh.jks'),'Thieu vh.jks: khong ky bang khoa khac, se khong cai de duoc'
# Mat khau khoa ky: bien PVZ_KS_PASS, hoac file vh.pass (khong dua len git)
if 'PVZ_KS_PASS' not in os.environ:
    assert os.path.exists('vh.pass'),'Thieu mat khau khoa ky: dat bien PVZ_KS_PASS hoac tao file vh.pass'
    os.environ['PVZ_KS_PASS']=open('vh.pass').read().strip()
subprocess.check_call([bt+'zipalign'+exe,'-f','-P','16','4','out/u.apk','out/a.apk'])
subprocess.check_call([bt+'apksigner'+bat,'sign','--ks','vh.jks','--ks-pass','env:PVZ_KS_PASS','--out',APK,'out/a.apk'])
subprocess.check_call([bt+'apksigner'+bat,'verify',APK]); print('signed and verified',os.path.getsize(APK))
