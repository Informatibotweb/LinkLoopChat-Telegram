package app.nexiquar.linkloopchat;
/** Credenziali API di LinkLoopChat, integrate nell'app da Nexiquar come nei
 *  client pubblici (iMe, Plus, ecc.): l'utente inserisce solo numero e codice,
 *  mai api_id/api_hash da my.telegram.org.
 *  I valori reali vengono iniettati in build (variabili LINKLOOP_API_ID /
 *  LINKLOOP_API_HASH) appena Telegram sblocca la creazione dell'app; nel
 *  sorgente pubblico restano vuoti e nessuna credenziale e' committata. */
public final class AppCredentials {
 public static final int API_ID = 0;
 public static final String API_HASH = "";
 public static boolean embedded(){ return API_ID>0 && API_HASH!=null && API_HASH.length()>=16; }
 private AppCredentials(){}
}
