package app.nexiquar.linkloopchat;
import java.util.*;
/** Anteprima dichiarata usata solo senza credenziali integrate: non simula
 *  un accesso Telegram reale. Con le credenziali Nexiquar gira TdlibEngine. */
public final class PendingTdlibEngine implements TelegramEngine {
 private Listener l;
 private final List<String[]> demoChats=new ArrayList<>();
 public void start(int apiId,String apiHash,Listener listener){l=listener;
  l.onState(State.NEED_PHONE,"Numero e codice: le credenziali app le integra Nexiquar.");}
 public void sendPhone(String p){
  l.onState(State.NEED_CODE,"Anteprima: con TDLib Telegram invierà qui il codice.");}
 public void sendCode(String c){
  l.onState(State.READY,"Anteprima dichiarata: nessun account Telegram collegato.");demo();}
 public void sendPassword(String p){sendCode("");}
 private static String[] chat(String id,String title,String prev,String time,
   String unread,String flags,String type,String sub){
  return new String[]{id,title,prev,time,unread,flags,"",type,sub,""};}
 private static String[] msg(String id,String text,boolean mine,String kind){
  return new String[]{id,text,mine?"1":"0",mine?"14:22":"14:21",kind,
   "","","","","0","0","",""};}
 private void demo(){
  demoChats.clear();
  demoChats.add(chat("archived","Chat archiviate","LinkLoopChat News: nuova interfaccia","14:28","3","","archive",""));
  demoChats.add(chat("saved","Messaggi salvati","Tu: allega da Nexiquar Drive, foto, video…","14:22","","pt","saved","i tuoi messaggi"));
  demoChats.add(chat("nexiquar","Nexiquar","Client Telegram non ufficiale Nexiquar","14:14","6","vo","private","in linea"));
  demoChats.add(chat("team","Team Nexiquar","Sara: la nuova grafica è pronta","13:58","2","o","group","3 membri"));
  demoChats.add(chat("news","LinkLoopChat News","Liquid Glass sobrio, layout Telegram","13:46","128","mv","channel","canale"));
  demoChats.add(chat("support","LinkLoopChat Supporto","Come funziona l'accesso con numero e codice","13:36","","b","bot","bot"));
  demoChats.add(chat("foto","Foto e video","Tu: ecco le foto del drone","12:04","","t","private","ultimo accesso di recente"));
  l.onChats(demoChats);requestContacts();requestProfile();savedMessages();
 }
 private void savedMessages(){
  l.onMessages("saved",Arrays.asList(
   msg("1","Foto, sticker, video, documenti e audio veri da Telegram",false,"text"),
   new String[]{"5","Foto visibile in chat","0","14:23","photo",
     "assets/logo.png","assets/logo.png","logo.png","image/png","0","0","",""},
   new String[]{"6","Documento.pdf","1","14:24","document","","",
     "Documento.pdf","application/pdf","204800","0","",""},
   new String[]{"7","Messaggio vocale","0","14:25","voice","","","","",
     "0","7","",""}));
 }
 public void openChat(String id){
  if(id.equals("saved")){savedMessages();return;}
  String title=id,prev="Anteprima LinkLoopChat";
  for(String[] c:demoChats)if(c[0].equals(id)){title=c[1];prev=c[2];}
  l.onMessages(id,Arrays.asList(
   msg("1",prev,false,"text"),
   msg("2","Anteprima dichiarata: accedi per vedere le chat vere",false,"text")));
 }
 public void sendMessage(String chat,String text){
  l.onMessages(chat,Collections.singletonList(msg("local"+System.currentTimeMillis(),text,true,"text")));}
 public void requestContacts(){
  if(l==null)return;
  l.onContacts(Arrays.asList(
   new String[]{"nexiquar","Nexiquar","nexiquar","","","in linea","0"},
   new String[]{"team","Team Nexiquar","","","","3 membri","0"}));}
 public void requestProfile(){
  if(l==null)return;
  l.onProfile(new String[]{"me","Profilo anteprima","","",
   "Accedi con numero e codice per vedere il tuo profilo Telegram vero.",
   "","anteprima","private","",""});}
 public void requestChatInfo(String chat){
  if(l==null)return;
  for(String[] c:demoChats)if(c[0].equals(chat)){
   l.onChatInfo(chat,new String[]{c[0],c[1],"","","Anteprima dichiarata.",
    "",c[8],c[7],c[7].equals("bot")?"/start\tAvvia il bot\n/help\tAiuto":"", ""});
   return;}}
 public void openContact(String userId){l.onNavigateChat(userId,userId);openChat(userId);}
 public void clickInline(String chat,String messageId,String type,String data){
  l.onNotice("Anteprima: pulsante bot non collegato a Telegram.");}
 public void downloadMedia(String chat,String messageId){
  l.onNotice("Anteprima: nessun file Telegram da scaricare.");}
 public void sendFile(String chat,String path,String kind){
  l.onMessages(chat,Collections.singletonList(
   msg("local"+System.currentTimeMillis(),new java.io.File(path).getName(),true,kind)));}
 public void react(String chat,String messageId,String emoji){
  l.onMessages(chat,Collections.singletonList(msg("local"+System.currentTimeMillis(),emoji,true,"text")));}
 public void editMessage(String chat,String messageId,String text){
  l.onMessages(chat,Collections.singletonList(msg(messageId,text,true,"text")));}
 public void deleteMessage(String chat,String messageId){l.onNotice("Anteprima: messaggio eliminato localmente.");}
 public void pinMessage(String chat,String messageId){l.onNotice("Anteprima: messaggio fissato localmente.");}
 public void logout(){l.onState(State.NEED_PHONE,"Anteprima chiusa.");}
}
