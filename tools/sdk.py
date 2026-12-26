"""Find the Android SDK on Windows, macOS or Linux."""
import os,sys,glob,re
WIN=os.name=='nt'
def sdk():
    c=[os.environ.get('ANDROID_HOME'),os.environ.get('ANDROID_SDK_ROOT'),os.path.join(os.environ.get('LOCALAPPDATA',''),'Android','Sdk') if WIN else None,
       os.path.expanduser('~/Library/Android/sdk'),os.path.expanduser('~/Android/Sdk'),'/opt/homebrew/share/android-commandlinetools','/usr/local/share/android-commandlinetools']
    for p in c:
        if p and os.path.isdir(p): return p
    sys.exit('Khong thay Android SDK. Cai Android Studio hoac dat bien ANDROID_HOME.')
def build_tools():
    exe,bat=('.exe','.bat') if WIN else ('','')
    d=[p for p in glob.glob(os.path.join(sdk(),'build-tools','*')) if os.path.exists(os.path.join(p,'zipalign'+exe))]
    d=sorted(d,key=lambda p:[int(x) for x in re.findall(r'\d+',os.path.basename(p))])
    if not d or int(re.findall(r'\d+',os.path.basename(d[-1]))[0])<35: sys.exit('Can Android build-tools 35 tro len (zipalign -P 16).')
    return d[-1]+os.sep,exe,bat
if __name__=='__main__': print(os.path.join(sdk(),'platform-tools','adb'+('.exe' if WIN else '')).replace('\\','/'))
