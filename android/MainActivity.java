package app.nexiquar.linkloopchat;
import android.app.*;import android.content.*;import android.graphics.*;import android.os.*;import android.text.*;import android.view.*;import android.widget.*;import java.util.*;
public class MainActivity extends Activity implements TelegramEngine.Listener{
 TextView status,chats,messages;EditText apiId,apiHash,phone,code,password,msg;TelegramEngine engine=new PendingTdlibEngine();SharedPreferences prefs;
 EditText field(String hint,int type){EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setSingleLine(true);return e;}
 Button button(String t,View.OnClickListener l){Button b=new Button(this);b.setText(t);b.setOnClickListener(l);return b;}
 protected void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("telegram",MODE_PRIVATE);
  ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(36,36,36,36);scroll.addView(root);
  TextView title=new TextView(this);title.setText("LinkLoopChat");title.setTextSize(32);title.setTypeface(Typeface.DEFAULT_BOLD);root.addView(title);
  status=new TextView(this);status.setTextSize(16);root.addView(status);
  apiId=field("api_id",InputType.TYPE_CLASS_NUMBER);apiHash=field("api_hash",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  apiId.setText(prefs.getString("api_id",""));apiHash.setText(prefs.getString("api_hash",""));root.addView(apiId);root.addView(apiHash);
  root.addView(button("Salva credenziali sul telefono",v->{prefs.edit().putString("api_id",apiId.getText().toString().trim()).putString("api_hash",apiHash.getText().toString().trim()).apply();start();}));
  phone=field("Numero Telegram +39…",InputType.TYPE_CLASS_PHONE);root.addView(phone);root.addView(button("Invia codice",v->engine.sendPhone(phone.getText().toString())));
  code=field("Codice Telegram",InputType.TYPE_CLASS_TEXT);root.addView(code);root.addView(button("Conferma codice",v->engine.sendCode(code.getText().toString())));
  password=field("Password 2FA se richiesta",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);root.addView(password);root.addView(button("Conferma password",v->engine.sendPassword(password.getText().toString())));
  chats=new TextView(this);chats.setTextSize(18);root.addView(chats);messages=new TextView(this);messages.setTextSize(17);root.addView(messages);
  msg=field("Messaggio",InputType.TYPE_CLASS_TEXT);root.addView(msg);root.addView(button("Invia",v->{messages.append("\nTu: "+msg.getText());engine.sendMessage("saved",msg.getText().toString());msg.setText("");}));
  setContentView(scroll);start();}
 void start(){int id=0;try{id=Integer.parseInt(apiId.getText().toString().trim());}catch(Exception ignored){}engine.start(id,apiHash.getText().toString(),this);}
 public void onState(TelegramEngine.State s,String m){runOnUiThread(()->status.setText(m));}
 public void onChats(List<String[]> c){runOnUiThread(()->{StringBuilder x=new StringBuilder("\nChat\n");for(String[] a:c)x.append("• ").append(a[1]).append(" — ").append(a[2]).append("\n");chats.setText(x);});}
 public void onMessages(String chat,List<String> m){runOnUiThread(()->{StringBuilder x=new StringBuilder();for(String a:m)x.append(a).append("\n");messages.setText(x);});}
}
