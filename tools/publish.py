#!/usr/bin/env python3
import sys,pathlib,base64
sys.path.insert(0,str(pathlib.Path.home()/'workspace/custom-connectors/custom.github-releases/bin'))
from gh import req,upload_asset
OWNER='Informatibotweb';REPO='LinkLoopChat-Telegram';ROOT=pathlib.Path(__file__).resolve().parent.parent;OUT=pathlib.Path.home()/'workspace/your_files/linkloopchat-telegram'
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}')
if st!=200:
 st,j=req('POST','https://api.github.com/user/repos',{'name':REPO,'description':'LinkLoopChat client Telegram non ufficiale Nexiquar per Android Linux Windows','private':False,'auto_init':True});print('create',st);assert st in (200,201),j
for rel in ['core/cloud/Json.java','core/cloud/Crypto.java','core/cloud/Tg.java','core/cloud/DriveClient.java','core/cloud/Config.java','README.md','NOTICE.md','LICENSE','core/TelegramEngine.java','core/PendingTdlibEngine.java','core/TdlibEngine.java','core/AppCredentials.java','native/README.md','desktop/Main.java','android/MainActivity.java','tools/build.py','tools/publish.py','assets/icon.png','assets/logo.png','DESIGN.md','lib/imageio-webp-3.12.0.jar','lib/imageio-core-3.12.0.jar','lib/imageio-metadata-3.12.0.jar','lib/common-lang-3.12.0.jar','lib/common-io-3.12.0.jar','lib/common-image-3.12.0.jar','lib/jlayer-1.0.1.jar','lib/mp3spi-1.9.5.4.jar','lib/tritonus-share-0.3.7.4.jar','lib/jorbis-0.0.17.4.jar','lib/vorbisspi-1.0.3.3.jar']:
 st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}');data={'message':'LinkLoopChat 1.3.0 sticker animati, sezioni, player musicale, ricerca pubblica, web','content':base64.b64encode((ROOT/rel).read_bytes()).decode()}
 if st==200 and isinstance(j,dict) and 'sha' in j:data['sha']=j['sha']
 st,j=req('PUT',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}',data);print('put',rel,st);assert st in (200,201),str(j)[:300]
tag='v1.3.0';st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}')
if st==200:rel=j
else:
 st,j=req('POST',f'https://api.github.com/repos/{OWNER}/{REPO}/releases',{'tag_name':tag,'name':'LinkLoopChat 1.3.0 sticker animati, sezioni forum, player musicale, ricerca pubblica','body':'LinkLoopChat 1.3.0 per Android, Linux e Windows. Sticker animati veri (WebM in loop su Android, WebP animato su PC: prima su desktop erano invisibili), pannello sticker Salvati/Recenti/Pacchetti, click su uno sticker apre il pacchetto con Aggiungi pacchetto e Salva nei preferiti. Sezioni forum visibili: lista sezioni e chip, niente piu sezione aperta a caso. Player musicale interno con coda, seek, avanti/indietro (desktop MP3/OGG/WAV interni). Icona Linux corretta nella barra delle app, compenetrazioni corrette, messaggi lunghi a capo senza tagli, Liquid Glass piu opaco e leggibile. Ricerca pubblica di canali e gruppi esterni con apertura e iscrizione. Versione web su https://linkloopchat.netlify.app (grafica responsive Android/Linux/Windows/macOS). Chat vere TDLib, credenziali integrate da Nexiquar: accesso solo numero e codice. Client non ufficiale. Da verificare sul Redmi e sul PC reali.','draft':False,'prerelease':False});print('release',st);assert st in (200,201),j;rel=j
existing={a['name'] for a in rel.get('assets',[])}
assets=['LinkLoopChat-1.3.0-Android.apk','LinkLoopChat-1.3.0-Linux-x64.deb','LinkLoopChat-1.3.0-Linux-x64.tar.gz','LinkLoopChat-1.3.0-Windows-x64.zip','screenshot-chat-1.3.0.png','screenshot-login-1.3.0.png','anteprima-app-1.3.0.jpg','SHA256SUMS.txt']
for f in [OUT/n for n in assets]:
 if f.is_file() and f.name not in existing:
  st,j=upload_asset(rel['upload_url'],str(f),f.name);print('upload',f.name,st);assert st in (200,201),str(j)[:300]
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}');print(j['html_url'],'assets',len(j['assets']))
for a in j['assets']:print(a['name'],a['size'],a['browser_download_url'])
