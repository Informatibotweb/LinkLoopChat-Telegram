#!/usr/bin/env python3
import sys,pathlib,base64
sys.path.insert(0,str(pathlib.Path.home()/'workspace/custom-connectors/custom.github-releases/bin'))
from gh import req,upload_asset
OWNER='Informatibotweb';REPO='LinkLoopChat-Telegram';ROOT=pathlib.Path(__file__).resolve().parent.parent;OUT=pathlib.Path.home()/'workspace/your_files/linkloopchat-telegram'
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}')
if st!=200:
 st,j=req('POST','https://api.github.com/user/repos',{'name':REPO,'description':'LinkLoopChat client Telegram non ufficiale Nexiquar per Android Linux Windows','private':False,'auto_init':True});print('create',st);assert st in (200,201),j
for rel in ['core/cloud/Json.java','core/cloud/Crypto.java','core/cloud/Tg.java','core/cloud/DriveClient.java','core/cloud/Config.java','README.md','NOTICE.md','LICENSE','core/TelegramEngine.java','core/PendingTdlibEngine.java','core/TdlibEngine.java','core/AppCredentials.java','native/README.md','desktop/Main.java','android/MainActivity.java','tools/build.py','tools/publish.py','assets/icon.png','assets/logo.png','DESIGN.md']:
 st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}');data={'message':'LinkLoopChat 1.2.0 Liquid Glass ovunque, info iOS, picker Nexiquar Cloud diretto','content':base64.b64encode((ROOT/rel).read_bytes()).decode()}
 if st==200 and isinstance(j,dict) and 'sha' in j:data['sha']=j['sha']
 st,j=req('PUT',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}',data);print('put',rel,st);assert st in (200,201),str(j)[:300]
tag='v1.2.0';st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}')
if st==200:rel=j
else:
 st,j=req('POST',f'https://api.github.com/repos/{OWNER}/{REPO}/releases',{'tag_name':tag,'name':'LinkLoopChat 1.2.0 Liquid Glass ovunque, info Telegram iOS, Nexiquar Cloud diretto','body':'LinkLoopChat 1.2.0 per Android, Linux e Windows. Redesign Telegram iOS: Liquid Glass su tutto (fogli e menu in vetro, niente dialoghi grigi; righe chat, bolle, header, tab bar e composer in vetro trasparente con rifrazione). Info persona come Telegram iOS: foto hero a tutto schermo, nome/stato sopra la foto, azioni in vetro (chiama/video/silenzia/cerca o comandi bot), card cellulare/username/bio, schede media con conteggi veri; fix bio che mostrava il formattedText grezzo. Picker Nexiquar Cloud diretto: accedi con account Nexiquar dentro LinkLoopChat, navighi le cartelle, cerchi il file e viene decifrato e inviato subito in chat, senza scaricarlo a mano da Drive. Chat vere TDLib, credenziali integrate da Nexiquar: accesso solo numero e codice. Client non ufficiale. Da verificare sul Redmi reale.','draft':False,'prerelease':False});print('release',st);assert st in (200,201),j;rel=j
existing={a['name'] for a in rel.get('assets',[])}
assets=['LinkLoopChat-1.2.0-Android.apk','LinkLoopChat-1.2.0-Linux-x64.deb','LinkLoopChat-1.2.0-Linux-x64.tar.gz','LinkLoopChat-1.2.0-Windows-x64.zip','screenshot-chat-1.2.0.png','screenshot-login-1.2.0.png','anteprima-app-1.2.0.jpg','SHA256SUMS.txt']
for f in [OUT/n for n in assets]:
 if f.is_file() and f.name not in existing:
  st,j=upload_asset(rel['upload_url'],str(f),f.name);print('upload',f.name,st);assert st in (200,201),str(j)[:300]
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}');print(j['html_url'],'assets',len(j['assets']))
for a in j['assets']:print(a['name'],a['size'],a['browser_download_url'])
