package app.nexiquar.linkloopchat;
import com.sun.jna.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
/** Motore Telegram vero basato su TDLib (tdjson) via JNA.
 *  Credenziali app integrate in build da Nexiquar: l'utente usa solo
 *  numero di telefono, codice Telegram ed eventuale password 2FA. */
public final class TdlibEngine implements TelegramEngine {
 public static String dataDir=null;
 public interface TdJson extends Library {
  int td_create_client_id();
  void td_send(int clientId,String request);
  String td_receive(double timeout);
  String td_execute(String request);
 }
 private TdJson td; private int clientId; private Listener l;
 private int apiId; private String apiHash;
 private volatile State state=State.NEED_PHONE;
 private volatile String currentChat=null;
 private volatile String lastSentText=null; private volatile long lastSentAt=0;
 private final Map<String,Map<String,Object>> chats=new ConcurrentHashMap<>();
 private final ScheduledExecutorService sched=Executors.newSingleThreadScheduledExecutor();
 private volatile ScheduledFuture<?> pendingEmit=null;
 private int extraSeq=0;
 private volatile boolean paramsSent=false;

 public void start(int apiId,String apiHash,Listener listener){
  this.apiId=apiId;this.apiHash=apiHash;this.l=listener;
  Thread t=new Thread(this::run,"linkloop-tdlib");t.setDaemon(true);t.start();
 }
 private TdJson load(){
  Map<String,Object> opts=new HashMap<>();
  opts.put(Library.OPTION_STRING_ENCODING,"UTF-8");
  List<String> candidates=new ArrayList<>();
  String prop=System.getProperty("linkloop.tdjson");
  if(prop!=null)candidates.add(prop);
  String env=System.getenv("LINKLOOP_TDJSON");
  if(env!=null)candidates.add(env);
  boolean win=System.getProperty("os.name","").toLowerCase().contains("win");
  String libName=win?"tdjson.dll":"libtdjson.so";
  try{
   File jarDir=new File(TdlibEngine.class.getProtectionDomain()
     .getCodeSource().getLocation().toURI()).getParentFile();
   if(jarDir!=null)candidates.add(new File(jarDir,libName).getPath());
  }catch(Exception ignored){}
  candidates.add(new File(System.getProperty("user.dir","."),libName).getPath());
  candidates.add("tdjson");
  Exception last=null;
  for(String c:candidates){
   try{ return Native.load(c,TdJson.class,opts); }
   catch(Throwable e){ last=e instanceof Exception?(Exception)e:new RuntimeException(e); }
  }
  throw new RuntimeException("Libreria TDLib non trovata",last);
 }
 private void run(){
  try{
   td=load();
   try{ td.td_execute("{\"@type\":\"setLogVerbosityLevel\",\"new_verbosity_level\":1}"); }
   catch(Throwable ignored){}
   clientId=td.td_create_client_id();
   send(obj("@type","getAuthorizationState"));
   while(true){
    String r=td.td_receive(10.0);
    if(r==null)continue;
    Object parsed=Json.parse(r);
    if(parsed instanceof Map)handle(asMap(parsed));
   }
  }catch(Throwable e){
   state=State.ERROR;
   if(l!=null)l.onState(State.ERROR,"Motore Telegram non avviato: "+e.getMessage());
  }
 }
 private synchronized void send(Map<String,Object> req){
  if(td==null||clientId==0)return;
  td.td_send(clientId,Json.write(req));
 }
 private Map<String,Object> req(String type){
  Map<String,Object> m=obj("@type",type);m.put("@extra","r"+(++extraSeq));return m;
 }
 private void handle(Map<String,Object> m){
  String type=str(m.get("@type"));
  if(type.equals("updateAuthorizationState")){
   Map<String,Object> s=asMap(m.get("authorization_state"));
   authState(str(s.get("@type")),s);
  }else if(type.startsWith("authorizationState")){
   authState(type,m);
  }else if(type.equals("error")){
   String msg=str(m.get("message"));
   if(l!=null)l.onState(state,friendlyError(msg));
  }else if(type.equals("updateNewChat")){
   Map<String,Object> chat=asMap(m.get("chat"));
   chats.put(str(chat.get("id")),chat);scheduleEmit();
  }else if(type.equals("updateChatTitle")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("title",m.get("title"));scheduleEmit();}
  }else if(type.equals("updateChatLastMessage")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("last_message",m.get("last_message"));
    if(m.get("positions")!=null)c.put("positions",m.get("positions"));scheduleEmit();}
  }else if(type.equals("updateChatPosition")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){
    List<Object> pos=new ArrayList<>();
    Object old=c.get("positions");
    if(old instanceof List)for(Object p:(List<?>)old){
     Map<String,Object> pm=asMap(p);
     if(!str(asMap(pm.get("list")).get("@type"))
        .equals(str(asMap(asMap(m.get("position")).get("list")).get("@type"))))pos.add(p);
    }
    pos.add(m.get("position"));c.put("positions",pos);scheduleEmit();
   }
  }else if(type.equals("updateChatReadInbox")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("unread_count",m.get("unread_count"));scheduleEmit();}
  }else if(type.equals("updateChatNotificationSettings")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("notification_settings",m.get("notification_settings"));scheduleEmit();}
  }else if(type.equals("updateNewMessage")){
   Map<String,Object> msg=asMap(m.get("message"));
   String chatId=str(msg.get("chat_id"));
   boolean outgoing=Boolean.TRUE.equals(msg.get("is_outgoing"));
   String text=messageText(msg);
   if(outgoing&&text.equals(lastSentText)
      &&System.currentTimeMillis()-lastSentAt<15000)return;
   if(chatId.equals(currentChat)&&l!=null)
    l.onMessages(chatId,Collections.singletonList(outgoing?"Tu: "+text:text));
  }else if(type.equals("messages")){
   // risposta a getChatHistory: @extra = hist:<chatId>
   String extra=str(m.get("@extra"));
   if(extra.startsWith("hist:")){
    String chatId=extra.substring(5);
    List<Object> arr=m.get("messages") instanceof List
      ?(List<Object>)m.get("messages"):Collections.emptyList();
    List<String> out=new ArrayList<>();
    for(int i=arr.size()-1;i>=0;i--){
     Map<String,Object> msg=asMap(arr.get(i));
     if(msg.isEmpty())continue;
     String text=messageText(msg);
     out.add(Boolean.TRUE.equals(msg.get("is_outgoing"))?"Tu: "+text:text);
    }
    if(out.isEmpty())out.add("Nessun messaggio in questa chat.");
    if(l!=null)l.onMessages(chatId,out);
   }
  }
 }
 private void authState(String type,Map<String,Object> s){
  switch(type){
   case "authorizationStateWaitTdlibParameters": {
    if(paramsSent)break;paramsSent=true;
    String dir=dataDir;
    if(dir==null)dir=new File(System.getProperty("user.home","."),
      ".local/share/linkloopchat/tdlib").getPath();
    new File(dir).mkdirs();
    Map<String,Object> r=req("setTdlibParameters");
    r.put("use_test_dc",false);
    r.put("database_directory",dir);
    r.put("files_directory",dir+"/files");
    r.put("database_encryption_key","");
    r.put("use_file_database",true);
    r.put("use_chat_info_database",true);
    r.put("use_message_database",true);
    r.put("use_secret_chats",false);
    r.put("api_id",apiId);
    r.put("api_hash",apiHash);
    r.put("system_language_code","it");
    r.put("device_model","LinkLoopChat");
    r.put("system_version",System.getProperty("os.name","")+" "
      +System.getProperty("os.version",""));
    r.put("application_version","1.0.0");
    send(r);break;
   }
   case "authorizationStateWaitPhoneNumber":
    state=State.NEED_PHONE;
    if(l!=null)l.onState(state,"Inserisci il numero Telegram e premi Invia codice.");
    break;
   case "authorizationStateWaitCode":
    state=State.NEED_CODE;
    if(l!=null)l.onState(state,"Codice inviato da Telegram: inseriscilo e premi Accedi.");
    break;
   case "authorizationStateWaitPassword":
    state=State.NEED_PASSWORD;
    if(l!=null)l.onState(state,"Inserisci la password 2FA e premi Accedi.");
    break;
   case "authorizationStateWaitRegistration": {
    Map<String,Object> r=req("registerUser");
    r.put("first_name","Utente");r.put("last_name","");
    r.put("disable_notification",false);send(r);break;
   }
   case "authorizationStateReady":
    state=State.READY;
    if(l!=null)l.onState(state,"Accesso effettuato. Carico le tue chat…");
    Map<String,Object> r=req("loadChats");
    r.put("chat_list",obj("@type","chatListMain"));r.put("limit",100);
    send(r);scheduleEmit();break;
   case "authorizationStateLoggingOut":
   case "authorizationStateClosing":
    state=State.NEED_PHONE;break;
   case "authorizationStateClosed":
    state=State.NEED_PHONE;
    if(l!=null)l.onState(state,"Sessione chiusa. Riavvia l'app per accedere.");
    break;
   default:break;
  }
 }
 private String friendlyError(String msg){
  if(msg==null||msg.isEmpty())return "Errore Telegram, riprova.";
  if(msg.contains("PHONE_NUMBER_INVALID"))return "Numero non valido: controlla prefisso e cifre.";
  if(msg.contains("PHONE_CODE_INVALID"))return "Codice non valido: controlla e riprova.";
  if(msg.contains("PHONE_CODE_EXPIRED"))return "Codice scaduto: richiedine uno nuovo con Invia codice.";
  if(msg.contains("PASSWORD_HASH_INVALID"))return "Password 2FA non corretta.";
  if(msg.contains("FLOOD_WAIT"))return "Troppi tentativi: aspetta un po' e riprova.";
  if(msg.contains("API_ID_INVALID"))return "Credenziali app non valide: contatta Nexiquar.";
  return "Telegram: "+msg;
 }
 public void sendPhone(String phone){
  String p=phone==null?"":phone.replaceAll("[^0-9+]","");
  if(!p.startsWith("+"))p="+"+p;
  Map<String,Object> r=req("setAuthenticationPhoneNumber");
  r.put("phone_number",p);send(r);
  if(l!=null)l.onState(State.NEED_PHONE,"Invio il codice a "+p+"…");
 }
 public void sendCode(String code){
  String c=code==null?"":code.trim();
  if(c.isEmpty())return;
  Map<String,Object> r=req("checkAuthenticationCode");
  r.put("code",c);send(r);
 }
 public void sendPassword(String password){
  Map<String,Object> r=req("checkAuthenticationPassword");
  r.put("password",password==null?"":password);send(r);
 }
 public void openChat(String id){
  currentChat=id;
  if(id==null||!id.matches("-?\\d+"))return;
  Map<String,Object> r=obj("@type","getChatHistory");
  r.put("@extra","hist:"+id);
  r.put("chat_id",Long.parseLong(id));
  r.put("from_message_id",0L);r.put("offset",0);r.put("limit",50);
  r.put("only_local",false);send(r);
 }
 public void sendMessage(String chat,String text){
  if(chat==null||!chat.matches("-?\\d+")||text==null||text.trim().isEmpty())return;
  lastSentText=text;lastSentAt=System.currentTimeMillis();
  Map<String,Object> content=obj("@type","inputMessageText");
  Map<String,Object> ft=obj("@type","formattedText");
  ft.put("text",text);ft.put("entities",new ArrayList<>());
  content.put("text",ft);content.put("clear_draft",true);
  Map<String,Object> r=req("sendMessage");
  r.put("chat_id",Long.parseLong(chat));
  r.put("input_message_content",content);send(r);
 }
 private void scheduleEmit(){
  if(pendingEmit!=null&&!pendingEmit.isDone())return;
  pendingEmit=sched.schedule(this::emitChats,350,TimeUnit.MILLISECONDS);
 }
 private void emitChats(){
  if(l==null||state!=State.READY)return;
  List<Map<String,Object>> list=new ArrayList<>(chats.values());
  list.removeIf(c->mainOrder(c)==0);
  list.sort((a,b)->Long.compare(mainOrder(b),mainOrder(a)));
  List<String[]> rows=new ArrayList<>();
  for(Map<String,Object> c:list){
   String id=str(c.get("id"));
   String title=str(c.get("title"));if(title.isEmpty())title="Chat";
   Map<String,Object> last=asMap(c.get("last_message"));
   String preview=last.isEmpty()?"":messageText(last);
   if(Boolean.TRUE.equals(last.get("is_outgoing"))&&!preview.isEmpty())
    preview="Tu: "+preview;
   String time="";
   Object date=last.get("date");
   if(date instanceof Number){
    Calendar cal=Calendar.getInstance();
    cal.setTimeInMillis(((Number)date).longValue()*1000L);
    time=String.format(Locale.ITALY,"%02d:%02d",
      cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE));
   }
   Object unread=c.get("unread_count");
   String unreadS=unread instanceof Number&&((Number)unread).intValue()>0
     ?String.valueOf(((Number)unread).intValue()):"";
   StringBuilder flags=new StringBuilder();
   Map<String,Object> ns=asMap(c.get("notification_settings"));
   Object muteFor=ns.get("mute_for");
   if(muteFor instanceof Number&&((Number)muteFor).longValue()>0)flags.append('m');
   if(Boolean.TRUE.equals(c.get("is_pinned")))flags.append('p');
   rows.add(new String[]{id,title,preview,time,unreadS,flags.toString()});
  }
  l.onChats(rows);
 }
 private long mainOrder(Map<String,Object> c){
  Object pos=c.get("positions");
  if(pos instanceof List)for(Object p:(List<?>)pos){
   Map<String,Object> pm=asMap(p);
   if(str(asMap(pm.get("list")).get("@type")).equals("chatListMain")){
    Object o=pm.get("order");
    if(o instanceof Number)return ((Number)o).longValue();
    try{return Long.parseLong(str(o));}catch(Exception e){return 0;}
   }
  }
  return 0;
 }
 static String messageText(Map<String,Object> msg){
  Map<String,Object> content=asMap(msg.get("content"));
  String t=str(content.get("@type"));
  switch(t){
   case "messageText": return str(asMap(content.get("text")).get("text"));
   case "messagePhoto": return caption(content,"📷 Foto");
   case "messageVideo": return caption(content,"🎬 Video");
   case "messageDocument": return caption(content,"📄 Documento");
   case "messageAudio": return caption(content,"🎵 Audio");
   case "messageVoiceNote": return "🎤 Messaggio vocale";
   case "messageVideoNote": return "🎥 Videomessaggio";
   case "messageSticker": return "Sticker";
   case "messageAnimation": return caption(content,"GIF");
   case "messageLocation": return "📍 Posizione";
   case "messagePoll": return "📊 "+str(asMap(content.get("poll")).get("question"));
   case "messageContact": return "👤 Contatto";
   case "messageCall": return "📞 Chiamata";
   default: return t.startsWith("message")?"Messaggio":"";
  }
 }
 private static String caption(Map<String,Object> content,String fallback){
  String cap=str(asMap(content.get("caption")).get("text"));
  return cap.isEmpty()?fallback:fallback+" · "+cap;
 }
 static Map<String,Object> obj(Object... kv){
  Map<String,Object> m=new LinkedHashMap<>();
  for(int i=0;i+1<kv.length;i+=2)m.put(String.valueOf(kv[i]),kv[i+1]);
  return m;
 }
 @SuppressWarnings("unchecked")
 static Map<String,Object> asMap(Object o){
  return o instanceof Map?(Map<String,Object>)o:Collections.emptyMap();
 }
 static String str(Object o){return o==null?"":String.valueOf(o);}

 /** JSON minimale (parser+writer) sufficiente per tdjson. */
 static final class Json{
  private final String s;private int i;
  private Json(String s){this.s=s;}
  static Object parse(String s){Json j=new Json(s);j.ws();return j.value();}
  private void ws(){while(i<s.length()&&s.charAt(i)<=' ')i++;}
  private Object value(){
   ws();if(i>=s.length())return null;char c=s.charAt(i);
   if(c=='{'){i++;Map<String,Object> m=new LinkedHashMap<>();ws();
    if(i<s.length()&&s.charAt(i)=='}'){i++;return m;}
    while(true){ws();String k=string();ws();if(i<s.length()&&s.charAt(i)==':')i++;
     m.put(k,value());ws();
     if(i<s.length()&&s.charAt(i)==','){i++;continue;}
     if(i<s.length()&&s.charAt(i)=='}')i++;break;}
    return m;}
   if(c=='['){i++;List<Object> a=new ArrayList<>();ws();
    if(i<s.length()&&s.charAt(i)==']'){i++;return a;}
    while(true){a.add(value());ws();
     if(i<s.length()&&s.charAt(i)==','){i++;continue;}
     if(i<s.length()&&s.charAt(i)==']')i++;break;}
    return a;}
   if(c=='"')return string();
   if(s.startsWith("true",i)){i+=4;return Boolean.TRUE;}
   if(s.startsWith("false",i)){i+=5;return Boolean.FALSE;}
   if(s.startsWith("null",i)){i+=4;return null;}
   int start=i;
   while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
   String n=s.substring(start,i);
   try{return Long.parseLong(n);}catch(Exception e){}
   try{return Double.parseDouble(n);}catch(Exception e){return n;}
  }
  private String string(){
   StringBuilder b=new StringBuilder();
   if(i<s.length()&&s.charAt(i)=='"')i++;
   while(i<s.length()){
    char c=s.charAt(i++);
    if(c=='"')break;
    if(c=='\\'&&i<s.length()){
     char e=s.charAt(i++);
     switch(e){
      case 'n':b.append('\n');break;
      case 't':b.append('\t');break;
      case 'r':b.append('\r');break;
      case 'b':b.append('\b');break;
      case 'f':b.append('\f');break;
      case 'u':
       if(i+4<=s.length()){
        int cp=Integer.parseInt(s.substring(i,i+4),16);i+=4;
        if(Character.isHighSurrogate((char)cp)&&i+6<=s.length()
           &&s.charAt(i)=='\\'&&s.charAt(i+1)=='u'){
         int lo=Integer.parseInt(s.substring(i+2,i+6),16);
         if(Character.isLowSurrogate((char)lo)){
          b.appendCodePoint(Character.toCodePoint((char)cp,(char)lo));i+=6;break;}
        }
        b.append((char)cp);
       }break;
      default:b.append(e);
     }
    }else b.append(c);
   }
   return b.toString();
  }
  static String write(Object o){
   StringBuilder b=new StringBuilder();write(o,b);return b.toString();
  }
  private static void write(Object o,StringBuilder b){
   if(o==null)b.append("null");
   else if(o instanceof String){
    b.append('"');
    for(char c:((String)o).toCharArray()){
     switch(c){
      case '"':b.append("\\\"");break;
      case '\\':b.append("\\\\");break;
      case '\n':b.append("\\n");break;
      case '\r':b.append("\\r");break;
      case '\t':b.append("\\t");break;
      default:
       if(c<0x20)b.append(String.format("\\u%04x",(int)c));
       else b.append(c);
     }
    }
    b.append('"');
   }else if(o instanceof Map){
    b.append('{');boolean first=true;
    for(Map.Entry<?,?> e:((Map<?,?>)o).entrySet()){
     if(!first)b.append(',');first=false;
     write(String.valueOf(e.getKey()),b);b.append(':');write(e.getValue(),b);
    }
    b.append('}');
   }else if(o instanceof Iterable){
    b.append('[');boolean first=true;
    for(Object x:(Iterable<?>)o){
     if(!first)b.append(',');first=false;write(x,b);
    }
    b.append(']');
   }else b.append(String.valueOf(o));
  }
 }
}
