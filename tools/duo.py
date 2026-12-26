"""Bien dich duo/duo.c (che do 2 nguoi) thanh out/libduo.so. Can Android NDK: dat ANDROID_NDK_HOME, hoac giai nen vao ../ndk-tai/."""
import os,sys,glob,subprocess
c=[os.environ.get('ANDROID_NDK_HOME')]+sorted(glob.glob('../ndk-tai/android-ndk-*'),reverse=True)
b=[x for r in c if r for x in glob.glob(os.path.join(r,'toolchains/llvm/prebuilt/*/bin/clang'+('.exe' if os.name=='nt' else '')))]
if not b: sys.exit('Can Android NDK: dat ANDROID_NDK_HOME (r28 tro len)')
os.makedirs('out',exist_ok=True)
subprocess.check_call([b[0],'--target=aarch64-linux-android26','-shared','-fPIC','-O2','-Wall','-Wl,-z,max-page-size=16384',*(['-DTHU'] if os.environ.get('PVZ_THU') else []),'-o','out/libduo.so','duo/duo.c','-llog','-ldl'])
print('duo ok',os.path.getsize('out/libduo.so'))
