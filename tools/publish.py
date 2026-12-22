#!/usr/bin/env python3
import sys,pathlib,base64
sys.path.insert(0,str(pathlib.Path.home()/'workspace/custom-connectors/custom.github-releases/bin'))
from gh import req,upload_asset
OWNER='Informatibotweb';REPO='LinkLoopChat-Telegram';ROOT=pathlib.Path(__file__).resolve().parent.parent;OUT=pathlib.Path.home()/'workspace/your_files/linkloopchat-telegram'
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}')
if st!=200:
 st,j=req('POST','https://api.github.com/user/repos',{'name':REPO,'description':'LinkLoopChat client Telegram non ufficiale Nexiquar per Android Linux Windows','private':False,'auto_init':True});print('create',st);assert st in (200,201),j
for rel in ['README.md','NOTICE.md','LICENSE','core/TelegramEngine.java','core/PendingTdlibEngine.java','core/AppCredentials.java','desktop/Main.java','android/MainActivity.java','tools/build.py','tools/publish.py','assets/icon.png','assets/logo.png','DESIGN.md']:
 st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}');data={'message':'LinkLoopChat 0.9.1 fix icone sovrapposte e bolla ciao tagliata','content':base64.b64encode((ROOT/rel).read_bytes()).decode()}
 if st==200 and isinstance(j,dict) and 'sha' in j:data['sha']=j['sha']
 st,j=req('PUT',f'https://api.github.com/repos/{OWNER}/{REPO}/contents/{rel}',data);print('put',rel,st);assert st in (200,201),str(j)[:300]
tag='v0.9.1';st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}')
if st==200:rel=j
else:
 st,j=req('POST',f'https://api.github.com/repos/{OWNER}/{REPO}/releases',{'tag_name':tag,'name':'LinkLoopChat 0.9.1 fix icone e bolla (provvisoria)','body':'LinkLoopChat 0.9.1 per Android, Linux e Windows. Fix dallo screenshot Redmi di Mattia: icone header (telefono/cerca/tre punti) e composer (emoji/graffetta/microfono/invio) non sono piu enormi e sovrapposte: glifi 21dp (invio 20) con tratto sottile 1.65 in cerchi vetro da 38dp dentro bottoni 42dp, margini 4-6dp tra i bottoni, microfono e invio separati. Bolla in uscita con larghezza minima 108dp, padding 14 e riga ora+doppia spunta spaziata: anche un messaggio corto come ciao si legge intero senza tagli ne sovrapposizioni. Tab 25, ricerca 20. Restano vero Liquid Glass Apple chiaro, logo Liquid Composer, layout Telegram ufficiale, allega Nexiquar Drive/foto/video/documenti/audio/posizione/sondaggi/contatti, emoji/sticker/GIF, vocali, reazioni, rispondi/modifica/fissa, cerca. Perche l APK pesa solo circa 419 KB: e solo interfaccia Java, senza TDLib e senza librerie native; crescera quando TDLib sara integrato con le credenziali. Accesso solo numero e codice: credenziali integrate da Nexiquar dopo lo sblocco Telegram. Provvisoria: chat vere con TDLib, Android da riverificare sul Redmi.','draft':False,'prerelease':True});print('release',st);assert st in (200,201),j;rel=j
existing={a['name'] for a in rel.get('assets',[])}
assets=['LinkLoopChat-0.9.1-Android.apk','LinkLoopChat-0.9.1-Linux-x64.deb','LinkLoopChat-0.9.1-Linux-x64.tar.gz','LinkLoopChat-0.9.1-Windows-x64.zip','screenshot-chat-0.9.1.png','screenshot-login-0.9.1.png','anteprima-app-0.9.1.jpg','SHA256SUMS.txt']
for f in [OUT/n for n in assets]:
 if f.is_file() and f.name not in existing:
  st,j=upload_asset(rel['upload_url'],str(f),f.name);print('upload',f.name,st);assert st in (200,201),str(j)[:300]
st,j=req('GET',f'https://api.github.com/repos/{OWNER}/{REPO}/releases/tags/{tag}');print(j['html_url'],'assets',len(j['assets']))
for a in j['assets']:print(a['name'],a['size'],a['browser_download_url'])
