#!/usr/bin/env python3
import os,pathlib,shutil,subprocess,zipfile,tarfile,hashlib
from PIL import Image,ImageFilter
ROOT=pathlib.Path(__file__).resolve().parent.parent;WS=ROOT.parent;OUT=WS/'your_files'/'linkloopchat-telegram';BUILD=ROOT/'build';VERSION='1.3.0'
JDK=pathlib.Path.home()/'tools'/'jdk17'/'bin';SDK=pathlib.Path.home()/'tools'/'android-sdk';BT=SDK/'build-tools'/'35.0.0';AJ=SDK/'platforms'/'android-35'/'android.jar'
def run(c):print('+',' '.join(map(str,c)));subprocess.run([str(x) for x in c],check=True,env={**os.environ,'JAVA_HOME':str(JDK.parent),'PATH':str(JDK)+os.pathsep+os.environ.get('PATH','')})
def jre(n):b=WS/'nexiquar-drive-app'/'build'/'jre'/n;return [p for p in b.iterdir() if p.is_dir()][0]
if BUILD.exists():shutil.rmtree(BUILD)
BUILD.mkdir(parents=True);OUT.mkdir(parents=True,exist_ok=True)
gen=BUILD/'gen';gen.mkdir(parents=True)
api_id=os.environ.get('LINKLOOP_API_ID','0');api_hash=os.environ.get('LINKLOOP_API_HASH','')
cred=ROOT/'core'/'AppCredentials.java'
cred_file=os.environ.get('LINKLOOP_CREDENTIALS_FILE','')
if cred_file and pathlib.Path(cred_file).is_file():
 gen.mkdir(parents=True,exist_ok=True);cred=gen/'AppCredentials.java';shutil.copy(cred_file,cred);print('Credenziali LinkLoopChat integrate in build da file sicuro (valori non mostrati)')
elif api_id!='0' and api_hash:
 cred=gen/'AppCredentials.java'
 cred.write_text('package app.nexiquar.linkloopchat;\npublic final class AppCredentials{public static final int API_ID='+api_id+';public static final String API_HASH="'+api_hash+'";public static boolean embedded(){return API_ID>0&&API_HASH.length()>=16;}private AppCredentials(){}}\n')
 print('Credenziali LinkLoopChat integrate in build (valori non mostrati)')
cloud_src=[ROOT/'core'/'cloud'/n for n in ['Json.java','Crypto.java','Tg.java','DriveClient.java']]
drive_cfg=WS/'nexiquar-drive-app'/'core'/'app'/'nexiquar'/'drive'/'core'/'Config.java'
if drive_cfg.is_file():
 cfg_dir=gen/'cloud';cfg_dir.mkdir(parents=True,exist_ok=True)
 cfg=cfg_dir/'Config.java'
 cfg.write_text(drive_cfg.read_text().replace('package app.nexiquar.drive.core;','package app.nexiquar.linkloopchat.cloud;'))
 print('Config Nexiquar Cloud integrata in build (valori non mostrati)')
else:
 cfg=ROOT/'core'/'cloud'/'Config.java';print('ATTENZIONE: config Nexiquar Cloud placeholder')
cloud_src.append(cfg)
cls=BUILD/'classes';cls.mkdir();run([JDK/'javac' ,'-encoding','UTF-8','-cp',ROOT/'lib'/'jna-5.14.0.jar','-d',cls,ROOT/'core'/'TelegramEngine.java',ROOT/'core'/'PendingTdlibEngine.java',ROOT/'core'/'TdlibEngine.java',cred,ROOT/'desktop'/'Main.java']+cloud_src)
# fat jar: JNA + decoder WebP (sticker desktop) + audio MP3/OGG (player interno)
# I servizi SPI (META-INF/services) vanno uniti, non sovrascritti.
import zipfile as _zf
services={}
for jar_name in ['jna-5.14.0.jar','imageio-webp-3.12.0.jar','imageio-core-3.12.0.jar',
 'imageio-metadata-3.12.0.jar','common-lang-3.12.0.jar','common-io-3.12.0.jar',
 'common-image-3.12.0.jar','jlayer-1.0.1.jar','mp3spi-1.9.5.4.jar',
 'tritonus-share-0.3.7.4.jar','jorbis-0.0.17.4.jar','vorbisspi-1.0.3.3.jar']:
 with _zf.ZipFile(ROOT/'lib'/jar_name) as z:
  for n in z.namelist():
   if n.endswith('/') or n in ('META-INF/MANIFEST.MF',):continue
   if n.startswith('META-INF/') and not n.startswith('META-INF/services/'):continue
   if n.startswith('META-INF/services/'):
    services.setdefault(n,[]).append(z.read(n).decode('utf-8','ignore'));continue
   dest=cls/n;dest.parent.mkdir(parents=True,exist_ok=True);dest.write_bytes(z.read(n))
for n,parts in services.items():
 lines=[]
 for part in parts:
  for line in part.splitlines():
   line=line.strip()
   if line and not line.startswith('#') and line not in lines:lines.append(line)
 dest=cls/n;dest.parent.mkdir(parents=True,exist_ok=True)
 dest.write_text('\n'.join(lines)+'\n')
shutil.copy(ROOT/'assets'/'logo.png',cls/'logo.png');jar=BUILD/'linkloopchat.jar';mf=BUILD/'MANIFEST.MF';mf.write_text('Main-Class: app.nexiquar.linkloopchat.Main\n');run([JDK/'jar','--create','--file',jar,'--manifest',mf,'-C',cls,'.'])
# Linux tar + deb
stage=BUILD/'linux'/'LinkLoopChat';stage.mkdir(parents=True);shutil.copytree(jre('linux-x64'),stage/'runtime',symlinks=True);shutil.copy(jar,stage/'linkloopchat.jar');shutil.copy(ROOT/'assets'/'icon.png',stage/'icon.png');shutil.copy(ROOT/'assets'/'logo.png',stage/'logo.png');shutil.copy(ROOT/'LICENSE',stage/'LICENSE');shutil.copy(ROOT/'NOTICE.md',stage/'NOTICE.md')
shutil.copy(ROOT/'native'/'linux-x64'/'libtdjson.so',stage/'libtdjson.so');subprocess.run(['strip','--strip-unneeded',str(stage/'libtdjson.so')])
sh=stage/'linkloopchat';sh.write_text('#!/bin/sh\nDIR="$(CDPATH= cd -- "$(dirname -- "$(readlink -f "$0")")" && pwd)"\nexec "$DIR/runtime/bin/java" -jar "$DIR/linkloopchat.jar" "$@"\n');sh.chmod(0o755)
(stage/'linkloopchat.desktop').write_text('[Desktop Entry]\nType=Application\nName=LinkLoopChat\nComment=Client Telegram non ufficiale Nexiquar\nExec=/opt/linkloopchat/linkloopchat\nIcon=linkloopchat\nTerminal=false\nCategories=Network;Chat;\nStartupWMClass=app.nexiquar.linkloopchat.Main\nStartupNotify=true\n')
with tarfile.open(OUT/f'LinkLoopChat-{VERSION}-Linux-x64.tar.gz','w:gz',compresslevel=1) as t:t.add(stage,arcname='LinkLoopChat')
deb=BUILD/'deb';shutil.copytree(stage,deb/'opt'/'linkloopchat');(deb/'usr'/'share'/'applications').mkdir(parents=True);shutil.copy(stage/'linkloopchat.desktop',deb/'usr'/'share'/'applications'/'linkloopchat.desktop')
logo_im=Image.open(ROOT/'assets'/'icon.png').convert('RGBA')
for sz in (48,64,128,256,512):
 icons=deb/'usr'/'share'/'icons'/'hicolor'/f'{sz}x{sz}'/'apps';icons.mkdir(parents=True)
 logo_im.resize((sz,sz)).save(icons/'linkloopchat.png')
pix=deb/'usr'/'share'/'pixmaps';pix.mkdir(parents=True)
logo_im.resize((128,128)).save(pix/'linkloopchat.png')
(deb/'DEBIAN').mkdir();kb=sum(p.stat().st_size for p in deb.rglob('*') if p.is_file() and not p.is_symlink())//1024
(deb/'DEBIAN'/'control').write_text(f'Package: linkloopchat\nVersion: {VERSION}\nSection: net\nPriority: optional\nArchitecture: amd64\nInstalled-Size: {kb}\nMaintainer: Nexiquar\nDescription: LinkLoopChat client Telegram non ufficiale\n Motore TDLib integrato, accesso con numero e codice.\n')
for p in deb.rglob('*'):
 if not p.is_symlink():p.chmod(0o755 if p.is_dir() or os.access(p,os.X_OK) else 0o644)
run(['dpkg-deb','-Zgzip','-z1','--build','--root-owner-group',deb,OUT/f'LinkLoopChat-{VERSION}-Linux-x64.deb'])
# Windows
wst=BUILD/'windows'/'LinkLoopChat';wst.mkdir(parents=True);shutil.copytree(jre('windows-x64'),wst/'runtime',symlinks=True);shutil.copy(jar,wst/'linkloopchat.jar');shutil.copy(ROOT/'assets'/'icon.png',wst/'icon.png');shutil.copy(ROOT/'assets'/'logo.png',wst/'logo.png');shutil.copy(ROOT/'LICENSE',wst/'LICENSE');shutil.copy(ROOT/'NOTICE.md',wst/'NOTICE.md')
shutil.copy(ROOT/'native'/'windows-x64'/'tdjson.dll',wst/'tdjson.dll')
(wst/'LinkLoopChat.bat').write_text('@echo off\r\nstart "" "%~dp0runtime\\bin\\javaw.exe" -jar "%~dp0linkloopchat.jar"\r\n')
(wst/'LEGGIMI.txt').write_text('LinkLoopChat per Windows\r\nDoppio clic LinkLoopChat.bat. Runtime e motore TDLib inclusi. Accedi con numero e codice Telegram.\r\n')
with zipfile.ZipFile(OUT/f'LinkLoopChat-{VERSION}-Windows-x64.zip','w',zipfile.ZIP_DEFLATED,compresslevel=1) as z:
 for p in wst.rglob('*'):
  if p.is_file():z.write(p,p.relative_to(wst.parent))
# Android
out=BUILD/'android';out.mkdir();acls=out/'classes';acls.mkdir();run([JDK/'javac','-encoding','UTF-8','-cp',str(AJ)+os.pathsep+str(ROOT/'lib'/'jna-android-classes.jar'),'-d',acls,ROOT/'core'/'TelegramEngine.java',ROOT/'core'/'PendingTdlibEngine.java',ROOT/'core'/'TdlibEngine.java',cred,ROOT/'android'/'MainActivity.java']+cloud_src)
cjar=out/'classes.jar';run([JDK/'jar','--create','--file',cjar,'-C',acls,'.']);run([BT/'d8','--lib',AJ,'--min-api','26','--output',out,cjar,ROOT/'lib'/'jna-android-classes.jar'])
res=out/'res';logo=Image.open(ROOT/'assets'/'icon.png').convert('RGBA')
for nm,px in {'mdpi':48,'hdpi':72,'xhdpi':96,'xxhdpi':144,'xxxhdpi':192}.items():
 d=res/f'mipmap-{nm}';d.mkdir(parents=True);canvas=int(px*108/48)
 bg=logo.resize((int(canvas*1.25),)*2).filter(ImageFilter.GaussianBlur(canvas*0.06));bg=bg.crop(((bg.width-canvas)//2,(bg.height-canvas)//2,(bg.width+canvas)//2,(bg.height+canvas)//2))
 fg=Image.new('RGBA',(canvas,canvas),(0,0,0,0));art=logo.resize((int(canvas*.64),)*2);fg.alpha_composite(art,((canvas-art.width)//2,(canvas-art.height)//2))
 bg.save(d/'ic_launcher_background.png');fg.save(d/'ic_launcher_foreground.png');logo.resize((px,px)).save(d/'ic_launcher.png');logo.resize((px,px)).save(d/'ic_launcher_round.png')
dr=res/'drawable-nodpi';dr.mkdir(parents=True);Image.open(ROOT/'assets'/'logo.png').convert('RGBA').resize((512,512)).save(dr/'logo.png')
anyd=res/'mipmap-anydpi-v26';anyd.mkdir(parents=True);xml='<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android"><background android:drawable="@mipmap/ic_launcher_background"/><foreground android:drawable="@mipmap/ic_launcher_foreground"/></adaptive-icon>\n'
(anyd/'ic_launcher.xml').write_text(xml);(anyd/'ic_launcher_round.xml').write_text(xml)
manifest=out/'AndroidManifest.xml';manifest.write_text('''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.nexiquar.linkloopchat">
<uses-permission android:name="android.permission.INTERNET"/><uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/><uses-permission android:name="android.permission.RECORD_AUDIO"/><uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>
<application android:label="LinkLoopChat" android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round" android:theme="@android:style/Theme.Material.NoActionBar" android:allowBackup="false" android:extractNativeLibs="true">
<activity android:name=".MainActivity" android:exported="true" android:configChanges="orientation|screenSize|keyboardHidden"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity>
<provider android:name=".MainActivity$FileProvider" android:authorities="app.nexiquar.linkloopchat.files" android:exported="false" android:grantUriPermissions="true"/></application></manifest>''')
run([BT/'aapt2','compile','--dir',res,'-o',out/'res.zip']);unsigned=out/'unsigned.apk'
run([BT/'aapt2','link','-o',unsigned,'-I',AJ,'--manifest',manifest,'--min-sdk-version','26','--target-sdk-version','35','--version-code','15','--version-name',VERSION,out/'res.zip'])
with zipfile.ZipFile(unsigned,'a',zipfile.ZIP_DEFLATED) as z:
 z.write(out/'classes.dex','classes.dex')
 for abi,src in [('arm64-v8a','android-arm64'),('armeabi-v7a','android-arm'),('x86_64','android-x64')]:
  z.write(ROOT/'native'/src/'libtdjson.so',f'lib/{abi}/libtdjson.so')
  z.write(ROOT/'native'/'jna'/abi/'libjnidispatch.so',f'lib/{abi}/libjnidispatch.so')
aligned=out/'aligned.apk';run([BT/'zipalign','-f','4',unsigned,aligned]);apk=OUT/f'LinkLoopChat-{VERSION}-Android.apk';ks=WS/'nexiquar-drive-app'/'build'/'nexiquar-drive.keystore'
run([BT/'apksigner','sign','--ks',ks,'--ks-pass','pass:nexiquar-drive','--key-pass','pass:nexiquar-drive','--out',apk,aligned]);run([BT/'apksigner','verify','--print-certs',apk])
lines=[f"{hashlib.sha256(p.read_bytes()).hexdigest()}  {p.name}" for p in sorted(OUT.iterdir()) if p.is_file() and VERSION in p.name]
(OUT/'SHA256SUMS.txt').write_text('\n'.join(lines)+'\n');print('\n'.join(lines))
