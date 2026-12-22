package app.nexiquar.linkloopchat;
import java.util.*;
/** Adapter boundary for TDLib. Native tdjson is intentionally not bundled until
 * Mattia's own api_id/api_hash exist; no credentials are embedded. The UI state
 * machine already follows TDLib authorization states. Preview chats are clearly
 * labelled as preview and never simulate a real Telegram login. */
public final class PendingTdlibEngine implements TelegramEngine {
 private Listener l;
 private List<String[]> demoChats=new ArrayList<>();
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
  // id, nome, anteprima, ora, non letti, flag: m=muto p=fissato o=online v=verificato t=spunte
  c.add(new String[]{"archived","Chat archiviate","LinkLoopChat News: nuova interfaccia","14:28","3",""});
  c.add(new String[]{"saved","Messaggi salvati","Tu: allega da Nexiquar Drive, foto, video…","14:22","","pt"});
  c.add(new String[]{"nexiquar","Nexiquar","Client Telegram non ufficiale Nexiquar","14:14","6","vo"});
  c.add(new String[]{"team","Team Nexiquar","Sara: la nuova grafica è pronta","13:58","2","o"});
  c.add(new String[]{"news","LinkLoopChat News","Liquid Glass sobrio, layout Telegram","13:46","128","mv"});
  c.add(new String[]{"support","LinkLoopChat Supporto","Come funziona l'accesso con numero e codice","13:36","",""});
  c.add(new String[]{"foto","Foto e video","Tu: ecco le foto del drone","12:04","","t"});
  demoChats=c;l.onChats(c);savedMessages();
 }
 private void savedMessages(){
  l.onMessages("saved",Arrays.asList(
   "Benvenuto in LinkLoopChat",
   "Tu: ciao",
   "Tu: Allega da Nexiquar Drive, foto, video, documenti e audio",
   "Vocali, posizione, sondaggi, sticker e GIF dal pulsante allega",
   "Tu: Tasto destro su un messaggio: reazioni, rispondi, modifica, fissa",
   "Accedi solo con numero e codice: le credenziali app le integra Nexiquar"));
 }
 public void openChat(String id){
  if(id.equals("nexiquar"))l.onMessages(id,Arrays.asList(
   "LinkLoopChat è il client Telegram non ufficiale di Nexiquar",
   "Appena Telegram sblocca la creazione dell'app, colleghiamo TDLib e arrivano le chat vere"));
  else if(id.equals("news"))l.onMessages(id,Arrays.asList(
   "Novità: Liquid Glass del Nexiquar Store",
   "Android, Linux e Windows con la stessa grafica"));
  else if(id.equals("saved"))savedMessages();
  else{
   String preview="Anteprima LinkLoopChat";
   for(String[] c:demoChats)if(c[0].equals(id))preview=c[2];
   l.onMessages(id,Arrays.asList(preview,
    "Anteprima dichiarata: le chat vere arrivano con il motore TDLib"));
  }
 }
 public void sendMessage(String chat,String text){l.onMessages(chat,Arrays.asList(text));}
}
