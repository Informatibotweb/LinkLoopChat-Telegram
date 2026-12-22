package app.nexiquar.linkloopchat;
import android.app.*;import android.content.*;import android.graphics.*;import android.os.*;
import android.text.*;import android.view.*;import android.widget.*;import java.util.*;

/** LinkLoopChat Android — client Telegram non ufficiale Nexiquar.
 *  Vero Liquid Glass come il Nexiquar Store: aurora colorata, pannelli che
 *  campionano e sfocano davvero il backdrop, rifrazione, speculare, rim light,
 *  bordi stondati e tocco elastico. Motore TDLib predisposto via TelegramEngine;
 *  nessuna credenziale inclusa. */
public class MainActivity extends Activity implements TelegramEngine.Listener{
 static final int TEXT=Color.rgb(0x1B,0x1B,0x2B),SUB=Color.rgb(0x4A,0x4A,0x63),
   BLUE=Color.rgb(0x00,0x71,0xE3);
 TextView status,chatTitle,chatSub;
 EditText apiId,apiHash,phone,code,password,msg,search;
 TelegramEngine engine=new PendingTdlibEngine();SharedPreferences prefs;
 FrameLayout rootView;AuroraView auroraView;Bitmap blurredAurora;
 LinearLayout screenBox,chatRows,bubbleBox;ScrollView bubbleScroll;
 List<String[]> chatData=new ArrayList<>();String current="saved",screen="login";
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 TextView tv(String s,float size,int color,boolean bold){
   TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
   if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;
 }

 // ================= VERO LIQUID GLASS (come Nexiquar Store) =================
 static void drawAurora(Canvas c,int w,int h){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setShader(new LinearGradient(0,0,w,h,
     new int[]{Color.rgb(0xE6,0xDE,0xFF),Color.rgb(0xD8,0xF4,0xFF),Color.rgb(0xFF,0xE3,0xF1),Color.rgb(0xE2,0xFF,0xEA)},
     new float[]{0f,.38f,.72f,1f},Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);
   Object[][] blobs={{.08f,.05f,.62f,Color.rgb(0x7C,0x4D,0xFF)},{.95f,.10f,.55f,Color.rgb(0x00,0xC2,0xFF)},
     {.88f,.48f,.58f,Color.rgb(0xFF,0x4D,0xB8)},{.05f,.62f,.55f,Color.rgb(0x00,0xE0,0xA4)},
     {.45f,.95f,.65f,Color.rgb(0xFF,0x9E,0x2C)},{.55f,.30f,.42f,Color.rgb(0x4D,0x7C,0xFF)}};
   for(Object[] b:blobs){
     float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);int col=(int)b[3];
     p.setShader(new RadialGradient(cx,cy,r,
       new int[]{Color.argb(215,Color.red(col),Color.green(col),Color.blue(col)),
                 Color.argb(110,Color.red(col),Color.green(col),Color.blue(col)),Color.TRANSPARENT},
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
         int c=px[yy*w+xx];a+=Color.alpha(c);r+=Color.red(c);g+=Color.green(c);b+=Color.blue(c);n++;
       }
       out[y*w+x]=Color.argb((int)(a/n),(int)(r/n),(int)(g/n),(int)(b/n));
     }
     px=out;
   }
   Bitmap o=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);o.setPixels(px,0,w,0,0,w,h);return o;
 }
 void makeBlurredAurora(int w,int h){
   if(w<=0||h<=0)return;int s=4;
   Bitmap small=Bitmap.createBitmap(Math.max(1,w/s),Math.max(1,h/s),Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(small);c.scale(1f/s,1f/s);drawAurora(c,w,h);
   blurredAurora=boxBlur(small,5);
 }
 class GlassPanel extends LinearLayout{
   float radiusDp;int mode;boolean selected=false; // 0 chiaro 1 vivido 2 solo-selezionato 3 bolla propria
   final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   GlassPanel(float radiusDp,int mode){
     super(MainActivity.this);this.radiusDp=radiusDp;this.mode=mode;
     setWillNotDraw(false);setBackgroundColor(Color.TRANSPARENT);setClipToOutline(true);
     setOutlineProvider(new ViewOutlineProvider(){
       public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(radiusDp));}});
     setElevation(dp(7));
     if(Build.VERSION.SDK_INT>=28){
       setOutlineAmbientShadowColor(Color.argb(90,90,60,200));
       setOutlineSpotShadowColor(Color.argb(110,40,90,220));
     }
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
     if(mode==2&&!selected){super.onDraw(c);return;}
     float rad=Math.min(dp(radiusDp),Math.min(w,h)/2f);
     Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),rad,rad,Path.Direction.CW);
     c.save();c.clipPath(clip);
     if((mode==0||mode==2)&&blurredAurora!=null&&rootView!=null){
       int[] loc=new int[2],rloc=new int[2];
       getLocationOnScreen(loc);rootView.getLocationOnScreen(rloc);
       float x=(loc[0]-rloc[0])/4f,y=(loc[1]-rloc[1])/4f,sw=w/4f,sh=h/4f,zoom=.055f;
       Rect src=new Rect(Math.max(0,(int)(x+sw*zoom)),Math.max(0,(int)(y+sh*zoom)),
         Math.min(blurredAurora.getWidth(),(int)(x+sw*(1-zoom))),
         Math.min(blurredAurora.getHeight(),(int)(y+sh*(1-zoom))));
       paint.setShader(null);paint.setAlpha(255);
       c.drawBitmap(blurredAurora,src,new RectF(0,0,w,h),paint);
     }
     int top,bottom;
     if(mode==1){top=Color.argb(215,0x6A,0x3D,0xE8);bottom=Color.argb(215,0x00,0x7E,0xC7);}
     else if(mode==3){top=Color.argb(240,0x2E,0x9B,0xFF);bottom=Color.argb(240,0x00,0x5F,0xD6);}
     else if(mode==2){top=Color.argb(150,0xBF,0xE2,0xFF);bottom=Color.argb(120,0x8F,0xC8,0xFF);}
     else{top=Color.argb(128,255,255,255);bottom=Color.argb(88,240,248,255);}
     paint.setStyle(Paint.Style.FILL);
     paint.setShader(new LinearGradient(0,0,0,h,top,bottom,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,0,h*.62f,
       Color.argb(mode==0||mode==2?122:86,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,w,h,
       new int[]{Color.argb(46,255,255,255),Color.TRANSPARENT,Color.argb(30,180,220,255)},
       new float[]{0f,.5f,1f},Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);paint.setShader(null);c.restore();
     float rimW=Math.max(1.2f,dp(1.1f));
     paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(rimW);
     paint.setShader(new LinearGradient(0,0,w,h,
       new int[]{Color.argb(235,190,240,255),Color.argb(200,255,255,255),Color.argb(170,205,180,255)},
       new float[]{0f,.5f,1f},Shader.TileMode.CLAMP));
     c.drawRoundRect(new RectF(rimW/2,rimW/2,w-rimW/2,h-rimW/2),rad,rad,paint);
     paint.setShader(null);paint.setStyle(Paint.Style.FILL);
     super.onDraw(c);
   }
 }
 class GlassButton extends Button{
   final boolean solid;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
   GlassButton(String text,boolean solid){
     super(MainActivity.this);this.solid=solid;
     setText(text);setAllCaps(false);setTextSize(15);setTypeface(Typeface.DEFAULT_BOLD);
     setTextColor(solid?Color.WHITE:BLUE);setBackgroundColor(Color.TRANSPARENT);
     setStateListAnimator(null);setPadding(dp(22),dp(8),dp(22),dp(8));
     setMinHeight(dp(46));setMinimumHeight(dp(46));setElevation(dp(4));
     setOutlineProvider(new ViewOutlineProvider(){
       public void getOutline(View v,Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),v.getHeight()/2f);}});
     if(Build.VERSION.SDK_INT>=28)setOutlineSpotShadowColor(Color.argb(120,0,90,220));
     pressElastic(this);
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();float rad=h/2f;
     Path clip=new Path();clip.addRoundRect(new RectF(0,0,w,h),rad,rad,Path.Direction.CW);
     c.save();c.clipPath(clip);
     if(!solid&&blurredAurora!=null&&rootView!=null){
       int[] loc=new int[2],rloc=new int[2];
       getLocationOnScreen(loc);rootView.getLocationOnScreen(rloc);
       float x=(loc[0]-rloc[0])/4f,y=(loc[1]-rloc[1])/4f,sw=w/4f,sh=h/4f;
       paint.setShader(null);
       c.drawBitmap(blurredAurora,new Rect(Math.max(0,(int)(x+sw*.06f)),Math.max(0,(int)(y+sh*.06f)),
           Math.min(blurredAurora.getWidth(),(int)(x+sw*.94f)),
           Math.min(blurredAurora.getHeight(),(int)(y+sh*.94f))),new RectF(0,0,w,h),paint);
     }
     int top=solid?Color.argb(242,0x2E,0x9B,0xFF):Color.argb(158,255,255,255);
     int bottom=solid?Color.argb(242,0x00,0x5F,0xD6):Color.argb(112,235,246,255);
     paint.setStyle(Paint.Style.FILL);
     paint.setShader(new LinearGradient(0,0,0,h,top,bottom,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);
     paint.setShader(new LinearGradient(0,0,0,h*.65f,
       Color.argb(solid?92:132,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
     c.drawRect(0,0,w,h,paint);paint.setShader(null);c.restore();
     float rimW=Math.max(1.1f,dp(1f));
     paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(rimW);
     paint.setShader(new LinearGradient(0,0,w,h,
       new int[]{Color.argb(230,200,242,255),Color.argb(195,255,255,255),Color.argb(170,205,180,255)},
       new float[]{0f,.5f,1f},Shader.TileMode.CLAMP));
     c.drawRoundRect(new RectF(rimW/2,rimW/2,w-rimW/2,h-rimW/2),rad,rad,paint);
     paint.setShader(null);paint.setStyle(Paint.Style.FILL);
     super.onDraw(c);
   }
 }
 void pressElastic(View v){
   v.setOnTouchListener((view,ev)->{
     if(ev.getAction()==MotionEvent.ACTION_DOWN)
       view.animate().scaleX(.93f).scaleY(.93f).setDuration(90).start();
     else if(ev.getAction()==MotionEvent.ACTION_UP||ev.getAction()==MotionEvent.ACTION_CANCEL)
       view.animate().scaleX(1f).scaleY(1f).setDuration(320)
         .setInterpolator(new android.view.animation.OvershootInterpolator(2.2f)).start();
     return false;
   });
 }
 class Avatar extends View{
   final String initials;final int c1,c2;
   Avatar(String name){
     super(MainActivity.this);
     String[] p=name.trim().split("\\s+");
     initials=(p[0].substring(0,1)+(p.length>1?p[1].substring(0,1):"")).toUpperCase(Locale.ITALIAN);
     int[][] pal={{Color.rgb(0x7C,0x4D,0xFF),Color.rgb(0x00,0xC2,0xFF)},
       {Color.rgb(0xFF,0x4D,0xB8),Color.rgb(0xFF,0x9E,0x2C)},
       {Color.rgb(0x00,0xE0,0xA4),Color.rgb(0x00,0x89,0xC7)},
       {Color.rgb(0x4D,0x7C,0xFF),Color.rgb(0xC2,0x18,0x5B)}};
     int[] c=pal[Math.abs(name.hashCode())%pal.length];c1=c[0];c2=c[1];
     setElevation(dp(3));
   }
   protected void onDraw(Canvas c){
     int w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setShader(new LinearGradient(0,0,w,h,c1,c2,Shader.TileMode.CLAMP));
     c.drawOval(1,1,w-1,h-1,p);
     p.setShader(new LinearGradient(0,0,0,h/2f,Color.argb(120,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP));
     c.drawOval(1,1,w-1,h-1,p);p.setShader(null);
     p.setColor(Color.WHITE);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(h*.38f);
     p.setTextAlign(Paint.Align.CENTER);
     c.drawText(initials,w/2f,h/2f-(p.descent()+p.ascent())/2,p);
   }
 }
 Avatar avatar(String name,int sizeDp){
   Avatar a=new Avatar(name);
   a.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp),dp(sizeDp)));return a;
 }
 EditText field(String hint,int type){
   EditText e=new EditText(this);e.setHint(hint);e.setInputType(type);e.setSingleLine(true);
   e.setBackgroundColor(Color.TRANSPARENT);e.setTextColor(TEXT);e.setHintTextColor(SUB);
   e.setTextSize(16);e.setPadding(dp(16),dp(11),dp(16),dp(11));return e;
 }
 GlassPanel fieldBox(EditText e){
   GlassPanel g=new GlassPanel(20,0);g.setOrientation(LinearLayout.VERTICAL);g.addView(e);return g;
 }
 LinearLayout.LayoutParams lp(int top){
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);return p;
 }

 // ================= UI =================
 protected void onCreate(Bundle b){
   super.onCreate(b);prefs=getSharedPreferences("telegram",MODE_PRIVATE);
   rootView=new FrameLayout(this);
   auroraView=new AuroraView();rootView.addView(auroraView,new FrameLayout.LayoutParams(-1,-1));
   screenBox=new LinearLayout(this);screenBox.setOrientation(LinearLayout.VERTICAL);
   rootView.addView(screenBox,new FrameLayout.LayoutParams(-1,-1));
   setContentView(rootView);
   apiId=field("api_id",InputType.TYPE_CLASS_NUMBER);
   apiHash=field("api_hash",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
   apiId.setText(prefs.getString("api_id",""));apiHash.setText(prefs.getString("api_hash",""));
   phone=field("Numero Telegram +39…",InputType.TYPE_CLASS_PHONE);
   code=field("Codice Telegram",InputType.TYPE_CLASS_TEXT);
   password=field("Password 2FA (se richiesta)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
   showLogin();start();
 }
 void showLogin(){
   screen="login";screenBox.removeAllViews();
   ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Color.TRANSPARENT);
   scroll.setVerticalScrollBarEnabled(false);
   LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(LinearLayout.VERTICAL);
   wrap.setPadding(dp(18),dp(36),dp(18),dp(24));scroll.addView(wrap);
   GlassPanel card=new GlassPanel(30,0);card.setOrientation(LinearLayout.VERTICAL);
   card.setPadding(dp(24),dp(26),dp(24),dp(22));
   LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);
   head.setGravity(Gravity.CENTER_HORIZONTAL);
   head.addView(avatar("Link Loop",78));
   TextView title=tv("LinkLoopChat",30,TEXT,true);title.setGravity(Gravity.CENTER);
   head.addView(title,lp(10));
   TextView sub=tv("Client Telegram non ufficiale Nexiquar",14,SUB,false);sub.setGravity(Gravity.CENTER);
   head.addView(sub);card.addView(head);
   status=tv("",13.5f,SUB,false);status.setGravity(Gravity.CENTER);card.addView(status,lp(14));
   addStep(card,"1 · Credenziali API (solo sul telefono)",apiId,apiHash,"Salva credenziali",v->{
     prefs.edit().putString("api_id",apiId.getText().toString().trim())
       .putString("api_hash",apiHash.getText().toString().trim()).apply();start();
   });
   addStep(card,"2 · Numero Telegram",phone,null,"Invia codice",
     v->engine.sendPhone(phone.getText().toString()));
   addStep(card,"3 · Codice ricevuto via Telegram",code,password,"Conferma e apri le chat",v->{
     if(!password.getText().toString().isEmpty())engine.sendPassword(password.getText().toString());
     else engine.sendCode(code.getText().toString());
   });
   GlassButton preview=new GlassButton("Guarda l'anteprima dell'interfaccia",false);
   preview.setOnClickListener(v->engine.sendCode(""));
   card.addView(preview,lp(4));
   wrap.addView(card);screenBox.addView(scroll);
 }
 void addStep(LinearLayout card,String label,EditText a,EditText b,String btn,View.OnClickListener act){
   card.addView(tv(label,13.5f,TEXT,true),lp(16));
   card.addView(fieldBox(a),lp(7));
   if(b!=null)card.addView(fieldBox(b),lp(8));
   GlassButton gb=new GlassButton(btn,true);gb.setOnClickListener(act);
   card.addView(gb,lp(10));
 }
 void showChats(){
   screen="chats";screenBox.removeAllViews();
   LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(LinearLayout.VERTICAL);
   wrap.setPadding(dp(16),dp(34),dp(16),dp(16));
   LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
   head.addView(avatar("Link Loop",52));
   LinearLayout ht=new LinearLayout(this);ht.setOrientation(LinearLayout.VERTICAL);
   ht.setPadding(dp(12),0,0,0);
   ht.addView(tv("LinkLoopChat",24,TEXT,true));
   ht.addView(tv("Client Telegram Nexiquar",13,SUB,false));
   head.addView(ht);wrap.addView(head);
   search=field("Cerca chat…",InputType.TYPE_CLASS_TEXT);
   wrap.addView(fieldBox(search),lp(14));
   ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Color.TRANSPARENT);
   scroll.setVerticalScrollBarEnabled(false);
   chatRows=new LinearLayout(this);chatRows.setOrientation(LinearLayout.VERTICAL);
   chatRows.setPadding(0,dp(12),0,dp(8));scroll.addView(chatRows);
   wrap.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   GlassButton account=new GlassButton("Account e accesso",false);
   account.setOnClickListener(v->showLogin());wrap.addView(account);
   screenBox.addView(wrap);renderChats();
 }
 void renderChats(){
   if(chatRows==null)return;chatRows.removeAllViews();
   for(String[] c:chatData){
     GlassPanel row=new GlassPanel(24,0);row.setOrientation(LinearLayout.HORIZONTAL);
     row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(11),dp(12),dp(11));
     row.addView(avatar(c[1],54));
     LinearLayout t=new LinearLayout(this);t.setOrientation(LinearLayout.VERTICAL);
     t.setPadding(dp(12),0,0,0);
     t.addView(tv(c[1],16.5f,TEXT,true));
     TextView prev=tv(c[2],13.5f,SUB,false);prev.setMaxLines(1);
     prev.setEllipsize(TextUtils.TruncateAt.END);t.addView(prev);
     row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
     row.setOnClickListener(v->{current=c[0];showConversation(c);engine.openChat(c[0]);});
     pressElastic(row);chatRows.addView(row,lp(8));
   }
 }
 void showConversation(String[] c){
   screen="chat";screenBox.removeAllViews();
   LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(LinearLayout.VERTICAL);
   wrap.setPadding(dp(14),dp(30),dp(14),dp(14));
   GlassPanel head=new GlassPanel(26,0);head.setOrientation(LinearLayout.HORIZONTAL);
   head.setGravity(Gravity.CENTER_VERTICAL);head.setPadding(dp(10),dp(9),dp(14),dp(9));
   GlassButton back=new GlassButton("‹",false);back.setTextSize(22);
   back.setPadding(dp(16),dp(2),dp(16),dp(2));
   back.setOnClickListener(v->showChats());head.addView(back);
   LinearLayout avWrap=new LinearLayout(this);avWrap.setPadding(dp(8),0,0,0);
   avWrap.addView(avatar(c[1],48));head.addView(avWrap);
   LinearLayout ht=new LinearLayout(this);ht.setOrientation(LinearLayout.VERTICAL);
   ht.setPadding(dp(11),0,0,0);
   chatTitle=tv(c[1],18,TEXT,true);chatSub=tv(c[2],12.5f,SUB,false);
   ht.addView(chatTitle);ht.addView(chatSub);head.addView(ht);
   wrap.addView(head);
   bubbleScroll=new ScrollView(this);bubbleScroll.setBackgroundColor(Color.TRANSPARENT);
   bubbleScroll.setVerticalScrollBarEnabled(false);
   bubbleBox=new LinearLayout(this);bubbleBox.setOrientation(LinearLayout.VERTICAL);
   bubbleBox.setPadding(dp(2),dp(12),dp(2),dp(8));bubbleScroll.addView(bubbleBox);
   wrap.addView(bubbleScroll,new LinearLayout.LayoutParams(-1,0,1));
   LinearLayout composer=new LinearLayout(this);composer.setGravity(Gravity.CENTER_VERTICAL);
   msg=field("Scrivi un messaggio…",InputType.TYPE_CLASS_TEXT);
   GlassPanel msgBox=fieldBox(msg);
   composer.addView(msgBox,new LinearLayout.LayoutParams(0,-2,1));
   GlassButton send=new GlassButton("Invia",true);
   LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(-2,-2);slp.leftMargin=dp(9);
   send.setLayoutParams(slp);
   send.setOnClickListener(v->{
     String t=msg.getText().toString().trim();if(t.isEmpty())return;
     addBubble(t,true);msg.setText("");engine.sendMessage(current,t);
   });
   composer.addView(send);wrap.addView(composer);
   screenBox.addView(wrap);
 }
 void addBubble(String text,boolean mine){
   LinearLayout line=new LinearLayout(this);
   line.setGravity(mine?Gravity.END:Gravity.START);
   GlassPanel b=new GlassPanel(21,mine?3:0);b.setOrientation(LinearLayout.VERTICAL);
   b.setPadding(dp(15),dp(10),dp(15),dp(8));
   TextView t=tv(text,15.5f,mine?Color.WHITE:TEXT,false);t.setMaxWidth(dp(280));
   b.addView(t);
   b.addView(tv(mine?"Tu · anteprima":"LinkLoopChat · anteprima",10.5f,
     mine?Color.argb(210,255,255,255):SUB,false));
   line.addView(b);bubbleBox.addView(line,lp(7));
   bubbleScroll.post(()->bubbleScroll.fullScroll(View.FOCUS_DOWN));
 }
 void start(){
   int id=0;try{id=Integer.parseInt(apiId.getText().toString().trim());}catch(Exception ignored){}
   engine.start(id,apiHash.getText().toString(),this);
 }
 public void onState(TelegramEngine.State s,String m){
   runOnUiThread(()->{
     if(status!=null)status.setText(m);
     if(s==TelegramEngine.State.READY&&!screen.equals("chat"))showChats();
   });
 }
 public void onChats(List<String[]> c){
   runOnUiThread(()->{chatData=new ArrayList<>(c);if(screen.equals("chats"))renderChats();});
 }
 public void onMessages(String chat,List<String> m){
   runOnUiThread(()->{
     if(!screen.equals("chat")||!chat.equals(current)||bubbleBox==null)return;
     if(m.size()==1&&bubbleBox.getChildCount()>0)return; // eco anteprima: non duplicare
     bubbleBox.removeAllViews();
     for(String x:m)addBubble(x,x.startsWith("Tu: "));
   });
 }
 public void onBackPressed(){
   if(screen.equals("chat"))showChats();else super.onBackPressed();
 }
}
