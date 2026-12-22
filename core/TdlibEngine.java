package app.nexiquar.linkloopchat;
import com.sun.jna.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
/** Motore Telegram vero basato su TDLib (tdjson) via JNA.
 *  Credenziali app integrate in build da Nexiquar: l'utente usa solo
 *  numero di telefono, codice Telegram ed eventuale password 2FA.
 *  Dopo l'accesso carica chat, foto profilo, contatti, profilo, info
 *  contatto/gruppo/canale, comandi e pulsanti inline dei bot e media
 *  (foto, video, documenti, audio, vocali, sticker, GIF) scaricati da TDLib. */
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
 private volatile String currentChat=null,lastSentText=null,meId="";
 private volatile long lastSentAt=0;
 private final Map<String,Map<String,Object>> chats=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> users=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> userFull=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> supergroups=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> supergroupFull=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> basicGroups=new ConcurrentHashMap<>();
 private final Map<String,Map<String,Object>> basicGroupFull=new ConcurrentHashMap<>();
 private final Map<String,String> filePaths=new ConcurrentHashMap<>();
 private final Set<String> downloadRequested=ConcurrentHashMap.newKeySet();
 private final Map<String,Map<String,Map<String,Object>>> messagesByChat=new ConcurrentHashMap<>();
 private final Map<String,String> messageMainFile=new ConcurrentHashMap<>();
 private final Map<String,String> pinnedText=new ConcurrentHashMap<>();
 private volatile List<String> contactIds=new ArrayList<>();
 private volatile boolean contactsWanted=false,profileWanted=false;
 private volatile String infoWantedChat=null;
 private final ScheduledExecutorService sched=Executors.newSingleThreadScheduledExecutor();
 private volatile ScheduledFuture<?> pendingEmit=null;
 private int extraSeq=0;
 private volatile boolean paramsSent=false;
 // Sticker / forum topics / ricerca pubblica
 private volatile long currentThreadId=0;
 private volatile String pendingOpenChat=null,topicsWantedChat=null;
 private volatile boolean stickerSetsWanted=false,publicWanted=false;
 private volatile List<Map<String,Object>> installedSets=new ArrayList<>();
 private final Map<String,List<Map<String,Object>>> stickersByScope=new ConcurrentHashMap<>();
 private final Set<String> stickerScopesWanted=ConcurrentHashMap.newKeySet();
 private final Map<String,String> stickerEmojiById=new ConcurrentHashMap<>();
 private final Map<String,List<Map<String,Object>>> topicsByChat=new ConcurrentHashMap<>();
 private volatile List<String> publicChatIds=new ArrayList<>();
 private final Set<String> supergroupRequested=ConcurrentHashMap.newKeySet();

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
 private Map<String,Object> req(String type,String extra){
  Map<String,Object> m=obj("@type",type);m.put("@extra",extra);return m;
 }
 private void handle(Map<String,Object> m){
  String type=str(m.get("@type")),extra=str(m.get("@extra"));
  if(type.equals("updateAuthorizationState")){
   Map<String,Object> s=asMap(m.get("authorization_state"));
   authState(str(s.get("@type")),s);
  }else if(type.startsWith("authorizationState")){
   authState(type,m);
  }else if(type.equals("error")){
   String msg=str(m.get("message"));
   if(extra.startsWith("openCheck:")&&pendingOpenChat!=null){
    // Supergroup non leggibile: apri comunque la cronologia normale.
    String id=pendingOpenChat;pendingOpenChat=null;
    if(id.equals(currentChat))openChatHistory(id);
   }else if(isNoticeExtra(extra)&&l!=null)l.onNotice(friendlyError(msg));
   else if(l!=null)l.onState(state,friendlyError(msg));
  }else if(type.equals("updateNewChat")){
   Map<String,Object> chat=asMap(m.get("chat"));
   chats.put(str(chat.get("id")),chat);registerChatPhoto(chat);ensureSupergroup(chat);scheduleEmit();
  }else if(type.equals("chat")){
   chats.put(str(m.get("id")),m);registerChatPhoto(m);ensureSupergroup(m);
   if(extra.equals("openContact")||extra.startsWith("openPublic:")){
    String id=str(m.get("id"));currentChat=id;
    if(l!=null)l.onNavigateChat(id,chatTitle(m));
    openChat(id);
   }else if(extra.startsWith("openChatFetch:")){
    openChat(str(m.get("id")));
   }else if(extra.startsWith("publicChat:")){
    emitPublicChats();
   }
   scheduleEmit();
  }else if(type.equals("updateChatTitle")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("title",m.get("title"));scheduleEmit();}
  }else if(type.equals("updateChatPhoto")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("photo",m.get("photo"));registerChatPhoto(c);scheduleEmit();}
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
  }else if(type.equals("updateChatReadOutbox")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("last_read_outbox_message_id",
     m.get("last_read_outbox_message_id"));scheduleEmit();}
  }else if(type.equals("updateChatNotificationSettings")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("notification_settings",m.get("notification_settings"));scheduleEmit();}
  }else if(type.equals("updateChatPinnedMessage")){
   Map<String,Object> c=chats.get(str(m.get("chat_id")));
   if(c!=null){c.put("pinned_message_id",m.get("pinned_message_id"));
    loadPinned(str(m.get("chat_id")));scheduleEmit();}
  }else if(type.equals("updateUser")){
   Map<String,Object> u=asMap(m.get("user"));
   users.put(str(u.get("id")),u);registerUserPhoto(u);scheduleEmit();
  }else if(type.equals("user")){
   users.put(str(m.get("id")),m);registerUserPhoto(m);
   if(extra.equals("me")){meId=str(m.get("id"));requestUserFull(meId);emitProfile();}
   scheduleEmit();
  }else if(type.equals("updateUserStatus")){
   Map<String,Object> u=users.get(str(m.get("user_id")));
   if(u!=null){u.put("status",m.get("status"));scheduleEmit();}
  }else if(type.equals("updateUserFullInfo")||type.equals("userFullInfo")){
   String id=type.equals("userFullInfo")?extraValue(extra):str(m.get("user_id"));
   Map<String,Object> full=type.equals("userFullInfo")?m:asMap(m.get("user_full_info"));
   if(!id.isEmpty()){userFull.put(id,full);registerFullPhoto(full);}
   if(id.equals(meId))emitProfile();
   scheduleEmit();
  }else if(type.equals("updateSupergroup")){
   Map<String,Object> g=asMap(m.get("supergroup"));
   supergroups.put(str(g.get("id")),g);maybeResumeOpen();scheduleEmit();
  }else if(type.equals("supergroup")){
   supergroups.put(str(m.get("id")),m);maybeResumeOpen();scheduleEmit();
  }else if(type.equals("updateSupergroupFullInfo")||type.equals("supergroupFullInfo")){
   String id=type.equals("supergroupFullInfo")?extraValue(extra):str(m.get("supergroup_id"));
   Map<String,Object> full=type.equals("supergroupFullInfo")?m:asMap(m.get("supergroup_full_info"));
   if(!id.isEmpty()){supergroupFull.put(id,full);registerFullPhoto(full);}
   scheduleEmit();
  }else if(type.equals("updateBasicGroup")){
   Map<String,Object> g=asMap(m.get("basic_group"));
   basicGroups.put(str(g.get("id")),g);scheduleEmit();
  }else if(type.equals("basicGroup")){
   basicGroups.put(str(m.get("id")),m);scheduleEmit();
  }else if(type.equals("updateBasicGroupFullInfo")||type.equals("basicGroupFullInfo")){
   String id=type.equals("basicGroupFullInfo")?extraValue(extra):str(m.get("basic_group_id"));
   Map<String,Object> full=type.equals("basicGroupFullInfo")?m:asMap(m.get("basic_group_full_info"));
   if(!id.isEmpty()){basicGroupFull.put(id,full);registerFullPhoto(full);}
   scheduleEmit();
  }else if(type.equals("users")){
   List<String> ids=new ArrayList<>();
   for(Object x:list(m.get("user_ids")))ids.add(str(x));
   contactIds=ids;
   for(String id:ids)if(!users.containsKey(id))requestUser(id);
   emitContacts();
  }else if(type.equals("updateFile")||type.equals("file")){
   Map<String,Object> file=type.equals("file")?m:asMap(m.get("file"));
   registerFile(file,true);scheduleEmit();
  }else if(type.equals("updateNewMessage")){
   Map<String,Object> msg=asMap(m.get("message"));
   registerMessage(msg);
   String chatId=str(msg.get("chat_id"));
   if(chatId.equals(currentChat)&&threadMatchesOpen(msg))emitMessages(chatId);
   scheduleEmit();
  }else if(type.equals("updateMessageContent")){
   String chatId=str(m.get("chat_id")),id=str(m.get("message_id"));
   String key=findBucket(chatId,id);
   if(key!=null){
    Map<String,Object> msg=messagesByChat.get(key).get(id);
    msg.put("content",m.get("new_content"));registerMessage(msg,key);
    if(key.equals(currentViewKey()))emitMessages(chatId);}
  }else if(type.equals("updateMessageEdited")){
   String chatId=str(m.get("chat_id")),id=str(m.get("message_id"));
   String key=findBucket(chatId,id);
   if(key!=null){
    Map<String,Object> msg=messagesByChat.get(key).get(id);
    msg.put("edit_date",m.get("edit_date"));
    if(m.get("reply_markup")!=null)msg.put("reply_markup",m.get("reply_markup"));
    if(key.equals(currentViewKey()))emitMessages(chatId);}
  }else if(type.equals("updateDeleteMessages")){
   String chatId=str(m.get("chat_id"));boolean hit=false;
   for(Map.Entry<String,Map<String,Map<String,Object>>> e:messagesByChat.entrySet()){
    if(!e.getKey().equals(chatId)&&!e.getKey().startsWith(chatId+"#"))continue;
    for(Object x:list(m.get("message_ids")))
     if(e.getValue().remove(str(x))!=null&&e.getKey().equals(currentViewKey()))hit=true;
   }
   if(hit)emitMessages(chatId);
  }else if(type.equals("updateMessageSendSucceeded")){
   Map<String,Object> msg=asMap(m.get("message"));
   registerMessage(msg);
   if(str(msg.get("chat_id")).equals(currentChat)&&threadMatchesOpen(msg))
    emitMessages(currentChat);
  }else if(type.equals("messages")){
   if(extra.startsWith("hist:")||extra.startsWith("histTopic:")){
    // hist:<chatId> oppure histTopic:<chatId>#<topicId>: bucket separati.
    String key=extra.startsWith("histTopic:")?extra.substring(10):extra.substring(5);
    String chatId=key.contains("#")?key.substring(0,key.indexOf('#')):key;
    for(Object x:list(m.get("messages"))){
     Map<String,Object> msg=asMap(x);
     if(!msg.isEmpty())registerMessage(msg,key);
    }
    emitMessagesKey(chatId,key);
   }
  }else if(type.equals("message")){
   if(extra.startsWith("pinned:")){
    String chatId=extra.substring(7);
    pinnedText.put(chatId,messageText(m));registerMessage(m);scheduleEmit();
   }
  }else if(type.equals("stickerSets")){
   List<Map<String,Object>> sets=new ArrayList<>();
   for(Object x:list(m.get("sets"))){
    Map<String,Object> set=asMap(x);sets.add(set);
    downloadFile(fileId(asMap(asMap(set.get("thumbnail")).get("file"))),16);
   }
   installedSets=sets;emitStickerSets();
   // stickerSetInfo non ha il conteggio: chiedilo con getStickerSet (senza scaricare).
   for(Map<String,Object> set:sets){
    if(set.get("stickers") instanceof List)continue;
    Map<String,Object> r=req("getStickerSet","stickerSetCount:"+str(set.get("id")));
    try{r.put("set_id",Long.parseLong(str(set.get("id"))));}catch(Exception e){continue;}
    send(r);}
  }else if(type.equals("stickerSet")&&extra.startsWith("stickerSetCount:")){
   String setId=extra.substring(16);
   for(Map<String,Object> set:installedSets)
    if(str(set.get("id")).equals(setId))
     set.put("sticker_count",list(m.get("stickers")).size());
   emitStickerSets();
  }else if(type.equals("stickerSet")){
   String scope=extra.startsWith("stickerSet:")?extra.substring(11):str(m.get("id"));
   storeStickers(scope,list(m.get("stickers")));emitStickers(scope);
  }else if(type.equals("stickers")){
   String scope=extra.startsWith("stickers:")?extra.substring(9):"saved";
   storeStickers(scope,list(m.get("stickers")));emitStickers(scope);
  }else if(type.equals("updateFavoriteStickers")){
   storeStickers("saved",list(m.get("stickers")));
   if(stickerScopesWanted.contains("saved"))emitStickers("saved");
  }else if(type.equals("updateRecentStickers")){
   if(!Boolean.TRUE.equals(m.get("is_attached"))){
    storeStickers("recent",list(m.get("stickers")));
    if(stickerScopesWanted.contains("recent"))emitStickers("recent");}
  }else if(type.equals("updateInstalledStickerSets")){
   if(stickerSetsWanted
      &&str(asMap(m.get("sticker_type")).get("@type")).equals("stickerTypeRegular"))
    requestStickerSets();
  }else if(type.equals("forumTopics")){
   String chatId=extra.startsWith("topics:")?extra.substring(7):topicsWantedChat;
   if(chatId!=null){
    List<Map<String,Object>> topics=new ArrayList<>();
    for(Object x:list(m.get("topics")))topics.add(new LinkedHashMap<>(asMap(x)));
    topicsByChat.put(chatId,topics);emitTopics(chatId);}
  }else if(type.equals("updateForumTopicInfo")){
   String chatId=str(m.get("chat_id"));
   Map<String,Object> info=asMap(m.get("info"));
   List<Map<String,Object>> topics=
     topicsByChat.computeIfAbsent(chatId,k->new ArrayList<>());
   boolean found=false;
   for(Map<String,Object> t:topics)
    if(str(asMap(t.get("info")).get("id")).equals(str(info.get("id")))){
     t.put("info",info);found=true;}
   if(!found){
    Map<String,Object> t=new LinkedHashMap<>();
    t.put("message_thread_id",info.get("id"));t.put("info",info);
    t.put("unread_count",0);topics.add(t);}
   if(chatId.equals(topicsWantedChat)||chatId.equals(currentChat))emitTopics(chatId);
  }else if(type.equals("updateForumTopic")){
   String chatId=str(m.get("chat_id")),tid=str(m.get("message_thread_id"));
   List<Map<String,Object>> topics=topicsByChat.get(chatId);
   if(topics!=null)for(Map<String,Object> t:topics)
    if(topicIdOf(t).equals(tid))t.put("unread_count",m.get("unread_count"));
   if(chatId.equals(topicsWantedChat)||chatId.equals(currentChat))emitTopics(chatId);
  }else if(type.equals("chats")){
   if(extra.equals("publicSearch")){
    List<String> ids=new ArrayList<>();
    for(Object x:list(m.get("chat_ids")))ids.add(str(x));
    publicChatIds=ids;
    for(String id:ids){
     Map<String,Object> r=req("getChat","publicChat:"+id);
     try{r.put("chat_id",Long.parseLong(id));}catch(Exception e){continue;}
     send(r);}
    emitPublicChats();
   }
  }else if(type.equals("callbackQueryAnswer")){
   String text=str(m.get("text")),url=str(m.get("url"));
   if(l!=null){
    if(!url.isEmpty())l.onNotice("URL:"+url);
    else if(!text.isEmpty())l.onNotice(text);
    else l.onNotice("Comando bot eseguito.");
   }
  }else if(type.equals("ok")){
   if(extra.startsWith("installSet:")){
    if(l!=null)l.onNotice("Pacchetto sticker installato.");
    if(stickerSetsWanted)requestStickerSets();
   }else if(extra.startsWith("join:")){
    if(l!=null)l.onNotice("Iscrizione completata.");
    scheduleEmit();
   }
   // altre risposte senza dati (download avviato, logout, ecc.)
  }
 }
 private String extraValue(String extra){
  int i=extra.indexOf(':');return i<0?"":extra.substring(i+1);}
 private boolean isNoticeExtra(String extra){
  return extra.startsWith("callback")||extra.startsWith("sticker")
   ||extra.startsWith("topics:")||extra.startsWith("histTopic:")
   ||extra.startsWith("public")||extra.startsWith("openPublic:")
   ||extra.startsWith("join:")||extra.startsWith("installSet:")
   ||extra.startsWith("favSticker")||extra.startsWith("sendSticker");}
 /** Per username/isForum serve l'oggetto supergroup: richiedilo una volta. */
 private void ensureSupergroup(Map<String,Object> c){
  Map<String,Object> t=asMap(c.get("type"));
  if(!str(t.get("@type")).equals("chatTypeSupergroup"))return;
  String gid=str(t.get("supergroup_id"));
  if(gid.isEmpty()||supergroups.containsKey(gid)||!supergroupRequested.add(gid))return;
  Map<String,Object> r=req("getSupergroup","supergroup:"+gid);
  try{r.put("supergroup_id",Long.parseLong(gid));}catch(Exception e){return;}
  send(r);
 }
 private boolean isForumChat(Map<String,Object> c){
  if(c==null)return false;
  Map<String,Object> t=asMap(c.get("type"));
  if(!str(t.get("@type")).equals("chatTypeSupergroup"))return false;
  Map<String,Object> g=supergroups.get(str(t.get("supergroup_id")));
  return g!=null&&Boolean.TRUE.equals(g.get("is_forum"));
 }
 private boolean isForumChat(String chatId){
  return chatId!=null&&isForumChat(chats.get(chatId));}
 private String usernameForChat(Map<String,Object> c){
  Map<String,Object> t=asMap(c.get("type"));String tt=str(t.get("@type"));
  if(tt.equals("chatTypePrivate")||tt.equals("chatTypeSecret")){
   Map<String,Object> u=users.get(str(t.get("user_id")));
   return u==null?"":usernameOf(u);
  }
  if(tt.equals("chatTypeSupergroup")){
   Map<String,Object> g=supergroups.get(str(t.get("supergroup_id")));
   return g==null?"":usernameOf(g);
  }
  return "";
 }
 /** Apertura in attesa dell'oggetto supergroup (per sapere se e' forum). */
 private void maybeResumeOpen(){
  String id=pendingOpenChat;if(id==null)return;
  Map<String,Object> c=chats.get(id);if(c==null)return;
  Map<String,Object> t=asMap(c.get("type"));
  if(str(t.get("@type")).equals("chatTypeSupergroup")
     &&!supergroups.containsKey(str(t.get("supergroup_id"))))return;
  pendingOpenChat=null;
  if(id.equals(currentChat))openChat(id);
 }
 private long effectiveThread(String chatId,long threadId){
  // Nei forum il topic Generale ha id 1; TDLib puo' dare thread 0 sui suoi messaggi.
  return threadId==0&&isForumChat(chatId)?1:threadId;
 }
 private boolean threadMatchesOpen(Map<String,Object> msg){
  String chatId=str(msg.get("chat_id"));
  if(!isForumChat(chatId))return true;
  if(currentThreadId==0)return false; // lista sezioni aperta: non inquinare
  return effectiveThread(chatId,longOf(msg.get("message_thread_id")))==currentThreadId;
 }
 private String bucketKeyOf(Map<String,Object> msg){
  String chatId=str(msg.get("chat_id"));
  long thread=effectiveThread(chatId,longOf(msg.get("message_thread_id")));
  return isForumChat(chatId)&&thread>0?chatId+"#"+thread:chatId;
 }
 private String currentViewKey(){
  if(currentChat==null)return null;
  return currentThreadId>0?currentChat+"#"+currentThreadId:currentChat;
 }
 private String findBucket(String chatId,String messageId){
  for(Map.Entry<String,Map<String,Map<String,Object>>> e:messagesByChat.entrySet())
   if((e.getKey().equals(chatId)||e.getKey().startsWith(chatId+"#"))
      &&e.getValue().containsKey(messageId))return e.getKey();
  return null;
 }
 private void addThread(Map<String,Object> r,String chat){
  if(chat!=null&&chat.equals(currentChat)&&currentThreadId>0)
   r.put("message_thread_id",currentThreadId);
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
    r.put("application_version","1.1.0");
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
    r.put("chat_list",obj("@type","chatListMain"));r.put("limit",100);send(r);
    Map<String,Object> ra=req("loadChats");
    ra.put("chat_list",obj("@type","chatListArchive"));ra.put("limit",100);send(ra);
    send(req("getMe","me"));requestContacts();
    if(stickerSetsWanted)requestStickerSets();
    for(String scope:new ArrayList<>(stickerScopesWanted)){
     if(scope.equals("saved"))requestSavedStickers();
     else if(scope.equals("recent"))requestRecentStickers();
     else requestStickerSet(scope);}
    scheduleEmit();break;
   case "authorizationStateLoggingOut":
   case "authorizationStateClosing":
    state=State.NEED_PHONE;break;
   case "authorizationStateClosed":
    state=State.NEED_PHONE;paramsSent=false;
    chats.clear();messagesByChat.clear();contactIds=new ArrayList<>();meId="";
    currentThreadId=0;pendingOpenChat=null;topicsWantedChat=null;
    installedSets=new ArrayList<>();stickersByScope.clear();
    stickerScopesWanted.clear();topicsByChat.clear();publicChatIds=new ArrayList<>();
    if(l!=null)l.onState(state,"Sessione chiusa. Accedi di nuovo con numero e codice.");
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
  if(msg.contains("CHAT_NOT_FOUND"))return "Chat non trovata su Telegram.";
  if(msg.contains("MESSAGE_ID_INVALID"))return "Messaggio non più disponibile.";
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
  String c=code==null?"":code.trim();if(c.isEmpty())return;
  Map<String,Object> r=req("checkAuthenticationCode");r.put("code",c);send(r);
 }
 public void sendPassword(String password){
  Map<String,Object> r=req("checkAuthenticationPassword");
  r.put("password",password==null?"":password);send(r);
 }
 public void openChat(String id){
  currentChat=id;currentThreadId=0;
  if(id==null||!id.matches("-?\\d+"))return;
  Map<String,Object> c=chats.get(id);
  if(c==null){
   // Chat mai vista (es. da ricerca pubblica): prima getChat, poi si decide.
   Map<String,Object> r=req("getChat","openChatFetch:"+id);
   r.put("chat_id",Long.parseLong(id));send(r);return;
  }
  Map<String,Object> t=asMap(c.get("type"));
  if(str(t.get("@type")).equals("chatTypeSupergroup")
     &&!supergroups.containsKey(str(t.get("supergroup_id")))){
   // Non so ancora se e' forum: aspetta il supergroup, niente cronologia a caso.
   pendingOpenChat=id;
   String gid=str(t.get("supergroup_id"));supergroupRequested.add(gid);
   Map<String,Object> r=req("getSupergroup","openCheck:"+id);
   r.put("supergroup_id",Long.parseLong(gid));send(r);
   requestChatInfo(id);loadPinned(id);
   Map<String,Object> open=req("openChat");open.put("chat_id",Long.parseLong(id));send(open);
   return;
  }
  pendingOpenChat=null;
  requestChatInfo(id);loadPinned(id);
  Map<String,Object> open=req("openChat");open.put("chat_id",Long.parseLong(id));send(open);
  if(isForumChat(c)){
   // Forum: la UI mostra la lista sezioni, nessuna sezione caricata a caso.
   requestTopics(id);
  }else openChatHistory(id);
 }
 private void openChatHistory(String id){
  Map<String,Object> r=obj("@type","getChatHistory");
  r.put("@extra","hist:"+id);
  r.put("chat_id",Long.parseLong(id));
  r.put("from_message_id",0L);r.put("offset",0);r.put("limit",80);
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
  r.put("chat_id",Long.parseLong(chat));addThread(r,chat);
  r.put("input_message_content",content);send(r);
 }
 public void sendFile(String chat,String path,String kind){
  if(chat==null||!chat.matches("-?\\d+")||path==null)return;
  File f=new File(path);if(!f.isFile()){if(l!=null)l.onNotice("File non trovato: "+f.getName());return;}
  String k=kind==null?"document":kind.toLowerCase(Locale.ROOT);
  Map<String,Object> input=obj("@type","inputFileLocal");input.put("path",f.getAbsolutePath());
  Map<String,Object> caption=obj("@type","formattedText");
  caption.put("text","");caption.put("entities",new ArrayList<>());
  Map<String,Object> content;
  if(k.contains("photo")||k.contains("foto")){
   content=obj("@type","inputMessagePhoto");content.put("photo",input);
   content.put("thumbnail",null);content.put("added_sticker_file_ids",new ArrayList<>());
   content.put("width",0);content.put("height",0);content.put("caption",caption);
   content.put("show_caption_above_media",false);content.put("has_spoiler",false);
  }else if(k.contains("video")){
   content=obj("@type","inputMessageVideo");content.put("video",input);
   content.put("thumbnail",null);content.put("added_sticker_file_ids",new ArrayList<>());
   content.put("duration",0);content.put("width",0);content.put("height",0);
   content.put("supports_streaming",true);content.put("caption",caption);
   content.put("show_caption_above_media",false);content.put("has_spoiler",false);
  }else if(k.contains("audio")){
   content=obj("@type","inputMessageAudio");content.put("audio",input);
   content.put("album_cover_thumbnail",null);content.put("duration",0);
   content.put("title",f.getName());content.put("performer","");content.put("caption",caption);
  }else if(k.contains("voice")||k.contains("vocal")){
   content=obj("@type","inputMessageVoiceNote");content.put("voice_note",input);
   content.put("duration",0);content.put("waveform","");content.put("caption",caption);
  }else if(k.contains("sticker")){
   content=obj("@type","inputMessageSticker");content.put("sticker",input);
   content.put("thumbnail",null);content.put("width",0);content.put("height",0);
   content.put("emoji","");
  }else{
   content=obj("@type","inputMessageDocument");content.put("document",input);
   content.put("thumbnail",null);content.put("disable_content_type_detection",false);
   content.put("caption",caption);
  }
  Map<String,Object> r=req("sendMessage");
  r.put("chat_id",Long.parseLong(chat));addThread(r,chat);
  r.put("input_message_content",content);send(r);
  if(l!=null)l.onNotice("Invio "+f.getName()+"…");
 }
 public void react(String chat,String messageId,String emoji){
  Map<String,Object> reaction=obj("@type","reactionTypeEmoji");reaction.put("emoji",emoji);
  Map<String,Object> r=req("addMessageReaction");
  r.put("chat_id",Long.parseLong(chat));r.put("message_id",Long.parseLong(messageId));
  r.put("reaction_type",reaction);r.put("is_big",false);r.put("update_recent_reactions",true);send(r);}
 public void editMessage(String chat,String messageId,String text){
  Map<String,Object> ft=obj("@type","formattedText");ft.put("text",text);ft.put("entities",new ArrayList<>());
  Map<String,Object> content=obj("@type","inputMessageText");content.put("text",ft);content.put("clear_draft",true);
  Map<String,Object> r=req("editMessageText");
  r.put("chat_id",Long.parseLong(chat));r.put("message_id",Long.parseLong(messageId));
  r.put("input_message_content",content);send(r);}
 public void deleteMessage(String chat,String messageId){
  Map<String,Object> r=req("deleteMessages");
  r.put("chat_id",Long.parseLong(chat));
  r.put("message_ids",Arrays.asList(Long.parseLong(messageId)));r.put("revoke",true);send(r);}
 public void pinMessage(String chat,String messageId){
  Map<String,Object> r=req("pinChatMessage");
  r.put("chat_id",Long.parseLong(chat));r.put("message_id",Long.parseLong(messageId));
  r.put("disable_notification",false);r.put("only_for_self",false);send(r);}
 public void logout(){send(req("logOut"));}
 // ---------- Sticker ----------
 public void requestStickerSets(){
  stickerSetsWanted=true;
  if(state!=State.READY)return;
  Map<String,Object> r=req("getInstalledStickerSets","stickerSets");
  r.put("sticker_type",obj("@type","stickerTypeRegular"));send(r);
 }
 public void requestStickerSet(String id){
  if(id==null||!id.matches("-?\\d+"))return;
  stickerScopesWanted.add(id);
  Map<String,Object> r=req("getStickerSet","stickerSet:"+id);
  r.put("set_id",Long.parseLong(id));send(r);
 }
 public void requestSavedStickers(){
  stickerScopesWanted.add("saved");
  send(req("getFavoriteStickers","stickers:saved"));
 }
 public void requestRecentStickers(){
  stickerScopesWanted.add("recent");
  Map<String,Object> r=req("getRecentStickers","stickers:recent");
  r.put("is_attached",false);send(r);
 }
 public void sendSticker(String chat,String stickerId){
  if(chat==null||!chat.matches("-?\\d+")||stickerId==null||stickerId.isEmpty())return;
  Map<String,Object> input=obj("@type","inputFileRemote");input.put("id",stickerId);
  Map<String,Object> content=obj("@type","inputMessageSticker");
  content.put("sticker",input);content.put("thumbnail",null);
  content.put("width",0);content.put("height",0);
  content.put("emoji",stickerEmojiById.getOrDefault(stickerId,""));
  Map<String,Object> r=req("sendMessage","sendSticker");
  r.put("chat_id",Long.parseLong(chat));addThread(r,chat);
  r.put("input_message_content",content);send(r);
 }
 public void toggleFavoriteSticker(String stickerId,boolean fav){
  if(stickerId==null||stickerId.isEmpty())return;
  Map<String,Object> input=obj("@type","inputFileRemote");input.put("id",stickerId);
  Map<String,Object> r=req(fav?"addFavoriteSticker":"removeFavoriteSticker","favSticker");
  r.put("sticker",input);send(r);
 }
 public void installStickerSet(String id){
  if(id==null||!id.matches("-?\\d+"))return;
  Map<String,Object> r=req("changeStickerSet","installSet:"+id);
  r.put("set_id",Long.parseLong(id));
  r.put("is_installed",true);r.put("is_archived",false);send(r);
 }
 // ---------- Forum topics ----------
 public void requestTopics(String chat){
  if(chat==null||!chat.matches("-?\\d+"))return;
  topicsWantedChat=chat;
  Map<String,Object> r=req("getForumTopics","topics:"+chat);
  r.put("chat_id",Long.parseLong(chat));r.put("query","");
  r.put("offset_date",0);r.put("offset_message_id",0L);
  r.put("offset_message_thread_id",0L);r.put("limit",100);send(r);
 }
 public void openTopic(String chat,String topicId){
  if(chat==null||!chat.matches("-?\\d+")||topicId==null||!topicId.matches("-?\\d+"))return;
  currentChat=chat;currentThreadId=Long.parseLong(topicId);
  topicsWantedChat=chat;
  Map<String,Object> r=req("getForumTopicHistory","histTopic:"+chat+"#"+topicId);
  r.put("chat_id",Long.parseLong(chat));
  r.put("message_thread_id",currentThreadId);
  r.put("from_message_id",0L);r.put("offset",0);r.put("limit",80);send(r);
  emitMessages(chat); // subito quanto gia' noto per questa sezione (anche vuoto)
 }
 // ---------- Ricerca pubblica ----------
 public void searchPublicChats(String query){
  publicWanted=true;
  Map<String,Object> r=req("searchPublicChats","publicSearch");
  r.put("query",query==null?"":query);send(r);
 }
 public void openPublicChat(String chatId){
  if(chatId==null||!chatId.matches("-?\\d+"))return;
  Map<String,Object> r=req("getChat","openPublic:"+chatId);
  r.put("chat_id",Long.parseLong(chatId));send(r);
 }
 public void joinChat(String chatId){
  if(chatId==null||!chatId.matches("-?\\d+"))return;
  Map<String,Object> r=req("joinChat","join:"+chatId);
  r.put("chat_id",Long.parseLong(chatId));send(r);
 }
 public void requestContacts(){
  contactsWanted=true;
  if(state!=State.READY)return;
  send(req("getContacts","contacts"));
 }
 public void requestProfile(){
  profileWanted=true;
  if(state!=State.READY)return;
  if(meId.isEmpty())send(req("getMe","me"));
  else{requestUserFull(meId);emitProfile();}
 }
 public void requestChatInfo(String chat){
  infoWantedChat=chat;
  Map<String,Object> c=chats.get(chat);
  if(c==null){
   if(chat!=null&&chat.matches("-?\\d+")){
    Map<String,Object> r=req("getChat","chatinfo:"+chat);
    r.put("chat_id",Long.parseLong(chat));send(r);}
   return;
  }
  Map<String,Object> t=asMap(c.get("type"));String tt=str(t.get("@type"));
  if(tt.equals("chatTypePrivate")||tt.equals("chatTypeSecret")){
   String uid=str(t.get("user_id"));requestUser(uid);requestUserFull(uid);
  }else if(tt.equals("chatTypeSupergroup")){
   String gid=str(t.get("supergroup_id"));
   Map<String,Object> r=req("getSupergroup","supergroup:"+gid);
   r.put("supergroup_id",Long.parseLong(gid));send(r);
   Map<String,Object> rf=req("getSupergroupFullInfo","supergroupFull:"+gid);
   rf.put("supergroup_id",Long.parseLong(gid));send(rf);
  }else if(tt.equals("chatTypeBasicGroup")){
   String gid=str(t.get("basic_group_id"));
   Map<String,Object> r=req("getBasicGroup","basicGroup:"+gid);
   r.put("basic_group_id",Long.parseLong(gid));send(r);
   Map<String,Object> rf=req("getBasicGroupFullInfo","basicGroupFull:"+gid);
   rf.put("basic_group_id",Long.parseLong(gid));send(rf);
  }
  emitChatInfo(chat);
 }
 public void openContact(String userId){
  if(userId==null||!userId.matches("-?\\d+"))return;
  Map<String,Object> r=req("createPrivateChat","openContact");
  r.put("user_id",Long.parseLong(userId));r.put("force",false);send(r);
 }
 public void clickInline(String chat,String messageId,String type,String data){
  if(type.equals("callback")){
   Map<String,Object> payload=obj("@type","callbackQueryPayloadData");
   payload.put("data",data);
   Map<String,Object> r=req("getCallbackQueryAnswer","callback");
   r.put("chat_id",Long.parseLong(chat));
   r.put("message_id",Long.parseLong(messageId));r.put("payload",payload);send(r);
   if(l!=null)l.onNotice("Comando bot inviato…");
  }else if(type.equals("user"))openContact(data);
  else if(l!=null)l.onNotice("URL:"+data);
 }
 public void downloadMedia(String chat,String messageId){
  String fid=messageMainFile.get(chat+":"+messageId);
  if(fid==null||fid.isEmpty()){if(l!=null)l.onNotice("File non disponibile.");return;}
  downloadRequested.remove(fid);downloadFile(fid,32);
  if(l!=null)l.onNotice("Scarico il file da Telegram…");
 }
 private void requestUser(String uid){
  if(uid==null||uid.isEmpty()||!uid.matches("-?\\d+"))return;
  Map<String,Object> r=req("getUser","user:"+uid);
  r.put("user_id",Long.parseLong(uid));send(r);
 }
 private void requestUserFull(String uid){
  if(uid==null||uid.isEmpty()||!uid.matches("-?\\d+"))return;
  Map<String,Object> r=req("getUserFullInfo","userFull:"+uid);
  r.put("user_id",Long.parseLong(uid));send(r);
 }
 private void loadPinned(String chatId){
  Map<String,Object> c=chats.get(chatId);if(c==null)return;
  String pid=str(c.get("pinned_message_id"));
  if(pid.isEmpty()||pid.equals("0")){pinnedText.remove(chatId);return;}
  if(pinnedText.containsKey(chatId))return;
  Map<String,Object> r=req("getMessage","pinned:"+chatId);
  r.put("chat_id",Long.parseLong(chatId));r.put("message_id",Long.parseLong(pid));send(r);
 }
 // ---------- File / foto ----------
 private void registerFile(Map<String,Object> file,boolean completedOnly){
  if(file==null||file.isEmpty())return;
  String id=str(file.get("id"));if(id.isEmpty())return;
  Map<String,Object> local=asMap(file.get("local"));
  String path=str(local.get("path"));
  boolean done=Boolean.TRUE.equals(local.get("is_downloading_completed"));
  if(!path.isEmpty()&&(!completedOnly||done)&&new File(path).isFile()){
   filePaths.put(id,path);downloadRequested.remove(id);
  }
 }
 private String fileId(Map<String,Object> file){
  if(file==null||file.isEmpty())return "";
  registerFile(file,true);return str(file.get("id"));
 }
 private String filePath(Map<String,Object> file){
  String id=fileId(file);return id.isEmpty()?"":filePaths.getOrDefault(id,"");
 }
 private void downloadFile(String id,int priority){
  if(id==null||id.isEmpty()||filePaths.containsKey(id))return;
  if(!downloadRequested.add(id))return;
  Map<String,Object> r=req("downloadFile","download:"+id);
  try{r.put("file_id",Long.parseLong(id));}catch(Exception e){return;}
  r.put("priority",priority);r.put("offset",0L);r.put("limit",0L);
  r.put("synchronous",false);send(r);
 }
 private void downloadPhoto(Map<String,Object> photo){
  if(photo==null||photo.isEmpty())return;
  String id=fileId(asMap(photo.get("small")));
  if(id.isEmpty())id=fileId(asMap(photo.get("big")));
  downloadFile(id,12);
 }
 private void registerChatPhoto(Map<String,Object> chat){
  downloadPhoto(asMap(chat.get("photo")));
  Map<String,Object> t=asMap(chat.get("type"));
  if(str(t.get("@type")).equals("chatTypePrivate")){
   String uid=str(t.get("user_id"));
   if(!users.containsKey(uid))requestUser(uid);
  }
 }
 private void registerUserPhoto(Map<String,Object> user){
  downloadPhoto(asMap(user.get("profile_photo")));
 }
 private void registerFullPhoto(Map<String,Object> full){
  Map<String,Object> photo=asMap(full.get("photo"));
  if(!photo.isEmpty()){
   // chatPhotoInfo / profilePhoto: sizes oppure small/big
   downloadPhoto(photo);
   for(Object x:list(photo.get("sizes"))){
    Map<String,Object> s=asMap(x);downloadFile(fileId(asMap(s.get("photo"))),10);}
  }
 }
 private String chatPhotoPath(Map<String,Object> c){
  String p=filePath(asMap(asMap(c.get("photo")).get("small")));
  if(p.isEmpty())p=filePath(asMap(asMap(c.get("photo")).get("big")));
  if(!p.isEmpty())return p;
  Map<String,Object> t=asMap(c.get("type"));
  if(str(t.get("@type")).equals("chatTypePrivate")){
   Map<String,Object> u=users.get(str(t.get("user_id")));
   if(u!=null)return userPhotoPath(u);
  }
  return "";
 }
 private String userPhotoPath(Map<String,Object> u){
  String p=filePath(asMap(asMap(u.get("profile_photo")).get("small")));
  if(p.isEmpty())p=filePath(asMap(asMap(u.get("profile_photo")).get("big")));
  return p;
 }
 // ---------- Emit ----------
 private void scheduleEmit(){
  if(pendingEmit!=null&&!pendingEmit.isDone())return;
  pendingEmit=sched.schedule(()->{
   emitChats();
   // Forum con lista sezioni aperta (o apertura in attesa): niente messaggi.
   if(currentChat!=null&&currentThreadId>0)emitMessages(currentChat);
   else if(currentChat!=null&&!isForumChat(currentChat)
      &&!currentChat.equals(pendingOpenChat))emitMessages(currentChat);
   if(contactsWanted)emitContacts();
   if(profileWanted)emitProfile();
   if(infoWantedChat!=null)emitChatInfo(infoWantedChat);
   if(stickerSetsWanted)emitStickerSets();
   for(String scope:stickerScopesWanted)emitStickers(scope);
   if(topicsWantedChat!=null)emitTopics(topicsWantedChat);
   if(publicWanted)emitPublicChats();
  },300,TimeUnit.MILLISECONDS);
 }
 private void emitChats(){
  if(l==null||state!=State.READY)return;
  List<Map<String,Object>> list=new ArrayList<>(chats.values());
  list.removeIf(c->mainOrder(c)==0&&archiveOrder(c)==0);
  list.sort((a,b)->Long.compare(Math.max(mainOrder(b),archiveOrder(b)),
                                 Math.max(mainOrder(a),archiveOrder(a))));
  List<String[]> rows=new ArrayList<>();
  for(Map<String,Object> c:list)rows.add(chatRow(c));
  l.onChats(rows);
 }
 private String[] chatRow(Map<String,Object> c){
   String id=str(c.get("id"));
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
   if(isPinned(c))flags.append('p');
   if(archiveOrder(c)!=0&&mainOrder(c)==0)flags.append('a');
   if(isVerified(c))flags.append('v');
   if(isOnline(c))flags.append('o');
   if(chatType(c).equals("bot"))flags.append('b');
   if(Boolean.TRUE.equals(last.get("is_outgoing"))){
    long lastId=longOf(last.get("id")),readId=longOf(c.get("last_read_outbox_message_id"));
    flags.append(readId>=lastId&&lastId>0?'t':'s');
   }
   boolean forum=isForumChat(c);
   if(forum)flags.append('f');
   return new String[]{id,chatTitle(c),preview,time,unreadS,flags.toString(),
     chatPhotoPath(c),chatType(c),chatSubtitle(c),
     pinnedText.getOrDefault(id,""),usernameForChat(c),forum?"1":"0"};
 }
 private long orderOf(Map<String,Object> c,String listType){
  for(Object p:list(c.get("positions"))){
   Map<String,Object> pm=asMap(p);
   if(str(asMap(pm.get("list")).get("@type")).equals(listType))
    return longOf(pm.get("order"));
  }
  return 0;
 }
 private long mainOrder(Map<String,Object> c){return orderOf(c,"chatListMain");}
 private long archiveOrder(Map<String,Object> c){return orderOf(c,"chatListArchive");}
 private boolean isPinned(Map<String,Object> c){
  for(Object p:list(c.get("positions")))
   if(Boolean.TRUE.equals(asMap(p).get("is_pinned")))return true;
  return false;
 }
 private String chatType(Map<String,Object> c){
  Map<String,Object> t=asMap(c.get("type"));String tt=str(t.get("@type"));
  if(tt.equals("chatTypePrivate")){
   String uid=str(t.get("user_id"));
   if(!meId.isEmpty()&&uid.equals(meId))return "saved";
   Map<String,Object> u=users.get(uid);
   if(u!=null&&str(asMap(u.get("type")).get("@type")).equals("userTypeBot"))return "bot";
   return "private";
  }
  if(tt.equals("chatTypeSupergroup"))
   return Boolean.TRUE.equals(t.get("is_channel"))?"channel":"group";
  if(tt.equals("chatTypeBasicGroup"))return "group";
  if(tt.equals("chatTypeSecret"))return "private";
  return "private";
 }
 private String chatTitle(Map<String,Object> c){
  if(chatType(c).equals("saved"))return "Messaggi salvati";
  String title=str(c.get("title"));
  return title.isEmpty()?"Chat":title;
 }
 private boolean isVerified(Map<String,Object> c){
  Map<String,Object> t=asMap(c.get("type"));String tt=str(t.get("@type"));
  if(tt.equals("chatTypePrivate")){
   Map<String,Object> u=users.get(str(t.get("user_id")));
   return u!=null&&Boolean.TRUE.equals(u.get("is_verified"));
  }
  if(tt.equals("chatTypeSupergroup")){
   Map<String,Object> g=supergroups.get(str(t.get("supergroup_id")));
   return g!=null&&Boolean.TRUE.equals(g.get("is_verified"));
  }
  return false;
 }
 private boolean isOnline(Map<String,Object> c){
  Map<String,Object> t=asMap(c.get("type"));
  if(!str(t.get("@type")).equals("chatTypePrivate"))return false;
  Map<String,Object> u=users.get(str(t.get("user_id")));
  return u!=null&&str(asMap(u.get("status")).get("@type")).equals("userStatusOnline");
 }
 private String userStatus(Map<String,Object> u){
  if(u==null)return "";
  if(str(asMap(u.get("type")).get("@type")).equals("userTypeBot"))return "bot";
  switch(str(asMap(u.get("status")).get("@type"))){
   case "userStatusOnline":return "in linea";
   case "userStatusOffline":return "ultimo accesso di recente";
   case "userStatusRecently":return "ultimo accesso di recente";
   case "userStatusLastWeek":return "ultimo accesso la settimana scorsa";
   case "userStatusLastMonth":return "ultimo accesso il mese scorso";
   default:return "";
  }
 }
 private String chatSubtitle(Map<String,Object> c){
  String type=chatType(c);
  Map<String,Object> t=asMap(c.get("type"));
  if(type.equals("saved"))return "i tuoi messaggi";
  if(type.equals("private")||type.equals("bot")){
   Map<String,Object> u=users.get(str(t.get("user_id")));
   String s=userStatus(u);return s.isEmpty()?(type.equals("bot")?"bot":""):s;
  }
  if(type.equals("channel")){
   Map<String,Object> g=supergroups.get(str(t.get("supergroup_id")));
   long n=g==null?0:longOf(g.get("member_count"));
   return n>0?n+" iscritti":"canale";
  }
  if(type.equals("group")){
   long n=0;
   if(str(t.get("@type")).equals("chatTypeSupergroup")){
    Map<String,Object> g=supergroups.get(str(t.get("supergroup_id")));
    if(g!=null)n=longOf(g.get("member_count"));
   }else{
    Map<String,Object> g=basicGroups.get(str(t.get("basic_group_id")));
    if(g!=null)n=longOf(g.get("member_count"));
   }
   return n>0?n+" membri":"gruppo";
  }
  return "";
 }
 private String textOf(Object o){
  if(o instanceof Map)return str(asMap(o).get("text"));
  return str(o);
 }
 private String usernameOf(Map<String,Object> o){
  String u=str(o.get("username"));if(!u.isEmpty())return u;
  Map<String,Object> usernames=asMap(o.get("usernames"));
  for(Object x:list(usernames.get("active_usernames")))return str(x);
  return "";
 }
 private String userName(Map<String,Object> u){
  if(u==null)return "";
  String n=(str(u.get("first_name"))+" "+str(u.get("last_name"))).trim();
  if(n.isEmpty())n=usernameOf(u);
  return n.isEmpty()?"Utente Telegram":n;
 }
 private void emitContacts(){
  if(l==null||state!=State.READY)return;
  List<String[]> rows=new ArrayList<>();
  for(String id:contactIds){
   Map<String,Object> u=users.get(id);if(u==null)continue;
   rows.add(new String[]{id,userName(u),usernameOf(u),str(u.get("phone_number")),
     userPhotoPath(u),userStatus(u),
     str(asMap(u.get("type")).get("@type")).equals("userTypeBot")?"1":"0"});
  }
  rows.sort(Comparator.comparing(a->a[1].toLowerCase(Locale.ITALIAN)));
  l.onContacts(rows);
 }
 private String botCommands(Map<String,Object> full){
  StringBuilder b=new StringBuilder();
  Map<String,Object> bot=asMap(full.get("bot_info"));
  for(Object x:list(bot.get("commands"))){
   Map<String,Object> cmd=asMap(x);
   if(b.length()>0)b.append('\n');
   b.append('/').append(str(cmd.get("command"))).append('\t')
    .append(str(cmd.get("description")));
  }
  return b.toString();
 }
 private void emitProfile(){
  if(l==null||meId.isEmpty())return;
  Map<String,Object> u=users.get(meId);if(u==null)return;
  Map<String,Object> full=userFull.getOrDefault(meId,Collections.emptyMap());
  l.onProfile(new String[]{meId,userName(u),usernameOf(u),str(u.get("phone_number")),
    textOf(full.get("bio")),userPhotoPath(u),userStatus(u),"private",
    botCommands(full),""});
 }
 private void emitChatInfo(String chatId){
  if(l==null||chatId==null)return;
  Map<String,Object> c=chats.get(chatId);if(c==null)return;
  Map<String,Object> t=asMap(c.get("type"));String tt=str(t.get("@type"));
  String username="",phone="",bio="",members="",commands="";
  if(tt.equals("chatTypePrivate")||tt.equals("chatTypeSecret")){
   String uid=str(t.get("user_id"));
   Map<String,Object> u=users.get(uid);
   Map<String,Object> full=userFull.getOrDefault(uid,Collections.emptyMap());
   if(u!=null){username=usernameOf(u);phone=str(u.get("phone_number"));}
   bio=textOf(full.get("bio"));
   Map<String,Object> bot=asMap(full.get("bot_info"));
   String botDesc=str(bot.get("description"));
   if(!botDesc.isEmpty())bio=bio.isEmpty()?botDesc:bio+"\n"+botDesc;
   commands=botCommands(full);
   long common=longOf(full.get("common_chats_count"));
   if(common>0)members=common+" gruppi in comune";
  }else if(tt.equals("chatTypeSupergroup")){
   String gid=str(t.get("supergroup_id"));
   Map<String,Object> g=supergroups.get(gid);
   Map<String,Object> full=supergroupFull.getOrDefault(gid,Collections.emptyMap());
   if(g!=null){username=usernameOf(g);
    long n=longOf(g.get("member_count"));
    if(n>0)members=n+(chatType(c).equals("channel")?" iscritti":" membri");}
   bio=textOf(full.get("description"));
  }else if(tt.equals("chatTypeBasicGroup")){
   String gid=str(t.get("basic_group_id"));
   Map<String,Object> g=basicGroups.get(gid);
   Map<String,Object> full=basicGroupFull.getOrDefault(gid,Collections.emptyMap());
   if(g!=null){long n=longOf(g.get("member_count"));if(n>0)members=n+" membri";}
   bio=textOf(full.get("description"));
  }
  l.onChatInfo(chatId,new String[]{chatId,chatTitle(c),username,phone,bio,
    chatPhotoPath(c),chatSubtitle(c),chatType(c),commands,members});
 }
 // ---------- Emit sticker / topics / ricerca pubblica ----------
 private void emitStickerSets(){
  if(l==null)return;
  List<String[]> rows=new ArrayList<>();
  for(Map<String,Object> set:installedSets){
   String count="";
   if(set.get("stickers") instanceof List)
    count=String.valueOf(((List<?>)set.get("stickers")).size());
   else if(set.get("sticker_count")!=null)count=str(set.get("sticker_count"));
   else if(set.get("count")!=null)count=str(set.get("count"));
   rows.add(new String[]{str(set.get("id")),str(set.get("title")),
     str(set.get("name")),count,
     filePath(asMap(asMap(set.get("thumbnail")).get("file"))),
     Boolean.TRUE.equals(set.get("is_installed"))?"i":""});
  }
  l.onStickerSets(rows);
 }
 private static String stickerFormatOf(Map<String,Object> s){
  switch(str(asMap(s.get("format")).get("@type"))){
   case "stickerFormatAnimated":return "animated";
   case "stickerFormatVideo":return "video";
   case "stickerFormatStatic":return "static";
   default:
    if(Boolean.TRUE.equals(s.get("is_animated")))return "animated";
    if(Boolean.TRUE.equals(s.get("is_video")))return "video";
    return "static";
  }
 }
 private void storeStickers(String scope,List<Object> raw){
  List<Map<String,Object>> stickers=new ArrayList<>();
  int n=0;
  for(Object x:raw){
   if(n++>=120)break;
   Map<String,Object> s=asMap(x);stickers.add(s);
   Map<String,Object> f=asMap(s.get("sticker"));
   String remoteId=str(asMap(f.get("remote")).get("id"));
   if(!remoteId.isEmpty())stickerEmojiById.put(remoteId,str(s.get("emoji")));
   downloadFile(fileId(f),18);
   downloadFile(fileId(asMap(asMap(s.get("thumbnail")).get("file"))),22);
  }
  stickersByScope.put(scope,stickers);
 }
 private void emitStickers(String scope){
  if(l==null)return;
  List<String[]> rows=new ArrayList<>();
  for(Map<String,Object> s:stickersByScope.getOrDefault(scope,Collections.emptyList())){
   Map<String,Object> f=asMap(s.get("sticker"));
   rows.add(new String[]{str(asMap(f.get("remote")).get("id")),str(s.get("emoji")),
     filePath(f),filePath(asMap(asMap(s.get("thumbnail")).get("file"))),
     stickerFormatOf(s),str(s.get("set_id")),
     str(s.get("width")),str(s.get("height"))});
  }
  l.onStickers(scope,rows);
 }
 private String topicIdOf(Map<String,Object> t){
  String id=str(t.get("message_thread_id"));
  if(id.isEmpty()||id.equals("0"))id=str(asMap(t.get("info")).get("id"));
  return id;
 }
 private void emitTopics(String chatId){
  if(l==null||chatId==null)return;
  List<String[]> rows=new ArrayList<>();
  for(Map<String,Object> t:topicsByChat.getOrDefault(chatId,Collections.emptyList())){
   Map<String,Object> info=asMap(t.get("info"));
   rows.add(new String[]{topicIdOf(t),str(info.get("name")),
     str(t.get("unread_count")),str(asMap(info.get("icon")).get("color")),
     Boolean.TRUE.equals(info.get("is_closed"))?"1":"0"});
  }
  l.onTopics(chatId,rows);
 }
 private void emitPublicChats(){
  if(l==null)return;
  List<String[]> rows=new ArrayList<>();
  for(String id:publicChatIds){
   Map<String,Object> c=chats.get(id);
   if(c!=null)rows.add(chatRow(c));
  }
  l.onPublicChats(rows);
 }
 // ---------- Messaggi / media ----------
 private void registerMessage(Map<String,Object> msg){
  registerMessage(msg,bucketKeyOf(msg));
 }
 private void registerMessage(Map<String,Object> msg,String bucketKey){
  String chatId=str(msg.get("chat_id")),id=str(msg.get("id"));
  if(chatId.isEmpty()||id.isEmpty())return;
  messagesByChat.computeIfAbsent(bucketKey,k->new ConcurrentHashMap<>()).put(id,msg);
  Media media=mediaOf(msg);
  if(!media.mainFileId.isEmpty()){
   messageMainFile.put(chatId+":"+id,media.mainFileId);
   if(media.autoDownload)downloadFile(media.mainFileId,20);
  }
  if(!media.thumbFileId.isEmpty())downloadFile(media.thumbFileId,24);
  Map<String,Object> sender=asMap(msg.get("sender_id"));
  if(str(sender.get("@type")).equals("messageSenderUser")){
   String uid=str(sender.get("user_id"));
   if(!users.containsKey(uid))requestUser(uid);
  }
 }
 private void emitMessages(String chatId){
  String key=chatId!=null&&chatId.equals(currentChat)&&currentThreadId>0
    ?chatId+"#"+currentThreadId:chatId;
  emitMessagesKey(chatId,key);
 }
 private void emitMessagesKey(String chatId,String key){
  if(l==null||chatId==null)return;
  Map<String,Map<String,Object>> byId=messagesByChat.get(key);
  List<String[]> rows=new ArrayList<>();
  if(byId!=null){
   List<Map<String,Object>> msgs=new ArrayList<>(byId.values());
   msgs.sort(Comparator.comparingLong((Map<String,Object> m)->longOf(m.get("date")))
     .thenComparingLong(m->longOf(m.get("id"))));
   for(Map<String,Object> msg:msgs)rows.add(messageRow(msg));
  }
  l.onMessages(chatId,rows);
 }
 private String[] messageRow(Map<String,Object> msg){
  Media media=mediaOf(msg);
  boolean mine=Boolean.TRUE.equals(msg.get("is_outgoing"));
  String time="";
  Object date=msg.get("date");
  if(date instanceof Number){
   Calendar cal=Calendar.getInstance();
   cal.setTimeInMillis(((Number)date).longValue()*1000L);
   time=String.format(Locale.ITALY,"%02d:%02d",
     cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE));
  }
  String sender="";
  Map<String,Object> s=asMap(msg.get("sender_id"));
  if(!mine&&str(s.get("@type")).equals("messageSenderUser")){
   Map<String,Object> u=users.get(str(s.get("user_id")));
   if(u!=null)sender=userName(u);
  }else if(!mine&&str(s.get("@type")).equals("messageSenderChat")){
   Map<String,Object> c=chats.get(str(s.get("chat_id")));
   if(c!=null)sender=chatTitle(c);
  }
  return new String[]{str(msg.get("id")),messageText(msg),mine?"1":"0",time,
    media.kind,media.mainPath,media.thumbPath,media.fileName,media.mime,
    String.valueOf(media.size),String.valueOf(media.duration),
    inlineKeyboard(msg),sender,media.stickerFormat,media.stickerSetId,
    media.stickerRemoteId,String.valueOf(longOf(msg.get("message_thread_id")))};
 }
 private static String b64(String s){
  return Base64.getUrlEncoder().withoutPadding()
    .encodeToString((s==null?"":s).getBytes(java.nio.charset.StandardCharsets.UTF_8));
 }
 private String inlineKeyboard(Map<String,Object> msg){
  Map<String,Object> markup=asMap(msg.get("reply_markup"));
  if(!str(markup.get("@type")).equals("replyMarkupInlineKeyboard"))return "";
  StringBuilder out=new StringBuilder();
  for(Object rowObj:list(markup.get("rows"))){
   if(out.length()>0)out.append('\n');
   boolean first=true;
   for(Object btnObj:list(rowObj)){
    Map<String,Object> btn=asMap(btnObj);
    Map<String,Object> bt=asMap(btn.get("type"));
    String btType=str(bt.get("@type")),kind="callback",data="";
    switch(btType){
     case "inlineKeyboardButtonTypeCallback":kind="callback";data=str(bt.get("data"));break;
     case "inlineKeyboardButtonTypeUrl":kind="url";data=str(bt.get("url"));break;
     case "inlineKeyboardButtonTypeWebApp":kind="url";data=str(bt.get("url"));break;
     case "inlineKeyboardButtonTypeLoginUrl":kind="url";data=str(bt.get("url"));break;
     case "inlineKeyboardButtonTypeSwitchInline":
      kind="switch";data=str(bt.get("query"));break;
     case "inlineKeyboardButtonTypeUser":kind="user";data=str(bt.get("user_id"));break;
     case "inlineKeyboardButtonTypeBuy":kind="buy";data="";break;
     case "inlineKeyboardButtonTypeCallbackWithPassword":
      kind="callback";data=str(bt.get("data"));break;
     default:kind="callback";data=str(bt.get("data"));break;
    }
    if(!first)out.append('\t');first=false;
    out.append(b64(str(btn.get("text")))).append('.')
       .append(b64(kind)).append('.').append(b64(data));
   }
  }
  return out.toString();
 }
 private static final class Media{
  String kind="text",mainFileId="",thumbFileId="",mainPath="",thumbPath="",
    fileName="",mime="",stickerFormat="",stickerSetId="",stickerRemoteId="";
  long size=0,duration=0;boolean autoDownload=false;
 }
 private Media mediaOf(Map<String,Object> msg){
  Media media=new Media();
  Map<String,Object> content=asMap(msg.get("content"));
  String t=str(content.get("@type"));
  switch(t){
   case "messagePhoto": {
    media.kind="photo";media.autoDownload=true;
    Map<String,Object> best=null,thumb=null;
    for(Object x:list(asMap(content.get("photo")).get("sizes"))){
     Map<String,Object> s=asMap(x);long w=longOf(s.get("width"));
     if(thumb==null||w<longOf(thumb.get("width")))thumb=s;
     if(w<=1280&&(best==null||w>longOf(best.get("width"))))best=s;
     if(best==null)best=s;
    }
    if(best!=null){Map<String,Object> f=asMap(best.get("photo"));
     media.mainFileId=fileId(f);media.mainPath=filePath(f);media.size=longOf(f.get("size"));}
    if(thumb!=null){Map<String,Object> f=asMap(thumb.get("photo"));
     media.thumbFileId=fileId(f);media.thumbPath=filePath(f);}
    media.mime="image/jpeg";break;}
   case "messageVideo": {
    media.kind="video";
    Map<String,Object> v=asMap(content.get("video"));
    Map<String,Object> f=asMap(v.get("video"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.fileName=str(v.get("file_name"));media.mime=str(v.get("mime_type"));
    media.duration=longOf(v.get("duration"));media.size=longOf(f.get("size"));
    thumbOf(media,asMap(v.get("thumbnail")));break;}
   case "messageAnimation": {
    media.kind="animation";media.autoDownload=true;
    Map<String,Object> a=asMap(content.get("animation"));
    Map<String,Object> f=asMap(a.get("animation"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.fileName=str(a.get("file_name"));media.mime=str(a.get("mime_type"));
    media.duration=longOf(a.get("duration"));media.size=longOf(f.get("size"));
    thumbOf(media,asMap(a.get("thumbnail")));break;}
   case "messageDocument": {
    media.kind="document";
    Map<String,Object> d=asMap(content.get("document"));
    Map<String,Object> f=asMap(d.get("document"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.fileName=str(d.get("file_name"));media.mime=str(d.get("mime_type"));
    media.size=longOf(f.get("size"));thumbOf(media,asMap(d.get("thumbnail")));break;}
   case "messageAudio": {
    media.kind="audio";media.autoDownload=true;
    Map<String,Object> a=asMap(content.get("audio"));
    Map<String,Object> f=asMap(a.get("audio"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.fileName=str(a.get("file_name"));media.mime=str(a.get("mime_type"));
    media.duration=longOf(a.get("duration"));media.size=longOf(f.get("size"));
    thumbOf(media,asMap(a.get("album_cover_thumbnail")));break;}
   case "messageVoiceNote": {
    media.kind="voice";media.autoDownload=true;
    Map<String,Object> v=asMap(content.get("voice_note"));
    Map<String,Object> f=asMap(v.get("voice"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.mime=str(v.get("mime_type"));media.duration=longOf(v.get("duration"));
    media.size=longOf(f.get("size"));break;}
   case "messageVideoNote": {
    media.kind="video";
    Map<String,Object> v=asMap(content.get("video_note"));
    Map<String,Object> f=asMap(v.get("video"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.duration=longOf(v.get("duration"));media.size=longOf(f.get("size"));
    thumbOf(media,asMap(v.get("thumbnail")));break;}
   case "messageSticker": {
    media.kind="sticker";media.autoDownload=true;
    Map<String,Object> s=asMap(content.get("sticker"));
    Map<String,Object> f=asMap(s.get("sticker"));
    media.mainFileId=fileId(f);media.mainPath=filePath(f);
    media.size=longOf(f.get("size"));
    media.stickerFormat=stickerFormatOf(s);
    media.mime=media.stickerFormat.equals("animated")?"application/x-tgsticker"
      :media.stickerFormat.equals("video")?"video/webm":"image/webp";
    media.stickerSetId=str(s.get("set_id"));
    media.stickerRemoteId=str(asMap(f.get("remote")).get("id"));
    if(!media.stickerRemoteId.isEmpty())
     stickerEmojiById.put(media.stickerRemoteId,str(s.get("emoji")));
    thumbOf(media,asMap(s.get("thumbnail")));break;}
   default:media.kind="text";break;
  }
  if(media.size>30L*1024*1024)media.autoDownload=false;
  return media;
 }
 private void thumbOf(Media media,Map<String,Object> thumbnail){
  if(thumbnail==null||thumbnail.isEmpty())return;
  Map<String,Object> f=asMap(thumbnail.get("file"));
  media.thumbFileId=fileId(f);media.thumbPath=filePath(f);
 }
 static String messageText(Map<String,Object> msg){
  Map<String,Object> content=asMap(msg.get("content"));
  String t=str(content.get("@type"));
  switch(t){
   case "messageText": return str(asMap(content.get("text")).get("text"));
   case "messagePhoto": return caption(content,"");
   case "messageVideo": return caption(content,"");
   case "messageAnimation": return caption(content,"GIF");
   case "messageDocument": {
    Map<String,Object> d=asMap(content.get("document"));
    String cap=caption(content,"");
    return cap.isEmpty()?str(d.get("file_name")):str(d.get("file_name"))+"\n"+cap;}
   case "messageAudio": {
    Map<String,Object> a=asMap(content.get("audio"));
    String title=str(a.get("title")),performer=str(a.get("performer"));
    String cap=caption(content,"");
    String name=!title.isEmpty()?title:str(a.get("file_name"));
    if(!performer.isEmpty())name=performer+" — "+name;
    return cap.isEmpty()?name:name+"\n"+cap;}
   case "messageVoiceNote": return caption(content,"Messaggio vocale");
   case "messageVideoNote": return "Videomessaggio";
   case "messageSticker": {
    String emoji=str(asMap(content.get("sticker")).get("emoji"));
    return emoji.isEmpty()?"Sticker":emoji;}
   case "messageLocation": {
    Map<String,Object> loc=asMap(content.get("location"));
    return "📍 Posizione\n"+str(loc.get("latitude"))+", "+str(loc.get("longitude"));}
   case "messageVenue": {
    Map<String,Object> v=asMap(content.get("venue"));
    return "📍 "+str(v.get("title"))+"\n"+str(v.get("address"));}
   case "messagePoll": {
    Map<String,Object> poll=asMap(content.get("poll"));
    StringBuilder b=new StringBuilder("📊 ")
      .append(str(asMap(poll.get("question")).get("text")));
    for(Object x:list(poll.get("options"))){
     Map<String,Object> o=asMap(x);
     b.append("\n• ").append(str(asMap(o.get("text")).get("text")));
     long votes=longOf(o.get("voter_count"));
     if(votes>0)b.append(" · ").append(votes);
    }
    return b.toString();}
   case "messageContact": {
    Map<String,Object> c=asMap(content.get("contact"));
    String name=(str(c.get("first_name"))+" "+str(c.get("last_name"))).trim();
    return "👤 "+name+"\n"+str(c.get("phone_number"));}
   case "messageCall": return "📞 Chiamata";
   case "messageInvoice": return "🧾 "+str(asMap(content.get("invoice")).get("title"));
   case "messageGame": return "🎮 "+str(asMap(content.get("game")).get("title"));
   case "messageDice": return str(content.get("emoji"))+" "+str(content.get("value"));
   default: return t.startsWith("message")?"Messaggio":"";
  }
 }
 private static String caption(Map<String,Object> content,String fallback){
  String cap=str(asMap(content.get("caption")).get("text"));
  return cap.isEmpty()?fallback:cap;
 }
 static List<Object> list(Object o){
  return o instanceof List?(List<Object>)o:Collections.emptyList();}
 static long longOf(Object o){
  if(o instanceof Number)return ((Number)o).longValue();
  try{return Long.parseLong(str(o));}catch(Exception e){return 0;}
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
