package app.nexiquar.linkloopchat;
/** Adapter boundary for TDLib. Native tdjson is intentionally not bundled until
 * Mattia's own api_id/api_hash exist; no credentials are embedded. The UI state
 * machine already follows TDLib authorization states. */
public final class PendingTdlibEngine implements TelegramEngine {
 private Listener l;
 public void start(int apiId,String apiHash,Listener listener){l=listener;
  if(apiId<=0||apiHash==null||apiHash.trim().length()<16){l.onState(State.NEED_CREDENTIALS,"Inserisci api_id e api_hash di LinkLoopChat. Restano solo su questo dispositivo.");return;}
  l.onState(State.NEED_PHONE,"Credenziali salvate localmente. Inserisci il numero Telegram.");}
 public void sendPhone(String p){l.onState(State.NEED_CODE,"Numero ricevuto. Quando TDLib sarà collegato, Telegram invierà qui il codice.");}
 public void sendCode(String c){l.onState(State.READY,"Anteprima pronta: collegamento TDLib da attivare con le credenziali ufficiali.");demo();}
 public void sendPassword(String p){l.onState(State.READY,"Password ricevuta localmente.");demo();}
 private void demo(){java.util.List<String[]> c=new java.util.ArrayList<>();c.add(new String[]{"saved","Messaggi salvati","Anteprima LinkLoopChat"});c.add(new String[]{"nexiquar","Nexiquar","Client Telegram non ufficiale"});l.onChats(c);l.onMessages("saved",java.util.Arrays.asList("Benvenuto in LinkLoopChat","Login numero + codice già predisposto","Nessuna credenziale è inclusa nell'app"));}
 public void openChat(String id){l.onMessages(id,java.util.Arrays.asList("Chat pronta per TDLib"));}
 public void sendMessage(String chat,String text){l.onMessages(chat,java.util.Arrays.asList(text));}
}
