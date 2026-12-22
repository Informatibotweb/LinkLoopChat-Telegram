package app.nexiquar.linkloopchat;
import android.app.*;import android.content.*;import android.graphics.*;import android.net.Uri;
import android.os.*;import android.text.*;import android.view.*;import android.widget.*;
import java.util.*;

/** LinkLoopChat Android — client Telegram non ufficiale Nexiquar.
 *  Layout del Telegram ufficiale dello screenshot (titolo + menu, ricerca
 *  "Cerca chat" a pillola, Chat archiviate, righe chat con avatar/ora/badge,
 *  pulsante + e barra inferiore flottante Chat/Contatti/Impostazioni/Profilo)
 *  con la grafica Liquid Glass del Nexiquar Store: aurora scura dietro tutto,
 *  ogni pannello campiona il backdrop, lo sfoca davvero (bitmap ridotta +
 *  box blur), lo rifrange con zoom verso il centro, tinta vetro, riflesso
 *  speculare, rim light ciano/bianco/viola, ombre morbide colorate.
 *  Accesso solo numero + codice: api_id/api_hash integrati nell'app da
 *  Nexiquar (AppCredentials), mai my.telegram.org per l'utente.
 *  Motore TDLib predisposto via TelegramEngine. */
public class MainActivity extends Activity implements TelegramEngine.Listener{
 // Palette ufficiale Telegram darkblue (.attheme GPLv2)
 static final int BG=Color.rgb(0x0B,0x12,0x26),PANEL=Color.rgb(0x1B,0x2A,0x4A),
   BAR=Color.rgb(0x1E,0x2E,0x52),SEARCH=Color.rgb(0x22,0x33,0x59),
   TEXT=Color.rgb(0xFF,0xFF,0xFF),SUB=Color.rgb(0xB9,0xC6,0xDE),
   BLUE=Color.rgb(0x2A,0xAB,0xEE),UNREAD=Color.rgb(0x64,0xB5,0xEF),
   BUBBLE_IN=Color.rgb(0x24,0x36,0x5E),BUBBLE_OUT=Color.rgb(0x1E,0x6F,0xD6);
 TextView status,chatTitle,chatSub,pinnedView;
 EditText phone,code,password,msg,search;
 TelegramEngine engine=new PendingTdlibEngine();
 FrameLayout rootView;LinearLayout screenBox,chatRows,bubbleBox;
 ScrollView bubbleScroll;
 List<String[]> chatData=new ArrayList<>();
 String current="saved",screen="login",replyTo=null,pendingAttach="📄 Documento";
 boolean recording=false;
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 // ===== VERO LIQUID GLASS DEL NEXIQUAR STORE (variante aurora scura) =====
 Bitmap blurredAurora;
 static void drawAurora(Canvas c,int w,int h){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setShader(new LinearGradient(0,0,w,h,
     new int[]{Color.rgb(0x16,0x1B,0x3D),Color.rgb(0x0B,0x1E,0x3A),
       Color.rgb(0x24,0x14,0x3D),Color.rgb(0x0A,0x24,0x2E)},
     new float[]{0f,.38f,.72f,1f},Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);
   Object[][] blobs={
     {.05f,.02f,.62f,Color.rgb(0x5B,0x3D,0xFF)},{.98f,.06f,.55f,Color.rgb(0x00,0x9E,0xFF)},
     {.92f,.46f,.58f,Color.rgb(0xC2,0x2E,0x8F)},{.02f,.60f,.55f,Color.rgb(0x00,0xA8,0x7A)},
     {.45f,.98f,.65f,Color.rgb(0xB8,0x5A,0x1E)},{.55f,.28f,.42f,Color.rgb(0x2E,0x5C,0xFF)}};
   for(Object[] b:blobs){
     float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);
     int col=(int)b[3];
     p.setShader(new RadialGradient(cx,cy,r,
       new int[]{Color.argb(175,Color.red(col),Color.green(col),Color.blue(col)),
                 Color.argb(110,Color.red(col),Color.green(col),Color.blue(col)),
                 Color.TRANSPARENT},
       new float[]{0f,.55f,1f},Shader.TileMode.CLAMP));
     c.drawCircle(cx,cy,r,p);
   }
   p.setShader(null);
 }
 class AuroraView extends View{
   AuroraView(){super(MainActivity.this);}
   protected void onDraw(Canvas c){drawAurora(c,getWidth(),getHeight());}
   protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);makeBlurredAurora(w,h);}
 }
 static Bitmap boxBlur(Bitmap src,int radius){
   int w=src.getWidth(),h=src.getHeight();int[] px=new int[w*h];src.getPixels(px,0,w,0,0,w,h);
   for(int pass=0;pass<2;pass++){
     int[] out=new int[w*h];
     for(int y=0;y<h;y++)for(int x=0;x<w;x++){
       long a=0,r=0,g=0,b=0;int n=0;
       for(int k=-radius;k<=radius;k++){
         int xx=pass==0?Math.min(w-1,Math.max(0,x+k)):x;
         int yy=pass==0?y:Math.min(h-1,Math.max(0,y+k));
         int col=px[yy*w+xx];a+=Color.alpha(col);r+=Color.red(col);g+=Color.green(col);b+=Color.blue(col);n++;
       }
       out[y*w+x]=Color.argb((int)(a/n),(int)(r/n),(int)(g/n),(int)(b/n));
     }
     px=out;
   }
   Bitmap o=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);o.setPixels(px,0,w,0,0,w,h);return o;
 }
 void makeBlurredAurora(int w,int h){
   if(w<=0||h<=0)return;
   int s=4;Bitmap small=Bitmap.createBitmap(Math.max(1,w/s),Math.max(1,h/s),Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(small);c.scale(1f/s,1f/s);drawAurora(c,w,h);
   blurredAurora=boxBlur(small,5);
 }
 TextView tv(String s,float size,int color,boolean bold){
   TextView t=new TextView(this);t.setText(s);t.setTextSize(size);
   t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;
 }
 /** Vetro scuro Liquid Glass: traslucido, speculare, rim light, ombra. */
 class GlassPanel extends LinearLayout{
   float radiusDp;int base;
   final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   GlassPanel(float radiusDp,int base){
     super(MainActivity.this);this.radiusDp=radiusDp;this.base=base;
     setWillNotDraw(false);setBackgroundColor(Color.TRANSPARENT);
     setClipToOutline(true);
     setOutlineProvider(new ViewOutlineProvider(){
       public void getOutline(View v,Outline o){
         o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(radiusDp));}});
     setElevation(dp(7));
     if(Build.VERSION.SDK_INT>=28){setOutlineAmbientShadowColor(Color.argb(90,90,60,200));setOutlineSpotShadowColor(Color.argb(110,40,90,220));}
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
     float rad=Math.min(dp(radiusDp),Math.min(w,h)/2f);
     Path clip=new Path();
     clip.addRoundRect(new RectF(0,0,w,h),rad,rad,Path.Direction.CW);
     c.save();c.clipPath(clip);
     // backdrop vero campionato, sfocato e rifratto (zoom verso il centro)
     if(blurredAurora!=null&&rootView!=null){
       int[] loc=new int[2],rloc=new int[2];
       getLocationOnScreen(loc);rootView.getLocationOnScreen(rloc);
       float x=(loc[0]-rloc[0])/4f,y=(loc[1]-rloc[1])/4f,sw=w/4f,sh=h/4f,zoom=.055f;
       Rect src=new Rect(Math.max(0,(int)(x+sw*zoom)),Math.max(0,(int)(y+sh*zoom)),
         Math.min(blurredAurora.getWidth(),(int)(x+sw*(1-zoom))),
         Math.min(blurredAurora.getHeight(),(int)(y+sh*(1-zoom))));
       paint.setShader(null);paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);
       c.drawBitmap(blurredAurora,src,new RectF(0,0,w,h),paint);
     }
     int top=Color.argb(165,Color.red(base),Color.green(base),Color.blue(base));
     int bot=Color.argb(185,Math.max(0,Color.red(base)-14),
       Math.max(0,Color.green(base)-14),Math.max(0,Color.blue(base)-14));
     paint.setStyle(Paint.Style.FILL);
     paint.setShader(new LinearGradient(0,0,0,h,top,bot,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,0,h*.55f,
       Color.argb(120,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,w,h,
       new int[]{Color.argb(46,255,255,255),Color.TRANSPARENT,
         Color.argb(30,180,220,255)},
       new float[]{0f,.5f,1f},Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);paint.setShader(null);c.restore();
     float rim=Math.max(1.1f,dp(1f));
     paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(rim);
     paint.setShader(new LinearGradient(0,0,w,h,
       new int[]{Color.argb(235,190,240,255),Color.argb(200,255,255,255),
         Color.argb(170,205,180,255)},
       new float[]{0f,.5f,1f},Shader.TileMode.CLAMP));
     c.drawRoundRect(new RectF(rim/2,rim/2,w-rim/2,h-rim/2),rad,rad,paint);
     paint.setShader(null);paint.setStyle(Paint.Style.FILL);
     super.onDraw(c);
   }
 }
 class GlassButton extends Button{
   final boolean solid;
   final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
   GlassButton(String text,boolean solid){
     super(MainActivity.this);this.solid=solid;
     setText(text);setAllCaps(false);setTextSize(15);
     setTypeface(Typeface.DEFAULT_BOLD);
     setTextColor(solid?Color.WHITE:UNREAD);
     setBackgroundColor(Color.TRANSPARENT);setStateListAnimator(null);
     setPadding(dp(20),dp(8),dp(20),dp(8));
     setMinHeight(dp(46));setMinimumHeight(dp(46));setElevation(dp(4));
     setOutlineProvider(new ViewOutlineProvider(){
       public void getOutline(View v,Outline o){
         o.setRoundRect(0,0,v.getWidth(),v.getHeight(),v.getHeight()/2f);}});
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();float rad=h/2f;
     Path clip=new Path();
     clip.addRoundRect(new RectF(0,0,w,h),rad,rad,Path.Direction.CW);
     c.save();c.clipPath(clip);
     if(!solid&&blurredAurora!=null&&rootView!=null){
       int[] loc=new int[2],rloc=new int[2];
       getLocationOnScreen(loc);rootView.getLocationOnScreen(rloc);
       float x=(loc[0]-rloc[0])/4f,y=(loc[1]-rloc[1])/4f,sw=w/4f,sh=h/4f;
       paint.setShader(null);paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);
       c.drawBitmap(blurredAurora,new Rect(Math.max(0,(int)(x+sw*.06f)),Math.max(0,(int)(y+sh*.06f)),
           Math.min(blurredAurora.getWidth(),(int)(x+sw*.94f)),
           Math.min(blurredAurora.getHeight(),(int)(y+sh*.94f))),
         new RectF(0,0,w,h),paint);
     }
     int top=solid?Color.argb(240,0x2E,0x9B,0xFF):Color.argb(120,0x2A,0x3E,0x66);
     int bot=solid?Color.argb(240,0x00,0x5F,0xD6):Color.argb(150,0x1E,0x2E,0x52);
     paint.setStyle(Paint.Style.FILL);
     paint.setShader(new LinearGradient(0,0,0,h,top,bot,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,0,h*.6f,
       Color.argb(solid?90:120,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);paint.setShader(null);c.restore();
     float rim=Math.max(1.1f,dp(1f));
     paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(rim);
     paint.setColor(Color.argb(140,170,220,255));
     c.drawRoundRect(new RectF(rim/2,rim/2,w-rim/2,h-rim/2),rad,rad,paint);
     paint.setStyle(Paint.Style.FILL);
     super.onDraw(c);
   }
 }
 class Avatar extends View{
   final String initials;final int c1,c2;
   Avatar(String name){
     super(MainActivity.this);
     String[] p=name.trim().split("\\s+");
     initials=(p[0].substring(0,1)+(p.length>1?p[1].substring(0,1):""))
       .toUpperCase(Locale.ITALIAN);
     int[][] pal={{Color.rgb(0xE1,0x70,0x76),Color.rgb(0xD9,0x5E,0x67)},
       {Color.rgb(0xFA,0xA7,0x74),Color.rgb(0xF0,0x8A,0x5C)},
       {Color.rgb(0xA6,0x95,0xE7),Color.rgb(0x8A,0x7D,0xE0)},
       {Color.rgb(0x7B,0xC8,0x62),Color.rgb(0x5C,0xB5,0x4A)},
       {Color.rgb(0x6E,0xC9,0xCB),Color.rgb(0x4A,0xB3,0xB5)},
       {Color.rgb(0x65,0xAD,0xE1),Color.rgb(0x4A,0x95,0xD9)},
       {Color.rgb(0xEE,0x7A,0xAE),Color.rgb(0xE0,0x5E,0x97)}};
     int[] c=pal[Math.abs(name.hashCode())%pal.length];c1=c[0];c2=c[1];
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setShader(new LinearGradient(0,0,w,h,c1,c2,Shader.TileMode.CLAMP));
     c.drawOval(1,1,w-1,h-1,p);p.setShader(null);
     p.setColor(Color.WHITE);p.setTypeface(Typeface.DEFAULT_BOLD);
     p.setTextSize(h*.38f);p.setTextAlign(Paint.Align.CENTER);
     c.drawText(initials,w/2f,h/2f-(p.descent()+p.ascent())/2,p);
   }
 }
 Avatar avatar(String name,int sizeDp){
   Avatar a=new Avatar(name);
   a.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp),dp(sizeDp)));
   return a;
 }
 EditText field(String hint,int type){
   EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);
   e.setSingleLine(true);e.setBackgroundColor(Color.TRANSPARENT);
   e.setTextColor(TEXT);e.setHintTextColor(SUB);e.setTextSize(16);
   e.setPadding(dp(16),dp(11),dp(16),dp(11));return e;
 }
 GlassPanel fieldBox(EditText e){
   GlassPanel g=new GlassPanel(24,SEARCH);
   g.setOrientation(LinearLayout.VERTICAL);g.addView(e);return g;
 }
 LinearLayout.LayoutParams lp(int top){
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
   p.topMargin=dp(top);return p;
 }
 protected void onCreate(Bundle b){
   super.onCreate(b);
   getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
   rootView=new FrameLayout(this);rootView.setBackgroundColor(BG);
   rootView.addView(new AuroraView(),new FrameLayout.LayoutParams(-1,-1));
   screenBox=new LinearLayout(this);screenBox.setOrientation(LinearLayout.VERTICAL);
   rootView.addView(screenBox,new FrameLayout.LayoutParams(-1,-1));
   setContentView(rootView);
   phone=field("Numero di telefono",InputType.TYPE_CLASS_PHONE);
   phone.setText("+39");
   code=field("Codice ricevuto via Telegram",InputType.TYPE_CLASS_TEXT);
   password=field("Password 2FA (se richiesta)",
     InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
   msg=field("Messaggio",InputType.TYPE_CLASS_TEXT);
   search=field("🔍   Cerca chat",InputType.TYPE_CLASS_TEXT);
   search.addTextChangedListener(new TextWatcher(){
     public void beforeTextChanged(CharSequence s,int a,int b,int c){}
     public void onTextChanged(CharSequence s,int a,int b,int c){renderChats();}
     public void afterTextChanged(Editable s){}});
   showLogin();
   engine.start(AppCredentials.API_ID,AppCredentials.API_HASH,this);
 }
 void showLogin(){
   screen="login";screenBox.removeAllViews();
   ScrollView scroll=new ScrollView(this);
   LinearLayout col=new LinearLayout(this);
   col.setOrientation(LinearLayout.VERTICAL);
   col.setPadding(dp(20),dp(36),dp(20),dp(28));col.setGravity(Gravity.CENTER_HORIZONTAL);
   GlassPanel card=new GlassPanel(32,PANEL);card.setOrientation(LinearLayout.VERTICAL);
   card.setPadding(dp(26),dp(28),dp(26),dp(24));card.setGravity(Gravity.CENTER_HORIZONTAL);
   col.addView(card,new LinearLayout.LayoutParams(-1,-2));
   Avatar av=avatar("Link Loop",92);card.addView(av);
   TextView title=tv("LinkLoopChat",28,TEXT,true);
   title.setGravity(Gravity.CENTER);card.addView(title,lp(16));
   TextView sub=tv("Accedi con il tuo numero Telegram",15,SUB,false);
   sub.setGravity(Gravity.CENTER);card.addView(sub,lp(4));
   status=tv("",13.5f,SUB,false);status.setGravity(Gravity.CENTER);
   card.addView(status,lp(16));
   card.addView(fieldBox(phone),lp(10));
   GlassButton send=new GlassButton("Invia codice",true);
   send.setOnClickListener(v->engine.sendPhone(phone.getText().toString()));
   card.addView(send,lp(12));
   card.addView(fieldBox(code),lp(18));
   card.addView(fieldBox(password),lp(10));
   GlassButton login=new GlassButton("Accedi",true);
   login.setOnClickListener(v->{
     if(password.getText().length()>0)
       engine.sendPassword(password.getText().toString());
     else engine.sendCode(code.getText().toString());
   });
   card.addView(login,lp(12));
   GlassButton preview=new GlassButton("Guarda l'anteprima",false);
   preview.setOnClickListener(v->engine.sendCode(""));
   card.addView(preview,lp(10));
   TextView note=tv("Client non ufficiale Nexiquar. Le credenziali dell'app "
     +"sono integrate: ti servono solo numero e codice.",12,SUB,false);
   note.setGravity(Gravity.CENTER);card.addView(note,lp(18));
   scroll.addView(col);screenBox.addView(scroll,new LinearLayout.LayoutParams(-1,-1));
 }
 /** Barra inferiore Liquid Glass flottante, come il nuovo Telegram. */
 View bottomBar(String active){
   GlassPanel bar=new GlassPanel(36,BAR);
   bar.setOrientation(LinearLayout.HORIZONTAL);
   bar.setPadding(dp(8),dp(6),dp(8),dp(6));
   String[][] tabs={{"💬","Chat"},{"👤","Contatti"},
     {"⚙️","Impostazioni"},{"🙂","Profilo"}};
   for(String[] t:tabs){
     LinearLayout item=new LinearLayout(this);
     item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER);
     item.setPadding(dp(4),dp(4),dp(4),dp(4));
     boolean sel=t[1].equals(active);
     TextView icon=tv(t[0].equals("Chat")?"💬 6":t[0],21,sel?BLUE:SUB,false);icon.setGravity(Gravity.CENTER);
     TextView label=tv(t[1],12.5f,sel?BLUE:SUB,true);label.setGravity(Gravity.CENTER);
     item.addView(icon);item.addView(label);
     item.setOnClickListener(v->{
       if(t[1].equals("Chat"))showChatList();
       else showSimple(t[1]);
     });
     bar.addView(item,new LinearLayout.LayoutParams(0,-2,1f));
   }
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
   p.setMargins(dp(14),dp(6),dp(14),dp(12));
   bar.setLayoutParams(p);
   return bar;
 }
 void showChatList(){
   screen="list";screenBox.removeAllViews();
   LinearLayout head=new LinearLayout(this);
   head.setOrientation(LinearLayout.HORIZONTAL);head.setGravity(Gravity.CENTER_VERTICAL);
   head.setPadding(dp(18),dp(14),dp(10),dp(6));
   TextView title=tv("LinkLoopChat",27,TEXT,true);
   head.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
   TextView dots=tv("⋮",26,TEXT,true);dots.setPadding(dp(12),0,dp(12),0);
   dots.setOnClickListener(v->settingsDialog());
   head.addView(dots);screenBox.addView(head);
   LinearLayout searchWrap=new LinearLayout(this);
   searchWrap.setPadding(dp(14),dp(4),dp(14),dp(8));
   searchWrap.addView(fieldBox(search),new LinearLayout.LayoutParams(-1,-2));
   screenBox.addView(searchWrap);
   FrameLayout body=new FrameLayout(this);
   ScrollView scroll=new ScrollView(this);
   chatRows=new LinearLayout(this);chatRows.setOrientation(LinearLayout.VERTICAL);
   chatRows.setPadding(0,0,0,dp(84));
   scroll.addView(chatRows);body.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
   GlassButton fab=new GlassButton("＋",true);
   fab.setTextSize(28);fab.setPadding(0,0,0,dp(2));
   FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(58),dp(58));
   fp.gravity=Gravity.BOTTOM|Gravity.END;fp.setMargins(0,0,dp(16),dp(92));
   fab.setLayoutParams(fp);
   fab.setOnClickListener(v->toast("Nuovo messaggio (anteprima)"));
   body.addView(fab);
   screenBox.addView(body,new LinearLayout.LayoutParams(-1,0,1f));
   screenBox.addView(bottomBar("Chat"));
   renderChats();
 }
 void renderChats(){
   if(chatRows==null)return;chatRows.removeAllViews();
   String q=search.getText().toString().trim().toLowerCase();
   for(String[] c:chatData){
     if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
     GlassPanel row=new GlassPanel(26,PANEL);
     row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
     row.setPadding(dp(14),dp(11),dp(14),dp(11));
     row.addView(avatar(c[0].equals("archived")?"Chat archiviate":c[1],58));
     LinearLayout t=new LinearLayout(this);
     t.setOrientation(LinearLayout.VERTICAL);t.setPadding(dp(12),0,0,0);
     LinearLayout top=new LinearLayout(this);
     top.setOrientation(LinearLayout.HORIZONTAL);
     TextView name=tv(c[1],17f,TEXT,true);name.setSingleLine(true);
     name.setEllipsize(TextUtils.TruncateAt.END);
     top.addView(name,new LinearLayout.LayoutParams(0,-2,1f));
     if(c.length>3&&!c[3].isEmpty())top.addView(tv(c[3],12,SUB,false));
     t.addView(top);
     LinearLayout bot=new LinearLayout(this);
     bot.setOrientation(LinearLayout.HORIZONTAL);bot.setGravity(Gravity.CENTER_VERTICAL);
     TextView prev=tv(c[2],14.5f,SUB,false);prev.setSingleLine(true);
     prev.setEllipsize(TextUtils.TruncateAt.END);
     bot.addView(prev,new LinearLayout.LayoutParams(0,-2,1f));
     if(c.length>4&&!c[4].isEmpty()){
       TextView badge=tv(c[4],11.5f,Color.WHITE,true);
       badge.setGravity(Gravity.CENTER);
       badge.setPadding(dp(7),dp(1),dp(7),dp(1));
       android.graphics.drawable.GradientDrawable d=
         new android.graphics.drawable.GradientDrawable();
       d.setColor(UNREAD);d.setCornerRadius(dp(11));badge.setBackground(d);
       bot.addView(badge);
     }
     t.addView(bot);
     row.addView(t,new LinearLayout.LayoutParams(0,-2,1f));
     row.setOnClickListener(v->{
       current=c[0];showConversation(c[1],c[2]);engine.openChat(c[0]);
     });
     LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
     rp.setMargins(dp(12),dp(5),dp(12),dp(5));chatRows.addView(row,rp);
   }
 }
 void showConversation(String title,String sub){
   screen="chat";screenBox.removeAllViews();
   GlassPanel header=new GlassPanel(28,BAR);
   header.setOrientation(LinearLayout.HORIZONTAL);
   header.setGravity(Gravity.CENTER_VERTICAL);
   header.setPadding(dp(6),dp(8),dp(8),dp(8));
   LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2);
   hp.setMargins(dp(10),dp(10),dp(10),dp(4));header.setLayoutParams(hp);
   TextView back=tv("←",24,TEXT,false);back.setPadding(dp(10),0,dp(10),0);
   back.setOnClickListener(v->showChatList());header.addView(back);
   header.addView(avatar(title,44));
   LinearLayout t=new LinearLayout(this);
   t.setOrientation(LinearLayout.VERTICAL);t.setPadding(dp(10),0,0,0);
   chatTitle=tv(title,16.5f,TEXT,true);chatSub=tv(sub,12.5f,SUB,false);
   chatSub.setSingleLine(true);chatSub.setEllipsize(TextUtils.TruncateAt.END);
   t.addView(chatTitle);t.addView(chatSub);
   header.addView(t,new LinearLayout.LayoutParams(0,-2,1f));
   TextView dots=tv("⋮",24,TEXT,true);dots.setPadding(dp(10),0,dp(10),0);
   dots.setOnClickListener(v->profileDialog());header.addView(dots);
   screenBox.addView(header);
   pinnedView=tv("📌 Nessun messaggio fissato",12.5f,SUB,false);
   pinnedView.setPadding(dp(16),dp(6),dp(16),dp(6));
   pinnedView.setBackgroundColor(Color.TRANSPARENT);screenBox.addView(pinnedView);
   bubbleScroll=new ScrollView(this);
   bubbleBox=new LinearLayout(this);bubbleBox.setOrientation(LinearLayout.VERTICAL);
   bubbleBox.setPadding(dp(10),dp(8),dp(10),dp(8));
   bubbleScroll.addView(bubbleBox);
   screenBox.addView(bubbleScroll,new LinearLayout.LayoutParams(-1,0,1f));
   GlassPanel composer=new GlassPanel(28,BAR);
   composer.setOrientation(LinearLayout.HORIZONTAL);
   composer.setGravity(Gravity.CENTER_VERTICAL);
   composer.setPadding(dp(6),dp(5),dp(6),dp(5));
   TextView emoji=tv("😀",22,SUB,false);emoji.setPadding(dp(8),0,dp(4),0);
   emoji.setOnClickListener(v->emojiDialog());composer.addView(emoji);
   composer.addView(fieldBox(msg),new LinearLayout.LayoutParams(0,-2,1f));
   TextView attach=tv("📎",21,SUB,false);attach.setPadding(dp(8),0,dp(4),0);
   attach.setOnClickListener(v->attachDialog());composer.addView(attach);
   GlassButton mic=new GlassButton("🎤",false);
   mic.setPadding(dp(12),dp(6),dp(12),dp(6));
   mic.setOnClickListener(v->voice(mic));composer.addView(mic);
   GlassButton send=new GlassButton("➤",true);
   send.setPadding(dp(14),dp(6),dp(14),dp(6));
   send.setOnClickListener(v->{
     String text=msg.getText().toString().trim();if(text.isEmpty())return;
     addBubble(replyTo==null?text:"↩ "+replyTo+"\n"+text,true);
     replyTo=null;msg.setText("");engine.sendMessage(current,text);
   });
   composer.addView(send);
   LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);
   cp.setMargins(dp(10),dp(6),dp(10),dp(10));composer.setLayoutParams(cp);
   screenBox.addView(composer);
 }
 void addBubble(String text,boolean mine){
   if(bubbleBox==null)return;
   LinearLayout line=new LinearLayout(this);
   line.setGravity(mine?Gravity.END:Gravity.START);
   GlassPanel b=new GlassPanel(18,mine?BUBBLE_OUT:BUBBLE_IN);
   b.setOrientation(LinearLayout.VERTICAL);
   b.setPadding(dp(12),dp(8),dp(12),dp(7));
   b.addView(tv(text,15.5f,TEXT,false));
   TextView meta=tv(mine?"✓✓ anteprima":"anteprima",10.5f,
     mine?Color.rgb(0xB8,0xD4,0xEC):SUB,false);
   meta.setGravity(Gravity.END);b.addView(meta);
   b.setOnLongClickListener(v->{bubbleDialog(b,text);return true;});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);
   p.setMargins(dp(4),dp(3),dp(4),dp(3));
   p.width=(int)(getResources().getDisplayMetrics().widthPixels*0.78f);
   line.addView(b,p);bubbleBox.addView(line);
   bubbleScroll.post(()->bubbleScroll.fullScroll(View.FOCUS_DOWN));
 }
 void bubbleDialog(View b,String text){
   String[] items={"👍 ❤️ 😂 🔥 👏 😮","Rispondi","Modifica","Fissa in alto","Copia","Elimina"};
   new AlertDialog.Builder(this).setItems(items,(d,i)->{
     if(i==0)addBubble("👍 reazione al messaggio",true);
     else if(i==1){replyTo=text;msg.requestFocus();toast("Rispondi a: "+text);}
     else if(i==2)addBubble(text+"  (modificato)",true);
     else if(i==3)pinnedView.setText("📌 "+text);
     else if(i==4){
       android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
       cm.setPrimaryClip(ClipData.newPlainText("LinkLoopChat",text));
       toast("Copiato");
     } else bubbleBox.removeView((View)b.getParent());
   }).show();
 }
 void attachDialog(){
   String[] items={"☁️ Nexiquar Drive","🖼 Foto","🎬 Video","📄 Documento",
     "🎵 Audio","📍 Posizione","📊 Sondaggio","👤 Contatto"};
   new AlertDialog.Builder(this).setTitle("Allega").setItems(items,(d,i)->{
     switch(i){
       case 0: driveDialog();break;
       case 1: pick("🖼 Foto","image/*");break;
       case 2: pick("🎬 Video","video/*");break;
       case 3: pick("📄 Documento","*/*");break;
       case 4: pick("🎵 Audio","audio/*");break;
       case 5: addBubble("📍 Posizione condivisa\nApri in mappa (anteprima)",true);break;
       case 6: pollDialog();break;
       default: addBubble("👤 Contatto condiviso (anteprima)",true);
     }
   }).show();
 }
 void driveDialog(){
   new AlertDialog.Builder(this).setTitle("Nexiquar Drive")
     .setMessage("Allega un file da Nexiquar Drive.")
     .setPositiveButton("Scegli file",(d,i)->pick("☁️ Nexiquar Drive","*/*"))
     .setNeutralButton("Apri Drive",(d,i)->startActivity(new Intent(
       Intent.ACTION_VIEW,Uri.parse("https://nexicloud.netlify.app/drive"))))
     .setNegativeButton("Annulla",null).show();
 }
 void pick(String label,String type){
   pendingAttach=label;
   Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
   intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType(type);
   try{startActivityForResult(intent,42);}
   catch(Exception e){toast("Nessuna app per scegliere il file");}
 }
 protected void onActivityResult(int req,int res,Intent data){
   super.onActivityResult(req,res,data);
   if(req==42&&res==RESULT_OK&&data!=null&&data.getData()!=null)
     addBubble(pendingAttach+": "+data.getData().getLastPathSegment()
       +"\npronto per l'invio",true);
 }
 void pollDialog(){
   EditText q=new EditText(this);q.setText("Quale opzione preferisci?");
   new AlertDialog.Builder(this).setTitle("Sondaggio").setView(q)
     .setPositiveButton("Crea",(d,i)->addBubble(
       "📊 Sondaggio: "+q.getText()+"\nSì  ·  No\nTocca un'opzione per votare (anteprima)",true))
     .setNegativeButton("Annulla",null).show();
 }
 void emojiDialog(){
   String[] items={"😀 😂 ❤️ 👍 🔥 🎉","Sticker","GIF"};
   new AlertDialog.Builder(this).setTitle("Emoji, sticker e GIF")
     .setItems(items,(d,i)->{
       if(i==0)msg.setText(msg.getText()+"😀");
       else if(i==1)addBubble("Sticker Nexiquar (anteprima)",true);
       else addBubble("GIF (anteprima)",true);
     }).show();
 }
 void voice(GlassButton mic){
   recording=!recording;mic.setText(recording?"⏹":"🎤");
   if(!recording)addBubble("🎤 Messaggio vocale · 0:07  ▶",true);
 }
 void showSimple(String title){
   screen="simple";screenBox.removeAllViews();
   TextView head=tv(title,24,TEXT,true);
   head.setPadding(dp(18),dp(16),dp(18),dp(8));screenBox.addView(head);
   ScrollView scroll=new ScrollView(this);
   LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
   String[] rows;
   if(title.equals("Contatti"))
     rows=new String[]{"👥 I tuoi contatti Telegram","➕ Nuovo contatto",
       "📞 Chiamate recenti"};
   else if(title.equals("Impostazioni"))
     rows=new String[]{"🔔 Notifiche e suoni","🔒 Privacy e sicurezza",
       "🎨 Aspetto: Liquid Glass Nexiquar Store","🌐 Lingua: Italiano",
       "💾 Archiviazione e dati","👤 Account e accesso"};
   else
     rows=new String[]{"🙂 Il tuo profilo Telegram","📷 Foto profilo",
       "✏️ Username e bio","☁️ Nexiquar Drive collegato"};
   for(String r:rows){
     GlassPanel card=new GlassPanel(24,PANEL);card.setOrientation(LinearLayout.VERTICAL);
     TextView row=tv(r,16,TEXT,false);
     row.setPadding(dp(18),dp(16),dp(18),dp(16));
     card.addView(row);
     card.setOnClickListener(v->{
       if(r.contains("Account"))showLogin();else toast(r+" (anteprima)");
     });
     LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
     rp.setMargins(dp(14),dp(5),dp(14),dp(5));col.addView(card,rp);
   }
   scroll.addView(col);
   screenBox.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
   screenBox.addView(bottomBar(title));
 }
 void profileDialog(){showSimple("Profilo");}
 void settingsDialog(){showSimple("Impostazioni");}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 public void onBackPressed(){
   if(screen.equals("chat")||screen.equals("simple"))showChatList();
   else super.onBackPressed();
 }
 public void onState(TelegramEngine.State s,String m){
   runOnUiThread(()->{
     if(status!=null)status.setText(m);
     if(s==TelegramEngine.State.READY)showChatList();
   });
 }
 public void onChats(List<String[]> c){
   runOnUiThread(()->{chatData=new ArrayList<>(c);renderChats();});
 }
 public void onMessages(String chat,List<String> m){
   runOnUiThread(()->{
     if(!chat.equals(current)||bubbleBox==null)return;
     if(m.size()==1&&bubbleBox.getChildCount()>0)return;
     bubbleBox.removeAllViews();
     for(String x:m)addBubble(x,x.startsWith("Tu: "));
   });
 }
}
