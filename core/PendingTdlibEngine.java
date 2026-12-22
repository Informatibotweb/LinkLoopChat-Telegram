package app.nexiquar.linkloopchat;
import java.util.*;
/** Adapter boundary for TDLib. Native tdjson is intentionally not bundled until
 * Mattia's own api_id/api_hash exist; no credentials are embedded. The UI state
 * machine already follows TDLib authorization states. Preview chats are clearly
 * labelled as preview and never simulate a real Telegram login. */
public final class PendingTdlibEngine implements TelegramEngine {
 private Listener l;
 public void start(int apiId,String apiHash,Listener listener){l=listener;
  if(apiId<=0||apiHash==null||apiHash.trim().length()<16){
   l.onState(State.NEED_PHONE,"Numero e codice: le credenziali app le integra Nexiquar.");return;}
  l.onState(State.NEED_PHONE,"Inserisci il numero Telegram.");}
 public void sendPhone(String p){
  l.onState(State.NEED_CODE,"Numero ricevuto. Quando TDLib sarà collegato, Telegram invierà qui il codice.");}
 public void sendCode(String c){
  l.onState(State.READY,"Anteprima pronta: collegamento TDLib da attivare con le credenziali ufficiali.");demo();}
 public void sendPassword(String p){
  l.onState(State.READY,"Password ricevuta localmente.");demo();}
 private void demo(){
  List<String[]> c=new ArrayList<>();
  c.add(new String[]{"archived","Chat archiviate","LinkLoopChat News: nuova interfaccia","14:28","3"});
  c.add(new String[]{"saved","Messaggi salvati","Allega da Nexiquar Drive, foto, video…","14:22",""});
  c.add(new String[]{"nexiquar","Nexiquar","Client Telegram non ufficiale Nexiquar","14:14","6"});
  c.add(new String[]{"news","LinkLoopChat News","Grafica ufficiale Telegram, Liquid Glass","13:46",""});
  c.add(new String[]{"support","LinkLoopChat Supporto","Come funziona l'accesso con numero e codice","13:36",""});
  l.onChats(c);savedMessages();
 }
 private void savedMessages(){
  l.onMessages("saved",Arrays.asList(
   "Benvenuto in LinkLoopChat",
   "Allega da Nexiquar Drive, foto, video, documenti e audio",
   "Vocali · posizione · sondaggi · sticker e GIF",
   "Tasto destro su un messaggio: reazioni, rispondi, modifica, fissa",
   "Accedi solo con numero e codice: le credenziali app le integra Nexiquar"));
 }
 public void openChat(String id){
  if(id.equals("nexiquar"))l.onMessages(id,Arrays.asList(
   "LinkLoopChat è il client Telegram non ufficiale di Nexiquar",
   "Appena Telegram sblocca la creazione dell'app, colleghiamo TDLib e arrivano le chat vere"));
  else if(id.equals("news"))l.onMessages(id,Arrays.asList(
   "Novità: grafica del Telegram ufficiale con Liquid Glass",
   "Android, Linux e Windows con la stessa grafica"));
  else savedMessages();
 }
 public void sendMessage(String chat,String text){l.onMessages(chat,Arrays.asList(text));}
}
