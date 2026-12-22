# Librerie native TDLib

I binari `libtdjson`/`tdjson.dll` (TDLib 1.8.71) per Android (arm64/arm/x86_64),
Linux x64 e Windows x64 provengono dal pacchetto pubblico `tdlib2` su pub.dev
(prebuilt dal sorgente tdlib/td, licenza Boost Software License 1.0, vedi
LICENSE-tdlib2). Non sono committati nel repo: `tools/build.py` li cerca in
`native/<piattaforma>/`. JNA (lib/) e' sotto LGPL/Apache, vedi lib/.
