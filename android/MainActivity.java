package app.nexiquar.linkloopchat;
import android.app.*;import android.content.*;import android.graphics.*;import android.net.Uri;
import android.os.*;import android.text.*;import android.view.*;import android.widget.*;
import java.util.*;

/** LinkLoopChat Android — client Telegram non ufficiale Nexiquar.
 *  Design system in DESIGN.md: layout Telegram ufficiale nuovo (lista piatta,
 *  ricerca a pillola, chip cartelle, FAB, tab bar flottante) + Liquid Glass
 *  Nexiquar Store solo sugli elementi flottanti. Stessi token del desktop.
 *  Accesso solo numero + codice, credenziali integrate da Nexiquar. */
public class MainActivity extends Activity implements TelegramEngine.Listener{
 // Tema chiaro Apple iOS 26: contenuto bianco, vetro trasparente sopra
 static final int BG=Color.rgb(0xE6,0xED,0xF7),PANE=Color.WHITE,
  PANE2=Color.rgb(0xEE,0xF3,0xF8),SELECTED=Color.rgb(0xDC,0xEE,0xFF),
  BUBBLE_IN=Color.WHITE,BUBBLE_OUT=Color.rgb(0xDF,0xF5,0xD2),
  SEARCH=Color.argb(215,255,255,255),TEXT=Color.rgb(0x11,0x13,0x18),
  SUB=Color.rgb(0x6E,0x7B,0x8A),
  ACCENT=Color.rgb(0x0A,0x84,0xFF),VIOLET=Color.rgb(0x7B,0x61,0xFF),
  HAIR=Color.argb(22,0,0,0),GREEN=Color.rgb(0x0A,0xC2,0x5E),
  ICON=Color.rgb(0x1C,0x1C,0x1E);
 TextView status,chatTitle,chatSub,pinnedView;
 EditText phone,code,password,msg,search;
 TelegramEngine engine=AppCredentials.embedded()?new TdlibEngine():new PendingTdlibEngine();
 FrameLayout rootView;LinearLayout screenBox,chatRows,bubbleBox;
 ScrollView bubbleScroll;Avatar headerAvatar;
 List<String[]> chatData=new ArrayList<>();
 String current="saved",screen="login",replyTo=null,pendingAttach="📄 Documento";
 boolean recording=false;
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 // Logo LinkLoopChat fatto con Liquid Composer (drawable/logo)
 Bitmap logoBmp;
 Bitmap logo(){if(logoBmp!=null)return logoBmp;
  int id=getResources().getIdentifier("logo","drawable",getPackageName());
  if(id!=0)logoBmp=BitmapFactory.decodeResource(getResources(),id);
  return logoBmp;}
 View logoView(final int sizeDp){
  View v=new View(this){protected void onDraw(Canvas c){
   int w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setFilterBitmap(true);float r=w*.22f;
   p.setColor(Color.argb(64,0,0,0));
   c.drawRoundRect(new RectF(1,dp(2),w-1,h-1),r,r,p);
   Bitmap im=logo();
   if(im!=null){Path clip=new Path();
    clip.addRoundRect(new RectF(0,0,w,h),r,r,Path.Direction.CW);
    c.save();c.clipPath(clip);
    c.drawBitmap(im,new Rect(0,0,im.getWidth(),im.getHeight()),
     new Rect(0,0,w,h),p);c.restore();}
   else{p.setShader(new LinearGradient(0,0,w,h,new int[]{ACCENT,VIOLET},
     null,Shader.TileMode.CLAMP));
    c.drawRoundRect(new RectF(0,0,w,h),r,r,p);p.setShader(null);}}};
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(sizeDp),dp(sizeDp));
  lp.gravity=Gravity.CENTER_HORIZONTAL;v.setLayoutParams(lp);return v;}
 // ---- Sfondo sobrio + vetro vero (backdrop sfocato campionato) ----
 Bitmap blurredBg;
 static void drawBg(Canvas c,int w,int h){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setShader(new LinearGradient(0,0,w,h,
   new int[]{Color.rgb(0xC9,0xE4,0xFF),Color.rgb(0xE9,0xE2,0xFF),
             Color.rgb(0xFF,0xE3,0xEE)},null,Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  Object[][] blobs={{.05f,-.02f,.6f,Color.rgb(0x5E,0xB8,0xFF)},
   {.98f,.05f,.55f,Color.rgb(0xB9,0x8C,0xFF)},{.9f,.95f,.6f,Color.rgb(0xFF,0x9E,0xC7)},
   {.08f,.98f,.55f,Color.rgb(0x6E,0xE3,0xD4)},{.5f,.45f,.5f,Color.rgb(0x8F,0xC9,0xFF)}};
  for(Object[] b:blobs){float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);
   int col=(int)b[3];
   p.setShader(new RadialGradient(cx,cy,r,
    new int[]{Color.argb(92,Color.red(col),Color.green(col),Color.blue(col)),
              Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
   c.drawCircle(cx,cy,r,p);}
  p.setShader(null);
 }
 class BgView extends View{
  BgView(){super(MainActivity.this);}
  protected void onDraw(Canvas c){drawBg(c,getWidth(),getHeight());}
  protected void onSizeChanged(int w,int h,int ow,int oh){
   super.onSizeChanged(w,h,ow,oh);makeBlurred(w,h);}
 }
 void makeBlurred(int w,int h){
  if(w<=0||h<=0)return;
  int sw=Math.max(1,w/4),sh=Math.max(1,h/4);
  Bitmap full=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  drawBg(new Canvas(full),w,h);
  Bitmap small=Bitmap.createScaledBitmap(full,sw,sh,true);full.recycle();
  for(int pass=0;pass<2;pass++){
   Bitmap out=Bitmap.createBitmap(sw,sh,Bitmap.Config.ARGB_8888);
   int[] px=new int[sw*sh];small.getPixels(px,0,sw,0,0,sw,sh);
   for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){
    long a=0,r=0,g=0,b=0;int n=0;
    for(int k=-10;k<=10;k++){
     int xx=pass==0?Math.min(sw-1,Math.max(0,x+k)):x;
     int yy=pass==0?y:Math.min(sh-1,Math.max(0,y+k));
     int col=px[yy*sw+xx];
     a+=Color.alpha(col);r+=Color.red(col);g+=Color.green(col);b+=Color.blue(col);n++;}
    out.setPixel(x,y,Color.argb((int)(a/n),(int)(r/n),(int)(g/n),(int)(b/n)));}
   small=out;}
  blurredBg=small;
 }
 void paintGlass(Canvas c,View v,float radiusDp){
  int w=v.getWidth(),h=v.getHeight();float r=dp(radiusDp);
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  Path path=new Path();path.addRoundRect(new RectF(.5f,.5f,w-.5f,h-.5f),r,r,Path.Direction.CW);
  // ombra morbida a due strati
  for(int i=0;i<2;i++){p.setColor(Color.argb(i==0?26:40,70,90,140));
   c.save();c.translate(0,dp(2+i*2));c.drawPath(path,p);c.restore();}
  c.save();c.clipPath(path);
  int avgR=0x1B,avgG=0x28,avgB=0x36;
  if(blurredBg!=null&&rootView!=null){
   int[] loc=new int[2];v.getLocationInWindow(loc);
   int[] rloc=new int[2];rootView.getLocationInWindow(rloc);
   float sx=blurredBg.getWidth()/(float)Math.max(1,rootView.getWidth());
   float sy=blurredBg.getHeight()/(float)Math.max(1,rootView.getHeight());
   p.setFilterBitmap(true);
   // rifrazione a lente: bande inset con zoom crescente verso i bordi
   float[] zooms={.02f,.05f,.09f,.15f};
   int[] insets={0,dp(3),dp(7),dp(12)};
   for(int i=0;i<zooms.length;i++){
    float zoom=zooms[i];int ins=Math.min(insets[i],Math.min(w,h)/4);
    int dw=w-2*ins,dh=h-2*ins;if(dw<=0||dh<=0)continue;
    int x0=Math.max(0,(int)(((loc[0]-rloc[0])+ins+dw*zoom)*sx));
    int y0=Math.max(0,(int)(((loc[1]-rloc[1])+ins+dh*zoom)*sy));
    int x1=Math.min(blurredBg.getWidth(),(int)(((loc[0]-rloc[0])+ins+dw*(1-zoom))*sx));
    int y1=Math.min(blurredBg.getHeight(),(int)(((loc[1]-rloc[1])+ins+dh*(1-zoom))*sy));
    if(x1>x0&&y1>y0)c.drawBitmap(blurredBg,new Rect(x0,y0,x1,y1),
     new Rect(ins,ins,ins+dw,ins+dh),p);}
   // tinta adattiva: colore medio sotto il vetro
   long sr=0,sg=0,sb=0;int n=0;
   for(int yy=0;yy<4;yy++)for(int xx=0;xx<6;xx++){
    int bx=Math.min(blurredBg.getWidth()-1,Math.max(0,
     (int)(((loc[0]-rloc[0])+w*(xx+.5f)/6)*sx)));
    int by=Math.min(blurredBg.getHeight()-1,Math.max(0,
     (int)(((loc[1]-rloc[1])+h*(yy+.5f)/4)*sy)));
    int col=blurredBg.getPixel(bx,by);
    sr+=Color.red(col);sg+=Color.green(col);sb+=Color.blue(col);n++;}
   if(n>0){avgR=(int)(sr/n);avgG=(int)(sg/n);avgB=(int)(sb/n);}}
  int lum=(avgR*3+avgG*6+avgB)/10;
  // vetro CHIARO trasparente Apple: bianco appena velato, si vede sotto
  int alpha=Math.max(88,Math.min(138,150-lum/3));
  p.setShader(new LinearGradient(0,0,0,h,
   new int[]{Color.argb(alpha,255,255,255),
             Color.argb(Math.min(255,alpha+26),(255*3+avgR)/4,(255*3+avgG)/4,(255*3+avgB)/4)},
   null,Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  // speculare diagonale + luce superiore
  p.setShader(new LinearGradient(0,0,w*.75f,h*.9f,
   new int[]{Color.argb(105,255,255,255),Color.argb(28,255,255,255),Color.TRANSPARENT},
   new float[]{0f,.45f,1f},Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  p.setShader(new LinearGradient(0,0,0,h*.34f,
   new int[]{Color.argb(95,255,255,255),Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  // spessore: ombra interna in basso
  p.setShader(new LinearGradient(0,h*.72f,0,h,
   new int[]{Color.TRANSPARENT,Color.argb(26,60,80,120)},null,Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);p.setShader(null);c.restore();
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.1f));
  // dispersione appena visibile ai bordi
  p.setColor(Color.argb(85,120,210,255));
  Path p1=new Path();p1.addRoundRect(new RectF(.4f,.4f,w-1.2f,h-1.2f),r,r,Path.Direction.CW);
  c.drawPath(p1,p);
  p.setColor(Color.argb(65,255,170,200));
  Path p2=new Path();p2.addRoundRect(new RectF(1.2f,1.2f,w-.4f,h-.4f),r,r,Path.Direction.CW);
  c.drawPath(p2,p);
  p.setShader(new LinearGradient(0,0,w,h,
   new int[]{Color.argb(215,255,255,255),Color.argb(110,255,255,255),
             Color.argb(92,255,255,255)},null,Shader.TileMode.CLAMP));
  c.drawPath(path,p);p.setShader(null);p.setStyle(Paint.Style.FILL);
 }
 class GlassPanel extends LinearLayout{
  final float radius;
  GlassPanel(float radius){super(MainActivity.this);this.radius=radius;
   setWillNotDraw(false);}
  protected void onDraw(Canvas c){paintGlass(c,this,radius);super.onDraw(c);}
 }
 // ---- Icone vettoriali (come desktop) ----
 void icon(Canvas c,String name,float cx,float cy,float s,int col){
  Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  p.setColor(col);p.setStyle(Paint.Style.STROKE);
  p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
  float u=s/24f;p.setStrokeWidth(1.65f); // tratto sottile in unita' griglia 24 (0.9.1)
  c.save();c.translate(cx-12*u,cy-12*u);c.scale(u,u);
  Path path=new Path();
  switch(name){
   case "search":c.drawCircle(9.5f,9.5f,5.5f,p);c.drawLine(15,15,20,20,p);break;
   case "dots":p.setStyle(Paint.Style.FILL);
    for(int i=0;i<3;i++)c.drawCircle(12,5.5f+i*6.5f,1.35f,p);break;
   case "emoji":c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);
    c.drawCircle(9,10,1.1f,p);c.drawCircle(15,10,1.1f,p);
    p.setStyle(Paint.Style.STROKE);
    c.drawArc(new RectF(7,10,17,18),20,140,false,p);break;
   case "clip":path.moveTo(20,12.5f);path.lineTo(12.5f,20);
    path.cubicTo(10,22.5f,6,22.5f,4,20);path.cubicTo(2,18,2,14.5f,4.5f,12);
    path.lineTo(15,1.5f);path.cubicTo(17,0,20,0,21.5f,2);
    path.cubicTo(23,4,23,7,21,9);path.lineTo(11,19);c.drawPath(path,p);break;
   case "mic":c.drawRoundRect(new RectF(9,3,15,14),3,3,p);
    c.drawArc(new RectF(5,8,19,20),0,180,false,p);c.drawLine(12,20,12,22,p);break;
   case "send":path.moveTo(21,3);path.lineTo(10,14);path.moveTo(21,3);
    path.lineTo(14,21);path.lineTo(10,14);path.lineTo(3,10);path.close();
    p.setStyle(Paint.Style.FILL);c.drawPath(path,p);break;
   case "phone":path.moveTo(5,4);path.cubicTo(5,3,6,2,7,3);path.lineTo(9,7);
    path.lineTo(7,9);path.cubicTo(8,12,12,16,15,17);path.lineTo(17,15);
    path.lineTo(21,17);path.cubicTo(22,18,21,20,19,20);
    path.cubicTo(11,20,4,13,5,4);c.drawPath(path,p);break;
   case "chat":c.drawRoundRect(new RectF(3,4,21,17),3,3,p);
    path.moveTo(8,17);path.lineTo(8,21);path.lineTo(13,17);c.drawPath(path,p);break;
   case "person":c.drawCircle(12,7,4,p);
    c.drawArc(new RectF(4,13,20,25),200,140,false,p);break;
   case "gear":p.setStrokeWidth(2.0f);
    for(int i=0;i<8;i++){double a=i*Math.PI/4;
     c.drawLine((float)(12+7*Math.cos(a)),(float)(12+7*Math.sin(a)),
                (float)(12+9.5*Math.cos(a)),(float)(12+9.5*Math.sin(a)),p);}
    p.setStrokeWidth(1.65f);c.drawCircle(12,12,4,p);break;
   case "archive":c.drawRoundRect(new RectF(3,5,21,10),1,1,p);
    c.drawLine(5,10,5,19,p);c.drawLine(19,10,19,19,p);c.drawLine(5,19,19,19,p);
    c.drawLine(12,12,12,17,p);c.drawLine(9,15,12,18,p);c.drawLine(15,15,12,18,p);break;
   case "mute":path.moveTo(4,10);path.lineTo(8,10);path.lineTo(13,5);
    path.lineTo(13,19);path.lineTo(8,14);path.lineTo(4,14);path.close();
    c.drawPath(path,p);c.drawLine(16,9,21,15,p);c.drawLine(21,9,16,15,p);break;
   case "pin":path.moveTo(9,3);path.lineTo(15,3);path.lineTo(14,10);
    path.lineTo(18,14);path.lineTo(6,14);path.lineTo(10,10);path.close();
    c.drawPath(path,p);c.drawLine(12,14,12,21,p);break;
   case "check":path.moveTo(3,13);path.lineTo(8,18);path.lineTo(20,6);
    c.drawPath(path,p);path.reset();path.moveTo(11,18);path.lineTo(20,6);
    c.drawPath(path,p);break;
   case "saved":path.moveTo(6,3);path.lineTo(18,3);path.lineTo(18,21);
    path.lineTo(12,16);path.lineTo(6,21);path.close();c.drawPath(path,p);break;
   case "pencil":path.moveTo(4,20);path.lineTo(5,15);path.lineTo(16,4);
    path.lineTo(20,8);path.lineTo(9,19);path.close();c.drawPath(path,p);break;
   case "back":path.moveTo(15,5);path.lineTo(8,12);path.lineTo(15,19);
    c.drawPath(path,p);break;
  }
  c.restore();
 }
 class IconBtn extends View{
  final String ic;boolean solid=false,active=false;float glyphDp=21f;
  IconBtn(String ic){super(MainActivity.this);this.ic=ic;
   setClickable(true);setFocusable(true);}
  protected void onDraw(Canvas c){
   int w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   // cerchio inset di 2dp: bottoni adiacenti non si toccano/sovrappongono
   float rad=Math.min(w,h)/2f-dp(2);
   if(solid){p.setShader(new LinearGradient(0,0,w,h,
     new int[]{Color.rgb(0x3E,0xB6,0xF5),Color.rgb(0x1E,0x7F,0xD6)},
     null,Shader.TileMode.CLAMP));
    c.drawCircle(w/2f,h/2f,rad,p);
    p.setShader(new LinearGradient(0,0,0,h/2f,
     new int[]{Color.argb(28,255,255,255),Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
    c.drawCircle(w/2f,h/2f,rad,p);}
   else{p.setColor(Color.argb(isPressed()||active?205:150,255,255,255));
    c.drawCircle(w/2f,h/2f,rad,p);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));
    p.setColor(Color.argb(190,255,255,255));
    c.drawCircle(w/2f,h/2f,rad,p);p.setStyle(Paint.Style.FILL);}
   icon(c,ic,w/2f,h/2f,dp(glyphDp),
    solid?Color.WHITE:(active?ACCENT:ICON));
  }
 }
 class Avatar extends View{
  String name;boolean online;
  Avatar(String name,boolean online){super(MainActivity.this);
   this.name=name;this.online=online;}
  protected void onDraw(Canvas c){
   int s=Math.min(getWidth(),getHeight());
   int[][] pal={{Color.rgb(0xE1,0x70,0x76),Color.rgb(0xD9,0x5E,0x67)},
    {Color.rgb(0xFA,0xA7,0x74),Color.rgb(0xF0,0x8A,0x5C)},
    {Color.rgb(0xA6,0x95,0xE7),Color.rgb(0x8A,0x7D,0xE0)},
    {Color.rgb(0x7B,0xC8,0x62),Color.rgb(0x5C,0xB5,0x4A)},
    {Color.rgb(0x6E,0xC9,0xCB),Color.rgb(0x4A,0xB3,0xB5)},
    {Color.rgb(0x65,0xAD,0xE1),Color.rgb(0x4A,0x95,0xD9)},
    {Color.rgb(0xEE,0x7A,0xAE),Color.rgb(0xE0,0x5E,0x97)}};
   int hs=0;for(char ch:name.toCharArray())hs=hs*31+ch;
   int[] col=pal[Math.abs(hs)%pal.length];
   if(name.equals("Messaggi salvati"))col=new int[]{ACCENT,Color.rgb(0x1E,0x7F,0xD6)};
   if(name.equals("Chat archiviate"))col=new int[]{Color.rgb(0x5A,0x6B,0x7A),Color.rgb(0x45,0x55,0x64)};
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setShader(new LinearGradient(0,0,s,s,col,null,Shader.TileMode.CLAMP));
   c.drawCircle(s/2f,s/2f,s/2f,p);p.setShader(null);
   if(name.equals("Messaggi salvati"))icon(c,"saved",s/2f,s/2f,s*.52f,Color.WHITE);
   else if(name.equals("Chat archiviate"))icon(c,"archive",s/2f,s/2f,s*.52f,Color.WHITE);
   else{String[] parts=name.trim().split("\\s+");
    String ini=(parts[0].substring(0,1)+(parts.length>1?parts[1].substring(0,1):""))
     .toUpperCase(Locale.ITALIAN);
    p.setColor(Color.WHITE);p.setTypeface(Typeface.DEFAULT_BOLD);
    p.setTextSize(s*.36f);p.setTextAlign(Paint.Align.CENTER);
    c.drawText(ini,s/2f,s/2f-(p.descent()+p.ascent())/2,p);}
   if(online){float d=Math.max(dp(11),s/4f);
    p.setColor(PANE);c.drawCircle(s-d/2-dp(1),s-d/2-dp(1),d/2+dp(1),p);
    p.setColor(GREEN);c.drawCircle(s-d/2-dp(1),s-d/2-dp(1),d/2,p);}
  }
 }
 TextView tv(String s,float size,int col,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);
  t.setTextColor(col);if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);return t;}
 LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
 LinearLayout.LayoutParams lpM(int w,int h,int l,int t,int r,int b){
  LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(w,h);
  x.setMargins(dp(l),dp(t),dp(r),dp(b));return x;}
 EditText field(String hint,int type){
  EditText e=new EditText(this);e.setHint(hint);e.setTextSize(15);
  e.setTextColor(TEXT);e.setHintTextColor(SUB);e.setSingleLine(true);
  e.setBackground(null);e.setInputType(type);
  e.setPadding(dp(4),0,dp(4),0);return e;}
 // I campi persistenti (login, ricerca, composer) sopravvivono al cambio
 // schermata: prima di reinserirli vanno staccati dal vecchio genitore,
 // altrimenti Android lancia "child already has a parent".
 View detach(View v){
  ViewParent p=v.getParent();
  if(p instanceof ViewGroup)((ViewGroup)p).removeView(v);
  return v;
 }
 LinearLayout pillField(EditText e,String ic){
  LinearLayout p=new LinearLayout(this){protected void onDraw(Canvas c){
   Paint pt=new Paint(Paint.ANTI_ALIAS_FLAG);pt.setColor(SEARCH);
   c.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),
    getHeight()/2f,getHeight()/2f,pt);
   pt.setStyle(Paint.Style.STROKE);pt.setStrokeWidth(dp(1));
   pt.setColor(Color.argb(200,255,255,255));
   c.drawRoundRect(new RectF(dp(.5f),dp(.5f),getWidth()-dp(.5f),getHeight()-dp(.5f)),
    getHeight()/2f,getHeight()/2f,pt);super.onDraw(c);}};
  p.setWillNotDraw(false);p.setOrientation(LinearLayout.HORIZONTAL);
  p.setGravity(Gravity.CENTER_VERTICAL);p.setPadding(dp(14),0,dp(14),0);
  if(ic!=null){View iv=new View(this){protected void onDraw(Canvas c){
    icon(c,ic,getWidth()/2f,getHeight()/2f,dp(20),SUB);}};
   p.addView(iv,lp(dp(24),dp(24)));}
  p.addView(detach(e),new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.MATCH_PARENT,1));
  return p;
 }
 Button primary(String t){
  Button b=new Button(this){protected void onDraw(Canvas c){
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setShader(new LinearGradient(0,0,getWidth(),0,
    new int[]{ACCENT,Color.rgb(0x1E,0x7F,0xD6)},null,Shader.TileMode.CLAMP));
   c.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),dp(14),dp(14),p);
   p.setShader(new LinearGradient(0,0,0,getHeight()/2f,
    new int[]{Color.argb(26,255,255,255),Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
   c.drawRoundRect(new RectF(0,0,getWidth(),getHeight()),dp(14),dp(14),p);
   super.onDraw(c);}};
  b.setText(t);b.setTextSize(15.5f);b.setTextColor(Color.WHITE);
  b.setTypeface(Typeface.DEFAULT_BOLD);b.setAllCaps(false);
  b.setBackground(null);b.setStateListAnimator(null);return b;
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().setStatusBarColor(Color.rgb(0xD8,0xE6,0xF8));getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
  rootView=new FrameLayout(this);
  rootView.addView(new BgView(),new FrameLayout.LayoutParams(-1,-1));
  screenBox=new LinearLayout(this);screenBox.setOrientation(LinearLayout.VERTICAL);
  rootView.addView(screenBox,new FrameLayout.LayoutParams(-1,-1));
  setContentView(rootView);
  phone=field("+39 333 000 0000",InputType.TYPE_CLASS_PHONE);phone.setText("+39");
  code=field("Codice ricevuto via Telegram",InputType.TYPE_CLASS_NUMBER);
  password=field("Solo se richiesta",
   InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  msg=field("Messaggio",InputType.TYPE_CLASS_TEXT);
  search=field("Cerca chat",InputType.TYPE_CLASS_TEXT);
  search.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){renderChats();}
   public void afterTextChanged(Editable s){}});
  TdlibEngine.dataDir=new java.io.File(getFilesDir(),"tdlib").getPath();
  showLogin();
  engine.start(AppCredentials.API_ID,AppCredentials.API_HASH,this);
 }
 void showLogin(){
  screen="login";screenBox.removeAllViews();
  ScrollView sv=new ScrollView(this);
  LinearLayout wrap=new LinearLayout(this);wrap.setOrientation(LinearLayout.VERTICAL);
  wrap.setGravity(Gravity.CENTER);wrap.setPadding(dp(20),dp(28),dp(20),dp(28));
  GlassPanel card=new GlassPanel(32);card.setOrientation(LinearLayout.VERTICAL);
  card.setPadding(dp(28),dp(30),dp(28),dp(24));
  card.addView(logoView(84));
  TextView title=tv("LinkLoopChat",27,TEXT,true);title.setGravity(Gravity.CENTER);
  card.addView(title,lpM(-1,-2,0,14,0,0));
  TextView sub=tv("Accedi con il tuo numero Telegram",14.5f,SUB,false);
  sub.setGravity(Gravity.CENTER);card.addView(sub,lpM(-1,-2,0,5,0,0));
  status=tv(" ",13,SUB,false);status.setGravity(Gravity.CENTER);
  card.addView(status,lpM(-1,-2,0,12,0,0));
  addStep(card,"Numero di telefono",phone,"Invia codice",
   v->engine.sendPhone(phone.getText().toString()));
  addStep(card,"Codice Telegram",code,null,null);
  addStep(card,"Password 2FA",password,"Accedi",
   v->{if(password.getText().length()>0)
         engine.sendPassword(password.getText().toString());
        else engine.sendCode(code.getText().toString());});
  Button preview=new Button(this);preview.setText("Guarda l'anteprima");
  preview.setTextSize(14);preview.setTextColor(ACCENT);
  preview.setTypeface(Typeface.DEFAULT_BOLD);preview.setAllCaps(false);
  preview.setBackground(null);preview.setStateListAnimator(null);
  preview.setOnClickListener(v->{engine=new PendingTdlibEngine();engine.start(0,"",this);engine.sendCode("");});
  if(AppCredentials.embedded())preview.setVisibility(View.GONE);
  card.addView(preview,lpM(-1,dp(44),0,2,0,0));
  TextView note=tv("Client non ufficiale Nexiquar. Le credenziali dell'app sono "
   +"integrate: ti servono solo numero e codice.",11.5f,SUB,false);
  note.setGravity(Gravity.CENTER);card.addView(note,lpM(-1,-2,6,6,6,0));
  wrap.addView(card,new LinearLayout.LayoutParams(-1,-2));
  sv.addView(wrap);screenBox.addView(sv,new LinearLayout.LayoutParams(-1,-1));
 }
 void addStep(LinearLayout card,String label,EditText e,String btn,
              View.OnClickListener act){
  card.addView(tv(label,12.5f,SUB,true),lpM(-1,-2,2,14,0,6));
  card.addView(pillField(e,null),lp(-1,dp(48)));
  if(btn!=null){Button b=primary(btn);b.setOnClickListener(act);
   card.addView(b,lpM(-1,dp(48),0,12,0,0));}
 }
 // ---------- Lista chat ----------
 void showChatList(){
  screen="list";screenBox.removeAllViews();
  FrameLayout frame=new FrameLayout(this);
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
  col.setBackgroundColor(Color.argb(232,255,255,255));
  LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.VERTICAL);
  head.setPadding(dp(16),dp(14),dp(16),dp(10));
  LinearLayout titleRow=new LinearLayout(this);
  titleRow.setOrientation(LinearLayout.HORIZONTAL);titleRow.setGravity(Gravity.CENTER_VERTICAL);
  View tlogo=logoView(30);
  LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(dp(30),dp(30));
  tlp.setMargins(0,0,dp(8),0);titleRow.addView(tlogo,tlp);
  titleRow.addView(tv("LinkLoopChat",26,TEXT,true),
   new LinearLayout.LayoutParams(0,-2,1));
  IconBtn dots=new IconBtn("dots");dots.setOnClickListener(v->settingsDialog());
  titleRow.addView(dots,lp(dp(44),dp(44)));head.addView(titleRow);
  head.addView(pillField(search,"search"),lpM(-1,dp(48),0,12,0,0));
  LinearLayout chips=new LinearLayout(this);chips.setOrientation(LinearLayout.HORIZONTAL);
  String[] folders={"Tutti","Personali","Gruppi","Canali"};
  for(int i=0;i<folders.length;i++){final boolean sel=i==0;
   TextView ch=tv(folders[i],13.5f,sel?Color.WHITE:ICON,sel);
   ch.setPadding(dp(13),dp(6),dp(13),dp(6));
   ch.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(sel?ACCENT:Color.argb(190,255,255,255));
     c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
      getBounds().height()/2f,p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   LinearLayout.LayoutParams cp=lp(-2,-2);cp.setMargins(0,0,dp(6),0);
   chips.addView(ch,cp);}
  head.addView(chips,lpM(-1,-2,0,10,0,0));
  col.addView(head);
  ScrollView sv=new ScrollView(this);
  chatRows=new LinearLayout(this);chatRows.setOrientation(LinearLayout.VERTICAL);
  chatRows.setPadding(dp(6),dp(2),dp(6),dp(104));
  sv.addView(chatRows);col.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  frame.addView(col,new FrameLayout.LayoutParams(-1,-1));
  // FAB
  IconBtn fab=new IconBtn("pencil");fab.solid=true;fab.glyphDp=24f;
  fab.setOnClickListener(v->contactsDialog());
  FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(62),dp(62));
  fp.gravity=Gravity.BOTTOM|Gravity.END;fp.setMargins(0,0,dp(16),dp(104));
  frame.addView(fab,fp);
  frame.addView(tabBar(),tabParams());
  screenBox.addView(frame,new LinearLayout.LayoutParams(-1,-1));
  renderChats();
 }
 FrameLayout.LayoutParams tabParams(){
  FrameLayout.LayoutParams tp=new FrameLayout.LayoutParams(-1,dp(76));
  tp.gravity=Gravity.BOTTOM;tp.setMargins(dp(14),0,dp(14),dp(14));return tp;
 }
 GlassPanel tabBar(){
  GlassPanel bar=new GlassPanel(38);bar.setOrientation(LinearLayout.HORIZONTAL);
  bar.setPadding(dp(8),dp(8),dp(8),dp(8));
  String[][] tabs={{"chat","Chat"},{"person","Contatti"},
   {"gear","Impostazioni"},{"person","Profilo"}};
  for(int i=0;i<tabs.length;i++){final int idx=i;
   View tab=new View(this){protected void onDraw(Canvas c){
    int w=getWidth(),h=getHeight();boolean sel=idx==0;
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    if(sel){p.setColor(Color.argb(70,0x0A,0x84,0xFF));
     c.drawRoundRect(new RectF(dp(2),dp(1),w-dp(2),h-dp(1)),dp(30),dp(30),p);}
    icon(c,tabs[idx][0],w/2f,dp(21),dp(25),sel?ACCENT:ICON);
    if(idx==0){p.setColor(Color.rgb(0xFF,0x3B,0x30));
     c.drawCircle(w/2f+dp(14),dp(11),dp(9),p);
     p.setColor(Color.WHITE);p.setTypeface(Typeface.DEFAULT_BOLD);
     p.setTextSize(dp(12));p.setTextAlign(Paint.Align.CENTER);
     c.drawText("6",w/2f+dp(14),dp(11)-(p.descent()+p.ascent())/2,p);}
    p.setColor(sel?ACCENT:ICON);
    p.setTypeface(sel?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
    p.setTextSize(dp(12));p.setTextAlign(Paint.Align.CENTER);
    c.drawText(tabs[idx][1],w/2f,h-dp(5),p);}};
   tab.setClickable(true);
   tab.setOnClickListener(v->{if(idx==1)contactsDialog();
    else if(idx==2)settingsDialog();else if(idx==3)profileDialog();});
   bar.addView(tab,new LinearLayout.LayoutParams(0,-1,1));}
  return bar;
 }
 static boolean flag(String[] c,char fl){return c.length>5&&c[5].indexOf(fl)>=0;}
 class ChatRow extends View{
  final String[] c;
  ChatRow(String[] c){super(MainActivity.this);this.c=c;setClickable(true);
   setOnClickListener(v->{current=c[0];
    showConversation(c[1],subFor(c));engine.openChat(c[0]);});}
  protected void onMeasure(int w,int h){
   setMeasuredDimension(MeasureSpec.getSize(w),dp(72));}
  protected void onDraw(Canvas cv){
   int w=getWidth(),h=getHeight();
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   if(isPressed()){p.setColor(PANE2);
    cv.drawRoundRect(new RectF(0,dp(2),w,h-dp(2)),dp(14),dp(14),p);}
   Avatar av=new Avatar(c[1],flag(c,'o'));
   av.measure(dp(54),dp(54));av.layout(0,0,dp(54),dp(54));
   cv.save();cv.translate(dp(10),dp(9));av.draw(cv);cv.restore();
   float tx=dp(76);
   p.setColor(TEXT);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(16));
   cv.drawText(c[1],tx,dp(30),p);
   float nx=tx+p.measureText(c[1])+dp(6);
   if(flag(c,'v')){p.setColor(ACCENT);cv.drawCircle(nx+dp(7),dp(24),dp(7.5f),p);
    p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(dp(1.7f));p.setStrokeCap(Paint.Cap.ROUND);
    Path ck=new Path();ck.moveTo(nx+dp(3.5f),dp(24.5f));
    ck.lineTo(nx+dp(6),dp(27));ck.lineTo(nx+dp(11),dp(20.5f));
    cv.drawPath(ck,p);p.setStyle(Paint.Style.FILL);nx+=dp(20);}
   if(flag(c,'m'))icon(cv,"mute",nx+dp(9),dp(25),dp(16),SUB);
   p.setTypeface(Typeface.DEFAULT);p.setTextSize(dp(12));
   String time=c.length>3?c[3]:"";float tw=p.measureText(time);
   float rx=w-dp(12)-tw;
   if(flag(c,'t'))icon(cv,"check",rx-dp(14),dp(25),dp(16),ACCENT);
   p.setColor(SUB);cv.drawText(time,rx,dp(29),p);
   p.setTextSize(dp(14));
   String prev=c[2];float maxW=w-tx-dp(58);
   while(p.measureText(prev)>maxW&&prev.length()>3)
    prev=prev.substring(0,prev.length()-2);
   if(!prev.equals(c[2]))prev=prev.trim()+"…";
   cv.drawText(prev,tx,dp(54),p);
   if(c.length>4&&!c[4].isEmpty()){
    p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(12));
    float bw=Math.max(dp(22),p.measureText(c[4])+dp(14));
    p.setColor(flag(c,'m')?Color.rgb(0xB9,0xC2,0xCC):ACCENT);
    cv.drawRoundRect(new RectF(w-dp(12)-bw,dp(40),w-dp(12),dp(62)),
     dp(11),dp(11),p);
    p.setColor(Color.WHITE);p.setTextAlign(Paint.Align.CENTER);
    cv.drawText(c[4],w-dp(12)-bw/2,dp(51)-(p.descent()+p.ascent())/2,p);
    p.setTextAlign(Paint.Align.LEFT);
   }else if(flag(c,'p'))icon(cv,"pin",w-dp(21),dp(51),dp(16),SUB);
   p.setColor(HAIR);cv.drawRect(tx,h-dp(1),w-dp(12),h,p);
  }
 }
 String subFor(String[] c){
  if(c[0].equals("saved"))return "Anteprima LinkLoopChat";
  if(flag(c,'o'))return "in linea";
  return "ultimo accesso di recente";}
 void renderChats(){
  if(chatRows==null)return;chatRows.removeAllViews();
  String q=search.getText().toString().trim().toLowerCase();
  for(String[] c:chatData){
   if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
   chatRows.addView(new ChatRow(c),lp(-1,dp(72)));}
 }
 // ---------- Conversazione ----------
 void showConversation(String title,String sub){
  screen="chat";screenBox.removeAllViews();
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
  LinearLayout header=new LinearLayout(this){
   protected void onDraw(Canvas c){Paint p=new Paint();
    p.setColor(Color.argb(225,255,255,255));
    c.drawRect(0,0,getWidth(),getHeight(),p);
    p.setColor(HAIR);c.drawRect(0,getHeight()-1,getWidth(),getHeight(),p);
    super.onDraw(c);}};
  header.setWillNotDraw(false);header.setOrientation(LinearLayout.HORIZONTAL);
  header.setGravity(Gravity.CENTER_VERTICAL);
  header.setPadding(dp(6),dp(10),dp(10),dp(10));
  IconBtn back=new IconBtn("back");back.setOnClickListener(v->showChatList());
  header.addView(back,lpM(dp(42),dp(42),0,0,4,0));
  headerAvatar=new Avatar(title,false);
  header.addView(headerAvatar,lp(dp(42),dp(42)));
  LinearLayout rt=new LinearLayout(this);rt.setOrientation(LinearLayout.VERTICAL);
  rt.setPadding(dp(11),0,0,0);
  chatTitle=tv(title,16.5f,TEXT,true);chatSub=tv(sub,13,SUB,false);
  rt.addView(chatTitle);rt.addView(chatSub);
  header.addView(rt,new LinearLayout.LayoutParams(0,-2,1));
  IconBtn call=new IconBtn("phone");call.setOnClickListener(v->profileDialog());
  IconBtn bs=new IconBtn("search");bs.setOnClickListener(v->searchDialog());
  IconBtn bp=new IconBtn("dots");bp.setOnClickListener(v->profileDialog());
  header.addView(call,lpM(dp(42),dp(42),6,0,0,0));
  header.addView(bs,lpM(dp(42),dp(42),6,0,0,0));
  header.addView(bp,lpM(dp(42),dp(42),6,0,0,0));
  col.addView(header);
  LinearLayout pinBar=new LinearLayout(this){
   protected void onDraw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(Color.argb(215,255,255,255));
    c.drawRect(0,0,getWidth(),getHeight(),p);
    p.setColor(ACCENT);
    c.drawRoundRect(new RectF(dp(16),dp(9),dp(19),getHeight()-dp(9)),dp(2),dp(2),p);
    p.setColor(HAIR);c.drawRect(0,getHeight()-1,getWidth(),getHeight(),p);
    super.onDraw(c);}};
  pinBar.setWillNotDraw(false);pinBar.setOrientation(LinearLayout.VERTICAL);
  pinBar.setPadding(dp(28),dp(7),dp(16),dp(7));
  pinBar.addView(tv("Messaggio fissato",12.5f,ACCENT,true));
  pinnedView=tv("Benvenuto in LinkLoopChat",13,SUB,false);
  pinBar.addView(pinnedView);col.addView(pinBar);
  bubbleScroll=new ScrollView(this);
  bubbleBox=new LinearLayout(this);bubbleBox.setOrientation(LinearLayout.VERTICAL);
  bubbleBox.setPadding(dp(14),dp(12),dp(14),dp(8));
  bubbleScroll.addView(bubbleBox);
  col.addView(bubbleScroll,new LinearLayout.LayoutParams(-1,0,1));
  // Composer in vetro
  LinearLayout compWrap=new LinearLayout(this);
  compWrap.setPadding(dp(12),dp(4),dp(12),dp(12));
  GlassPanel composer=new GlassPanel(31);
  composer.setOrientation(LinearLayout.HORIZONTAL);
  composer.setGravity(Gravity.CENTER_VERTICAL);
  composer.setPadding(dp(8),dp(7),dp(8),dp(7));
  IconBtn emoji=new IconBtn("emoji");emoji.setOnClickListener(v->emojiDialog());
  IconBtn attach=new IconBtn("clip");attach.setOnClickListener(v->attachDialog());
  composer.addView(emoji,lp(dp(42),dp(42)));
  composer.addView(attach,lpM(dp(42),dp(42),4,0,0,0));
  msg.setTextSize(15.5f);
  LinearLayout.LayoutParams msgLp=new LinearLayout.LayoutParams(0,dp(42),1);
  msgLp.setMargins(dp(6),0,dp(6),0);
  composer.addView(detach(msg),msgLp);
  IconBtn mic=new IconBtn("mic");mic.setOnClickListener(v->voice(mic));
  IconBtn send=new IconBtn("send");send.solid=true;send.glyphDp=20f;
  send.setOnClickListener(v->doSend());
  composer.addView(mic,lp(dp(42),dp(42)));
  composer.addView(send,lpM(dp(42),dp(42),6,0,0,0));
  compWrap.addView(composer,new LinearLayout.LayoutParams(-1,dp(60)));
  col.addView(compWrap);
  screenBox.addView(col,new LinearLayout.LayoutParams(-1,-1));
 }
 void doSend(){
  String t=msg.getText().toString().trim();if(t.isEmpty())return;
  addBubble(replyTo==null?t:"↩ "+replyTo+"\n"+t,true);
  replyTo=null;msg.setText("");engine.sendMessage(current,t);
 }
 void addDatePill(){
  TextView d=tv("Oggi",12.5f,ICON,true);
  d.setPadding(dp(14),dp(5),dp(14),dp(5));
  d.setBackground(new android.graphics.drawable.Drawable(){
   public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(Color.argb(185,255,255,255));
    c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
     getBounds().height()/2f,p);
    p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(200,255,255,255));
    c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
     getBounds().height()/2f,p);}
   public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
   public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
  LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER);
  line.addView(d);bubbleBox.addView(line,lpM(-1,-2,0,4,0,8));
 }
 void addBubble(String text,boolean mine){
  String clean=text.startsWith("Tu: ")?text.substring(4):text;
  LinearLayout line=new LinearLayout(this);
  line.setGravity(mine?Gravity.END:Gravity.START);
  LinearLayout b=new LinearLayout(this){
   protected void onDraw(Canvas c){
    int w=getWidth(),h=getHeight();float r=dp(18),tail=dp(6);
    Path path=new Path();
    if(mine){path.moveTo(r,0);path.lineTo(w-r,0);
     path.quadTo(w,0,w,r);path.lineTo(w,h-tail);
     path.quadTo(w,h,w-tail,h);path.lineTo(r,h);
     path.quadTo(0,h,0,h-r);path.lineTo(0,r);path.quadTo(0,0,r,0);}
    else{path.moveTo(r,0);path.lineTo(w-r,0);
     path.quadTo(w,0,w,r);path.lineTo(w,h-r);
     path.quadTo(w,h,w-r,h);path.lineTo(tail,h);
     path.quadTo(0,h,0,h-tail);path.lineTo(0,r);path.quadTo(0,0,r,0);}
    path.close();
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(Color.argb(36,70,90,140));
    c.save();c.translate(0,dp(2));c.drawPath(path,p);c.restore();
    p.setColor(mine?BUBBLE_OUT:BUBBLE_IN);c.drawPath(path,p);
    p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(30,0,0,0));
    c.drawPath(path,p);super.onDraw(c);}};
  b.setWillNotDraw(false);b.setOrientation(LinearLayout.VERTICAL);
  b.setPadding(dp(14),dp(9),dp(14),dp(7));b.setMinimumWidth(dp(mine?108:96));
  TextView t=tv(clean,15,TEXT,false);t.setLineSpacing(0,1.15f);
  int maxW=(int)(getResources().getDisplayMetrics().widthPixels*.78f);
  t.setMaxWidth(maxW-dp(28));t.setMinWidth(dp(52));b.addView(t);
  LinearLayout meta=new LinearLayout(this);
  meta.setOrientation(LinearLayout.HORIZONTAL);
  meta.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
  meta.setMinimumWidth(dp(mine?58:34));
  TextView metaTime=tv(mine?"14:22":"14:21",11,
   mine?Color.rgb(0x5A,0x8A,0x4A):SUB,false);
  metaTime.setIncludeFontPadding(false);
  meta.addView(metaTime);
  if(mine){View ck=new View(this){protected void onDraw(Canvas c){
    icon(c,"check",getWidth()/2f,getHeight()/2f,dp(15),ACCENT);}};
   meta.addView(ck,lpM(dp(19),dp(14),5,0,0,0));}
  LinearLayout.LayoutParams metaLp=new LinearLayout.LayoutParams(-2,-2);
  metaLp.gravity=Gravity.END;metaLp.setMargins(dp(10),dp(3),0,0);
  b.addView(meta,metaLp);
  b.setOnLongClickListener(v->{bubbleDialog(clean);return true;});
  line.addView(b,new LinearLayout.LayoutParams(-2,-2));
  bubbleBox.addView(line,lpM(-1,-2,0,3,0,3));
  bubbleScroll.post(()->bubbleScroll.fullScroll(View.FOCUS_DOWN));
 }
 void bubbleDialog(String text){
  String[] items={"Reagisci 👍","Reagisci ❤️","Reagisci 😂","Rispondi",
   "Modifica","Fissa in alto","Copia","Elimina"};
  new AlertDialog.Builder(this).setTitle("Messaggio")
   .setItems(items,(d,w)->{
    if(w<3)addBubble(items[w].replace("Reagisci ","")+"  reazione al messaggio",true);
    else if(w==3){replyTo=text;msg.requestFocus();}
    else if(w==4)addBubble(text+"  (modificato)",true);
    else if(w==5)pinnedView.setText(text);
    else if(w==6){android.content.ClipboardManager cm=(android.content.ClipboardManager)
      getSystemService(CLIPBOARD_SERVICE);
     cm.setPrimaryClip(ClipData.newPlainText("LinkLoopChat",text));
     toast("Copiato");}
    else toast("Eliminato (anteprima)");}).show();
 }
 void attachDialog(){
  String[] items={"☁️ Nexiquar Drive","🖼 Foto","🎬 Video","📄 Documento",
   "🎵 Audio","📍 Posizione","📊 Sondaggio","👤 Contatto"};
  new AlertDialog.Builder(this).setTitle("Allega")
   .setItems(items,(d,w)->{
    if(w==0)driveDialog();
    else if(w==5)addBubble("📍 Posizione condivisa\nApri in mappa (anteprima)",true);
    else if(w==6)pollDialog();
    else if(w==7)addBubble("👤 Contatto condiviso (anteprima)",true);
    else pick(items[w],w==1?"image/*":w==2?"video/*":w==4?"audio/*":"*/*");
   }).show();
 }
 void driveDialog(){
  new AlertDialog.Builder(this).setTitle("Nexiquar Drive")
   .setMessage("Allega da Nexiquar Drive: scegli un file scaricato da Drive "
    +"oppure apri Drive per scaricarlo.")
   .setPositiveButton("Scegli file",(d,w)->pick("☁️ Nexiquar Drive","*/*"))
   .setNeutralButton("Apri Drive",(d,w)->startActivity(new Intent(
     Intent.ACTION_VIEW,Uri.parse("https://nexicloud.netlify.app/drive"))))
   .setNegativeButton("Annulla",null).show();
 }
 void pick(String label,String type){
  pendingAttach=label;
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
  i.setType(type);i.addCategory(Intent.CATEGORY_OPENABLE);
  startActivityForResult(i,42);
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
   .setPositiveButton("Crea",(d,w)->addBubble("📊 Sondaggio: "
     +q.getText()+"\nSì  ·  No\nTocca un'opzione per votare (anteprima)",true))
   .setNegativeButton("Annulla",null).show();
 }
 void emojiDialog(){
  String[] items={"😀","😂","❤️","👍","🔥","🎉","Sticker Nexiquar","GIF"};
  new AlertDialog.Builder(this).setTitle("Emoji, sticker e GIF")
   .setItems(items,(d,w)->{
    if(w<6)msg.setText(msg.getText().toString()+items[w]);
    else addBubble(items[w]+" (anteprima)",true);}).show();
 }
 void voice(IconBtn mic){
  recording=!recording;mic.active=recording;mic.invalidate();
  if(!recording)addBubble("🎤 Messaggio vocale · 0:07  ▶",true);
 }
 void searchDialog(){
  EditText q=new EditText(this);
  new AlertDialog.Builder(this).setTitle("Cerca nei messaggi").setView(q)
   .setPositiveButton("Cerca",(d,w)->addBubble("Ricerca: \""
     +q.getText()+"\" — risultati in anteprima",false))
   .setNegativeButton("Annulla",null).show();
 }
 void showSimple(String title){
  String body=title.equals("Profilo")
   ?"Profilo, foto, username e bio si sincronizzeranno con Telegram tramite TDLib."
   :title.equals("Contatti")
   ?"I tuoi contatti Telegram appariranno qui dopo l'accesso."
   :"Notifiche attive · Privacy e sicurezza · Aspetto Liquid Glass Nexiquar · "
    +"Lingua Italiano · Archiviazione e dati";
  AlertDialog.Builder b=new AlertDialog.Builder(this)
   .setTitle(title).setMessage(body).setPositiveButton("OK",null);
  if(title.equals("Impostazioni"))
   b.setNeutralButton("Account e accesso",(d,w)->showLogin());
  b.show();
 }
 void profileDialog(){showSimple("Profilo");}
 void settingsDialog(){showSimple("Impostazioni");}
 void contactsDialog(){showSimple("Contatti");}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 public void onBackPressed(){
  if(screen.equals("chat"))showChatList();else super.onBackPressed();}
 public void onState(TelegramEngine.State s,String m){
  runOnUiThread(()->{if(status!=null)status.setText(m);
   if(s==TelegramEngine.State.READY)showChatList();});
 }
 public void onChats(List<String[]> c){
  runOnUiThread(()->{chatData=new ArrayList<>(c);renderChats();});}
 public void onMessages(String chat,List<String> m){
  runOnUiThread(()->{
   if(!chat.equals(current)||bubbleBox==null)return;
   if(m.size()==1&&bubbleBox.getChildCount()>1){
    String x=m.get(0);addBubble(x,x.startsWith("Tu: "));return;}
   bubbleBox.removeAllViews();addDatePill();
   for(String x:m)addBubble(x,x.startsWith("Tu: "));});
 }
}
