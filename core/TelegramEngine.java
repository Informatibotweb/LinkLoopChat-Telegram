package app.nexiquar.linkloopchat;
public interface TelegramEngine {
 enum State { NEED_CREDENTIALS, NEED_PHONE, NEED_CODE, NEED_PASSWORD, READY, ERROR }
 interface Listener {
  void onState(State s,String message);
  /** Riga chat: id, titolo, anteprima, ora, non letti, flag, foto, tipo,
   *  sottotitolo/stato, messaggio fissato, username, isForum(1/0).
   *  Flag 'f' se forum (supergroup is_forum). */
  void onChats(java.util.List<String[]> chats);
  /** Riga messaggio: id, testo/caption, mio(1/0), ora, tipo, file, miniatura,
   *  nome file, mime, dimensione, durata, tastiera inline codificata, mittente,
   *  stickerFormat(static|animated|video|""), stickerSetId, stickerId(remoto),
   *  messageThreadId. */
  void onMessages(String chat,java.util.List<String[]> messages);
  /** Riga contatto: id utente, nome, username, telefono, foto, stato, bot(1/0). */
  void onContacts(java.util.List<String[]> contacts);
  /** Profilo/info: id, nome, username, telefono, bio/descrizione, foto,
   *  stato/sottotitolo, tipo, comandi bot (righe comando\tdescrizione), membri. */
  void onProfile(String[] profile);
  void onChatInfo(String chat,String[] info);
  void onNavigateChat(String chat,String title);
  void onNotice(String message);
  /** Riga pacchetto sticker: id, title, name, count, thumbPath, flags (i=installato). */
  void onStickerSets(java.util.List<String[]> sets);
  /** scope = setId oppure "saved" oppure "recent".
   *  Riga sticker: stickerId, emoji, path, thumbPath, format, setId, width, height
   *  (format: static|animated|video; stickerId = id remoto file per invio/favoriti). */
  void onStickers(String scope,java.util.List<String[]> stickers);
  /** Riga topic forum: topicId, title, unread, iconColor, isClosed(1/0). */
  void onTopics(String chat,java.util.List<String[]> topics);
  /** Stessa riga chat di onChats (indice10 username, indice11 isForum 1/0). */
  void onPublicChats(java.util.List<String[]> chats);
 }
 void start(int apiId,String apiHash,Listener l);
 void sendPhone(String phone); void sendCode(String code); void sendPassword(String password);
 void openChat(String id); void sendMessage(String chat,String text);
 void requestContacts(); void requestProfile(); void requestChatInfo(String chat);
 void openContact(String userId);
 void clickInline(String chat,String messageId,String type,String data);
 void downloadMedia(String chat,String messageId);
 void sendFile(String chat,String path,String kind);
 void react(String chat,String messageId,String emoji);
 void editMessage(String chat,String messageId,String text);
 void deleteMessage(String chat,String messageId);
 void pinMessage(String chat,String messageId);
 void logout();
 void requestStickerSets(); void requestStickerSet(String id);
 void requestSavedStickers(); void requestRecentStickers();
 void sendSticker(String chat,String stickerId);
 void toggleFavoriteSticker(String stickerId,boolean fav);
 void installStickerSet(String id);
 void requestTopics(String chat); void openTopic(String chat,String topicId);
 void searchPublicChats(String query); void openPublicChat(String chatId);
 void joinChat(String chatId);
}
