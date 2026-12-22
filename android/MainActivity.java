package app.nexiquar.linkloopchat;
import android.app.*;import android.content.*;import android.graphics.*;import android.media.*;import android.net.Uri;
import android.os.*;import android.text.*;import android.view.*;import android.widget.*;
import android.graphics.drawable.*;
import java.io.*;import java.util.*;
import app.nexiquar.linkloopchat.cloud.*;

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
 List<String[]> chatData=new ArrayList<>(),contactsData=new ArrayList<>(),
  currentMessages=new ArrayList<>();
 String[] profileData=null;
 Map<String,String[]> chatInfoData=new HashMap<>();
 String current="saved",currentTitle="",currentType="private",screen="login",
  replyTo=null,pendingAttach="📄 Documento",folderFilter="Tutti";
 boolean recording=false,showArchived=false;
 MediaPlayer player=null;String playingPath=null;MediaRecorder recorder=null;
 List<String[]> stickerSets=new ArrayList<>(),publicChats=new ArrayList<>(),
  topicsData=new ArrayList<>();
 Map<String,List<String[]>> stickersByScope=new HashMap<>();
 String currentTopic="",currentTopicTitle="",publicQuery="";
 boolean currentForum=false,publicOpened=false;
 Handler uiHandler=new Handler(Looper.getMainLooper());
 Runnable publicSearchTask=null;
 // Player musicale interno: coda dai brani della chat
 List<String[]> musicQueue=new ArrayList<>();int musicIndex=-1;
 LinearLayout playerBar=null;TextView playerTitle=null,playerTime=null;
 IconBtn playerPlayBtn=null;SeekBar playerSeek=null;boolean seekDragging=false;
 Runnable playerTick=null;
 File voiceFile=null;
 DriveClient cloud=null;String cloudFolder=null,infoReturn="chat",infoSub="";
 Dialog cloudDlg=null;
 static final Map<String,Bitmap> bmpCache=new HashMap<>();
 static Bitmap bitmapFor(String path,int maxPx){
  if(path==null||path.isEmpty())return null;
  String key=path+"@"+maxPx;Bitmap cached=bmpCache.get(key);
  if(cached!=null)return cached;
  try{BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
   BitmapFactory.decodeFile(path,o);int sample=1;
   while(Math.max(o.outWidth,o.outHeight)/sample>maxPx)sample*=2;
   o.inJustDecodeBounds=false;o.inSampleSize=sample;
   Bitmap b=BitmapFactory.decodeFile(path,o);
   if(b!=null)bmpCache.put(key,b);return b;
  }catch(Exception e){return null;}}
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
  int alpha=Math.max(168,Math.min(214,225-lum/4)); // vetro piu opaco e leggibile (1.3)
  p.setShader(new LinearGradient(0,0,0,h,
   new int[]{Color.argb(alpha,255,255,255),
             Color.argb(Math.min(255,alpha+26),(255*3+avgR)/4,(255*3+avgG)/4,(255*3+avgB)/4)},
   null,Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  // speculare diagonale + luce superiore
  p.setShader(new LinearGradient(0,0,w*.75f,h*.9f,
   new int[]{Color.argb(72,255,255,255),Color.argb(18,255,255,255),Color.TRANSPARENT},
   new float[]{0f,.45f,1f},Shader.TileMode.CLAMP));
  c.drawRect(0,0,w,h,p);
  p.setShader(new LinearGradient(0,0,0,h*.34f,
   new int[]{Color.argb(64,255,255,255),Color.TRANSPARENT},null,Shader.TileMode.CLAMP));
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
   case "video":c.drawRoundRect(new RectF(3,7,16,17),2,2,p);
    path.moveTo(16,11);path.lineTo(21,8);path.lineTo(21,16);path.lineTo(16,13);c.drawPath(path,p);break;
   case "bell":path.moveTo(6,16);path.cubicTo(6,10,8,5,12,5);
    path.cubicTo(16,5,18,10,18,16);path.lineTo(20,19);path.lineTo(4,19);path.close();
    c.drawPath(path,p);c.drawArc(new RectF(10,19,14,22),0,180,false,p);break;
   case "cloud":path.moveTo(7,19);path.cubicTo(3,19,2,15,5,13);
    path.cubicTo(6,9,10,7,13,9);path.cubicTo(17,7,21,10,20,14);
    path.cubicTo(21,17,19,19,16,19);path.close();c.drawPath(path,p);break;
   case "folder":path.moveTo(3,6);path.lineTo(9,6);path.lineTo(11,9);
    path.lineTo(21,9);path.lineTo(21,19);path.lineTo(3,19);path.close();c.drawPath(path,p);break;
   case "file":path.moveTo(6,3);path.lineTo(15,3);path.lineTo(19,7);
    path.lineTo(19,21);path.lineTo(6,21);path.close();c.drawPath(path,p);
    path.reset();path.moveTo(15,3);path.lineTo(15,7);path.lineTo(19,7);c.drawPath(path,p);break;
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
  String name,photoPath="";boolean online;
  Avatar(String name,boolean online){super(MainActivity.this);
   this.name=name;this.online=online;}
  Avatar(String name,boolean online,String photoPath){this(name,online);
   this.photoPath=photoPath==null?"":photoPath;}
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
   Bitmap photo=bitmapFor(photoPath,192);
   if(photo!=null){p.setFilterBitmap(true);c.save();
    Path clip=new Path();clip.addCircle(s/2f,s/2f,s/2f,Path.Direction.CW);
    c.clipPath(clip);
    int side=Math.min(photo.getWidth(),photo.getHeight());
    c.drawBitmap(photo,new Rect((photo.getWidth()-side)/2,(photo.getHeight()-side)/2,
      (photo.getWidth()+side)/2,(photo.getHeight()+side)/2),new Rect(0,0,s,s),p);
    c.restore();
    if(online){float d=Math.max(dp(11),s/4f);
     p.setColor(PANE);c.drawCircle(s-d/2-dp(1),s-d/2-dp(1),d/2+dp(1),p);
     p.setColor(GREEN);c.drawCircle(s-d/2-dp(1),s-d/2-dp(1),d/2,p);}
    return;}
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
   public void onTextChanged(CharSequence s,int a,int b,int c){renderChats();
    final String q=s.toString().trim();
    if(publicSearchTask!=null)uiHandler.removeCallbacks(publicSearchTask);
    if(q.length()>=2){publicSearchTask=()->{publicQuery=q;
      engine.searchPublicChats(q);};
     uiHandler.postDelayed(publicSearchTask,650);}
    else{publicQuery="";publicChats=new ArrayList<>();}}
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
  col.setBackgroundColor(Color.argb(96,255,255,255));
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
  for(int i=0;i<folders.length;i++){final boolean sel=folders[i].equals(folderFilter);final String folder=folders[i];
   TextView ch=tv(folders[i],13.5f,sel?Color.WHITE:ICON,sel);
   ch.setPadding(dp(13),dp(6),dp(13),dp(6));
   ch.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(sel?ACCENT:Color.argb(190,255,255,255));
     c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
      getBounds().height()/2f,p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   ch.setClickable(true);
   ch.setOnClickListener(v->{folderFilter=folder;showArchived=false;showChatList();});
   LinearLayout.LayoutParams cp=lp(-2,-2);cp.setMargins(0,0,dp(6),0);
   chips.addView(ch,cp);}
  head.addView(chips,lpM(-1,-2,0,10,0,0));
  col.addView(head);
  ScrollView sv=new ScrollView(this);
  chatRows=new LinearLayout(this);chatRows.setOrientation(LinearLayout.VERTICAL);
  chatRows.setPadding(dp(6),dp(2),dp(6),dp(122));
  sv.addView(chatRows);col.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
  frame.addView(col,new FrameLayout.LayoutParams(-1,-1));
  // FAB
  IconBtn fab=new IconBtn("pencil");fab.solid=true;fab.glyphDp=24f;
  fab.setOnClickListener(v->contactsDialog());
  FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(62),dp(62));
  fp.gravity=Gravity.BOTTOM|Gravity.END;fp.setMargins(0,0,dp(16),dp(122));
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
    if(idx==0){int unread=0;
     for(String[] row:chatData)try{unread+=Integer.parseInt(row[4]);}catch(Exception ignored){}
     if(unread>0){String badge=unread>99?"99+":String.valueOf(unread);
      p.setColor(Color.rgb(0xFF,0x3B,0x30));
      float bw=Math.max(dp(18),p.measureText(badge)+dp(10));
      c.drawRoundRect(new RectF(w/2f+dp(5),dp(2),w/2f+dp(5)+bw,dp(20)),dp(9),dp(9),p);
      p.setColor(Color.WHITE);p.setTypeface(Typeface.DEFAULT_BOLD);
      p.setTextSize(dp(11));p.setTextAlign(Paint.Align.CENTER);
      c.drawText(badge,w/2f+dp(5)+bw/2,dp(11)-(p.descent()+p.ascent())/2,p);}}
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
   setOnClickListener(v->{
    if(c[0].equals("__archive")){showArchived=true;renderChats();return;}
    if(c[0].equals("__back")){showArchived=false;renderChats();return;}
    if(c[0].startsWith("__public:")){
     String id=c[0].substring(9);
     current=id;currentTitle=c[1];currentType=c.length>7?c[7]:"channel";
     currentForum=flag(c,'f');currentTopic="";currentTopicTitle="";
     topicsData=new ArrayList<>();publicOpened=true;
     showConversation(c[1],subFor(c));engine.openPublicChat(id);return;}
    current=c[0];currentTitle=c[1];currentType=c.length>7?c[7]:"private";
    currentForum=flag(c,'f');currentTopic="";currentTopicTitle="";
    topicsData=new ArrayList<>();publicOpened=false;
    showConversation(c[1],subFor(c));engine.openChat(c[0]);});}
  protected void onMeasure(int w,int h){
   setMeasuredDimension(MeasureSpec.getSize(w),dp(72));}
  protected void onDraw(Canvas cv){
   int w=getWidth(),h=getHeight();
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   p.setColor(Color.argb(isPressed()?225:168,255,255,255));
   cv.drawRoundRect(new RectF(dp(4),dp(3),w-dp(4),h-dp(3)),dp(20),dp(20),p);
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));
   p.setColor(Color.argb(205,255,255,255));
   cv.drawRoundRect(new RectF(dp(4.5f),dp(3.5f),w-dp(4.5f),h-dp(3.5f)),dp(20),dp(20),p);
   p.setStyle(Paint.Style.FILL);
   Avatar av=new Avatar(c[1],flag(c,'o'),c.length>6?c[6]:"");
   av.measure(dp(54),dp(54));av.layout(0,0,dp(54),dp(54));
   cv.save();cv.translate(dp(10),dp(9));av.draw(cv);cv.restore();
   float tx=dp(76);
   p.setColor(TEXT);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(dp(16));
   String title=c[1];float titleMax=w-tx-dp(74);
   while(p.measureText(title)>titleMax&&title.length()>3)
    title=title.substring(0,title.length()-2);
   if(!title.equals(c[1]))title=title.trim()+"…";
   cv.drawText(title,tx,dp(30),p);
   float nx=tx+p.measureText(title)+dp(6);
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
   
  }
 }
 String subFor(String[] c){
  if(c.length>8&&!c[8].isEmpty())return c[8];
  if(flag(c,'o'))return "in linea";
  return ""; }
 String pinnedFor(String id){
  for(String[] c:chatData)if(c[0].equals(id)&&c.length>9)return c[9];
  return "";}
 void renderChats(){
  if(chatRows==null)return;chatRows.removeAllViews();
  String q=search.getText().toString().trim().toLowerCase();
  boolean hasArchived=false;int archivedUnread=0;String archivedPrev="";
  for(String[] c:chatData)if(flag(c,'a')){hasArchived=true;
   try{archivedUnread+=Integer.parseInt(c[4]);}catch(Exception ignored){}
   if(archivedPrev.isEmpty())archivedPrev=c[1]+": "+c[2];}
  if(showArchived){
   chatRows.addView(new ChatRow(new String[]{"__back","Chat archiviate",
    "Tocca per tornare alle chat","","","","","archive","",""}),lp(-1,dp(72)));
  }else if(hasArchived&&q.isEmpty()&&folderFilter.equals("Tutti")){
   chatRows.addView(new ChatRow(new String[]{"__archive","Chat archiviate",
    archivedPrev,"",archivedUnread>0?String.valueOf(archivedUnread):"","","",
    "archive","",""}),lp(-1,dp(72)));
  }
  for(String[] c:chatData){
   boolean archived=flag(c,'a');
   if(showArchived!=archived)continue;
   String type=c.length>7?c[7]:"private";
   if(folderFilter.equals("Personali")&&!(type.equals("private")||type.equals("bot")||type.equals("saved")))continue;
   if(folderFilter.equals("Gruppi")&&!type.equals("group"))continue;
   if(folderFilter.equals("Canali")&&!type.equals("channel"))continue;
   if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
   chatRows.addView(new ChatRow(c),lp(-1,dp(72)));}
  // Ricerca pubblica: canali/gruppi esterni che non segui ancora
  if(q.length()>=2){
   TextView head=tv("Canali e gruppi pubblici",13,SUB,true);
   head.setPadding(dp(14),dp(14),dp(14),dp(6));
   chatRows.addView(head,lp(-1,-2));
   if(publicChats.isEmpty()){
    TextView wait=tv("Cerco su Telegram…",14,SUB,false);
    wait.setPadding(dp(14),dp(4),dp(14),dp(10));
    chatRows.addView(wait,lp(-1,-2));}
   for(String[] c:publicChats){
    boolean known=false;
    for(String[] k:chatData)if(k[0].equals(c[0]))known=true;
    if(known)continue;
    String[] row=c.clone();row[0]="__public:"+c[0];
    if(row.length>10&&!row[10].isEmpty()&&(row[2]==null||row[2].isEmpty()))
     row[2]="@"+row[10];
    chatRows.addView(new ChatRow(row),lp(-1,dp(72)));}}
 }
 // ---------- Conversazione ----------
 void showConversation(String title,String sub){
  screen="chat";screenBox.removeAllViews();
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
  LinearLayout header=new LinearLayout(this){
   protected void onDraw(Canvas c){Paint p=new Paint();
    p.setShader(new LinearGradient(0,0,0,getHeight(),new int[]{Color.argb(205,255,255,255),Color.argb(150,240,248,255)},null,Shader.TileMode.CLAMP));
    c.drawRect(0,0,getWidth(),getHeight(),p);p.setShader(null);
    p.setColor(HAIR);c.drawRect(0,getHeight()-1,getWidth(),getHeight(),p);
    super.onDraw(c);}};
  header.setWillNotDraw(false);header.setOrientation(LinearLayout.HORIZONTAL);
  header.setGravity(Gravity.CENTER_VERTICAL);
  header.setPadding(dp(6),dp(10),dp(10),dp(10));
  IconBtn back=new IconBtn("back");back.setOnClickListener(v->showChatList());
  header.addView(back,lpM(dp(42),dp(42),0,0,4,0));
  String headerPhoto="";
  for(String[] c:chatData)if(c[0].equals(current)&&c.length>6)headerPhoto=c[6];
  headerAvatar=new Avatar(title,false,headerPhoto);
  headerAvatar.setClickable(true);headerAvatar.setOnClickListener(v->chatInfoDialog());
  header.addView(headerAvatar,lp(dp(42),dp(42)));
  LinearLayout rt=new LinearLayout(this);rt.setOrientation(LinearLayout.VERTICAL);
  rt.setPadding(dp(11),0,0,0);
  chatTitle=tv(title,16.5f,TEXT,true);chatSub=tv(sub,13,SUB,false);
  rt.addView(chatTitle);rt.addView(chatSub);
  rt.setClickable(true);rt.setOnClickListener(v->chatInfoDialog());
  header.addView(rt,new LinearLayout.LayoutParams(0,-2,1));
  IconBtn bs=new IconBtn("search");bs.setOnClickListener(v->searchDialog());
  IconBtn bp=new IconBtn("dots");bp.setOnClickListener(v->chatMenuDialog());
  if(currentType.equals("bot")){
   TextView cmd=tv("/",22,ACCENT,true);cmd.setGravity(Gravity.CENTER);
   cmd.setClickable(true);cmd.setOnClickListener(v->botCommandsDialog());
   header.addView(cmd,lpM(dp(42),dp(42),6,0,0,0));}
  header.addView(bs,lpM(dp(42),dp(42),6,0,0,0));
  header.addView(bp,lpM(dp(42),dp(42),6,0,0,0));
  col.addView(header);
  LinearLayout pinBar=new LinearLayout(this){
   protected void onDraw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(Color.argb(165,255,255,255));
    c.drawRect(0,0,getWidth(),getHeight(),p);
    p.setColor(ACCENT);
    c.drawRoundRect(new RectF(dp(16),dp(9),dp(19),getHeight()-dp(9)),dp(2),dp(2),p);
    p.setColor(HAIR);c.drawRect(0,getHeight()-1,getWidth(),getHeight(),p);
    super.onDraw(c);}};
  pinBar.setWillNotDraw(false);pinBar.setOrientation(LinearLayout.VERTICAL);
  pinBar.setPadding(dp(28),dp(7),dp(16),dp(7));
  pinBar.addView(tv("Messaggio fissato",12.5f,ACCENT,true));
  pinnedView=tv(pinnedFor(current),13,SUB,false);
  pinnedView.setSingleLine(true);pinnedView.setEllipsize(TextUtils.TruncateAt.END);
  pinBar.addView(pinnedView);
  if(!pinnedFor(current).isEmpty())col.addView(pinBar);
  if(currentForum)col.addView(topicsBar());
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
  playerBar=buildPlayerBar();
  if(player!=null&&musicIndex>=0)col.addView(playerBar);
  col.addView(compWrap);
  screenBox.addView(col,new LinearLayout.LayoutParams(-1,-1));
 }

 // ---------- Sezioni forum (topics) ----------
 LinearLayout topicsBarBox=null;
 View topicsBar(){
  HorizontalScrollView hsv=new HorizontalScrollView(this);
  hsv.setHorizontalScrollBarEnabled(false);
  topicsBarBox=new LinearLayout(this);topicsBarBox.setOrientation(LinearLayout.HORIZONTAL);
  topicsBarBox.setPadding(dp(12),dp(8),dp(12),dp(8));
  hsv.addView(topicsBarBox);
  renderTopicChips();
  return hsv;
 }
 void renderTopicChips(){
  if(topicsBarBox==null)return;topicsBarBox.removeAllViews();
  if(topicsData.isEmpty()){
   topicsBarBox.addView(tv("Carico le sezioni…",13.5f,SUB,false));return;}
  for(String[] t:topicsData){
   final boolean sel=col(t,0).equals(currentTopic);
   String label=col(t,1)+(col(t,2).isEmpty()||col(t,2).equals("0")?""
     :"  "+col(t,2));
   TextView ch=tv(label,13.5f,sel?Color.WHITE:ICON,sel);
   ch.setPadding(dp(14),dp(8),dp(14),dp(8));ch.setClickable(true);
   ch.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(sel?ACCENT:Color.argb(215,255,255,255));
     c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
      getBounds().height()/2f,p);
     p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(200,255,255,255));
     c.drawRoundRect(new RectF(.5f,.5f,getBounds().width()-.5f,
      getBounds().height()-.5f),getBounds().height()/2f,
      getBounds().height()/2f,p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   ch.setOnClickListener(v->openTopicUi(t));
   LinearLayout.LayoutParams cp=lp(-2,-2);cp.setMargins(0,0,dp(7),0);
   topicsBarBox.addView(ch,cp);}
 }
 void openTopicUi(String[] t){
  currentTopic=col(t,0);currentTopicTitle=col(t,1);
  if(chatSub!=null)chatSub.setText("Sezione: "+currentTopicTitle);
  renderTopicChips();
  if(bubbleBox!=null){bubbleBox.removeAllViews();addDatePill();
   TextView wait=tv("Carico i messaggi della sezione…",14,SUB,false);
   wait.setGravity(Gravity.CENTER);bubbleBox.addView(wait,lpM(-1,-2,0,24,0,0));}
  engine.openTopic(current,currentTopic);
 }
 void showTopicList(){
  if(bubbleBox==null)return;
  bubbleBox.removeAllViews();
  TextView head=tv("Scegli una sezione",17,TEXT,true);
  head.setPadding(dp(6),dp(8),dp(6),dp(10));bubbleBox.addView(head);
  if(topicsData.isEmpty()){
   bubbleBox.addView(tv("Carico le sezioni da Telegram…",14.5f,SUB,false),
    lpM(-1,-2,6,6,6,6));return;}
  for(String[] t:topicsData){
   LinearLayout row=new LinearLayout(this);
   row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
   row.setPadding(dp(14),dp(13),dp(14),dp(13));row.setClickable(true);
   row.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(Color.argb(205,255,255,255));
     c.drawRoundRect(new RectF(0,dp(2),getBounds().width(),
      getBounds().height()-dp(2)),dp(18),dp(18),p);
     p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(205,255,255,255));
     c.drawRoundRect(new RectF(.5f,dp(2.5f),getBounds().width()-.5f,
      getBounds().height()-dp(2.5f)),dp(18),dp(18),p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   View dot=new View(this){protected void onDraw(Canvas c){
    Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    int colr=ACCENT;try{colr=Integer.parseInt(col(t,3));}catch(Exception ignored){}
    if(colr==0)colr=ACCENT;
    p.setColor(colr|0xFF000000);
    c.drawCircle(getWidth()/2f,getHeight()/2f,dp(9),p);}};
   row.addView(dot,lp(dp(30),dp(30)));
   TextView nm=tv(col(t,1),16,TEXT,true);
   nm.setSingleLine(true);nm.setEllipsize(TextUtils.TruncateAt.END);
   row.addView(nm,new LinearLayout.LayoutParams(0,-2,1));
   if(!col(t,2).isEmpty()&&!col(t,2).equals("0")){
    TextView badge=tv(col(t,2),12,Color.WHITE,true);
    badge.setPadding(dp(9),dp(3),dp(9),dp(3));
    badge.setBackground(new android.graphics.drawable.Drawable(){
     public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(ACCENT);
      c.drawRoundRect(new RectF(getBounds()),getBounds().height()/2f,
       getBounds().height()/2f,p);}
     public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
     public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
    row.addView(badge);}
   row.setOnClickListener(v->openTopicUi(t));
   bubbleBox.addView(row,lpM(-1,-2,0,3,0,3));}
 }
 // ---------- Player musicale interno ----------
 LinearLayout buildPlayerBar(){
  LinearLayout wrap=new LinearLayout(this);
  wrap.setPadding(dp(12),dp(2),dp(12),0);
  GlassPanel bar=new GlassPanel(26);bar.setOrientation(LinearLayout.VERTICAL);
  bar.setPadding(dp(14),dp(10),dp(14),dp(8));
  LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.HORIZONTAL);
  top.setGravity(Gravity.CENTER_VERTICAL);
  playerTitle=tv("🎵",14,TEXT,true);playerTitle.setSingleLine(true);
  playerTitle.setEllipsize(TextUtils.TruncateAt.END);
  top.addView(playerTitle,new LinearLayout.LayoutParams(0,-2,1));
  IconBtn prev=new IconBtn("back");prev.glyphDp=19f;
  prev.setOnClickListener(v->musicStep(-1));
  playerPlayBtn=new IconBtn("send");playerPlayBtn.glyphDp=19f;
  playerPlayBtn.setOnClickListener(v->musicToggle());
  IconBtn next=new IconBtn("back");next.glyphDp=19f;next.setRotation(180);
  next.setOnClickListener(v->musicStep(1));
  IconBtn close=new IconBtn("dots");close.glyphDp=19f;
  close.setOnClickListener(v->musicStop());
  top.addView(prev,lp(dp(40),dp(40)));
  top.addView(playerPlayBtn,lpM(dp(40),dp(40),4,0,0,0));
  top.addView(next,lpM(dp(40),dp(40),4,0,0,0));
  top.addView(close,lpM(dp(40),dp(40),4,0,0,0));
  bar.addView(top);
  LinearLayout seekRow=new LinearLayout(this);
  seekRow.setOrientation(LinearLayout.HORIZONTAL);
  seekRow.setGravity(Gravity.CENTER_VERTICAL);
  playerTime=tv("0:00 / 0:00",11.5f,SUB,false);
  playerSeek=new SeekBar(this);playerSeek.setMax(1000);
  playerSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar sb,int prog,boolean fromUser){}
   public void onStartTrackingTouch(SeekBar sb){seekDragging=true;}
   public void onStopTrackingTouch(SeekBar sb){seekDragging=false;
    if(player!=null){try{int dur=player.getDuration();
     if(dur>0)player.seekTo(dur*sb.getProgress()/1000);}catch(Exception ignored){}}}});
  seekRow.addView(playerSeek,new LinearLayout.LayoutParams(0,-2,1));
  seekRow.addView(playerTime);
  bar.addView(seekRow);
  wrap.addView(bar,new LinearLayout.LayoutParams(-1,-2));
  updatePlayerUi();
  return wrap;
 }
 void ensurePlayerBar(){
  if(playerBar!=null&&playerBar.getParent()!=null)return;
  if(screen.equals("chat"))showConversation(currentTitle,
    chatSub==null?"":chatSub.getText().toString());
 }
 void updatePlayerUi(){
  if(playerTitle==null)return;
  String title="🎵 Nessun brano";
  if(musicIndex>=0&&musicIndex<musicQueue.size()){
   String[] r=musicQueue.get(musicIndex);
   title="🎵 "+(col(r,1).isEmpty()?"Audio":col(r,1).split("\n")[0])
     +"  ·  "+(musicIndex+1)+"/"+musicQueue.size();}
  playerTitle.setText(title);
  if(playerPlayBtn!=null){playerPlayBtn.active=player!=null&&player.isPlaying();
   playerPlayBtn.invalidate();}
 }
 void startPlayerTick(){
  if(playerTick!=null)uiHandler.removeCallbacks(playerTick);
  playerTick=new Runnable(){public void run(){
   if(player!=null&&playerSeek!=null&&!seekDragging){
    try{int dur=player.getDuration(),pos=player.getCurrentPosition();
     if(dur>0)playerSeek.setProgress(pos*1000/dur);
     if(playerTime!=null)playerTime.setText(fmtDur(String.valueOf(pos/1000))
       +" / "+fmtDur(String.valueOf(Math.max(0,dur/1000))));}catch(Exception ignored){}}
   updatePlayerUi();
   uiHandler.postDelayed(this,500);}};
  uiHandler.post(playerTick);
 }
 void playMusicAt(int index){
  // coda = tutti gli audio/vocali scaricati della chat corrente
  musicQueue=new ArrayList<>();
  for(String[] r:currentMessages)
   if((col(r,4).equals("audio")||col(r,4).equals("voice"))&&!col(r,5).isEmpty())
    musicQueue.add(r);
  if(index<0||index>=musicQueue.size())return;
  musicIndex=index;
  String[] row=musicQueue.get(index);
  try{
   if(player!=null){player.release();player=null;}
   player=new MediaPlayer();player.setDataSource(col(row,5));
   player.setOnCompletionListener(mp->musicStep(1));
   player.prepare();player.start();playingPath=col(row,5);
   ensurePlayerBar();updatePlayerUi();startPlayerTick();
  }catch(Exception e){toast("Audio non riproducibile: "+e.getMessage());}
 }
 void playAudioRow(String[] row){
  int idx=0;boolean found=false;
  for(String[] r:currentMessages){
   if((col(r,4).equals("audio")||col(r,4).equals("voice"))&&!col(r,5).isEmpty()){
    if(col(r,0).equals(col(row,0))){found=true;break;}
    idx++;}}
  if(found)playMusicAt(idx);
  else{currentMessages.add(row);playMusicAt(0);}
 }
 void musicToggle(){
  if(player==null){if(musicIndex>=0)playMusicAt(musicIndex);return;}
  if(player.isPlaying())player.pause();else player.start();
  updatePlayerUi();
 }
 void musicStep(int dir){
  int next=musicIndex+dir;
  if(next<0)next=0;
  if(next>=musicQueue.size()){musicStop();return;}
  playMusicAt(next);
 }
 void musicStop(){
  if(player!=null){try{player.stop();}catch(Exception ignored){}
   player.release();player=null;}
  playingPath=null;musicIndex=-1;
  if(playerTick!=null)uiHandler.removeCallbacks(playerTick);
  if(playerBar!=null&&playerBar.getParent() instanceof ViewGroup)
   ((ViewGroup)playerBar.getParent()).removeView(playerBar);
 }
 void doSend(){
  String t=msg.getText().toString().trim();if(t.isEmpty())return;
  String shown=replyTo==null?t:"↩ "+replyTo+"\n"+t;
  addBubble(new String[]{"local"+System.currentTimeMillis(),shown,"1",
   new java.text.SimpleDateFormat("HH:mm",Locale.ITALIAN).format(new java.util.Date()),
   "text","","","","","0","0","",""});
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
 String col(String[] r,int i){return r!=null&&r.length>i&&r[i]!=null?r[i]:"";}
 String fmtSize(String v){try{long n=Long.parseLong(v);
  if(n<=0)return "";if(n<1024)return n+" B";
  if(n<1024*1024)return Math.max(1,n/1024)+" KB";
  return String.format(Locale.ITALIAN,"%.1f MB",n/1048576.0);}catch(Exception e){return "";}}
 String fmtDur(String v){try{long n=Long.parseLong(v);
  return String.format(Locale.ITALIAN,"%d:%02d",n/60,n%60);}catch(Exception e){return "";}}
 ImageView mediaImage(String path,int maxW,int maxH){
  Bitmap b=bitmapFor(path,900);if(b==null)return null;
  ImageView iv=new ImageView(this);iv.setImageBitmap(b);
  iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
  float scale=Math.min(1f,Math.min(maxW/(float)b.getWidth(),maxH/(float)b.getHeight()));
  int w=Math.max(dp(120),(int)(b.getWidth()*scale));
  int h=Math.max(dp(90),(int)(b.getHeight()*scale));
  iv.setLayoutParams(lp(w,h));
  iv.setClipToOutline(true);
  iv.setOutlineProvider(new ViewOutlineProvider(){
   public void getOutline(View view,Outline outline){
    outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),dp(14));}});
  return iv;
 }
 void openLocalFile(String path,String mime){
  if(path==null||path.isEmpty())return;
  File f=new File(path);
  Uri uri=Uri.parse("content://app.nexiquar.linkloopchat.files/"
    +Uri.encode(f.getAbsolutePath()));
  String type=mime==null||mime.isEmpty()?"*/*":mime;
  Intent i=new Intent(Intent.ACTION_VIEW);
  i.setDataAndType(uri,type);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
  try{startActivity(i);}catch(Exception e){toast("Nessuna app per aprire questo file");}
 }
 void playAudio(String path,TextView label){
  if(player!=null&&path.equals(playingPath)){musicToggle();return;}
  for(String[] r:currentMessages)if(col(r,5).equals(path)){playAudioRow(r);return;}
  playAudioRow(new String[]{"x","Audio","0","","audio",path,"","","","0","0","",""});
 }
 void showVideo(String path){
  if(path==null||path.isEmpty())return;
  VideoView vv=new VideoView(this);vv.setVideoPath(path);
  MediaController mc=new MediaController(this);mc.setAnchorView(vv);vv.setMediaController(mc);
  AlertDialog d=new AlertDialog.Builder(this,android.R.style.Theme_Material_Light_Dialog_NoActionBar).setView(vv)
   .setPositiveButton("Chiudi",(x,w)->vv.stopPlayback()).create();
  d.setOnDismissListener(x->vv.stopPlayback());d.show();vv.start();
 }
 void showPhoto(String path){
  Bitmap b=bitmapFor(path,1600);if(b==null){openLocalFile(path,"image/*");return;}
  ImageView iv=new ImageView(this);iv.setImageBitmap(b);
  iv.setAdjustViewBounds(true);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
  new AlertDialog.Builder(this).setView(iv).setPositiveButton("Chiudi",null).show();
 }
 void addBubble(String[] row){
  boolean mine=col(row,2).equals("1");
  String clean=col(row,1),kind=col(row,4),file=col(row,5),thumb=col(row,6);
  LinearLayout line=new LinearLayout(this);
  line.setGravity(mine?Gravity.END:Gravity.START);
  boolean sticker=kind.equals("sticker");
  LinearLayout b=new LinearLayout(this){
   protected void onDraw(Canvas c){
    if(sticker){super.onDraw(c);return;}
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
    p.setShader(new LinearGradient(0,0,w,h,mine?
     new int[]{Color.argb(235,0xE8,0xF8,0xDC),Color.argb(225,0xCF,0xEE,0xC0)}:
     new int[]{Color.argb(238,255,255,255),Color.argb(215,0xF2,0xF7,0xFF)},
     null,Shader.TileMode.CLAMP));c.drawPath(path,p);p.setShader(null);
    p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));p.setColor(Color.argb(190,255,255,255));
    c.drawPath(path,p);super.onDraw(c);}};
  b.setWillNotDraw(false);b.setOrientation(LinearLayout.VERTICAL);
  b.setPadding(dp(sticker?2:10),dp(sticker?2:8),dp(sticker?2:10),dp(sticker?2:7));
  b.setMinimumWidth(dp(mine?108:96));
  int maxW=(int)(getResources().getDisplayMetrics().widthPixels*.82f)-dp(28);
  String sender=col(row,12);
  if(!mine&&!sender.isEmpty()&&!sender.equals(currentTitle)){
   TextView sn=tv(sender,12.5f,ACCENT,true);
   sn.setMaxWidth(maxW-dp(20));sn.setSingleLine(false);b.addView(sn);}
  String imagePath=!thumb.isEmpty()?thumb:file;
  if(kind.equals("photo")||kind.equals("sticker")||kind.equals("video")
     ||kind.equals("animation")){
   View iv=sticker?stickerView(file,thumb,col(row,13),dp(180))
     :mediaImage(imagePath,dp(280),dp(330));
   if(iv!=null){
    iv.setClickable(true);
    iv.setOnClickListener(v->{
     if(sticker){stickerPackSheet(col(row,14),col(row,15));return;}
     if(kind.equals("video")||kind.equals("animation")){
      if(!file.isEmpty())showVideo(file);else engine.downloadMedia(current,col(row,0));
     }else if(!file.isEmpty()&&!file.endsWith(".tgs"))showPhoto(file);
     else if(!thumb.isEmpty())showPhoto(thumb);
     else engine.downloadMedia(current,col(row,0));});
    b.addView(iv);
    if(kind.equals("video")||kind.equals("animation")){
     TextView play=tv((file.isEmpty()?"⬇ Scarica video":"▶ Riproduci video")
       +(col(row,10).equals("0")?"":" · "+fmtDur(col(row,10))),13,ACCENT,true);
     play.setPadding(dp(4),dp(6),dp(4),0);play.setClickable(true);
     play.setOnClickListener(v->{if(!file.isEmpty())showVideo(file);
      else engine.downloadMedia(current,col(row,0));});
     b.addView(play);}
   }else{
    TextView ph=tv(kind.equals("sticker")?"Sticker":kind.equals("photo")?"📷 Foto":"🎬 Video",
      15,TEXT,true);ph.setClickable(true);
    ph.setOnClickListener(v->engine.downloadMedia(current,col(row,0)));
    b.addView(ph);}
  }
  if(kind.equals("audio")||kind.equals("voice")){
   TextView play=tv(file.isEmpty()?"⬇ Scarica audio":"▶  Riproduci",15,ACCENT,true);
   play.setPadding(dp(4),dp(4),dp(4),dp(2));play.setClickable(true);
   play.setOnClickListener(v->{if(!file.isEmpty())playAudioRow(row);
    else engine.downloadMedia(current,col(row,0));});
   b.addView(play);
  }
  if(kind.equals("document")){
   String name=col(row,7).isEmpty()?"Documento":col(row,7);
   TextView doc=tv("📄 "+name,15,TEXT,true);doc.setMaxWidth(maxW-dp(20));doc.setSingleLine(false);doc.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
   doc.setClickable(true);
   doc.setOnClickListener(v->{if(!file.isEmpty())openLocalFile(file,col(row,8));
    else engine.downloadMedia(current,col(row,0));});
   b.addView(doc);
   String meta=(fmtSize(col(row,9))+"  "+col(row,8)).trim();
   if(!meta.isEmpty())b.addView(tv(meta,12,SUB,false));
   TextView act=tv(file.isEmpty()?"⬇ Scarica documento":"Apri documento",13,ACCENT,true);
   act.setPadding(0,dp(5),0,0);act.setClickable(true);
   act.setOnClickListener(v->{if(!file.isEmpty())openLocalFile(file,col(row,8));
    else engine.downloadMedia(current,col(row,0));});
   b.addView(act);
  }
  boolean hideText=sticker||(kind.equals("photo")&&clean.isEmpty())
    ||(kind.equals("video")&&clean.isEmpty());
  if(!clean.isEmpty()&&!hideText){
   TextView t=tv(clean,15,TEXT,false);t.setLineSpacing(0,1.15f);
   t.setMaxWidth(maxW-dp(20));t.setMinWidth(dp(52));
   t.setSingleLine(false);t.setEllipsize(null);
   t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
   t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
   t.setPadding(dp(4),dp(3),dp(4),0);
   // comandi bot toccabili nel testo
   java.util.regex.Matcher m=java.util.regex.Pattern
     .compile("/[A-Za-z0-9_]+").matcher(clean);
   if(m.find()){
    android.text.SpannableString sp=new android.text.SpannableString(clean);
    m.reset();
    while(m.find()){final String cmd=m.group();
     sp.setSpan(new android.text.style.ClickableSpan(){
      public void onClick(View v){engine.sendMessage(current,cmd);toast("Comando "+cmd+" inviato");}
      public void updateDrawState(TextPaint ds){ds.setColor(ACCENT);ds.setUnderlineText(false);}
     },m.start(),m.end(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
    t.setText(sp);t.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
   }
   b.addView(t);
  }
  addInlineButtons(b,row);
  LinearLayout meta=new LinearLayout(this);
  meta.setOrientation(LinearLayout.HORIZONTAL);
  meta.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
  meta.setMinimumWidth(dp(mine?58:34));
  TextView metaTime=tv(col(row,3),11,mine?Color.rgb(0x5A,0x8A,0x4A):SUB,false);
  metaTime.setIncludeFontPadding(false);meta.addView(metaTime);
  if(mine){View ck=new View(this){protected void onDraw(Canvas c){
    icon(c,"check",getWidth()/2f,getHeight()/2f,dp(15),ACCENT);}};
   meta.addView(ck,lpM(dp(19),dp(14),5,0,0,0));}
  LinearLayout.LayoutParams metaLp=new LinearLayout.LayoutParams(-2,-2);
  metaLp.gravity=Gravity.END;metaLp.setMargins(dp(10),dp(3),0,0);
  b.addView(meta,metaLp);
  b.setOnLongClickListener(v->{bubbleDialog(row);return true;});
  line.addView(b,new LinearLayout.LayoutParams(-2,-2));
  bubbleBox.addView(line,lpM(-1,-2,0,3,0,3));
  bubbleScroll.post(()->bubbleScroll.fullScroll(View.FOCUS_DOWN));
 }
 String unb64(String s){
  try{return new String(android.util.Base64.decode(s,
    android.util.Base64.URL_SAFE|android.util.Base64.NO_PADDING),
    java.nio.charset.StandardCharsets.UTF_8);}catch(Exception e){return "";}
 }
 void addInlineButtons(LinearLayout bubble,String[] row){
  String encoded=col(row,11);if(encoded.isEmpty())return;
  for(String line:encoded.split("\n")){
   LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);
   for(String btn:line.split("\t")){
    String[] parts=btn.split("\\.",-1);if(parts.length<3)continue;
    String label=unb64(parts[0]),type=unb64(parts[1]),data=unb64(parts[2]);
    TextView bt=tv(label,13.5f,ACCENT,true);bt.setGravity(Gravity.CENTER);bt.setSingleLine(false);bt.setEllipsize(null);
    bt.setPadding(dp(10),dp(9),dp(10),dp(9));bt.setClickable(true);
    bt.setBackground(new android.graphics.drawable.Drawable(){
     public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(Color.argb(150,255,255,255));
      c.drawRoundRect(new RectF(1,1,getBounds().width()-1,getBounds().height()-1),
       dp(10),dp(10),p);}
     public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
     public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
    bt.setOnClickListener(v->{
     if(type.equals("url"))startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(data)));
     else if(type.equals("switch")){msg.setText(data);msg.requestFocus();}
     else if(type.equals("buy"))toast("Pagamento bot non supportato in LinkLoopChat");
     else engine.clickInline(current,col(row,0),type,data);});
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
    lp.setMargins(dp(2),dp(6),dp(2),0);r.addView(bt,lp);
   }
   bubble.addView(r,new LinearLayout.LayoutParams(-1,-2));
  }
 }
 void bubbleDialog(String[] row){
  String text=col(row,1);
  String[] items={"Reagisci 👍","Reagisci ❤️","Reagisci 😂","Rispondi",
   "Modifica","Fissa in alto","Copia","Elimina"};
  listSheet("Messaggio",items,w->{
    if(w<3)engine.react(current,col(row,0),
      items[w].replace("Reagisci ","").trim());
    else if(w==3){replyTo=text;msg.requestFocus();}
    else if(w==4){
     EditText e=field("Messaggio",InputType.TYPE_CLASS_TEXT);e.setText(text);
     glassSheet("Modifica messaggio",pillField(e,null),
      new String[]{"Annulla","Salva"},
      new View.OnClickListener[]{null,x->
       engine.editMessage(current,col(row,0),e.getText().toString())});}
    else if(w==5)engine.pinMessage(current,col(row,0));
    else if(w==6){android.content.ClipboardManager cm=(android.content.ClipboardManager)
      getSystemService(CLIPBOARD_SERVICE);
     cm.setPrimaryClip(ClipData.newPlainText("LinkLoopChat",text));
     toast("Copiato");}
    else engine.deleteMessage(current,col(row,0));});
 }
 // ---------- Fogli Liquid Glass (niente dialoghi Android grigi) ----------
 Dialog glassSheet(String title,View content,String[] buttons,
                   View.OnClickListener[] actions){
  Dialog d=new Dialog(this);
  d.requestWindowFeature(Window.FEATURE_NO_TITLE);
  GlassPanel panel=new GlassPanel(30);panel.setOrientation(LinearLayout.VERTICAL);
  panel.setPadding(dp(22),dp(20),dp(22),dp(16));
  if(title!=null&&!title.isEmpty())
   panel.addView(tv(title,19,TEXT,true),lpM(-1,-2,2,0,2,12));
  if(content!=null)panel.addView(content);
  if(buttons!=null&&buttons.length>0){
   LinearLayout row=new LinearLayout(this);
   row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.END);
   for(int i=0;i<buttons.length;i++){final int idx=i;
    TextView b=tv(buttons[i],15,ACCENT,true);
    b.setPadding(dp(16),dp(11),dp(16),dp(11));b.setClickable(true);
    b.setBackground(new android.graphics.drawable.Drawable(){
     public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(Color.argb(150,255,255,255));
      c.drawRoundRect(new RectF(0,0,getBounds().width(),getBounds().height()),
       getBounds().height()/2f,getBounds().height()/2f,p);
      p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(210,255,255,255));
      c.drawRoundRect(new RectF(.5f,.5f,getBounds().width()-.5f,
       getBounds().height()-.5f),getBounds().height()/2f,
       getBounds().height()/2f,p);}
     public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
     public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
    b.setOnClickListener(v->{d.dismiss();
     if(actions!=null&&idx<actions.length&&actions[idx]!=null)
      actions[idx].onClick(v);});
    LinearLayout.LayoutParams bp=lp(-2,-2);bp.setMargins(dp(8),0,0,0);
    row.addView(b,bp);}
   panel.addView(row,lpM(-1,-2,0,14,0,0));}
  FrameLayout wrap=new FrameLayout(this);wrap.setPadding(dp(14),dp(14),dp(14),dp(14));
  wrap.addView(panel,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER));
  d.setContentView(wrap);
  if(d.getWindow()!=null){
   d.getWindow().setBackgroundDrawable(
    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
   d.getWindow().setLayout(-1,-2);
   d.getWindow().setDimAmount(.28f);}
  d.show();return d;
 }
 void listSheet(String title,String[] items,java.util.function.IntConsumer pick){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  Dialog[] holder=new Dialog[1];
  for(int i=0;i<items.length;i++){final int idx=i;
   TextView row=tv(items[i],16,TEXT,false);
   row.setPadding(dp(14),dp(13),dp(14),dp(13));row.setClickable(true);
   row.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(Color.argb(120,255,255,255));
     c.drawRoundRect(new RectF(0,dp(2),getBounds().width(),
      getBounds().height()-dp(2)),dp(16),dp(16),p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   row.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();pick.accept(idx);});
   box.addView(row,lpM(-1,-2,0,2,0,2));}
  ScrollView sv=new ScrollView(this);sv.addView(box);
  holder[0]=glassSheet(title,sv,new String[]{"Chiudi"},null);
 }
 void messageSheet(String title,String message){
  TextView m=tv(message,15,TEXT,false);m.setLineSpacing(0,1.2f);
  glassSheet(title,m,new String[]{"OK"},null);
 }
 // ---------- Info persona in stile Telegram iOS ----------
 void showInfoScreen(String[] info,boolean own){
  infoReturn=screen.equals("info")?infoReturn:screen;
  if(chatSub!=null)infoSub=chatSub.getText().toString();
  screen="info";screenBox.removeAllViews();
  ScrollView sv=new ScrollView(this);
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
  col.setPadding(dp(14),dp(12),dp(14),dp(22));
  // Hero foto a tutto schermo con nome sopra, come Telegram iOS
  FrameLayout hero=new FrameLayout(this);
  final String photo=col(info,5),name=col(info,1);
  View heroBg=new View(this){protected void onDraw(Canvas c){
   int w=getWidth(),h=getHeight();Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
   Bitmap ph=bitmapFor(photo,1100);
   Path clip=new Path();
   clip.addRoundRect(new RectF(0,0,w,h),dp(30),dp(30),Path.Direction.CW);
   c.save();c.clipPath(clip);
   if(ph!=null){p.setFilterBitmap(true);
    float scale=Math.max(w/(float)ph.getWidth(),h/(float)ph.getHeight());
    int dw=(int)(ph.getWidth()*scale),dh=(int)(ph.getHeight()*scale);
    c.drawBitmap(ph,null,new Rect((w-dw)/2,(h-dh)/2,(w+dw)/2,(h+dh)/2),p);}
   else{p.setShader(new LinearGradient(0,0,w,h,
     new int[]{ACCENT,VIOLET,Color.rgb(0xFF,0x7A,0xB6)},null,Shader.TileMode.CLAMP));
    c.drawRect(0,0,w,h,p);p.setShader(null);
    Avatar av=new Avatar(name,false,"");av.measure(dp(150),dp(150));
    av.layout(0,0,dp(150),dp(150));
    c.save();c.translate(w/2f-dp(75),h/2f-dp(95));av.draw(c);c.restore();}
   p.setShader(new LinearGradient(0,h*.45f,0,h,
    new int[]{Color.TRANSPARENT,Color.argb(165,0,0,0)},null,Shader.TileMode.CLAMP));
   c.drawRect(0,0,w,h,p);p.setShader(null);c.restore();
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));
   p.setColor(Color.argb(160,255,255,255));
   c.drawRoundRect(new RectF(.5f,.5f,w-.5f,h-.5f),dp(30),dp(30),p);}};
  hero.addView(heroBg,new FrameLayout.LayoutParams(-1,-1));
  IconBtn back=new IconBtn("back");
  back.setOnClickListener(v->{if(infoReturn.equals("list"))showChatList();
   else{showConversation(currentTitle,infoSub);engine.openChat(current);}});
  FrameLayout.LayoutParams blp=new FrameLayout.LayoutParams(dp(46),dp(46));
  blp.setMargins(dp(14),dp(14),0,0);hero.addView(back,blp);
  LinearLayout heroText=new LinearLayout(this);
  heroText.setOrientation(LinearLayout.VERTICAL);
  heroText.setPadding(dp(22),0,dp(22),dp(18));
  TextView hn=tv(name,27,Color.WHITE,true);heroText.addView(hn);
  String sub=col(info,6);
  if(!sub.isEmpty())heroText.addView(tv(sub,14.5f,Color.argb(230,255,255,255),false));
  FrameLayout.LayoutParams htp=new FrameLayout.LayoutParams(-1,-2);
  htp.gravity=Gravity.BOTTOM;hero.addView(heroText,htp);
  col.addView(hero,lp(-1,dp(400)));
  // Azioni in vetro: chiama / video / silenzia / cerca / altro (bot: comandi)
  GlassPanel actions=new GlassPanel(28);actions.setOrientation(LinearLayout.HORIZONTAL);
  actions.setPadding(dp(10),dp(12),dp(10),dp(10));
  boolean bot=col(info,7).equals("bot")||currentType.equals("bot");
  String[][] acts=bot?new String[][]{{"chat","Comandi"},{"search","Cerca"},
    {"bell","Silenzia"},{"dots","Altro"}}
   :new String[][]{{"phone","Chiama"},{"video","Video"},{"bell","Silenzia"},
    {"search","Cerca"},{"dots","Altro"}};
  for(String[] a:acts){
   LinearLayout cell=new LinearLayout(this);cell.setOrientation(LinearLayout.VERTICAL);
   cell.setGravity(Gravity.CENTER_HORIZONTAL);cell.setClickable(true);
   IconBtn ib=new IconBtn(a[0]);ib.glyphDp=24f;
   ib.setOnClickListener(v->infoAction(a[1],bot));
   cell.addView(ib,lp(dp(52),dp(52)));
   TextView lab=tv(a[1],12,ICON,false);lab.setGravity(Gravity.CENTER);
   cell.addView(lab,lpM(-1,-2,0,3,0,0));
   cell.setOnClickListener(v->infoAction(a[1],bot));
   actions.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}
  col.addView(actions,lpM(-1,-2,0,14,0,0));
  // Card info in vetro
  GlassPanel card=new GlassPanel(28);card.setOrientation(LinearLayout.VERTICAL);
  card.setPadding(dp(20),dp(8),dp(20),dp(8));
  boolean any=false;
  if(!col(info,3).isEmpty()){addInfoRow(card,"cellulare",col(info,3));any=true;}
  if(!col(info,2).isEmpty()){addInfoRow(card,"username","@"+col(info,2));any=true;}
  if(!col(info,9).isEmpty()){addInfoRow(card,"info",col(info,9));any=true;}
  if(!col(info,4).isEmpty()){addInfoRow(card,bot?"descrizione":"bio",col(info,4));any=true;}
  if(!any)addInfoRow(card,"info","Nessuna informazione pubblica");
  col.addView(card,lpM(-1,-2,0,14,0,0));
  // Schede media con conteggi veri dai messaggi caricati
  if(!own){
   int media=0,files=0,voice=0,links=0,gifs=0;
   for(String[] r:currentMessages){String k=col(r,4);
    if(k.equals("photo")||k.equals("video"))media++;
    else if(k.equals("document"))files++;
    else if(k.equals("voice")||k.equals("audio"))voice++;
    else if(k.equals("animation"))gifs++;
    if(col(r,1).contains("http"))links++;}
   GlassPanel tabs=new GlassPanel(24);tabs.setOrientation(LinearLayout.HORIZONTAL);
   tabs.setPadding(dp(8),dp(10),dp(8),dp(10));
   String[][] tt={{"Media",media+""},{"File",files+""},{"Vocali",voice+""},
    {"Link",links+""},{"GIF",gifs+""}};
   for(String[] x:tt){LinearLayout cell=new LinearLayout(this);
    cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);
    TextView a=tv(x[0],13.5f,ACCENT,true);a.setGravity(Gravity.CENTER);
    TextView b=tv(x[1],12,SUB,false);b.setGravity(Gravity.CENTER);
    cell.addView(a);cell.addView(b);
    tabs.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}
   col.addView(tabs,lpM(-1,-2,0,14,0,0));}
  sv.addView(col);screenBox.addView(sv,new LinearLayout.LayoutParams(-1,-1));
 }
 void addInfoRow(LinearLayout card,String label,String value){
  if(card.getChildCount()>0){
   View hair=new View(this);hair.setBackgroundColor(HAIR);
   card.addView(hair,lp(-1,Math.max(1,dp(.7f))));}
  LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.VERTICAL);
  row.setPadding(0,dp(11),0,dp(11));
  row.addView(tv(label,12.5f,SUB,false));
  TextView v=tv(value,16,ACCENT,false);v.setLineSpacing(0,1.18f);
  row.addView(v,lpM(-1,-2,0,2,0,0));
  row.setClickable(true);
  row.setOnClickListener(x->{android.content.ClipboardManager cm=
    (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
   cm.setPrimaryClip(ClipData.newPlainText("LinkLoopChat",value));
   toast("Copiato");});
  card.addView(row);
 }
 void infoAction(String a,boolean bot){
  if(a.equals("Comandi"))botCommandsDialog();
  else if(a.equals("Cerca")){showConversation(currentTitle,infoSub);
   engine.openChat(current);searchDialog();}
  else if(a.equals("Chiama")||a.equals("Video"))
   messageSheet(a,"Le chiamate Telegram non sono ancora supportate in LinkLoopChat.");
  else if(a.equals("Silenzia"))toast("Notifiche: impostazione in arrivo");
  else chatMenuDialog();
 }
 // ---------- Picker Nexiquar Cloud diretto ----------
 void cloudPicker(){
  if(cloud!=null&&cloud.loggedIn()){cloudList();return;}
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  box.addView(tv("Accedi con il tuo account Nexiquar: scegli il file qui "
   +"e parte subito in chat, senza scaricarlo a mano.",14,SUB,false),
   lpM(-1,-2,2,0,2,14));
  EditText user=field("ID utente o email Nexiquar",InputType.TYPE_CLASS_TEXT);
  String saved=getSharedPreferences("linkloop",MODE_PRIVATE)
   .getString("cloudUser","");
  user.setText(saved);
  EditText pass=field("Password Nexiquar",
   InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  box.addView(tv("ID utente Nexiquar",12.5f,SUB,true),lpM(-1,-2,2,0,0,6));
  box.addView(pillField(user,"person"),lp(-1,dp(50)));
  box.addView(tv("Password",12.5f,SUB,true),lpM(-1,-2,2,14,0,6));
  box.addView(pillField(pass,null),lp(-1,dp(50)));
  TextView err=tv("",13,Color.rgb(0xD9,0x2C,0x2C),false);
  box.addView(err,lpM(-1,-2,2,10,2,0));
  Dialog[] holder=new Dialog[1];
  holder[0]=glassSheet("☁️ Nexiquar Cloud",box,
   new String[]{"Annulla","Accedi e scegli"},
   new View.OnClickListener[]{null,v->{
    String u=user.getText().toString().trim(),pw=pass.getText().toString();
    if(u.isEmpty()||pw.isEmpty()){toast("Inserisci ID e password Nexiquar");
     cloudPicker();return;}
    toast("Accesso a Nexiquar Cloud…");
    new Thread(()->{try{
      DriveClient dc=new DriveClient();dc.login(u,pw);cloud=dc;cloudFolder=null;
      getSharedPreferences("linkloop",MODE_PRIVATE).edit()
       .putString("cloudUser",u).apply();
      runOnUiThread(this::cloudList);
     }catch(Exception e){runOnUiThread(()->
      messageSheet("Nexiquar Cloud","Accesso non riuscito: "+e.getMessage()));}
    }).start();}});
 }
 String cloudStr(Map<String,Object> it,String k){
  Object v=it.get(k);return v==null?"":String.valueOf(v);}
 void cloudList(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  EditText q=field("Cerca in Nexiquar Cloud",InputType.TYPE_CLASS_TEXT);
  box.addView(pillField(q,"search"),lpM(-1,dp(48),0,0,0,10));
  if(cloudFolder!=null){
   TextView up=tv("‹  Indietro",15,ACCENT,true);
   up.setPadding(dp(6),dp(8),dp(6),dp(8));up.setClickable(true);
   up.setOnClickListener(v->{cloudFolder=cloudParent(cloudFolder);
    if(cloudDlg!=null)cloudDlg.dismiss();cloudList();});
   box.addView(up);}
  LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);
  ScrollView sv=new ScrollView(this);sv.addView(rows);
  box.addView(sv,lp(-1,dp(420)));
  Runnable render=()->{
   rows.removeAllViews();
   String needle=q.getText().toString().trim().toLowerCase(Locale.ITALIAN);
   List<Map<String,Object>> items=new ArrayList<>();
   for(Map<String,Object> it:cloud.miei()){
    if(Boolean.TRUE.equals(it.get("cestinato")))continue;
    boolean folder=cloudStr(it,"tipo").equals("cartella");
    if(needle.isEmpty()){
     String parent=cloudStr(it,"genitore");
     if(cloudFolder==null?!parent.isEmpty()&&!parent.equals("root")
        :!parent.equals(cloudFolder))continue;
    }else if(folder||!cloudStr(it,"nome").toLowerCase(Locale.ITALIAN)
        .contains(needle))continue;
    items.add(it);}
   items.sort((a,b)->{
    boolean fa=cloudStr(a,"tipo").equals("cartella");
    boolean fb=cloudStr(b,"tipo").equals("cartella");
    if(fa!=fb)return fa?-1:1;
    return cloudStr(a,"nome").compareToIgnoreCase(cloudStr(b,"nome"));});
   if(items.isEmpty())rows.addView(tv(needle.isEmpty()
     ?"Nessun file qui. Carica file da Nexiquar Drive e li trovi subito."
     :"Nessun file trovato.",14.5f,SUB,false),lpM(-1,-2,10,16,10,16));
   for(Map<String,Object> it:items){
    boolean folder=cloudStr(it,"tipo").equals("cartella");
    LinearLayout row=new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setClickable(true);
    row.setBackground(new android.graphics.drawable.Drawable(){
     public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(Color.argb(125,255,255,255));
      c.drawRoundRect(new RectF(0,dp(2),getBounds().width(),
       getBounds().height()-dp(2)),dp(17),dp(17),p);
      p.setStyle(Paint.Style.STROKE);p.setColor(Color.argb(190,255,255,255));
      c.drawRoundRect(new RectF(.5f,dp(2.5f),getBounds().width()-.5f,
       getBounds().height()-dp(2.5f)),dp(17),dp(17),p);}
     public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
     public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
    View ic=new View(this){protected void onDraw(Canvas c){
     icon(c,folder?"folder":"file",getWidth()/2f,getHeight()/2f,dp(26),
      folder?Color.rgb(0xF5,0xA6,0x23):ACCENT);}};
    row.addView(ic,lp(dp(40),dp(40)));
    LinearLayout texts=new LinearLayout(this);
    texts.setOrientation(LinearLayout.VERTICAL);texts.setPadding(dp(10),0,0,0);
    TextView nm=tv(cloudStr(it,"nome"),15.5f,TEXT,true);
    nm.setSingleLine(true);nm.setEllipsize(TextUtils.TruncateAt.END);
    texts.addView(nm);
    String meta=folder?"Cartella":(fmtSize(String.valueOf(
      (long)Double.parseDouble(cloudStr(it,"size").isEmpty()?"0"
        :cloudStr(it,"size"))))+"  "+cloudStr(it,"mime")).trim();
    texts.addView(tv(meta,12.5f,SUB,false));
    row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
    if(!folder)row.addView(tv("Invia",14,ACCENT,true));
    row.setOnClickListener(v->{
     if(folder){cloudFolder=cloudStr(it,"id");
      if(cloudDlg!=null)cloudDlg.dismiss();cloudList();}
     else cloudSend(it);});
    rows.addView(row,lpM(-1,-2,0,3,0,3));}};
  render.run();
  q.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){render.run();}
   public void afterTextChanged(Editable s){}});
  cloudDlg=glassSheet("☁️ Nexiquar Cloud",box,new String[]{"Chiudi"},null);
 }
 String cloudParent(String folderId){
  for(Map<String,Object> it:cloud.miei())
   if(cloudStr(it,"id").equals(folderId)){
    String p=cloudStr(it,"genitore");
    return p.isEmpty()||p.equals("root")?null:p;}
  return null;
 }
 void cloudSend(Map<String,Object> item){
  if(cloudDlg!=null)cloudDlg.dismiss();
  String name=cloudStr(item,"nome");
  toast("Preparo "+name+" da Nexiquar Cloud…");
  new Thread(()->{try{
    byte[] bytes=cloud.download(item,null);
    String safe=name.replaceAll("[^A-Za-z0-9._-]+","_");
    if(safe.isEmpty())safe="file";
    File out=new File(getCacheDir(),"cloud-"+System.currentTimeMillis()+"-"+safe);
    try(FileOutputStream os=new FileOutputStream(out)){os.write(bytes);}
    String mime=cloudStr(item,"mime");
    String kind=mime.startsWith("image/")?"photo"
     :mime.startsWith("video/")?"video"
     :mime.startsWith("audio/")?"audio":"document";
    runOnUiThread(()->{engine.sendFile(current,out.getAbsolutePath(),kind);
     toast(name+" inviato in chat ✓");});
   }catch(Exception e){runOnUiThread(()->
    messageSheet("Nexiquar Cloud","Invio non riuscito: "+e.getMessage()));}
  }).start();
 }
 void attachDialog(){
  String[] items={"☁️ Nexiquar Cloud","🖼 Foto","🎬 Video","📄 Documento",
   "🎵 Audio","📍 Posizione","📊 Sondaggio","👤 Contatto"};
  listSheet("Allega",items,w->{
    if(w==0)cloudPicker();
    else if(w==5)shareLocation();
    else if(w==6)pollDialog();
    else if(w==7)shareContact();
    else pick(items[w],w==1?"image/*":w==2?"video/*":w==4?"audio/*":"*/*");});
 }
 void pick(String label,String type){
  pendingAttach=label.contains("Foto")?"photo":label.contains("Video")?"video"
    :label.contains("Audio")?"audio":"document";
  Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
  i.setType(type);i.addCategory(Intent.CATEGORY_OPENABLE);
  startActivityForResult(i,42);
 }
 protected void onActivityResult(int req,int res,Intent data){
  super.onActivityResult(req,res,data);
  if(req!=42||res!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  new Thread(()->{
   try{
    String name="file";
    try(android.database.Cursor cur=getContentResolver().query(uri,null,null,null,null)){
     if(cur!=null&&cur.moveToFirst()){
      int idx=cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
      if(idx>=0&&cur.getString(idx)!=null)name=cur.getString(idx);}}
    File out=new File(getCacheDir(),"send-"+System.currentTimeMillis()+"-"+name);
    try(InputStream in=getContentResolver().openInputStream(uri);
        OutputStream os=new FileOutputStream(out)){
     byte[] buf=new byte[8192];int n;
     while((n=in.read(buf))>0)os.write(buf,0,n);}
    runOnUiThread(()->engine.sendFile(current,out.getAbsolutePath(),pendingAttach));
   }catch(Exception e){runOnUiThread(()->toast("Allegato non letto: "+e.getMessage()));}
  }).start();
 }
 void shareLocation(){
  if(checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
      !=android.content.pm.PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION},7);
   toast("Consenti la posizione e riprova");return;}
  android.location.LocationManager lm=(android.location.LocationManager)
    getSystemService(LOCATION_SERVICE);
  android.location.Location loc=null;
  for(String provider:lm.getProviders(true)){
   android.location.Location x=lm.getLastKnownLocation(provider);
   if(x!=null&&(loc==null||x.getTime()>loc.getTime()))loc=x;}
  if(loc==null){toast("Posizione non disponibile");return;}
  engine.sendMessage(current,"📍 Posizione\nhttps://maps.google.com/?q="
    +loc.getLatitude()+","+loc.getLongitude());
 }
 void shareContact(){
  if(profileData==null){engine.requestProfile();toast("Carico il tuo profilo…");return;}
  engine.sendMessage(current,"👤 "+col(profileData,1)
    +(col(profileData,2).isEmpty()?"":"\n@"+col(profileData,2))
    +(col(profileData,3).isEmpty()?"":"\n"+col(profileData,3)));
 }
 void pollDialog(){
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  EditText q=field("Domanda",InputType.TYPE_CLASS_TEXT);
  q.setText("Quale opzione preferisci?");
  EditText opts=field("Opzioni separate da virgola",InputType.TYPE_CLASS_TEXT);
  opts.setText("Sì, No");
  box.addView(pillField(q,null),lp(-1,dp(50)));
  box.addView(pillField(opts,null),lpM(-1,dp(50),0,12,0,0));
  glassSheet("📊 Sondaggio",box,new String[]{"Annulla","Invia"},
   new View.OnClickListener[]{null,w->engine.sendMessage(current,
     "📊 Sondaggio: "+q.getText()+"\n"
     +opts.getText().toString().replace(",","  ·  "))});
 }

 // ---------- Sticker animati veri ----------
 View stickerView(String file,String thumb,String format,int sizePx){
  String f=format==null?"":format;
  // video sticker WebM: riproduzione in loop senza audio
  if((f.equals("video")||file.endsWith(".webm"))&&!file.isEmpty()){
   TextureView tvv=new TextureView(this);
   tvv.setLayoutParams(lp(sizePx,sizePx));
   tvv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
    MediaPlayer mp=null;
    public void onSurfaceTextureAvailable(SurfaceTexture st,int w,int h){
     try{mp=new MediaPlayer();mp.setDataSource(file);
      mp.setSurface(new Surface(st));mp.setLooping(true);
      mp.setVolume(0,0);mp.prepareAsync();
      mp.setOnPreparedListener(MediaPlayer::start);
     }catch(Exception ignored){}}
    public void onSurfaceTextureSizeChanged(SurfaceTexture st,int w,int h){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture st){
     if(mp!=null){try{mp.stop();}catch(Exception ignored){}mp.release();}
     return true;}
    public void onSurfaceTextureUpdated(SurfaceTexture st){}});
   return tvv;
  }
  // WebP animato (e statico): AnimatedImageDrawable anima davvero
  String img=!file.isEmpty()&&!file.endsWith(".tgs")?file:thumb;
  if(!img.isEmpty()&&Build.VERSION.SDK_INT>=28){
   try{
    ImageDecoder.Source src=ImageDecoder.createSource(new File(img));
    Drawable dr=ImageDecoder.decodeDrawable(src);
    ImageView iv=new ImageView(this);iv.setImageDrawable(dr);
    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
    iv.setLayoutParams(lp(sizePx,sizePx));
    if(dr instanceof AnimatedImageDrawable){
     AnimatedImageDrawable ad=(AnimatedImageDrawable)dr;
     ad.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);ad.start();}
    return iv;
   }catch(Exception ignored){}
  }
  ImageView iv=mediaImage(img,sizePx,sizePx);
  if(iv!=null){iv.setLayoutParams(lp(sizePx,sizePx));
   iv.setScaleType(ImageView.ScaleType.FIT_CENTER);}
  return iv;
 }
 // Pannello sticker: Salvati / Recenti / Pacchetti + emoji
 void stickerPanel(){
  engine.requestStickerSets();engine.requestSavedStickers();
  engine.requestRecentStickers();
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  LinearLayout tabs=new LinearLayout(this);tabs.setOrientation(LinearLayout.HORIZONTAL);
  String[] names={"Salvati","Recenti","Pacchetti","Emoji"};
  LinearLayout content=new LinearLayout(this);
  content.setOrientation(LinearLayout.VERTICAL);
  Dialog[] holder=new Dialog[1];
  Runnable[] renders=new Runnable[4];
  for(int i=0;i<names.length;i++){final int idx=i;
   TextView tab=tv(names[i],14,ACCENT,true);tab.setGravity(Gravity.CENTER);
   tab.setPadding(dp(8),dp(10),dp(8),dp(10));tab.setClickable(true);
   tab.setOnClickListener(v->renders[idx].run());
   tabs.addView(tab,new LinearLayout.LayoutParams(0,-2,1));}
  box.addView(tabs);
  ScrollView sv=new ScrollView(this);sv.addView(content);
  box.addView(sv,lp(-1,dp(430)));
  renders[0]=()->renderStickerGrid(content,"saved",holder);
  renders[1]=()->renderStickerGrid(content,"recent",holder);
  renders[2]=()->renderStickerSets(content,holder);
  renders[3]=()->{content.removeAllViews();
   String[] items={"😀","😂","❤️","👍","🔥","🎉","😮","😢","🙏","👏","🤔","😎",
    "🥰","😴","🤯","🥳","😇","🙃","💯","✨","🎵","⚽","🍕","🚀"};
   LinearLayout row=null;
   for(int i=0;i<items.length;i++){
    if(i%6==0){row=new LinearLayout(this);
     row.setOrientation(LinearLayout.HORIZONTAL);content.addView(row);}
    final String e=items[i];
    TextView cell=tv(e,30,TEXT,false);cell.setGravity(Gravity.CENTER);
    cell.setPadding(0,dp(8),0,dp(8));cell.setClickable(true);
    cell.setOnClickListener(v->{msg.setText(msg.getText().toString()+e);
     if(holder[0]!=null)holder[0].dismiss();});
    row.addView(cell,new LinearLayout.LayoutParams(0,-2,1));}};
  renders[0].run();
  holder[0]=glassSheet("Sticker",box,new String[]{"Chiudi"},null);
  stickerPanelContent=content;stickerPanelHolder=holder;stickerPanelRenders=renders;
 }
 LinearLayout stickerPanelContent=null;Dialog[] stickerPanelHolder=null;
 Runnable[] stickerPanelRenders=null;String stickerPanelScope="saved";
 void renderStickerGrid(LinearLayout content,String scope,Dialog[] holder){
  stickerPanelScope=scope;
  content.removeAllViews();
  List<String[]> stickers=stickersByScope.get(scope);
  if(stickers==null||stickers.isEmpty()){
   content.addView(tv(scope.equals("saved")
     ?"Nessuno sticker salvato. Tocca uno sticker in chat e salvalo, "
      +"oppure apri un pacchetto."
     :"Carico gli sticker da Telegram…",14.5f,SUB,false),lpM(-1,-2,10,16,10,16));
   return;}
  LinearLayout row=null;
  for(int i=0;i<stickers.size();i++){
   if(i%4==0){row=new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);content.addView(row);}
   String[] st=stickers.get(i);
   View cell=stickerView(col(st,2),col(st,3),col(st,4),dp(78));
   if(cell==null)cell=tv(col(st,1).isEmpty()?"Sticker":col(st,1),28,TEXT,false);
   cell.setLayoutParams(new LinearLayout.LayoutParams(0,dp(84),1));
   cell.setClickable(true);
   cell.setOnClickListener(v->{engine.sendSticker(current,col(st,0));
    if(holder[0]!=null)holder[0].dismiss();});
   cell.setOnLongClickListener(v->{
    listSheet("Sticker",new String[]{"Salva nei preferiti",
      "Rimuovi dai preferiti","Apri pacchetto"},w->{
      if(w==0){engine.toggleFavoriteSticker(col(st,0),true);
       toast("Sticker salvato ⭐");}
      else if(w==1){engine.toggleFavoriteSticker(col(st,0),false);
       toast("Rimosso dai salvati");}
      else stickerPackSheet(col(st,5),col(st,0));});
    return true;});
   row.addView(cell);}
 }
 void renderStickerSets(LinearLayout content,Dialog[] holder){
  stickerPanelScope="sets";
  content.removeAllViews();
  if(stickerSets.isEmpty()){
   content.addView(tv("Carico i pacchetti da Telegram…",14.5f,SUB,false),
    lpM(-1,-2,10,16,10,16));return;}
  for(String[] set:stickerSets){
   LinearLayout row=new LinearLayout(this);
   row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
   row.setPadding(dp(12),dp(9),dp(12),dp(9));row.setClickable(true);
   row.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(Color.argb(190,255,255,255));
     c.drawRoundRect(new RectF(0,dp(2),getBounds().width(),
      getBounds().height()-dp(2)),dp(18),dp(18),p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   View thumb=stickerView("",col(set,4),"static",dp(52));
   if(thumb==null)thumb=tv("🎨",26,TEXT,false);
   row.addView(thumb,lp(dp(56),dp(56)));
   LinearLayout texts=new LinearLayout(this);
   texts.setOrientation(LinearLayout.VERTICAL);texts.setPadding(dp(12),0,0,0);
   TextView nm=tv(col(set,1),16,TEXT,true);
   nm.setSingleLine(true);nm.setEllipsize(TextUtils.TruncateAt.END);
   texts.addView(nm);
   texts.addView(tv(col(set,3)+" sticker",13,SUB,false));
   row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
   row.setOnClickListener(v->{
    engine.requestStickerSet(col(set,0));
    renderStickerGrid(content,col(set,0),holder);});
   content.addView(row,lpM(-1,-2,0,3,0,3));}
 }
 void stickerPackSheet(String setId,String stickerId){
  if(setId==null||setId.isEmpty()){
   messageSheet("Sticker","Pacchetto non disponibile per questo sticker.");
   return;}
  engine.requestStickerSet(setId);
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  String title="Pacchetto sticker";
  for(String[] set:stickerSets)if(col(set,0).equals(setId))title=col(set,1);
  LinearLayout content=new LinearLayout(this);
  content.setOrientation(LinearLayout.VERTICAL);
  ScrollView sv=new ScrollView(this);sv.addView(content);
  box.addView(sv,lp(-1,dp(400)));
  Dialog[] holder=new Dialog[1];
  renderStickerGrid(content,setId,holder);
  holder[0]=glassSheet(title,box,
   new String[]{"⭐ Salva sticker","Aggiungi pacchetto","Chiudi"},
   new View.OnClickListener[]{
    v->{if(stickerId!=null&&!stickerId.isEmpty()){
      engine.toggleFavoriteSticker(stickerId,true);
      toast("Sticker salvato ⭐");}},
    v->{engine.installStickerSet(setId);
     toast("Pacchetto aggiunto ai tuoi sticker ✓");},null});
  stickerPanelContent=content;stickerPanelHolder=holder;
  stickerPanelScope=setId;
 }
 void emojiDialog(){stickerPanel();}
 void voice(IconBtn mic){
  if(!recording){
   if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
       !=android.content.pm.PackageManager.PERMISSION_GRANTED){
    requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},8);
    toast("Consenti il microfono e riprova");return;}
   try{
    voiceFile=new File(getCacheDir(),"voice-"+System.currentTimeMillis()+".m4a");
    recorder=new MediaRecorder();
    recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
    recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
    recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
    recorder.setOutputFile(voiceFile.getAbsolutePath());
    recorder.prepare();recorder.start();recording=true;
    mic.active=true;mic.invalidate();toast("Registrazione… tocca di nuovo per inviare");
   }catch(Exception e){toast("Microfono non avviato: "+e.getMessage());}
  }else{
   try{recorder.stop();}catch(Exception ignored){}
   recorder.release();recorder=null;recording=false;mic.active=false;mic.invalidate();
   if(voiceFile!=null&&voiceFile.length()>0)
    engine.sendFile(current,voiceFile.getAbsolutePath(),"voice");
  }
 }
 void searchDialog(){
  EditText q=field("Cerca nei messaggi",InputType.TYPE_CLASS_TEXT);
  glassSheet("Cerca",pillField(q,"search"),new String[]{"Annulla","Cerca"},
   new View.OnClickListener[]{null,w->{
    String needle=q.getText().toString().toLowerCase(Locale.ITALIAN);
    List<String> found=new ArrayList<>();
    for(String[] row:currentMessages)
     if(col(row,1).toLowerCase(Locale.ITALIAN).contains(needle))
      found.add(col(row,3)+"  "+col(row,1));
    if(found.isEmpty())messageSheet("Cerca","Nessun risultato");
    else listSheet("Risultati ("+found.size()+")",
      found.toArray(new String[0]),x->{});}});
 }
 void chatInfoDialog(){
  engine.requestChatInfo(current);
  String[] info=chatInfoData.get(current);
  if(info==null){
   for(String[] c:chatData)if(c[0].equals(current))
    info=new String[]{c[0],c[1],"","","",c.length>6?c[6]:"",
      c.length>8?c[8]:"",c.length>7?c[7]:"","",""};
  }
  if(info==null)info=new String[]{current,currentTitle,"","","","","",currentType,"",""};
  showInfoScreen(info,false);
 }
 void chatMenuDialog(){
  List<String> items=new ArrayList<>();
  items.add("Info");
  if(currentForum)items.add("Sezioni");
  if(currentType.equals("bot"))items.add("Comandi bot");
  if(publicOpened)items.add(currentType.equals("channel")
    ?"Unisciti al canale":"Unisciti al gruppo");
  items.add("Cerca nei messaggi");
  listSheet(currentTitle,items.toArray(new String[0]),w->{
   String it=items.get(w);
   if(it.equals("Info"))chatInfoDialog();
   else if(it.equals("Sezioni")){currentTopic="";currentTopicTitle="";
    renderTopicChips();showTopicList();}
   else if(it.equals("Comandi bot"))botCommandsDialog();
   else if(it.startsWith("Unisciti")){engine.joinChat(current);
    toast("Iscrizione inviata a Telegram ✓");}
   else searchDialog();});
 }
 void botCommandsDialog(){
  engine.requestChatInfo(current);
  String[] info=chatInfoData.get(current);
  String commands=info==null?"":col(info,8);
  if(commands.isEmpty()){
   messageSheet("Comandi bot","Carico i comandi del bot da Telegram… "
     +"Riapri tra un attimo, oppure scrivi / nel campo messaggio.");return;}
  String[] lines=commands.split("\n");
  String[] labels=new String[lines.length];
  for(int i=0;i<lines.length;i++){
   String[] parts=lines[i].split("\t",2);
   labels[i]=parts[0]+(parts.length>1&&!parts[1].isEmpty()?" — "+parts[1]:"");}
  listSheet("Comandi bot",labels,w->{
    String cmd=lines[w].split("\t",2)[0];
    engine.sendMessage(current,cmd);toast("Comando "+cmd+" inviato");});
 }
 void contactsDialog(){
  engine.requestContacts();
  LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  if(contactsData.isEmpty())
   box.addView(tv("Carico i contatti da Telegram…",15,SUB,false),
     lpM(-1,-2,10,16,10,16));
  Dialog[] holder=new Dialog[1];
  for(String[] contact:contactsData){
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
   row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(9),dp(12),dp(9));
   row.setClickable(true);
   row.setBackground(new android.graphics.drawable.Drawable(){
    public void draw(Canvas c){Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
     p.setColor(Color.argb(125,255,255,255));
     c.drawRoundRect(new RectF(0,dp(2),getBounds().width(),
      getBounds().height()-dp(2)),dp(19),dp(19),p);}
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}});
   Avatar av=new Avatar(col(contact,1),col(contact,5).equals("in linea"),col(contact,4));
   row.addView(av,lp(dp(52),dp(52)));
   LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
   texts.setPadding(dp(13),0,0,0);
   texts.addView(tv(col(contact,1),16,TEXT,true));
   String sub=!col(contact,2).isEmpty()?"@"+col(contact,2)
     :!col(contact,3).isEmpty()?col(contact,3):col(contact,5);
   if(!sub.isEmpty())texts.addView(tv(sub,13,SUB,false));
   row.addView(texts,new LinearLayout.LayoutParams(0,-2,1));
   row.setOnClickListener(v->{if(holder[0]!=null)holder[0].dismiss();
    engine.openContact(col(contact,0));});
   box.addView(row,lpM(-1,-2,0,3,0,3));
  }
  ScrollView sv=new ScrollView(this);sv.addView(box);
  holder[0]=glassSheet("Contatti",sv,new String[]{"Chiudi"},null);
 }
 void profileDialog(){
  engine.requestProfile();
  if(profileData==null){
   messageSheet("Profilo","Carico il tuo profilo da Telegram…");return;}
  showInfoScreen(profileData,true);
 }
 void settingsDialog(){
  engine.requestProfile();
  String who=profileData==null?"Account Telegram collegato"
    :col(profileData,1)+(col(profileData,2).isEmpty()?"":"  @"+col(profileData,2));
  String[] items={who,"Profilo","Contatti","☁️ Nexiquar Cloud: "
    +(cloud!=null&&cloud.loggedIn()?"collegato":"accedi"),
   "Aspetto: Liquid Glass","Lingua: Italiano","Esci dall'account"};
  listSheet("Impostazioni",items,w->{
   if(w==1)profileDialog();else if(w==2)contactsDialog();
   else if(w==3)cloudPicker();
   else if(w==6)glassSheet("Esci",
     tv("Vuoi uscire dal tuo account Telegram in LinkLoopChat?",15,TEXT,false),
     new String[]{"Annulla","Esci"},
     new View.OnClickListener[]{null,x->engine.logout()});});
 }
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 public void onBackPressed(){
  if(screen.equals("chat")&&currentForum&&!currentTopic.isEmpty()){
   currentTopic="";currentTopicTitle="";renderTopicChips();showTopicList();}
  else if(screen.equals("chat"))showChatList();
  else if(screen.equals("info")){if(infoReturn.equals("list"))showChatList();
   else{showConversation(currentTitle,infoSub);engine.openChat(current);}}
  else super.onBackPressed();}
 protected void onDestroy(){
  if(player!=null)player.release();
  if(recorder!=null)recorder.release();
  super.onDestroy();}
 public void onState(TelegramEngine.State s,String m){
  runOnUiThread(()->{if(status!=null)status.setText(m);
   if(s==TelegramEngine.State.READY){engine.requestProfile();showChatList();}
   else if(s==TelegramEngine.State.NEED_PHONE&&screen.equals("list"))showLogin();});
 }
 public void onChats(List<String[]> c){
  runOnUiThread(()->{chatData=new ArrayList<>(c);renderChats();
   if(screen.equals("chat")){
    for(String[] row:chatData)if(row[0].equals(current)){
     if(chatSub!=null)chatSub.setText(subFor(row));
     if(headerAvatar!=null){headerAvatar.photoPath=row.length>6?row[6]:"";
      headerAvatar.online=flag(row,'o');headerAvatar.invalidate();}
    }}});}
 public void onMessages(String chat,List<String[]> m){
  runOnUiThread(()->{
   if(!chat.equals(current)||bubbleBox==null)return;
   if(currentForum&&currentTopic.isEmpty()){showTopicList();return;}
   currentMessages=new ArrayList<>(m);
   bubbleBox.removeAllViews();addDatePill();
   for(String[] row:m)addBubble(row);});
 }
 public void onContacts(List<String[]> c){
  runOnUiThread(()->contactsData=new ArrayList<>(c));}
 public void onProfile(String[] profile){
  runOnUiThread(()->profileData=profile);}
 public void onChatInfo(String chat,String[] info){
  runOnUiThread(()->{chatInfoData.put(chat,info);
   if(chat.equals(current)){
    if(chatSub!=null&&!col(info,6).isEmpty())chatSub.setText(col(info,6));
    if(headerAvatar!=null){headerAvatar.photoPath=col(info,5);headerAvatar.invalidate();}
    if(screen.equals("info"))showInfoScreen(info,false);
   }});}
 public void onNavigateChat(String chat,String title){
  runOnUiThread(()->{current=chat;currentTitle=title;
   if(currentType==null||currentType.isEmpty())currentType="private";
   showConversation(title,"");});}
 public void onStickerSets(List<String[]> sets){
  runOnUiThread(()->{stickerSets=new ArrayList<>(sets);
   if(stickerPanelContent!=null&&stickerPanelScope.equals("sets")
      &&stickerPanelHolder!=null&&stickerPanelHolder[0]!=null
      &&stickerPanelHolder[0].isShowing())
    renderStickerSets(stickerPanelContent,stickerPanelHolder);});}
 public void onStickers(String scope,List<String[]> stickers){
  runOnUiThread(()->{stickersByScope.put(scope,new ArrayList<>(stickers));
   if(stickerPanelContent!=null&&scope.equals(stickerPanelScope)
      &&stickerPanelHolder!=null&&stickerPanelHolder[0]!=null
      &&stickerPanelHolder[0].isShowing())
    renderStickerGrid(stickerPanelContent,scope,stickerPanelHolder);});}
 public void onTopics(String chat,List<String[]> topics){
  runOnUiThread(()->{if(!chat.equals(current))return;
   topicsData=new ArrayList<>(topics);currentForum=true;
   renderTopicChips();
   if(screen.equals("chat")&&currentTopic.isEmpty())showTopicList();});}
 public void onPublicChats(List<String[]> chats){
  runOnUiThread(()->{publicChats=new ArrayList<>(chats);renderChats();});}
 public void onNotice(String message){
  runOnUiThread(()->{
   if(message.startsWith("URL:"))
    startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(message.substring(4))));
   else toast(message);});}
 /** Provider per aprire documenti/media scaricati da TDLib con altre app. */
 public static class FileProvider extends ContentProvider{
  public boolean onCreate(){return true;}
  public android.database.Cursor query(Uri u,String[] p,String s,String[] a,String o){return null;}
  public String getType(Uri u){
   String path=Uri.decode(u.getPath()==null?"":u.getPath());
   String ext=android.webkit.MimeTypeMap.getFileExtensionFromUrl(path);
   String mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
   return mime==null?"*/*":mime;}
  public Uri insert(Uri u,ContentValues v){return null;}
  public int delete(Uri u,String s,String[] a){return 0;}
  public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
  public android.os.ParcelFileDescriptor openFile(Uri u,String mode)
      throws FileNotFoundException{
   String path=Uri.decode(u.getPath()==null?"":u.getPath());
   File f=new File(path);
   try{
    String canonical=f.getCanonicalPath();
    String files=getContext().getFilesDir().getCanonicalPath();
    String cache=getContext().getCacheDir().getCanonicalPath();
    if(!canonical.startsWith(files)&&!canonical.startsWith(cache))
     throw new FileNotFoundException("Percorso non consentito");
   }catch(IOException e){throw new FileNotFoundException(e.getMessage());}
   return android.os.ParcelFileDescriptor.open(f,
     android.os.ParcelFileDescriptor.MODE_READ_ONLY);}
 }
}
