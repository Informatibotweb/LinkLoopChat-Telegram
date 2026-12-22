package app.nexiquar.linkloopchat;
public interface TelegramEngine {
 enum State { NEED_CREDENTIALS, NEED_PHONE, NEED_CODE, NEED_PASSWORD, READY, ERROR }
 interface Listener { void onState(State s,String message); void onChats(java.util.List<String[]> chats); void onMessages(String chat,java.util.List<String> messages); }
 void start(int apiId,String apiHash,Listener l);
 void sendPhone(String phone); void sendCode(String code); void sendPassword(String password);
 void openChat(String id); void sendMessage(String chat,String text);
}
