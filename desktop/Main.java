package app.nexiquar.linkloopchat;
import javax.swing.*;import javax.swing.border.*;import java.awt.*;import java.awt.event.*;
import java.awt.geom.*;import java.awt.image.BufferedImage;import java.io.*;import java.util.*;
import javax.imageio.ImageIO;
import app.nexiquar.linkloopchat.cloud.*;

/** LinkLoopChat desktop (Linux/Windows) — client Telegram non ufficiale Nexiquar.
 *  Design system in DESIGN.md (specifica tipo Figma): layout del Telegram
 *  ufficiale nuovo — lista chat piatta, ricerca a pillola, chip cartelle,
 *  barra tab flottante — con Liquid Glass del Nexiquar Store solo sugli
 *  elementi flottanti (tab bar, composer, pillola data, card login).
 *  Accesso solo numero + codice: credenziali integrate da Nexiquar.
 *  Motore TDLib via TelegramEngine. */
public class Main implements TelegramEngine.Listener{
 // ---- Token (DESIGN.md) ----
 // Tema chiaro Apple iOS 26: contenuto bianco, vetro trasparente sopra
 static final Color BG=new Color(0xE6,0xED,0xF7),PANE=Color.WHITE,
  PANE2=new Color(0xEE,0xF3,0xF8),SELECTED=new Color(0xDC,0xEE,0xFF),
  BUBBLE_IN=Color.WHITE,BUBBLE_OUT=new Color(0xDF,0xF5,0xD2),
  SEARCH=new Color(255,255,255,215),TEXT=new Color(0x11,0x13,0x18),
  SUB=new Color(0x6E,0x7B,0x8A),
  ACCENT=new Color(0x0A,0x84,0xFF),VIOLET=new Color(0x7B,0x61,0xFF),
  HAIR=new Color(0,0,0,22),GREEN=new Color(0x0A,0xC2,0x5E),
  ICON=new Color(0x1C,0x1C,0x1E);
 static Font F(float s,boolean b){return new Font("SansSerif",b?Font.BOLD:Font.PLAIN,Math.round(s));}
 JFrame f=new JFrame("LinkLoopChat");
 CardLayout cards=new CardLayout();JPanel screens=new JPanel(cards);
 JLabel status=new JLabel(" "),chatTitle=new JLabel("Messaggi salvati"),
  chatSub=new JLabel(""),pinned=new JLabel("");
 JPanel pinBar;IconButton botCmdBtn;
 String replyTo=null;boolean recording=false;
 DriveClient cloud=null;String cloudFolder=null;
 JTextField phone=new JTextField("+39"),code=new HintField(),msg=new HintField(),search=new HintField();
 JPasswordField password=new HintPassword();
 JPanel chatRows=new JPanel(),bubbleBox=new JPanel();
 JScrollPane bubbleScroll;Avatar headerAvatar=new Avatar("Messaggi salvati",42,false);
 java.util.List<String[]> chatData=new ArrayList<>(),contactsData=new ArrayList<>(),
  currentMessages=new ArrayList<>();
 String[] profileData=null;Map<String,String[]> chatInfoData=new HashMap<>();
 String current="saved",currentTitle="Messaggi salvati",currentType="saved",
  folderFilter="Tutti";boolean showArchived=false;
 TelegramEngine engine=AppCredentials.embedded()?new TdlibEngine():new PendingTdlibEngine();
 static final Map<String,BufferedImage> imgCache=new HashMap<>();
 static BufferedImage imageFor(String path){
  if(path==null||path.isEmpty())return null;
  BufferedImage cached=imgCache.get(path);if(cached!=null)return cached;
  try{BufferedImage im=ImageIO.read(new File(path));
   if(im!=null)imgCache.put(path,im);return im;}catch(Exception e){return null;}}
 String col(String[] r,int i){return r!=null&&r.length>i&&r[i]!=null?r[i]:"";}
 String fmtSize(String v){try{long n=Long.parseLong(v);
   if(n<=0)return "";if(n<1024)return n+" B";
   if(n<1024*1024)return Math.max(1,n/1024)+" KB";
   return String.format(Locale.ITALIAN,"%.1f MB",n/1048576.0);}catch(Exception e){return "";}}
 String fmtDur(String v){try{long n=Long.parseLong(v);
   return String.format(Locale.ITALIAN,"%d:%02d",n/60,n%60);}catch(Exception e){return "";}}

 // ---- Sfondo: blu notte + due aloni sobri (mai arcobaleno) ----
 static BufferedImage bgImg,blurred;static int bgW,bgH;
 static void drawBg(Graphics2D g,int w,int h){
  g.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.55f,1f},
   new Color[]{new Color(0xC9,0xE4,0xFF),new Color(0xE9,0xE2,0xFF),
               new Color(0xFF,0xE3,0xEE)}));g.fillRect(0,0,w,h);
  Object[][] blobs={{.05f,-.02f,.6f,new Color(0x5E,0xB8,0xFF)},
   {.98f,.05f,.55f,new Color(0xB9,0x8C,0xFF)},{.9f,.95f,.6f,new Color(0xFF,0x9E,0xC7)},
   {.08f,.98f,.55f,new Color(0x6E,0xE3,0xD4)},{.5f,.45f,.5f,new Color(0x8F,0xC9,0xFF)}};
  for(Object[] b:blobs){float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);
   Color c=(Color)b[3];
   g.setPaint(new RadialGradientPaint(cx,cy,r,new float[]{0f,1f},
    new Color[]{new Color(c.getRed(),c.getGreen(),c.getBlue(),92),new Color(0,0,0,0)}));
   g.fillOval((int)(cx-r),(int)(cy-r),(int)(2*r),(int)(2*r));}
 }
 static void ensureBg(int w,int h){
  if(w<=0||h<=0||(w==bgW&&h==bgH&&bgImg!=null))return;bgW=w;bgH=h;
  bgImg=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
  Graphics2D g=bgImg.createGraphics();drawBg(g,w,h);g.dispose();
  int sw=Math.max(1,w/4),sh=Math.max(1,h/4);
  BufferedImage small=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
  Graphics2D sg=small.createGraphics();
  sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  sg.drawImage(bgImg,0,0,sw,sh,null);sg.dispose();
  for(int pass=0;pass<2;pass++){BufferedImage out=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
   for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){long a=0,r=0,gg=0,b=0;int n=0;
    for(int k=-10;k<=10;k++){int xx=pass==0?Math.min(sw-1,Math.max(0,x+k)):x;
     int yy=pass==0?y:Math.min(sh-1,Math.max(0,y+k));int col=small.getRGB(xx,yy);
     a+=(col>>>24)&255;r+=(col>>16)&255;gg+=(col>>8)&255;b+=col&255;n++;}
    out.setRGB(x,y,((int)(a/n)<<24)|((int)(r/n)<<16)|((int)(gg/n)<<8)|(int)(b/n));}
   small=out;}
  blurred=small;
 }
 // ---- Logo LinkLoopChat fatto con Liquid Composer (assets/logo.png nel jar) ----
 static BufferedImage logoImg;
 static BufferedImage logo(){
  if(logoImg!=null)return logoImg;
  try{java.io.InputStream in=Main.class.getResourceAsStream("/logo.png");
   if(in!=null){logoImg=ImageIO.read(in);in.close();}}catch(Exception ignored){}
  if(logoImg==null)for(String f:new String[]{"icon.png","assets/icon.png",
    System.getProperty("user.dir")+"/icon.png"})
   try{File ff=new File(f);if(ff.isFile()){logoImg=ImageIO.read(ff);break;}}catch(Exception ignored){}
  return logoImg;}
 static JComponent logoView(int size){
  JComponent v=new JComponent(){protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
   int w=getWidth(),h=getHeight();
   g2.setColor(new Color(0,0,0,64));
   g2.fill(new RoundRectangle2D.Float(1,3,w-2,h-3,w*.44f,w*.44f));
   BufferedImage im=logo();
   if(im!=null){g2.clip(new RoundRectangle2D.Float(0,0,w,h,w*.44f,w*.44f));
    g2.drawImage(im,0,0,w,h,null);}
   else{g2.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,1f},
     new Color[]{ACCENT,VIOLET}));
    g2.fill(new RoundRectangle2D.Float(0,0,w,h,w*.44f,w*.44f));}
   g2.dispose();}};
  v.setPreferredSize(new Dimension(size,size));
  v.setMinimumSize(new Dimension(size,size));
  v.setMaximumSize(new Dimension(size,size));return v;}
 /** Vetro serio migliorato (principi liquidglassdesign.com): backdrop
  *  campionato e sfocato, rifrazione a lente sui bordi (bande inset con
  *  zoom crescente), tinta grafite adattiva al colore/luminanza sotto,
  *  speculare diagonale, rim con dispersione appena visibile, spessore. */
 static void paintGlass(Graphics g,Component c,int radius,int tintAlpha){
  Graphics2D g2=(Graphics2D)g.create();
  g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  int w=c.getWidth(),h=c.getHeight();
  // ombra morbida a due strati (vetro sollevato, non piatto)
  for(int i=0;i<2;i++){g2.setColor(new Color(70,90,140,i==0?26:40));
   g2.fill(new RoundRectangle2D.Float(1,3+i*2,w-2,h-3,radius*2,radius*2));}
  g2.clip(new RoundRectangle2D.Float(.5f,.5f,w-1,h-1,radius*2,radius*2));
  int avgR=0xD8,avgG=0xE6,avgB=0xF5;
  try{Component top=SwingUtilities.getRoot(c);ensureBg(top.getWidth(),top.getHeight());
   if(blurred!=null){Point loc=SwingUtilities.convertPoint(c,0,0,top);
    double sx=blurred.getWidth()/(double)Math.max(1,top.getWidth()),
           sy=blurred.getHeight()/(double)Math.max(1,top.getHeight());
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
      RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    // rifrazione a lente: centro quasi fermo, bordi che piegano il backdrop
    float[] zooms={.02f,.05f,.09f,.15f};
    int[] insets={0,3,7,12};
    for(int i=0;i<zooms.length;i++){
     float zoom=zooms[i];int ins=Math.min(insets[i],Math.min(w,h)/4);
     int dw=w-2*ins,dh=h-2*ins;if(dw<=0||dh<=0)continue;
     int x0=Math.max(0,(int)((loc.x+ins+dw*zoom)*sx)),
         y0=Math.max(0,(int)((loc.y+ins+dh*zoom)*sy));
     int x1=Math.min(blurred.getWidth(),(int)((loc.x+ins+dw*(1-zoom))*sx)),
         y1=Math.min(blurred.getHeight(),(int)((loc.y+ins+dh*(1-zoom))*sy));
     if(x1>x0&&y1>y0)g2.drawImage(blurred,ins,ins,ins+dw,ins+dh,x0,y0,x1,y1,null);}
    // tinta adattiva: campiona il colore medio sotto il vetro
    long sr=0,sg=0,sb=0;int n=0;
    for(int yy=0;yy<4;yy++)for(int xx=0;xx<6;xx++){
     int bx=Math.min(blurred.getWidth()-1,Math.max(0,(int)((loc.x+w*(xx+.5)/6)*sx)));
     int by=Math.min(blurred.getHeight()-1,Math.max(0,(int)((loc.y+h*(yy+.5)/4)*sy)));
     int col=blurred.getRGB(bx,by);sr+=(col>>16)&255;sg+=(col>>8)&255;sb+=col&255;n++;}
    if(n>0){avgR=(int)(sr/n);avgG=(int)(sg/n);avgB=(int)(sb/n);}}
  }catch(Exception ignored){}
  // grafite serio mescolato al colore sotto (desaturato), alpha per luminanza
  int lum=(avgR*3+avgG*6+avgB)/10;
  // vetro CHIARO trasparente Apple: bianco appena velato, si vede sotto
  int alpha=Math.max(88,Math.min(138,150-lum/3));
  Color topC=new Color(255,255,255,alpha);
  Color botC=new Color((255*3+avgR)/4,(255*3+avgG)/4,(255*3+avgB)/4,Math.min(255,alpha+26));
  g2.setPaint(new GradientPaint(0,0,topC,0,h,botC));g2.fillRect(0,0,w,h);
  // speculare diagonale dall'alto-sinistra + linea di luce sul bordo superiore
  g2.setPaint(new LinearGradientPaint(0,0,w*.75f,h*.9f,new float[]{0f,.45f,1f},
   new Color[]{new Color(255,255,255,105),new Color(255,255,255,28),new Color(255,255,255,0)}));
  g2.fillRect(0,0,w,h);
  g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,95),0,(int)(h*.34),
   new Color(255,255,255,0)));g2.fillRect(0,0,w,h);
  // spessore: ombra interna in basso
  g2.setPaint(new GradientPaint(0,(int)(h*.72),new Color(60,80,120,0),0,h,new Color(60,80,120,26)));
  g2.fillRect(0,0,w,h);
  g2.dispose();
  Graphics2D g3=(Graphics2D)g.create();
  g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
  // dispersione appena visibile: ciano a sinistra/alto, caldo a destra/basso
  g3.setStroke(new BasicStroke(1.1f));
  g3.setColor(new Color(120,210,255,85));
  g3.draw(new RoundRectangle2D.Float(.4f,.4f,w-1.6f,h-1.6f,radius*2,radius*2));
  g3.setColor(new Color(255,170,200,65));
  g3.draw(new RoundRectangle2D.Float(1.2f,1.2f,w-1.6f,h-1.6f,radius*2,radius*2));
  g3.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
   new Color[]{new Color(255,255,255,215),new Color(255,255,255,110),new Color(255,255,255,150)}));
  g3.draw(new RoundRectangle2D.Float(.8f,.8f,w-1.6f,h-1.6f,radius*2,radius*2));
  g3.dispose();
 }
 static class GlassPanel extends JPanel{
  final int radius;GlassPanel(LayoutManager lm,int r){super(lm);radius=r;setOpaque(false);}
  GlassPanel(int r){this(null,r);}
  protected void paintComponent(Graphics g){paintGlass(g,this,radius,172);super.paintComponent(g);}
 }
 // ---- Icone vettoriali disegnate (tratto 1.8, 24px) ----
 static void icon(Graphics2D g,String name,int cx,int cy,int s,Color col){
  g.setColor(col);g.setStroke(new BasicStroke(1.65f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
  float u=s/24f;Graphics2D t=(Graphics2D)g.create();t.translate(cx-12*u,cy-12*u);t.scale(u,u);
  switch(name){
   case "search"->{t.drawOval(4,4,11,11);t.drawLine(15,15,20,20);}
   case "dots"->{t.setColor(col);for(int i=0;i<3;i++)t.fillOval(11,5+i*6,2.6f==2.6f?3:3,3);}
   case "emoji"->{t.drawOval(3,3,18,18);t.fillOval(8,9,2,2);t.fillOval(14,9,2,2);
     t.drawArc(7,10,10,8,200,140);}
   case "clip"->{Path2D p=new Path2D.Float();
     p.moveTo(20,12.5);p.lineTo(12.5,20);p.curveTo(10,22.5,6,22.5,4,20);
     p.curveTo(2,18,2,14.5,4.5,12);p.lineTo(15,1.5);p.curveTo(17,0,20,0,21.5,2);
     p.curveTo(23,4,23,7,21,9);p.lineTo(11,19);t.draw(p);}
   case "mic"->{t.drawRoundRect(9,3,6,11,6,6);t.drawArc(5,9,14,11,180,180);
     t.drawLine(12,20,12,22);}
   case "send"->{Path2D p=new Path2D.Float();p.moveTo(21,3);p.lineTo(10,14);
     p.moveTo(21,3);p.lineTo(14,21);p.lineTo(10,14);p.lineTo(3,10);p.closePath();
     t.setColor(col);t.fill(p);}
   case "phone"->{Path2D p=new Path2D.Float();
     p.moveTo(5,4);p.curveTo(5,3,6,2,7,3);p.lineTo(9,7);p.lineTo(7,9);
     p.curveTo(8,12,12,16,15,17);p.lineTo(17,15);p.lineTo(21,17);
     p.curveTo(22,18,21,20,19,20);p.curveTo(11,20,4,13,5,4);t.draw(p);}
   case "chat"->{t.drawRoundRect(3,4,18,13,6,6);Path2D p=new Path2D.Float();
     p.moveTo(8,17);p.lineTo(8,21);p.lineTo(13,17);t.draw(p);}
   case "person"->{t.drawOval(8,3,8,8);t.drawArc(4,13,16,12,20,140);}
   case "gear"->{t.setStroke(new BasicStroke(2.0f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
     for(int i=0;i<8;i++){double a=i*Math.PI/4;
     t.drawLine((int)(12+7*Math.cos(a)),(int)(12+7*Math.sin(a)),
                (int)(12+9.5*Math.cos(a)),(int)(12+9.5*Math.sin(a)));}
     t.setStroke(new BasicStroke(1.65f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
     t.drawOval(8,8,8,8);}
   case "archive"->{t.drawRoundRect(3,5,18,5,2,2);t.drawLine(5,10,5,19);
     t.drawLine(19,10,19,19);t.drawLine(5,19,19,19);t.drawLine(12,12,12,17);
     t.drawLine(9,15,12,18);t.drawLine(15,15,12,18);}
   case "mute"->{Path2D p=new Path2D.Float();p.moveTo(4,10);p.lineTo(8,10);
     p.lineTo(13,5);p.lineTo(13,19);p.lineTo(8,14);p.lineTo(4,14);p.closePath();t.draw(p);
     t.drawLine(16,9,21,15);t.drawLine(21,9,16,15);}
   case "pin"->{Path2D p=new Path2D.Float();p.moveTo(9,3);p.lineTo(15,3);
     p.lineTo(14,10);p.lineTo(18,14);p.lineTo(6,14);p.lineTo(10,10);p.closePath();
     t.draw(p);t.drawLine(12,14,12,21);}
   case "check"->{t.drawPolyline(new int[]{3,8,20},new int[]{13,18,6},3);
     t.drawPolyline(new int[]{11,20},new int[]{18,6},2);}
   case "saved"->{Path2D p=new Path2D.Float();p.moveTo(6,3);p.lineTo(18,3);
     p.lineTo(18,21);p.lineTo(12,16);p.lineTo(6,21);p.closePath();t.draw(p);}
   case "plus"->{t.drawLine(12,5,12,19);t.drawLine(5,12,19,12);}
   case "back"->{t.drawPolyline(new int[]{15,8,15},new int[]{5,12,19},3);}
  }
  t.dispose();
 }
 static class IconButton extends JButton{
  final String ic;boolean solid=false,active=false;Color fg=ICON;
  IconButton(String ic,int size){this.ic=ic;setPreferredSize(new Dimension(size,size));
   setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);
   setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));}
  protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   int w=getWidth(),h=getHeight();
   // cerchio inset di 2px: bottoni adiacenti non si toccano/sovrappongono
   if(solid){g2.setPaint(new GradientPaint(0,0,new Color(0x33,0x90,0xEC),w,h,
     new Color(0x1E,0x7F,0xD6)));g2.fillOval(2,2,w-4,h-4);
    g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,28),0,h/2,new Color(255,255,255,0)));
    g2.fillOval(2,2,w-4,h-4);}
   else{g2.setColor(new Color(255,255,255,getModel().isRollover()||active?205:150));
    g2.fillOval(2,2,w-4,h-4);
    g2.setColor(new Color(255,255,255,190));g2.setStroke(new BasicStroke(1f));
    g2.drawOval(2,2,w-5,h-5);}
   icon(g2,ic,w/2,h/2,solid?20:21,solid?Color.WHITE:(active?ACCENT:fg));
   g2.dispose();
  }
 }
 static class Avatar extends JComponent{
  String name,photoPath="";final int size;boolean online;
  Avatar(String name,int size,boolean online){this.name=name;this.size=size;this.online=online;
   setPreferredSize(new Dimension(size,size));setMinimumSize(new Dimension(size,size));
   setMaximumSize(new Dimension(size,size));}
  protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   Color[][] pal={{new Color(0xE1,0x70,0x76),new Color(0xD9,0x5E,0x67)},
    {new Color(0xFA,0xA7,0x74),new Color(0xF0,0x8A,0x5C)},
    {new Color(0xA6,0x95,0xE7),new Color(0x8A,0x7D,0xE0)},
    {new Color(0x7B,0xC8,0x62),new Color(0x5C,0xB5,0x4A)},
    {new Color(0x6E,0xC9,0xCB),new Color(0x4A,0xB3,0xB5)},
    {new Color(0x65,0xAD,0xE1),new Color(0x4A,0x95,0xD9)},
    {new Color(0xEE,0x7A,0xAE),new Color(0xE0,0x5E,0x97)}};
   int hs=0;for(char ch:name.toCharArray())hs=hs*31+ch;Color[] c=pal[Math.abs(hs)%pal.length];
   if(name.equals("Messaggi salvati"))c=new Color[]{ACCENT,new Color(0x1E,0x7F,0xD6)};
   if(name.equals("Chat archiviate"))c=new Color[]{new Color(0x5A,0x6B,0x7A),new Color(0x45,0x55,0x64)};
   g2.setPaint(new GradientPaint(0,0,c[0],size,size,c[1]));g2.fillOval(0,0,size,size);
   BufferedImage photo=imageFor(photoPath);
   if(photo!=null){g2.setClip(new Ellipse2D.Float(0,0,size,size));
    int side=Math.min(photo.getWidth(),photo.getHeight());
    g2.drawImage(photo,0,0,size,size,(photo.getWidth()-side)/2,
      (photo.getHeight()-side)/2,(photo.getWidth()+side)/2,
      (photo.getHeight()+side)/2,null);g2.setClip(null);
    if(online){int d=Math.max(11,size/4);
     g2.setColor(PANE);g2.fillOval(size-d-1,size-d-1,d+2,d+2);
     g2.setColor(GREEN);g2.fillOval(size-d,size-d,d,d);}
    g2.dispose();return;}
   if(name.equals("Messaggi salvati"))icon(g2,"saved",size/2,size/2,size*13/25,Color.WHITE);
   else if(name.equals("Chat archiviate"))icon(g2,"archive",size/2,size/2,size*13/25,Color.WHITE);
   else{String[] p=name.trim().split("\\s+");
    String ini=(p[0].substring(0,1)+(p.length>1?p[1].substring(0,1):"")).toUpperCase(Locale.ITALIAN);
    g2.setColor(Color.WHITE);g2.setFont(F(size*0.36f,true));
    FontMetrics fm=g2.getFontMetrics();
    g2.drawString(ini,(size-fm.stringWidth(ini))/2,(size+fm.getAscent()-fm.getDescent())/2);}
   if(online){int d=Math.max(11,size/4);
    g2.setColor(PANE);g2.fillOval(size-d-1,size-d-1,d+2,d+2);
    g2.setColor(GREEN);g2.fillOval(size-d,size-d,d,d);}
   g2.dispose();
  }
 }
 static class HintField extends JTextField{String hint="";
  protected void paintComponent(Graphics g){super.paintComponent(g);
   if(getText().isEmpty()&&!hint.isEmpty()){Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setColor(SUB);g2.setFont(getFont());FontMetrics fm=g2.getFontMetrics();
    g2.drawString(hint,getInsets().left,(getHeight()+fm.getAscent()-fm.getDescent())/2);
    g2.dispose();}}}
 static class HintPassword extends JPasswordField{String hint="";
  protected void paintComponent(Graphics g){super.paintComponent(g);
   if(getPassword().length==0&&!hint.isEmpty()){Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setColor(SUB);g2.setFont(getFont());FontMetrics fm=g2.getFontMetrics();
    g2.drawString(hint,getInsets().left,(getHeight()+fm.getAscent()-fm.getDescent())/2);
    g2.dispose();}}}
 JLabel lbl(String s,float size,Color c,boolean bold){
  JLabel l=new JLabel(s);l.setFont(F(size,bold));l.setForeground(c);return l;}
 JTextField field(JTextField t,String hint){
  t.setOpaque(false);t.setBorder(new EmptyBorder(0,2,0,2));t.setFont(F(15,false));
  t.setForeground(TEXT);t.setCaretColor(ACCENT);
  if(t instanceof HintField hf)hf.hint=hint;
  if(t instanceof HintPassword hp)hp.hint=hint;return t;}
 /** Campo a pillola con icona a sinistra. */
 JPanel pillField(JTextField t,String hint,String ic,Color bg){
  JPanel p=new JPanel(new BorderLayout(8,0)){
   protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setColor(bg);g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),
     getHeight(),getHeight()));g2.dispose();super.paintComponent(g);}};
  p.setOpaque(false);p.setBorder(new EmptyBorder(0,14,0,14));
  if(ic!=null){JComponent icc=new JComponent(){protected void paintComponent(Graphics g){
    Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    icon(g2,ic,getWidth()/2,getHeight()/2,20,SUB);g2.dispose();}};
   icc.setPreferredSize(new Dimension(24,24));p.add(icc,BorderLayout.WEST);}
  p.add(field(t,hint));return p;
 }
 Main(boolean demo,String shot){
  f.setDefaultCloseOperation(3);f.setSize(1180,760);if(logo()!=null)f.setIconImage(logo());
  f.setMinimumSize(new Dimension(940,600));f.setLocationRelativeTo(null);
  screens.setOpaque(false);
  screens.add(loginScreen(),"login");screens.add(chatScreen(),"chat");
  search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
   public void insertUpdate(javax.swing.event.DocumentEvent e){renderChats();}
   public void removeUpdate(javax.swing.event.DocumentEvent e){renderChats();}
   public void changedUpdate(javax.swing.event.DocumentEvent e){renderChats();}});
  JPanel root=new JPanel(new BorderLayout()){
   {setOpaque(false);}
   protected void paintComponent(Graphics g){ensureBg(getWidth(),getHeight());
    if(bgImg!=null)g.drawImage(bgImg,0,0,null);super.paintComponent(g);}};
  root.add(screens);f.add(root);f.setVisible(true);
  if(demo){engine=new PendingTdlibEngine();engine.start(0,"",this);engine.sendCode("");}
  else engine.start(AppCredentials.API_ID,AppCredentials.API_HASH,this);
  if(shot!=null){javax.swing.Timer t=new javax.swing.Timer(1000,e->{
   try{BufferedImage img=new BufferedImage(f.getWidth(),f.getHeight(),
     BufferedImage.TYPE_INT_ARGB);
    Graphics2D g=img.createGraphics();f.getContentPane().printAll(g);g.dispose();
    ImageIO.write(img,"png",new File(shot));System.out.println("shot "+shot);
   }catch(Exception ex){ex.printStackTrace();}
   System.exit(0);});t.setRepeats(false);t.start();}
 }
 // ---------- Login ----------
 JPanel loginScreen(){
  JPanel wrap=new JPanel(new GridBagLayout());wrap.setOpaque(false);
  GlassPanel card=new GlassPanel(32);
  card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
  card.setBorder(new EmptyBorder(34,36,28,36));
  card.setPreferredSize(new Dimension(420,648));
  JComponent logo=logoView(84);
  logo.setAlignmentX(.5f);card.add(logo);card.add(Box.createVerticalStrut(16));
  JLabel title=lbl("LinkLoopChat",27,TEXT,true);title.setAlignmentX(.5f);card.add(title);
  JLabel sub=lbl("Accedi con il tuo numero Telegram",14.5f,SUB,false);
  sub.setAlignmentX(.5f);card.add(Box.createVerticalStrut(5));card.add(sub);
  status.setFont(F(13,false));status.setForeground(SUB);status.setAlignmentX(.5f);status.setHorizontalAlignment(SwingConstants.CENTER);
  status.setMaximumSize(new Dimension(348,44));status.setPreferredSize(new Dimension(348,36));
  card.add(Box.createVerticalStrut(12));card.add(status);
  card.add(Box.createVerticalStrut(14));
  addStep(card,"Numero di telefono",phone,"+39 333 000 0000","Invia codice",
   e->engine.sendPhone(phone.getText()));
  addStep(card,"Codice Telegram",code,"Codice ricevuto via Telegram",null,null);
  addStep(card,"Password 2FA",password,"Solo se richiesta","Accedi",
   e->{if(password.getPassword().length>0)engine.sendPassword(new String(password.getPassword()));
       else engine.sendCode(code.getText());});
  JButton preview=new JButton("Guarda l'anteprima");
  preview.setFont(F(14,true));preview.setForeground(ACCENT);
  preview.setOpaque(false);preview.setContentAreaFilled(false);preview.setBorderPainted(false);
  preview.setFocusPainted(false);preview.setAlignmentX(.5f);
  preview.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  preview.addActionListener(e->{engine=new PendingTdlibEngine();engine.start(0,"",this);engine.sendCode("");});
  if(AppCredentials.embedded())preview.setVisible(false);
  card.add(preview);
  JLabel note=lbl("<html><div style='text-align:center;width:260px'>"
   +"Client non ufficiale Nexiquar. Le credenziali dell'app sono integrate: "
   +"ti servono solo numero e codice.</div></html>",11.5f,SUB,false);
  note.setAlignmentX(.5f);note.setHorizontalAlignment(SwingConstants.CENTER);card.add(Box.createVerticalStrut(12));card.add(note);
  wrap.add(card);return wrap;
 }
 void addStep(JPanel card,String label,JTextField a,String hint,String btn,ActionListener act){
  JLabel l=lbl(label,12.5f,SUB,true);l.setAlignmentX(0f);
  JPanel lr=new JPanel(new BorderLayout());lr.setOpaque(false);
  lr.setMaximumSize(new Dimension(348,18));lr.add(l,BorderLayout.WEST);card.add(lr);
  card.add(Box.createVerticalStrut(6));
  JPanel box=pillField(a,hint,null,SEARCH);
  box.setMaximumSize(new Dimension(348,48));box.setPreferredSize(new Dimension(348,48));
  // raggio 14 invece di pillola piena: ridisegna con bordo stondato
  card.add(box);card.add(Box.createVerticalStrut(12));
  if(btn!=null){JButton gb=primaryButton(btn);gb.setAlignmentX(.5f);
   gb.setMaximumSize(new Dimension(348,48));gb.setPreferredSize(new Dimension(348,48));
   gb.addActionListener(act);card.add(gb);card.add(Box.createVerticalStrut(16));}
 }
 JButton primaryButton(String t){
  JButton b=new JButton(t){protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g2.setPaint(new LinearGradientPaint(0,0,getWidth(),0,new float[]{0f,1f},
    new Color[]{new Color(0x33,0x90,0xEC),new Color(0x1E,0x7F,0xD6)}));
   g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),28,28));
   g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,26),0,getHeight()/2,
    new Color(255,255,255,0)));
   g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),28,28));
   g2.dispose();super.paintComponent(g);}};
  b.setFont(F(15.5f,true));b.setForeground(Color.WHITE);b.setOpaque(false);
  b.setContentAreaFilled(false);b.setBorderPainted(false);b.setFocusPainted(false);
  b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;
 }
 // ---------- Chat ----------
 JPanel chatScreen(){
  JPanel p=new JPanel(new BorderLayout());p.setOpaque(false);
  // Lista
  JPanel left=new JPanel(new BorderLayout()){
   protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
    g2.setColor(new Color(255,255,255,232));g2.fillRect(0,0,getWidth(),getHeight());
    g2.setColor(HAIR);g2.fillRect(getWidth()-1,0,1,getHeight());g2.dispose();
    super.paintComponent(g);}};
  left.setOpaque(false);left.setPreferredSize(new Dimension(362,600));
  JPanel lh=new JPanel();lh.setOpaque(false);
  lh.setLayout(new BoxLayout(lh,BoxLayout.Y_AXIS));
  lh.setBorder(new EmptyBorder(14,16,10,16));
  JPanel titleRow=new JPanel(new BorderLayout());titleRow.setOpaque(false);
  titleRow.setMaximumSize(new Dimension(400,38));
  JPanel titleLeft=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));
  titleLeft.setOpaque(false);titleLeft.add(logoView(30));
  titleLeft.add(lbl("LinkLoopChat",26,TEXT,true));
  titleRow.add(titleLeft,BorderLayout.WEST);
  JPanel ttools=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));ttools.setOpaque(false);
  IconButton plus=new IconButton("plus",42);plus.addActionListener(e->contactsDialog());
  IconButton dots=new IconButton("dots",42);dots.addActionListener(e->settingsDialog());
  ttools.add(plus);ttools.add(dots);titleRow.add(ttools,BorderLayout.EAST);
  lh.add(titleRow);lh.add(Box.createVerticalStrut(12));
  JPanel searchBox=pillField(search,"Cerca chat","search",SEARCH);
  searchBox.setMaximumSize(new Dimension(400,48));
  searchBox.setPreferredSize(new Dimension(330,48));lh.add(searchBox);
  lh.add(Box.createVerticalStrut(10));
  JPanel chips=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));chips.setOpaque(false);
  chips.setMaximumSize(new Dimension(400,32));
  String[] folders={"Tutti","Personali","Gruppi","Canali"};
  for(int i=0;i<folders.length;i++){final boolean sel=folders[i].equals(folderFilter);final String folder=folders[i];
   JButton ch=new JButton(folders[i]){protected void paintComponent(Graphics g){
    Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setColor(sel?ACCENT:new Color(255,255,255,190));
    g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),getHeight(),getHeight()));
    g2.dispose();super.paintComponent(g);}};
   ch.setFont(F(13.5f,sel));ch.setForeground(sel?Color.WHITE:ICON);ch.setOpaque(false);
   ch.setContentAreaFilled(false);ch.setBorderPainted(false);ch.setFocusPainted(false);
   ch.setBorder(new EmptyBorder(6,13,6,13));
   ch.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
   ch.addActionListener(e->{folderFilter=folder;showArchived=false;
    cards.show(screens,"chat");renderChats();
    // ricrea la schermata per aggiornare il chip selezionato
    screens.remove(1);screens.add(chatScreen(),"chat");cards.show(screens,"chat");
    renderChats();});
   chips.add(ch);}
  lh.add(chips);left.add(lh,BorderLayout.NORTH);
  chatRows.setOpaque(false);chatRows.setLayout(new BoxLayout(chatRows,BoxLayout.Y_AXIS));
  chatRows.setBorder(new EmptyBorder(2,6,8,6));
  JScrollPane cs=new JScrollPane(chatRows);cs.setOpaque(false);
  cs.getViewport().setOpaque(false);cs.setBorder(null);
  cs.getVerticalScrollBar().setUnitIncrement(16);
  cs.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
  cs.getVerticalScrollBar().setPreferredSize(new Dimension(0,0));
  left.add(cs);
  // Tab bar flottante in vetro
  JPanel lbWrap=new JPanel(new BorderLayout());lbWrap.setOpaque(false);
  lbWrap.setBorder(new EmptyBorder(6,12,12,12));
  GlassPanel lb=new GlassPanel(new GridLayout(1,4),38);
  lb.setBorder(new EmptyBorder(8,8,8,8));lb.setPreferredSize(new Dimension(330,76));
  String[][] tabs={{"chat","Chat"},{"person","Contatti"},{"gear","Impostazioni"},{"person","Profilo"}};
  for(int i=0;i<tabs.length;i++){final int idx=i;
   JPanel tab=new JPanel(){boolean hov=false;
    {setOpaque(false);setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     addMouseListener(new MouseAdapter(){
      public void mouseEntered(MouseEvent e){hov=true;repaint();}
      public void mouseExited(MouseEvent e){hov=false;repaint();}
      public void mouseClicked(MouseEvent e){
       if(idx==1)contactsDialog();else if(idx==2)settingsDialog();
       else if(idx==3)profileDialog();}});}
    protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     int w=getWidth(),h=getHeight();boolean sel=idx==0;
     if(sel||hov){g2.setColor(new Color(0x0A,0x84,0xFF,sel?70:36));
      g2.fill(new RoundRectangle2D.Float(2,1,w-4,h-2,60,60));}
     icon(g2,tabs[idx][0],w/2,21,25,sel?ACCENT:ICON);
     if(idx==0){int unread=0;
      for(String[] row:chatData)try{unread+=Integer.parseInt(row[4]);}catch(Exception ignored){}
      if(unread>0){String badge=unread>99?"99+":String.valueOf(unread);
       g2.setFont(F(11,true));FontMetrics fm=g2.getFontMetrics();
       int bw=Math.max(18,fm.stringWidth(badge)+10);
       g2.setColor(new Color(0xFF,0x3B,0x30));
       g2.fill(new RoundRectangle2D.Float(w/2+5,2,bw,18,18,18));
       g2.setColor(Color.WHITE);
       g2.drawString(badge,w/2+5+(bw-fm.stringWidth(badge))/2,
         2+(18+fm.getAscent()-fm.getDescent())/2);}}
     g2.setColor(sel?ACCENT:ICON);g2.setFont(F(12,sel));
     FontMetrics fm=g2.getFontMetrics();
     g2.drawString(tabs[idx][1],(w-fm.stringWidth(tabs[idx][1]))/2,h-5);
     g2.dispose();}};
   lb.add(tab);}
  lbWrap.add(lb);left.add(lbWrap,BorderLayout.SOUTH);
  p.add(left,BorderLayout.WEST);
  // Conversazione
  JPanel right=new JPanel(new BorderLayout());right.setOpaque(false);
  JPanel header=new JPanel(new BorderLayout(12,0)){
   protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
    g2.setColor(new Color(255,255,255,225));g2.fillRect(0,0,getWidth(),getHeight());
    g2.setColor(HAIR);g2.fillRect(0,getHeight()-1,getWidth(),1);g2.dispose();
    super.paintComponent(g);}};
  header.setOpaque(false);header.setBorder(new EmptyBorder(11,16,11,12));
  headerAvatar.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  headerAvatar.addMouseListener(new MouseAdapter(){
   public void mouseClicked(MouseEvent e){chatInfoDialog();}});
  header.add(headerAvatar,BorderLayout.WEST);
  JPanel rt=new JPanel();rt.setOpaque(false);
  rt.setLayout(new BoxLayout(rt,BoxLayout.Y_AXIS));
  chatTitle.setFont(F(16.5f,true));chatTitle.setForeground(TEXT);
  chatSub.setFont(F(13,false));chatSub.setForeground(SUB);
  rt.add(Box.createVerticalStrut(3));rt.add(chatTitle);
  rt.add(Box.createVerticalStrut(2));rt.add(chatSub);
  rt.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  rt.addMouseListener(new MouseAdapter(){
   public void mouseClicked(MouseEvent e){chatInfoDialog();}});
  header.add(rt);
  JPanel tools=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,2));tools.setOpaque(false);
  botCmdBtn=new IconButton("chat",42);botCmdBtn.setToolTipText("Comandi bot");
  botCmdBtn.addActionListener(e->botCommandsDialog());
  botCmdBtn.setVisible(currentType.equals("bot"));
  IconButton bs=new IconButton("search",42);bs.addActionListener(e->searchMessages());
  IconButton bp=new IconButton("dots",42);bp.addActionListener(e->chatMenuDialog());
  tools.add(botCmdBtn);tools.add(bs);tools.add(bp);header.add(tools,BorderLayout.EAST);
  JPanel north=new JPanel(new BorderLayout());north.setOpaque(false);
  north.add(header,BorderLayout.NORTH);
  pinBar=new JPanel(new BorderLayout(10,0)){
   protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
    g2.setColor(new Color(255,255,255,215));g2.fillRect(0,0,getWidth(),getHeight());
    g2.setColor(ACCENT);g2.fill(new RoundRectangle2D.Float(16,9,3,getHeight()-18,3,3));
    g2.setColor(HAIR);g2.fillRect(0,getHeight()-1,getWidth(),1);g2.dispose();
    super.paintComponent(g);}};
  pinBar.setOpaque(false);pinBar.setBorder(new EmptyBorder(7,28,7,16));
  JPanel pinTxt=new JPanel();pinTxt.setOpaque(false);
  pinTxt.setLayout(new BoxLayout(pinTxt,BoxLayout.Y_AXIS));
  pinTxt.add(lbl("Messaggio fissato",12.5f,ACCENT,true));
  pinned.setFont(F(13,false));pinned.setForeground(SUB);pinTxt.add(pinned);
  pinBar.add(pinTxt);pinBar.setVisible(!pinnedFor(current).isEmpty());
  pinned.setText(pinnedFor(current));north.add(pinBar,BorderLayout.SOUTH);
  right.add(north,BorderLayout.NORTH);
  bubbleBox.setOpaque(false);bubbleBox.setLayout(new BoxLayout(bubbleBox,BoxLayout.Y_AXIS));
  bubbleBox.setBorder(new EmptyBorder(14,22,10,22));
  bubbleScroll=new JScrollPane(bubbleBox);bubbleScroll.setOpaque(false);
  bubbleScroll.getViewport().setOpaque(false);bubbleScroll.setBorder(null);
  bubbleScroll.getVerticalScrollBar().setUnitIncrement(16);
  bubbleScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
  bubbleScroll.getVerticalScrollBar().setPreferredSize(new Dimension(0,0));
  right.add(bubbleScroll);
  // Composer flottante in vetro
  JPanel compWrap=new JPanel(new BorderLayout());compWrap.setOpaque(false);
  compWrap.setBorder(new EmptyBorder(4,16,14,16));
  GlassPanel composer=new GlassPanel(new BorderLayout(4,0),31);
  composer.setBorder(new EmptyBorder(7,8,7,8));
  composer.setPreferredSize(new Dimension(600,60));
  JPanel cbtns=new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));cbtns.setOpaque(false);
  IconButton emoji=new IconButton("emoji",42);emoji.addActionListener(e->emojiMenu(emoji));
  IconButton attach=new IconButton("clip",42);attach.addActionListener(e->attachMenu(attach));
  cbtns.add(emoji);cbtns.add(attach);composer.add(cbtns,BorderLayout.WEST);
  field(msg,"Messaggio");msg.setFont(F(15.5f,false));
  JPanel msgWrap=new JPanel(new BorderLayout());msgWrap.setOpaque(false);
  msgWrap.setBorder(new EmptyBorder(0,6,0,6));msgWrap.add(msg);composer.add(msgWrap);
  JPanel east=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));east.setOpaque(false);
  IconButton mic=new IconButton("mic",42);mic.addActionListener(e->voice(mic));
  IconButton send=new IconButton("send",42);send.solid=true;
  ActionListener doSend=e->{String t=msg.getText().trim();if(t.isEmpty())return;
   addBubble(new String[]{"local"+System.currentTimeMillis(),
     replyTo==null?t:"↩ "+replyTo+"\n"+t,"1",
     new java.text.SimpleDateFormat("HH:mm",Locale.ITALIAN).format(new java.util.Date()),
     "text","","","","","0","0","",""});
   replyTo=null;msg.setText("");engine.sendMessage(current,t);};
  send.addActionListener(doSend);msg.addActionListener(doSend);
  east.add(mic);east.add(send);composer.add(east,BorderLayout.EAST);
  compWrap.add(composer);right.add(compWrap,BorderLayout.SOUTH);
  p.add(right);return p;
 }
 // Riga chat piatta stile Telegram
 class ChatRow extends JPanel{
  final String[] c;final boolean sel;boolean hov=false;
  ChatRow(String[] c,boolean sel){this.c=c;this.sel=sel;setOpaque(false);
   setPreferredSize(new Dimension(350,72));setMaximumSize(new Dimension(2000,72));
   setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
   addMouseListener(new MouseAdapter(){
    public void mouseClicked(MouseEvent e){
     if(c[0].equals("__archive")){showArchived=true;renderChats();return;}
     if(c[0].equals("__back")){showArchived=false;renderChats();return;}
     current=c[0];currentTitle=c[1];currentType=c.length>7?c[7]:"private";
     chatTitle.setText(c[1]);chatSub.setText(subFor(c));
     headerAvatar.name=c[1];headerAvatar.photoPath=c.length>6?c[6]:"";
     headerAvatar.online=flag(c,'o');headerAvatar.repaint();
     if(botCmdBtn!=null)botCmdBtn.setVisible(currentType.equals("bot"));
     if(pinBar!=null){pinned.setText(pinnedFor(current));
      pinBar.setVisible(!pinnedFor(current).isEmpty());}
     renderChats();engine.openChat(c[0]);}
    public void mouseEntered(MouseEvent e){hov=true;repaint();}
    public void mouseExited(MouseEvent e){hov=false;repaint();}});}
  protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
   int w=getWidth(),h=getHeight();
   if(sel){g2.setColor(SELECTED);
    g2.fill(new RoundRectangle2D.Float(0,2,w,h-4,24,24));}
   else if(hov){g2.setColor(PANE2);
    g2.fill(new RoundRectangle2D.Float(0,2,w,h-4,24,24));}
   Avatar av=new Avatar(c[1],54,flag(c,'o'));av.photoPath=c.length>6?c[6]:"";
   Graphics2D ag=(Graphics2D)g2.create();ag.translate(10,9);
   av.setSize(54,54);av.paint(ag);ag.dispose();
   int tx=76;
   g2.setColor(TEXT);g2.setFont(F(16,true));
   String name=c[1];int nameW=g2.getFontMetrics().stringWidth(name);
   g2.drawString(name,tx,30);
   int nx=tx+nameW+6;
   if(flag(c,'v')){g2.setColor(ACCENT);g2.fillOval(nx,17,15,15);
    g2.setColor(Color.WHITE);g2.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    g2.drawPolyline(new int[]{nx+4,nx+7,nx+11},new int[]{25,28,21},3);nx+=20;}
   if(flag(c,'m'))icon(g2,"mute",nx+9,25,16,SUB);
   // ora + spunte
   g2.setFont(F(12,false));
   String time=c.length>3?c[3]:"";int tw=g2.getFontMetrics().stringWidth(time);
   int rx=w-12-tw;
   if(flag(c,'t'))icon(g2,"check",rx-14,25,16,ACCENT);
   g2.setColor(SUB);g2.drawString(time,rx,29);
   // anteprima
   g2.setFont(F(14,false));g2.setColor(SUB);
   String prev=c[2];int maxW=w-tx-58;
   FontMetrics fm=g2.getFontMetrics();
   while(fm.stringWidth(prev)>maxW&&prev.length()>3)
    prev=prev.substring(0,prev.length()-2);
   if(!prev.equals(c[2]))prev=prev.trim()+"…";
   g2.drawString(prev,tx,54);
   // badge / pin
   if(c.length>4&&!c[4].isEmpty()){
    g2.setFont(F(12,true));int bw=Math.max(22,g2.getFontMetrics().stringWidth(c[4])+14);
    g2.setColor(flag(c,'m')?new Color(0xB9,0xC2,0xCC):ACCENT);
    g2.fill(new RoundRectangle2D.Float(w-12-bw,40,bw,22,22,22));
    g2.setColor(Color.WHITE);
    g2.drawString(c[4],w-12-bw+(bw-g2.getFontMetrics().stringWidth(c[4]))/2,55);
   }else if(flag(c,'p'))icon(g2,"pin",w-21,51,16,SUB);
   if(!sel){g2.setColor(HAIR);g2.fillRect(tx,h-1,w-tx-12,1);}
   g2.dispose();
  }
 }
 static boolean flag(String[] c,char fl){
  return c.length>5&&c[5].indexOf(fl)>=0;}
 String subFor(String[] c){
  if(c.length>8&&!c[8].isEmpty())return c[8];
  if(flag(c,'o'))return "in linea";
  return "";}
 String pinnedFor(String id){
  for(String[] c:chatData)if(c[0].equals(id)&&c.length>9)return c[9];
  return "";}
 void renderChats(){
  chatRows.removeAll();
  String q=search.getText().trim().toLowerCase();
  boolean hasArchived=false;int archivedUnread=0;String archivedPrev="";
  for(String[] c:chatData)if(flag(c,'a')){hasArchived=true;
   try{archivedUnread+=Integer.parseInt(c[4]);}catch(Exception ignored){}
   if(archivedPrev.isEmpty())archivedPrev=c[1]+": "+c[2];}
  if(showArchived){
   chatRows.add(new ChatRow(new String[]{"__back","Chat archiviate",
     "Clicca per tornare alle chat","","","","","archive","",""},false));
  }else if(hasArchived&&q.isEmpty()&&folderFilter.equals("Tutti")){
   chatRows.add(new ChatRow(new String[]{"__archive","Chat archiviate",
     archivedPrev,"",archivedUnread>0?String.valueOf(archivedUnread):"","","",
     "archive","",""},false));
  }
  for(String[] c:chatData){
   boolean archived=flag(c,'a');
   if(showArchived!=archived)continue;
   String type=c.length>7?c[7]:"private";
   if(folderFilter.equals("Personali")&&!(type.equals("private")||type.equals("bot")||type.equals("saved")))continue;
   if(folderFilter.equals("Gruppi")&&!type.equals("group"))continue;
   if(folderFilter.equals("Canali")&&!type.equals("channel"))continue;
   if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
   chatRows.add(new ChatRow(c,c[0].equals(current)));}
  chatRows.revalidate();chatRows.repaint();
 }
 void addDatePill(){
  JPanel line=new JPanel(new FlowLayout(FlowLayout.CENTER,0,4));line.setOpaque(false);
  line.setMaximumSize(new Dimension(2000,36));
  JLabel d=new JLabel("Oggi"){protected void paintComponent(Graphics g){
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   g2.setColor(new Color(255,255,255,185));
   g2.fill(new RoundRectangle2D.Float(0,0,getWidth(),getHeight(),getHeight(),getHeight()));
   g2.setColor(new Color(255,255,255,200));
   g2.draw(new RoundRectangle2D.Float(.5f,.5f,getWidth()-1,getHeight()-1,getHeight(),getHeight()));
   g2.dispose();super.paintComponent(g);}};
  d.setFont(F(12.5f,true));d.setForeground(ICON);
  d.setBorder(new EmptyBorder(5,14,5,14));line.add(d);bubbleBox.add(line);
 }
 void openLocal(String path){
  if(path==null||path.isEmpty())return;
  try{Desktop.getDesktop().open(new File(path));}
  catch(Exception e){JOptionPane.showMessageDialog(f,"Impossibile aprire il file: "+e.getMessage());}
 }
 void playAudio(String path,JButton btn){
  try{
   if(path.toLowerCase(Locale.ROOT).endsWith(".wav")){
    javax.sound.sampled.AudioInputStream in=
      javax.sound.sampled.AudioSystem.getAudioInputStream(new File(path));
    javax.sound.sampled.Clip clip=javax.sound.sampled.AudioSystem.getClip();
    clip.open(in);clip.start();btn.setText("⏸ In riproduzione");
    clip.addLineListener(ev->{if(ev.getType()==javax.sound.sampled.LineEvent.Type.STOP)
      SwingUtilities.invokeLater(()->btn.setText("▶ Riproduci"));});
   }else openLocal(path);
  }catch(Exception e){openLocal(path);}
 }
 JComponent mediaImage(String path,int maxW,int maxH){
  BufferedImage im=imageFor(path);if(im==null)return null;
  float scale=Math.min(1f,Math.min(maxW/(float)im.getWidth(),maxH/(float)im.getHeight()));
  int w=Math.max(140,(int)(im.getWidth()*scale)),h=Math.max(100,(int)(im.getHeight()*scale));
  JComponent v=new JComponent(){
   protected void paintComponent(Graphics g){Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    g2.clip(new RoundRectangle2D.Float(0,0,w,h,28,28));
    g2.drawImage(im,0,0,w,h,null);g2.dispose();}};
  v.setPreferredSize(new Dimension(w,h));v.setMaximumSize(new Dimension(w,h));
  v.setAlignmentX(0f);v.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
  return v;
 }
 String unb64(String s){
  try{return new String(Base64.getUrlDecoder().decode(s),
    java.nio.charset.StandardCharsets.UTF_8);}catch(Exception e){return "";}
 }
 void addInlineButtons(JPanel bubble,String[] row){
  String encoded=col(row,11);if(encoded.isEmpty())return;
  for(String line:encoded.split("\n")){
   JPanel r=new JPanel(new GridLayout(1,0,6,0));r.setOpaque(false);
   r.setMaximumSize(new Dimension(2000,42));r.setAlignmentX(0f);
   for(String btn:line.split("\t")){
    String[] parts=btn.split("\\.",-1);if(parts.length<3)continue;
    String label=unb64(parts[0]),type=unb64(parts[1]),data=unb64(parts[2]);
    JButton bt=new JButton(label);bt.setFont(F(13.5f,true));bt.setForeground(ACCENT);
    bt.setFocusPainted(false);bt.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    bt.addActionListener(e->{
     if(type.equals("url")){try{Desktop.getDesktop().browse(new java.net.URI(data));}catch(Exception ex){}}
     else if(type.equals("switch")){msg.setText(data);msg.requestFocus();}
     else if(type.equals("buy"))JOptionPane.showMessageDialog(f,"Pagamento bot non supportato in LinkLoopChat");
     else engine.clickInline(current,col(row,0),type,data);});
    r.add(bt);
   }
   bubble.add(Box.createVerticalStrut(6));bubble.add(r);
  }
 }
 void addBubble(String[] row){
  boolean mine=col(row,2).equals("1");
  String clean=col(row,1),kind=col(row,4),file=col(row,5),thumb=col(row,6);
  JPanel line=new JPanel(new FlowLayout(mine?FlowLayout.RIGHT:FlowLayout.LEFT,0,3));
  line.setOpaque(false);line.setMaximumSize(new Dimension(2000,520));
  boolean sticker=kind.equals("sticker");
  JLabel measure=new JLabel();measure.setFont(F(15,false));
  int tw=measure.getFontMetrics(measure.getFont()).stringWidth(clean);
  int bw=kind.equals("text")?Math.min(430,Math.max(mine?118:104,tw+38)):340;
  JPanel b=new JPanel(){protected void paintComponent(Graphics g){
   if(sticker){super.paintComponent(g);return;}
   Graphics2D g2=(Graphics2D)g.create();
   g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
   int w=getWidth(),h=getHeight();int r=18,tail=6;
   Path2D p=new Path2D.Float();
   if(mine){p.moveTo(r,0);p.lineTo(w-r,0);p.quadTo(w,0,w,r);
    p.lineTo(w,h-tail);p.quadTo(w,h,w-tail,h);p.lineTo(r,h);
    p.quadTo(0,h,0,h-r);p.lineTo(0,r);p.quadTo(0,0,r,0);}
   else{p.moveTo(r,0);p.lineTo(w-r,0);p.quadTo(w,0,w,r);
    p.lineTo(w,h-r);p.quadTo(w,h,w-r,h);p.lineTo(tail,h);
    p.quadTo(0,h,0,h-tail);p.lineTo(0,r);p.quadTo(0,0,r,0);}
   p.closePath();
   g2.setColor(new Color(70,90,140,36));
   Graphics2D sh=(Graphics2D)g2.create();sh.translate(0,2);sh.fill(p);sh.dispose();
   g2.setColor(mine?BUBBLE_OUT:BUBBLE_IN);g2.fill(p);
   g2.setColor(new Color(0,0,0,30));g2.setStroke(new BasicStroke(1f));g2.draw(p);
   g2.dispose();super.paintComponent(g);}};
  b.setOpaque(false);b.setLayout(new BoxLayout(b,BoxLayout.Y_AXIS));
  b.setBorder(new EmptyBorder(sticker?2:9,sticker?2:14,sticker?2:7,sticker?2:14));
  b.setMinimumSize(new Dimension(mine?118:104,0));
  String sender=col(row,12);
  if(!mine&&!sender.isEmpty()&&!sender.equals(currentTitle)){
   JLabel sn=lbl(sender,12.5f,ACCENT,true);sn.setAlignmentX(0f);b.add(sn);}
  String imagePath=!thumb.isEmpty()?thumb:file;
  if(kind.equals("photo")||kind.equals("sticker")||kind.equals("video")
     ||kind.equals("animation")){
   JComponent iv=mediaImage(imagePath,sticker?190:320,sticker?190:360);
   if(iv!=null){
    iv.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){
     if(kind.equals("video")||kind.equals("animation")){
      if(!file.isEmpty())openLocal(file);else engine.downloadMedia(current,col(row,0));
     }else if(!file.isEmpty()&&!file.endsWith(".tgs"))openLocal(file);
     else if(!thumb.isEmpty())openLocal(thumb);
     else engine.downloadMedia(current,col(row,0));}});
    b.add(iv);
   }else{
    JButton ph=new JButton(kind.equals("sticker")?"Sticker"
      :kind.equals("photo")?"📷 Foto":"🎬 Video");
    ph.setAlignmentX(0f);
    ph.addActionListener(e->engine.downloadMedia(current,col(row,0)));b.add(ph);
   }
   if(kind.equals("video")||kind.equals("animation")){
    JButton play=new JButton((file.isEmpty()?"⬇ Scarica video":"▶ Riproduci video")
      +(col(row,10).equals("0")?"":" · "+fmtDur(col(row,10))));
    play.setAlignmentX(0f);play.setForeground(ACCENT);play.setFont(F(13,true));
    play.addActionListener(e->{if(!file.isEmpty())openLocal(file);
     else engine.downloadMedia(current,col(row,0));});
    b.add(Box.createVerticalStrut(6));b.add(play);
   }
  }
  if(kind.equals("audio")||kind.equals("voice")){
   JButton play=new JButton(file.isEmpty()?"⬇ Scarica audio":"▶ Riproduci");
   play.setAlignmentX(0f);play.setForeground(ACCENT);play.setFont(F(14,true));
   play.addActionListener(e->{if(!file.isEmpty())playAudio(file,play);
    else engine.downloadMedia(current,col(row,0));});
   b.add(play);
  }
  if(kind.equals("document")){
   String name=col(row,7).isEmpty()?"Documento":col(row,7);
   JLabel doc=lbl("📄 "+name,15,TEXT,true);doc.setAlignmentX(0f);b.add(doc);
   String meta=(fmtSize(col(row,9))+"  "+col(row,8)).trim();
   if(!meta.isEmpty()){JLabel ml=lbl(meta,12,SUB,false);ml.setAlignmentX(0f);b.add(ml);}
   JButton act=new JButton(file.isEmpty()?"⬇ Scarica documento":"Apri documento");
   act.setAlignmentX(0f);act.setForeground(ACCENT);act.setFont(F(13,true));
   act.addActionListener(e->{if(!file.isEmpty())openLocal(file);
    else engine.downloadMedia(current,col(row,0));});
   b.add(Box.createVerticalStrut(6));b.add(act);
  }
  boolean hideText=sticker||(kind.equals("photo")&&clean.isEmpty())
    ||(kind.equals("video")&&clean.isEmpty());
  if(!clean.isEmpty()&&!hideText){
   JLabel t=new JLabel("<html><div style='width:"+(bw-28)+"px'>"
    +escape(clean).replace("\n","<br>")+"</div></html>");
   t.setFont(F(15,false));t.setForeground(TEXT);t.setAlignmentX(0f);b.add(t);
   java.util.regex.Matcher m=java.util.regex.Pattern
     .compile("/[A-Za-z0-9_]+").matcher(clean);
   if(m.find()){
    JPanel cmds=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));cmds.setOpaque(false);
    cmds.setAlignmentX(0f);Set<String> seen=new HashSet<>();
    while(m.find()){String cmd=m.group();if(!seen.add(cmd))continue;
     JButton cb=new JButton(cmd);cb.setForeground(ACCENT);cb.setFont(F(13,true));
     cb.addActionListener(e->engine.sendMessage(current,cmd));cmds.add(cb);}
    b.add(cmds);
   }
  }
  addInlineButtons(b,row);
  b.add(Box.createVerticalStrut(3));
  JPanel meta=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));meta.setOpaque(false);
  meta.setMaximumSize(new Dimension(2000,16));
  JLabel mt=lbl(col(row,3),11,mine?new Color(0x5A,0x8A,0x4A):SUB,false);
  meta.add(mt);
  if(mine){JComponent ck=new JComponent(){protected void paintComponent(Graphics g){
    Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    icon(g2,"check",9,7,15,ACCENT);g2.dispose();}};
   ck.setPreferredSize(new Dimension(19,14));meta.add(ck);}
  b.add(meta);
  b.addMouseListener(new MouseAdapter(){
   public void mousePressed(MouseEvent e){
    if(e.isPopupTrigger()||SwingUtilities.isRightMouseButton(e))
     bubbleMenu(b,row,e);}});
  line.add(b);bubbleBox.add(line);bubbleBox.revalidate();
  SwingUtilities.invokeLater(()->{JScrollBar bar=bubbleScroll.getVerticalScrollBar();
   bar.setValue(bar.getMaximum());});
 }
 void bubbleMenu(JComponent b,String[] row,MouseEvent e){
  String text=col(row,1);
  JPopupMenu m=new JPopupMenu();
  JMenu react=new JMenu("Reagisci");
  for(String r:new String[]{"👍","❤️","😂","🔥","👏","😮"}){
   JMenuItem i=new JMenuItem(r);
   i.addActionListener(x->engine.react(current,col(row,0),r));react.add(i);}
  m.add(react);
  JMenuItem rep=new JMenuItem("Rispondi");
  rep.addActionListener(x->{replyTo=text;msg.requestFocus();});m.add(rep);
  JMenuItem ed=new JMenuItem("Modifica");
  ed.addActionListener(x->{String v=JOptionPane.showInputDialog(f,"Modifica messaggio",text);
   if(v!=null&&!v.isBlank())engine.editMessage(current,col(row,0),v);});m.add(ed);
  JMenuItem pin=new JMenuItem("Fissa in alto");
  pin.addActionListener(x->engine.pinMessage(current,col(row,0)));m.add(pin);
  JMenuItem cp=new JMenuItem("Copia");
  cp.addActionListener(x->Toolkit.getDefaultToolkit().getSystemClipboard()
   .setContents(new java.awt.datatransfer.StringSelection(text),null));m.add(cp);
  JMenuItem del=new JMenuItem("Elimina");
  del.addActionListener(x->engine.deleteMessage(current,col(row,0)));m.add(del);
  m.show(b,e.getX(),e.getY());
 }
 void attachMenu(JComponent anchor){
  JPopupMenu m=new JPopupMenu();
  String[][] items={{"☁️ Nexiquar Cloud","drive"},{"🖼 Foto","photo"},
   {"🎬 Video","video"},{"📄 Documento","document"},{"🎵 Audio","audio"},
   {"📊 Sondaggio","sondaggio"},{"👤 Contatto","contatto"}};
  for(String[] it:items){JMenuItem i=new JMenuItem(it[0]);
   i.addActionListener(x->attach(it[1]));m.add(i);}
  m.show(anchor,0,-m.getPreferredSize().height);
 }
 void attach(String kind){
  if(kind.equals("drive")){cloudPicker();return;}
  if(kind.equals("contatto")){
   if(profileData==null){engine.requestProfile();
    JOptionPane.showMessageDialog(f,"Carico il tuo profilo…");return;}
   engine.sendMessage(current,"👤 "+col(profileData,1)
     +(col(profileData,2).isEmpty()?"":"\n@"+col(profileData,2))
     +(col(profileData,3).isEmpty()?"":"\n"+col(profileData,3)));return;}
  if(kind.equals("sondaggio")){
   String q=JOptionPane.showInputDialog(f,"Domanda del sondaggio","Quale opzione preferisci?");
   if(q==null)return;
   String a=JOptionPane.showInputDialog(f,"Opzioni separate da virgola","Sì, No");
   if(a==null)return;
   engine.sendMessage(current,"📊 Sondaggio: "+q+"\n"+a.replace(",","  ·  "));return;}
  pickFile(kind);
 }
 void pickFile(String kind){
  JFileChooser fc=new JFileChooser();fc.setDialogTitle("Allega "+kind);
  if(fc.showOpenDialog(f)==JFileChooser.APPROVE_OPTION){
   File file=fc.getSelectedFile();
   engine.sendFile(current,file.getAbsolutePath(),kind);}
 }
 void emojiMenu(JComponent anchor){
  JPopupMenu m=new JPopupMenu();
  JPanel grid=new JPanel(new GridLayout(0,6,2,2));
  for(String e:new String[]{"😀","😂","❤️","👍","🔥","🎉","😮","😢","🙏","👏","🤔","😎"}){
   JButton b=new JButton(e);
   b.addActionListener(x->{msg.setText(msg.getText()+e);m.setVisible(false);});
   grid.add(b);}
  m.add(grid);m.show(anchor,0,-m.getPreferredSize().height);
 }
 javax.sound.sampled.TargetDataLine micLine;Thread micThread;File voiceFile;
 void voice(IconButton mic){
  if(!recording){
   try{
    javax.sound.sampled.AudioFormat fmt=new javax.sound.sampled.AudioFormat(
      44100,16,1,true,false);
    micLine=javax.sound.sampled.AudioSystem.getTargetDataLine(fmt);
    micLine.open(fmt);micLine.start();recording=true;mic.active=true;mic.repaint();
    voiceFile=File.createTempFile("linkloop-voice-",".wav");
    micThread=new Thread(()->{
     try(javax.sound.sampled.AudioInputStream in=
       new javax.sound.sampled.AudioInputStream(micLine)){
      javax.sound.sampled.AudioSystem.write(in,
        javax.sound.sampled.AudioFileFormat.Type.WAVE,voiceFile);
     }catch(Exception ignored){}});
    micThread.setDaemon(true);micThread.start();
    JOptionPane.showMessageDialog(f,"Registrazione in corso: tocca di nuovo il microfono per inviare.");
   }catch(Exception e){
    JOptionPane.showMessageDialog(f,"Microfono non disponibile: "+e.getMessage());}
  }else{
   recording=false;mic.active=false;mic.repaint();
   if(micLine!=null){micLine.stop();micLine.close();}
   try{if(micThread!=null)micThread.join(1500);}catch(Exception ignored){}
   if(voiceFile!=null&&voiceFile.length()>0)
    engine.sendFile(current,voiceFile.getAbsolutePath(),"voice");
  }
 }
 void searchMessages(){
  String q=JOptionPane.showInputDialog(f,"Cerca nei messaggi di questa chat");
  if(q==null||q.isBlank())return;
  String needle=q.toLowerCase(Locale.ITALIAN);
  java.util.List<String> found=new ArrayList<>();
  for(String[] row:currentMessages)
   if(col(row,1).toLowerCase(Locale.ITALIAN).contains(needle))
    found.add(col(row,3)+"  "+col(row,1));
  JOptionPane.showMessageDialog(f,found.isEmpty()?"Nessun risultato"
    :String.join("\n",found),"Risultati ("+found.size()+")",
    JOptionPane.INFORMATION_MESSAGE);
 }
 JPanel infoPanel(String[] info){
  JPanel box=new JPanel();box.setLayout(new BoxLayout(box,BoxLayout.Y_AXIS));
  box.setOpaque(false);box.setBorder(new EmptyBorder(6,6,6,6));
  box.setPreferredSize(new Dimension(430,640));
  // Hero foto stile Telegram iOS
  JPanel hero=new JPanel(null){
   protected void paintComponent(Graphics g){
    Graphics2D g2=(Graphics2D)g.create();
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    int w=getWidth(),h=getHeight();
    g2.clip(new RoundRectangle2D.Float(0,0,w,h,56,56));
    BufferedImage ph=imageFor(col(info,5));
    if(ph!=null){double scale=Math.max(w/(double)ph.getWidth(),h/(double)ph.getHeight());
     int dw=(int)(ph.getWidth()*scale),dh=(int)(ph.getHeight()*scale);
     g2.drawImage(ph,(w-dw)/2,(h-dh)/2,dw,dh,null);}
    else{g2.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.6f,1f},
      new Color[]{ACCENT,VIOLET,new Color(0xFF,0x7A,0xB6)}));
     g2.fillRect(0,0,w,h);
     Avatar av=new Avatar(col(info,1),150,false);
     av.setBounds(0,0,150,150);Graphics2D ag=(Graphics2D)g2.create();ag.translate(w/2-75,h/2-105);av.paint(ag);ag.dispose();}
    g2.setPaint(new GradientPaint(0,(int)(h*.45),new Color(0,0,0,0),0,h,
     new Color(0,0,0,165)));g2.fillRect(0,0,w,h);
    g2.setColor(Color.WHITE);g2.setFont(F(27,true));
    g2.drawString(col(info,1),22,h-44);
    if(!col(info,6).isEmpty()){g2.setFont(F(14,false));
     g2.setColor(new Color(255,255,255,230));
     g2.drawString(col(info,6),22,h-20);}
    g2.dispose();}};
  hero.setOpaque(false);hero.setPreferredSize(new Dimension(418,360));
  hero.setMaximumSize(new Dimension(418,360));hero.setAlignmentX(.5f);
  box.add(hero);box.add(Box.createVerticalStrut(14));
  GlassPanel card=new GlassPanel(26);
  card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
  card.setBorder(new EmptyBorder(8,20,8,20));
  card.setAlignmentX(.5f);card.setMaximumSize(new Dimension(418,1000));
  boolean bot=col(info,7).equals("bot");
  boolean any=false;
  if(!col(info,3).isEmpty()){addInfoRowD(card,"cellulare",col(info,3));any=true;}
  if(!col(info,2).isEmpty()){addInfoRowD(card,"username","@"+col(info,2));any=true;}
  if(!col(info,9).isEmpty()){addInfoRowD(card,"info",col(info,9));any=true;}
  if(!col(info,4).isEmpty()){
   addInfoRowD(card,bot?"descrizione":"bio",col(info,4));any=true;}
  if(!any)addInfoRowD(card,"info","Nessuna informazione pubblica");
  box.add(card);
  return box;
 }
 void addInfoRowD(JPanel card,String label,String value){
  if(card.getComponentCount()>0){
   JSeparator sep=new JSeparator();sep.setForeground(HAIR);
   sep.setMaximumSize(new Dimension(380,1));card.add(sep);}
  JPanel row=new JPanel();row.setLayout(new BoxLayout(row,BoxLayout.Y_AXIS));
  row.setOpaque(false);row.setBorder(new EmptyBorder(10,0,10,0));
  row.setAlignmentX(0f);
  JLabel l=lbl(label,12,SUB,false);row.add(l);
  JLabel v=new JLabel("<html><div style='width:360px'>"
   +escape(value).replace("\n","<br>")+"</div></html>");
  v.setFont(F(15,false));v.setForeground(ACCENT);row.add(v);
  card.add(row);
 }
 // ---------- Picker Nexiquar Cloud diretto ----------
 String cloudStr(java.util.Map<String,Object> it,String k){
  Object v=it.get(k);return v==null?"":String.valueOf(v);}
 void cloudPicker(){
  if(cloud!=null&&cloud.loggedIn()){cloudList();return;}
  JTextField user=new JTextField(
   java.util.prefs.Preferences.userNodeForPackage(Main.class)
    .get("cloudUser",""));
  JPasswordField pass=new JPasswordField();
  JPanel form=new JPanel();form.setLayout(new BoxLayout(form,BoxLayout.Y_AXIS));
  form.add(lbl("Accedi con il tuo account Nexiquar: scegli il file qui "
   +"e parte subito in chat.",13,SUB,false));
  form.add(Box.createVerticalStrut(12));
  form.add(lbl("ID utente Nexiquar",12,SUB,true));form.add(user);
  form.add(Box.createVerticalStrut(10));
  form.add(lbl("Password",12,SUB,true));form.add(pass);
  form.setPreferredSize(new Dimension(380,170));
  int c=JOptionPane.showConfirmDialog(f,form,"☁️ Nexiquar Cloud",
   JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
  if(c!=JOptionPane.OK_OPTION)return;
  String u=user.getText().trim(),pw=new String(pass.getPassword());
  if(u.isEmpty()||pw.isEmpty()){
   JOptionPane.showMessageDialog(f,"Inserisci ID e password Nexiquar");return;}
  new Thread(()->{try{
    DriveClient dc=new DriveClient();dc.login(u,pw);cloud=dc;cloudFolder=null;
    java.util.prefs.Preferences.userNodeForPackage(Main.class)
     .put("cloudUser",u);
    SwingUtilities.invokeLater(this::cloudList);
   }catch(Exception e){SwingUtilities.invokeLater(()->
    JOptionPane.showMessageDialog(f,"Accesso non riuscito: "+e.getMessage(),
     "Nexiquar Cloud",JOptionPane.ERROR_MESSAGE));}}).start();
 }
 void cloudList(){
  DefaultListModel<String> model=new DefaultListModel<>();
  java.util.List<java.util.Map<String,Object>> shown=new ArrayList<>();
  JTextField q=new JTextField();
  Runnable render=()->{
   model.clear();shown.clear();
   String needle=q.getText().trim().toLowerCase(Locale.ITALIAN);
   java.util.List<java.util.Map<String,Object>> items=new ArrayList<>();
   for(java.util.Map<String,Object> it:cloud.miei()){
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
   for(java.util.Map<String,Object> it:items){
    shown.add(it);
    boolean folder=cloudStr(it,"tipo").equals("cartella");
    long size=0;try{size=(long)Double.parseDouble(cloudStr(it,"size"));}
    catch(Exception ignored){}
    model.addElement((folder?"📁 ":"📄 ")+cloudStr(it,"nome")
     +(folder?"":"   ·   "+fmtSize(String.valueOf(size))));}
   if(items.isEmpty())model.addElement("Nessun file qui");};
  render.run();
  q.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
   public void insertUpdate(javax.swing.event.DocumentEvent e){render.run();}
   public void removeUpdate(javax.swing.event.DocumentEvent e){render.run();}
   public void changedUpdate(javax.swing.event.DocumentEvent e){render.run();}});
  JList<String> list=new JList<>(model);list.setFont(F(15,false));
  list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
  JPanel box=new JPanel(new BorderLayout(0,10));
  box.add(q,BorderLayout.NORTH);
  JScrollPane scroll=new JScrollPane(list);
  scroll.setPreferredSize(new Dimension(460,420));box.add(scroll);
  String[] opts=cloudFolder!=null
   ?new String[]{"Apri / Invia","Indietro","Chiudi"}
   :new String[]{"Apri / Invia","Chiudi"};
  int c=JOptionPane.showOptionDialog(f,box,"☁️ Nexiquar Cloud",
   JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,opts,opts[0]);
  if(cloudFolder!=null&&c==1){
   String parent=null;
   for(java.util.Map<String,Object> it:cloud.miei())
    if(cloudStr(it,"id").equals(cloudFolder)){
     String p=cloudStr(it,"genitore");
     parent=p.isEmpty()||p.equals("root")?null:p;}
   cloudFolder=parent;cloudList();return;}
  if(c!=0)return;
  int idx=list.getSelectedIndex();
  if(idx<0||idx>=shown.size())return;
  java.util.Map<String,Object> it=shown.get(idx);
  if(cloudStr(it,"tipo").equals("cartella")){
   cloudFolder=cloudStr(it,"id");cloudList();return;}
  String name=cloudStr(it,"nome");
  new Thread(()->{try{
    byte[] bytes=cloud.download(it,null);
    String safe=name.replaceAll("[^A-Za-z0-9._-]+","_");
    if(safe.isEmpty())safe="file";
    File out=File.createTempFile("cloud-","-"+safe);
    try(FileOutputStream os=new FileOutputStream(out)){os.write(bytes);}
    String mime=cloudStr(it,"mime");
    String kind=mime.startsWith("image/")?"photo"
     :mime.startsWith("video/")?"video"
     :mime.startsWith("audio/")?"audio":"document";
    engine.sendFile(current,out.getAbsolutePath(),kind);
    SwingUtilities.invokeLater(()->
     JOptionPane.showMessageDialog(f,name+" inviato in chat ✓"));
   }catch(Exception e){SwingUtilities.invokeLater(()->
    JOptionPane.showMessageDialog(f,"Invio non riuscito: "+e.getMessage(),
     "Nexiquar Cloud",JOptionPane.ERROR_MESSAGE));}}).start();
 }
 void chatInfoDialog(){
  engine.requestChatInfo(current);
  String[] info=chatInfoData.get(current);
  if(info==null)for(String[] c:chatData)if(c[0].equals(current))
   info=new String[]{c[0],c[1],"","","",c.length>6?c[6]:"",
     c.length>8?c[8]:"",c.length>7?c[7]:"","",""};
  if(info==null)info=new String[]{current,currentTitle,"","","","","",currentType,"",""};
  if(col(info,7).equals("bot")||currentType.equals("bot")){
   String[] opts={"Comandi bot","Chiudi"};
   int c=JOptionPane.showOptionDialog(f,infoPanel(info),"Info",
     0,JOptionPane.PLAIN_MESSAGE,null,opts,opts[1]);
   if(c==0)botCommandsDialog();
  }else JOptionPane.showMessageDialog(f,infoPanel(info),"Info",
    JOptionPane.PLAIN_MESSAGE);
 }
 void chatMenuDialog(){
  String[] opts=currentType.equals("bot")
   ?new String[]{"Info contatto","Comandi bot","Cerca nei messaggi"}
   :new String[]{"Info","Cerca nei messaggi"};
  int c=JOptionPane.showOptionDialog(f,currentTitle,"Menu",
    0,JOptionPane.PLAIN_MESSAGE,null,opts,opts[0]);
  if(c==0)chatInfoDialog();
  else if(currentType.equals("bot")&&c==1)botCommandsDialog();
  else if(c>=0)searchMessages();
 }
 void botCommandsDialog(){
  engine.requestChatInfo(current);
  String[] info=chatInfoData.get(current);
  String commands=info==null?"":col(info,8);
  if(commands.isEmpty()){
   JOptionPane.showMessageDialog(f,
     "Carico i comandi del bot da Telegram… Riapri tra un attimo, oppure scrivi / nel campo messaggio.",
     "Comandi bot",JOptionPane.INFORMATION_MESSAGE);return;}
  String[] lines=commands.split("\n");
  String[] labels=new String[lines.length];
  for(int i=0;i<lines.length;i++){
   String[] parts=lines[i].split("\t",2);
   labels[i]=parts[0]+(parts.length>1&&!parts[1].isEmpty()?" — "+parts[1]:"");}
  int c=JOptionPane.showOptionDialog(f,"Scegli un comando","Comandi bot",
    0,JOptionPane.PLAIN_MESSAGE,null,labels,labels[0]);
  if(c>=0)engine.sendMessage(current,lines[c].split("\t",2)[0]);
 }
 void contactsDialog(){
  engine.requestContacts();
  JPanel box=new JPanel();box.setLayout(new BoxLayout(box,BoxLayout.Y_AXIS));
  if(contactsData.isEmpty())box.add(lbl("Carico i contatti da Telegram…",15,SUB,false));
  JDialog[] holder=new JDialog[1];
  for(String[] contact:contactsData){
   JPanel row=new JPanel(new BorderLayout(13,0));
   row.setBorder(new EmptyBorder(8,10,8,10));
   row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
   Avatar av=new Avatar(col(contact,1),52,col(contact,5).equals("in linea"));
   av.photoPath=col(contact,4);row.add(av,BorderLayout.WEST);
   JPanel texts=new JPanel();texts.setLayout(new BoxLayout(texts,BoxLayout.Y_AXIS));
   texts.setOpaque(false);texts.add(lbl(col(contact,1),16,TEXT,true));
   String sub=!col(contact,2).isEmpty()?"@"+col(contact,2)
     :!col(contact,3).isEmpty()?col(contact,3):col(contact,5);
   if(!sub.isEmpty())texts.add(lbl(sub,13,SUB,false));
   row.add(texts);
   row.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){
    if(holder[0]!=null)holder[0].dispose();engine.openContact(col(contact,0));}});
   box.add(row);
  }
  JScrollPane scroll=new JScrollPane(box);
  scroll.setPreferredSize(new Dimension(420,520));
  JOptionPane pane=new JOptionPane(scroll,JOptionPane.PLAIN_MESSAGE,
    JOptionPane.DEFAULT_OPTION,null,new String[]{"Chiudi"},"Chiudi");
  holder[0]=pane.createDialog(f,"Contatti");holder[0].setVisible(true);
 }
 void profileDialog(){
  engine.requestProfile();
  if(profileData==null){
   JOptionPane.showMessageDialog(f,"Carico il tuo profilo da Telegram…",
     "Profilo",JOptionPane.INFORMATION_MESSAGE);return;}
  JOptionPane.showMessageDialog(f,infoPanel(profileData),"Profilo",
    JOptionPane.PLAIN_MESSAGE);
 }
 void settingsDialog(){
  engine.requestProfile();
  String who=profileData==null?"Account Telegram collegato"
    :col(profileData,1)+(col(profileData,2).isEmpty()?"":"  @"+col(profileData,2));
  String[] opts={who,"Profilo","Contatti","Aspetto: Liquid Glass Nexiquar",
   "Lingua: Italiano","Esci dall'account"};
  int c=JOptionPane.showOptionDialog(f,"Impostazioni LinkLoopChat","Impostazioni",
   0,JOptionPane.PLAIN_MESSAGE,null,opts,opts[1]);
  if(c==1)profileDialog();else if(c==2)contactsDialog();
  else if(c==5){
   int yes=JOptionPane.showConfirmDialog(f,
     "Vuoi uscire dal tuo account Telegram in LinkLoopChat?","Esci",
     JOptionPane.YES_NO_OPTION);
   if(yes==JOptionPane.YES_OPTION)engine.logout();}
 }
 static String escape(String s){
  return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
 public void onState(TelegramEngine.State s,String m){
  SwingUtilities.invokeLater(()->{
   status.setText("<html><div style='text-align:center;width:260px'>"
    +escape(m)+"</div></html>");
   if(s==TelegramEngine.State.READY){engine.requestProfile();cards.show(screens,"chat");}
   else if(s==TelegramEngine.State.NEED_PHONE)cards.show(screens,"login");});
 }
 public void onChats(java.util.List<String[]> c){
  SwingUtilities.invokeLater(()->{chatData=new ArrayList<>(c);renderChats();
   for(String[] row:chatData)if(row[0].equals(current)){
    chatSub.setText(subFor(row));
    headerAvatar.photoPath=row.length>6?row[6]:"";
    headerAvatar.online=flag(row,'o');headerAvatar.repaint();
    if(pinBar!=null){pinned.setText(pinnedFor(current));
     pinBar.setVisible(!pinnedFor(current).isEmpty());}
   }});}
 public void onMessages(String chat,java.util.List<String[]> m){
  SwingUtilities.invokeLater(()->{
   if(!chat.equals(current))return;
   currentMessages=new ArrayList<>(m);
   bubbleBox.removeAll();addDatePill();
   for(String[] row:m)addBubble(row);
   bubbleBox.revalidate();bubbleBox.repaint();});
 }
 public void onContacts(java.util.List<String[]> c){
  SwingUtilities.invokeLater(()->contactsData=new ArrayList<>(c));}
 public void onProfile(String[] profile){
  SwingUtilities.invokeLater(()->profileData=profile);}
 public void onChatInfo(String chat,String[] info){
  SwingUtilities.invokeLater(()->{chatInfoData.put(chat,info);
   if(chat.equals(current)){
    if(!col(info,6).isEmpty())chatSub.setText(col(info,6));
    headerAvatar.photoPath=col(info,5);headerAvatar.repaint();
   }});}
 public void onNavigateChat(String chat,String title){
  SwingUtilities.invokeLater(()->{current=chat;currentTitle=title;currentType="private";
   chatTitle.setText(title);chatSub.setText("");cards.show(screens,"chat");});}
 public void onNotice(String message){
  SwingUtilities.invokeLater(()->{
   if(message.startsWith("URL:")){
    try{Desktop.getDesktop().browse(new java.net.URI(message.substring(4)));}
    catch(Exception ignored){}
   }else JOptionPane.showMessageDialog(f,message,"LinkLoopChat",
     JOptionPane.INFORMATION_MESSAGE);});}
 public static void main(String[]a){
  boolean demo=Arrays.asList(a).contains("--demo");String shot=null;
  for(String s:a)if(s.startsWith("--shot="))shot=s.substring(7);
  final String fs=shot;
  SwingUtilities.invokeLater(()->new Main(demo,fs));
 }
}
