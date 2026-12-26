"""Dung APK Viet hoa: python build.py [vi] [en]  ->  out/vh.apk, out/en.apk  (chay bang python trong venv, Windows/macOS/Linux)"""
import os,sys,hashlib,zipfile,subprocess
os.chdir(os.path.dirname(os.path.abspath(__file__)))
SHA='f723a4726a3f32a03d85f52bb75d7b1fb08d0508a74e9b86bfeaeb727ffe0f6b'
h=hashlib.sha256()
with open('orig.apk','rb') as f:
    for b in iter(lambda:f.read(1<<20),b''): h.update(b)
if h.hexdigest()!=SHA: sys.exit('orig.apk khong dung ban goc 0.60.0 hoac bi hong khi chep')
if not os.path.exists('apk/.ok'):
    zipfile.ZipFile('orig.apk').extractall('apk'); open('apk/.ok','w').close()
os.makedirs('out',exist_ok=True)
env=dict(os.environ,PYTHONIOENCODING='utf8',PYTHONUTF8='1')
LANGS=sys.argv[1:] or ['vi','en']
for lang in LANGS:
  env['PVZ_LANG']=lang
  for s in('build_tr','arsc','dual','duo','meta_patch','patch','pack'):
    print('==',lang,s,flush=True); subprocess.check_call([sys.executable,f'tools/{s}.py'],env=env)
print('XONG:',*[{'vi':'out/vh.apk','en':'out/en.apk'}[l] for l in LANGS])
