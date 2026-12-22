# NOTICE — LinkLoopChat

LinkLoopChat è un client Telegram **non ufficiale** di Nexiquar, non affiliato a Telegram.

Il layout riprende quello del client ufficiale (lista chat, ricerca, barra
inferiore) e la grafica è il Liquid Glass del Nexiquar Store. Il codice
sorgente Android ufficiale è libero (GPLv2):
https://github.com/DrKLO/Telegram — client desktop ufficiale (GPLv3):
https://github.com/telegramdesktop/tdesktop

Questo repository è distribuito sotto GPLv2 (vedi LICENSE). Nome e logo Telegram non sono
usati come marchio dell'app: il rebrand è LinkLoopChat.

Le credenziali API (api_id/api_hash) di LinkLoopChat vengono integrate nell'app
da Nexiquar in fase di build, come nei client pubblici: l'utente accede solo con
numero di telefono e codice. Nel sorgente pubblico i valori sono vuoti
(`core/AppCredentials.java`) e nessuna credenziale è committata.
