#!/usr/bin/env python3
import sys,pathlib,base64
sys.path.insert(0,str(pathlib.Path.home()/'workspace/custom-connectors/custom.github-releases/bin'))
from gh import req,upload_asset
OWNER='Informatibotweb';REPO='LinkLoopChat-Telegram';ROOT=pathlib.Path(__file__).resolve().parent.parent;OUT=pathlib.Path.home()/'workspace/your_files/linkloopchat-telegram'
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}')
if st!=200:
 st,j=req('POST','https://api.github.com/user/repos',{'name':REPO,'description':'LinkLoopChat client Telegram non ufficiale Nexiquar per Android Linux Windows','private':False,'auto_init':True});print('create',st);assert st in (200,201),j
for rel in ['README.md','core/TelegramEngine.java','core/PendingTdlibEngine.java','desktop/Main.java','android/MainActivity.java','tools/build.py','tools/publish.py','assets/icon.png']:
 st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}');data={'message':'LinkLoopChat 0.2.0 Liquid Glass','content':base64.b64encode((ROOT/rel).read_bytes()).decode()}
 if st==200 and isinstance(j,dict) and 'sha' in j:data['sha']=j['sha']
 st,j=req('PUT',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}',data);print('put',rel,st);assert st in (200,201),str(j)[:300]
tag='v0.2.0';st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}')
if st==200:rel=j
else:
 st,j=req('POST',f'https://api.github.com/repos/{OWNER}/{REPO}/releases',{'tag_name':tag,'name':'LinkLoopChat 0.2.0 Liquid Glass (provvisoria)','body':'LinkLoopChat 0.2.0, client Telegram non ufficiale Nexiquar per Android, Linux e Windows.\n\nNuova interfaccia chat professionale in vero Liquid Glass come il Nexiquar Store (aurora, backdrop sfocato campionato, rifrazione, speculare, rim light, bordi stondati): lista chat, conversazione con bolle, composer e login a passi. Login numero/codice/password 2FA predisposto secondo gli stati TDLib. api_id/api_hash vengono inseriti dall utente e salvati solo sul dispositivo: nessuna credenziale e inclusa.\n\nStato provvisorio: motore nativo TDLib da collegare quando saranno disponibili le credenziali proprie LinkLoopChat; questa build non simula un accesso Telegram reale.','draft':False,'prerelease':True});print('release',st);assert st in (200,201),j;rel=j
existing={a['name'] for a in rel.get('assets',[])}
assets=['LinkLoopChat-0.2.0-Android.apk','LinkLoopChat-0.2.0-Linux-x64.deb','LinkLoopChat-0.2.0-Linux-x64.tar.gz','LinkLoopChat-0.2.0-Windows-x64.zip','screenshot-chat-0.2.0.png','screenshot-login-0.2.0.png','anteprima-app-0.2.0.jpg','SHA256SUMS.txt']
for f in [OUT/n for n in assets]:
 if f.is_file() and f.name not in existing:
  st,j=upload_asset(rel['upload_url'],str(f),f.name);print('upload',f.name,st);assert st in (200,201),str(j)[:300]
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}');print(j['html_url'],'assets',len(j['assets']))
for a in j['assets']:print(a['name'],a['size'],a['browser_download_url'])
