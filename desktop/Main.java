package app.nexiquar.linkloopchat;
import javax.swing.*;import javax.swing.border.*;import java.awt.*;import java.awt.event.*;
import java.awt.geom.*;import java.awt.image.BufferedImage;import java.io.*;import java.util.*;
import javax.imageio.ImageIO;

/** LinkLoopChat desktop (Linux/Windows) — client Telegram non ufficiale Nexiquar.
 *  Layout del Telegram ufficiale dello screenshot (titolo + menu, ricerca
 *  "Cerca chat" a pillola, Chat archiviate, righe chat avatar/ora/badge,
 *  pulsante + e barra inferiore flottante Chat/Contatti/Impostazioni/Profilo)
 *  con la grafica Liquid Glass del Nexiquar Store: aurora scura dietro tutto,
 *  pannelli che campionano il backdrop sfocato, rifrazione, tinta vetro,
 *  riflesso speculare, rim light ciano/bianco/viola, ombre morbide.
 *  Accesso solo numero + codice: api_id/api_hash sono integrati nell'app da
 *  Nexiquar (AppCredentials, iniettati in build dopo lo sblocco Telegram),
 *  l'utente non va mai su my.telegram.org. Motore TDLib via TelegramEngine. */
public class Main implements TelegramEngine.Listener{
 // Palette ufficiale Telegram darkblue (night/darkblue .attheme, GPLv2)
 static final Color BG=new Color(0x0B,0x12,0x26),PANEL=new Color(0x1B,0x2A,0x4A),
   BAR=new Color(0x1E,0x2E,0x52),SEARCH=new Color(0x22,0x33,0x59),
   TEXT=Color.WHITE,SUB=new Color(0xB9,0xC6,0xDE),
   BLUE=new Color(0x2A,0xAB,0xEE),UNREAD=new Color(0x64,0xB5,0xEF),
   BUBBLE_IN=new Color(0x24,0x36,0x5E),BUBBLE_OUT=new Color(0x1E,0x6F,0xD6),
   SELECTED=new Color(0x1E,0x6F,0xD6),HOVER=new Color(0x24,0x36,0x5E);
 JFrame f=new JFrame("LinkLoopChat");
 JPanel root=new AuroraPanel(new BorderLayout());
 CardLayout cards=new CardLayout();JPanel screens=new JPanel(cards);
 JLabel status=new JLabel(" "),chatTitle=new JLabel("Messaggi salvati"),
   chatSub=new JLabel("Anteprima LinkLoopChat"),pinned=new JLabel("Nessun messaggio fissato");
 String replyTo=null;boolean recording=false;
 JTextField phone=new JTextField("+39"),code=new HintField(),msg=new HintField(),search=new HintField();
 JPasswordField password=new HintPassword();
 JPanel chatRows=new JPanel(),bubbleBox=new JPanel();
 JScrollPane bubbleScroll;
 java.util.List<String[]> chatData=new ArrayList<>();
 String current="saved";TelegramEngine engine=new PendingTdlibEngine();

 // ===== VERO LIQUID GLASS DEL NEXIQUAR STORE (aurora scura) =====
 static BufferedImage auroraImg,blurredAurora;static int auroraW,auroraH;
 static void drawAurora(Graphics2D g,int w,int h){
   g.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.38f,.72f,1f},
     new Color[]{new Color(0x16,0x1B,0x3D),new Color(0x0B,0x1E,0x3A),
       new Color(0x24,0x14,0x3D),new Color(0x0A,0x24,0x2E)}));
   g.fillRect(0,0,w,h);
   Object[][] blobs={{.05f,.02f,.62f,new Color(0x5B,0x3D,0xFF)},{.98f,.06f,.55f,new Color(0x00,0x9E,0xFF)},
     {.92f,.46f,.58f,new Color(0xC2,0x2E,0x8F)},{.02f,.60f,.55f,new Color(0x00,0xA8,0x7A)},
     {.45f,.98f,.65f,new Color(0xB8,0x5A,0x1E)},{.55f,.28f,.42f,new Color(0x2E,0x5C,0xFF)}};
   for(Object[] b:blobs){
     float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);Color col=(Color)b[3];
     g.setPaint(new RadialGradientPaint(cx,cy,r,new float[]{0f,.55f,1f},
       new Color[]{new Color(col.getRed(),col.getGreen(),col.getBlue(),175),
         new Color(col.getRed(),col.getGreen(),col.getBlue(),110),new Color(0,0,0,0)}));
     g.fillOval((int)(cx-r),(int)(cy-r),(int)(2*r),(int)(2*r));
   }
 }
 static void ensureAurora(int w,int h){
   if(w<=0||h<=0||(w==auroraW&&h==auroraH&&auroraImg!=null))return;
   auroraW=w;auroraH=h;
   auroraImg=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
   Graphics2D g=auroraImg.createGraphics();drawAurora(g,w,h);g.dispose();
   int sw=Math.max(1,w/4),sh=Math.max(1,h/4);
   BufferedImage small=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
   Graphics2D sg=small.createGraphics();
   sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
   sg.drawImage(auroraImg,0,0,sw,sh,null);sg.dispose();
   // box blur due passaggi, come nello Store Android
   for(int pass=0;pass<2;pass++){
     BufferedImage out=new BufferedImage(sw,sh,BufferedImage.TYPE_INT_ARGB);
     for(int y=0;y<sh;y++)for(int x=0;x<sw;x++){
       long a=0,r=0,gg=0,b=0;int n=0;
       for(int k=-5;k<=5;k++){
         int xx=pass==0?Math.min(sw-1,Math.max(0,x+k)):x;
         int yy=pass==0?y:Math.min(sh-1,Math.max(0,y+k));
         int col=small.getRGB(xx,yy);a+=(col>>>24)&255;r+=(col>>16)&255;gg+=(col>>8)&255;b+=col&255;n++;
       }
       out.setRGB(x,y,((int)(a/n)<<24)|((int)(r/n)<<16)|((int)(gg/n)<<8)|(int)(b/n));
     }
     small=out;
   }
   blurredAurora=small;
 }
 static class AuroraPanel extends JPanel{
   AuroraPanel(LayoutManager lm){super(lm);setOpaque(false);}
   protected void paintComponent(Graphics g){
     ensureAurora(getWidth(),getHeight());
     if(auroraImg!=null)g.drawImage(auroraImg,0,0,null);
     super.paintComponent(g);
   }
 }
 /** Vetro Liquid Glass Store: backdrop sfocato campionato, rifrazione, speculare, rim. */
 static class GlassPanel extends JPanel{
   final int radius;Color base;boolean selected=false;
   GlassPanel(LayoutManager lm,int radius,Color base){super(lm);this.radius=radius;this.base=base;setOpaque(false);}
   GlassPanel(int radius,Color base){this(null,radius,base);}
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     int w=getWidth(),h=getHeight();
     g2.setColor(new Color(0,0,0,90));
     g2.fill(new RoundRectangle2D.Float(2,4,w-4,h-4,radius*2,radius*2));
     Shape clip=new RoundRectangle2D.Float(1,1,w-2,h-2,radius*2,radius*2);
     g2.clip(clip);
     // backdrop vero: aurora sfocata campionata dietro il pannello, rifratta
     try{
       Component topC=SwingUtilities.getRoot(this);
       ensureAurora(topC.getWidth(),topC.getHeight());
       if(blurredAurora!=null){
         Point loc=SwingUtilities.convertPoint(this,0,0,topC);
         int bw=blurredAurora.getWidth(),bh=blurredAurora.getHeight();
         double sx=bw/(double)Math.max(1,topC.getWidth()),sy=bh/(double)Math.max(1,topC.getHeight());
         float zoom=.055f;
         int x0=Math.max(0,(int)((loc.x+w*zoom)*sx)),y0=Math.max(0,(int)((loc.y+h*zoom)*sy));
         int x1=Math.min(bw,(int)((loc.x+w*(1-zoom))*sx)),y1=Math.min(bh,(int)((loc.y+h*(1-zoom))*sy));
         if(x1>x0&&y1>y0){
           g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
           g2.drawImage(blurredAurora,0,0,w,h,x0,y0,x1,y1,null);
         }
       }
     }catch(Exception ignored){}
     Color top=new Color(base.getRed(),base.getGreen(),base.getBlue(),165);
     Color bot=new Color(Math.max(0,base.getRed()-14),Math.max(0,base.getGreen()-14),
       Math.max(0,base.getBlue()-14),185);
     g2.setPaint(new GradientPaint(0,0,top,0,h,bot));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,120),0,(int)(h*.55),
       new Color(255,255,255,0)));
     g2.fillRect(0,0,w,h);
     g2.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(255,255,255,46),new Color(255,255,255,0),new Color(180,220,255,30)}));
     g2.fillRect(0,0,w,h);g2.dispose();
     Graphics2D g3=(Graphics2D)g.create();
     g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g3.setStroke(new BasicStroke(1.1f));
     g3.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(190,240,255,235),new Color(255,255,255,200),new Color(205,180,255,170)}));
     g3.draw(new RoundRectangle2D.Float(1.4f,1.4f,w-2.8f,h-2.8f,radius*2,radius*2));
     g3.dispose();super.paintComponent(g);
   }
 }
 static class GlassButton extends JButton{
   final boolean solid;
   GlassButton(String t,boolean solid){
     super(t);this.solid=solid;setOpaque(false);setContentAreaFilled(false);
     setBorderPainted(false);setFocusPainted(false);
     setForeground(solid?Color.WHITE:UNREAD);
     setFont(getFont().deriveFont(Font.BOLD,14f));
     setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     setBorder(new EmptyBorder(9,20,9,20));
   }
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     int w=getWidth(),h=getHeight();
     g2.clip(new RoundRectangle2D.Float(1,1,w-2,h-2,h,h));
     Color top=solid?new Color(0x2E,0x9B,0xFF,240):new Color(0x2A,0x3E,0x66,120);
     Color bot=solid?new Color(0x00,0x5F,0xD6,240):new Color(0x1E,0x2E,0x52,150);
     g2.setPaint(new GradientPaint(0,0,top,0,h,bot));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,solid?90:120),0,(int)(h*.6),
       new Color(255,255,255,0)));
     g2.fillRect(0,0,w,h);g2.dispose();
     Graphics2D g3=(Graphics2D)g.create();
     g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g3.setStroke(new BasicStroke(1.1f));
     g3.setColor(new Color(170,220,255,130));
     g3.draw(new RoundRectangle2D.Float(1.4f,1.4f,w-2.8f,h-2.8f,h,h));
     g3.dispose();super.paintComponent(g);
   }
 }
 static class Avatar extends JComponent{
   final String initials;final Color c1,c2;final int size;
   Avatar(String name,int size){
     this.size=size;setPreferredSize(new Dimension(size,size));
     String[] p=name.trim().split("\\s+");
     initials=(p[0].substring(0,1)+(p.length>1?p[1].substring(0,1):"")).toUpperCase(Locale.ITALIAN);
     Color[][] pal={{new Color(0xE1,0x70,0x76),new Color(0xD9,0x5E,0x67)},
       {new Color(0xFA,0xA7,0x74),new Color(0xF0,0x8A,0x5C)},
       {new Color(0xA6,0x95,0xE7),new Color(0x8A,0x7D,0xE0)},
       {new Color(0x7B,0xC8,0x62),new Color(0x5C,0xB5,0x4A)},
       {new Color(0x6E,0xC9,0xCB),new Color(0x4A,0xB3,0xB5)},
       {new Color(0x65,0xAD,0xE1),new Color(0x4A,0x95,0xD9)},
       {new Color(0xEE,0x7A,0xAE),new Color(0xE0,0x5E,0x97)}};
     Color[] c=pal[Math.abs(name.hashCode())%pal.length];c1=c[0];c2=c[1];
   }
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g2.setPaint(new GradientPaint(0,0,c1,size,size,c2));g2.fillOval(1,1,size-2,size-2);
     g2.setColor(Color.WHITE);g2.setFont(getFont().deriveFont(Font.BOLD,size*0.38f));
     FontMetrics fm=g2.getFontMetrics();
     g2.drawString(initials,(size-fm.stringWidth(initials))/2,
       (size+fm.getAscent()-fm.getDescent())/2);
     g2.dispose();
   }
 }
 static class HintField extends JTextField{
   String hint="";
   protected void paintComponent(Graphics g){
     super.paintComponent(g);
     if(getText().isEmpty()&&!hint.isEmpty()){
       Graphics2D g2=(Graphics2D)g.create();
       g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
       g2.setColor(SUB);g2.setFont(getFont());
       FontMetrics fm=g2.getFontMetrics();
       g2.drawString(hint,14,(getHeight()+fm.getAscent()-fm.getDescent())/2);g2.dispose();
     }
   }
 }
 static class HintPassword extends JPasswordField{
   String hint="";
   protected void paintComponent(Graphics g){
     super.paintComponent(g);
     if(getPassword().length==0&&!hint.isEmpty()){
       Graphics2D g2=(Graphics2D)g.create();
       g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
       g2.setColor(SUB);g2.setFont(getFont());
       FontMetrics fm=g2.getFontMetrics();
       g2.drawString(hint,14,(getHeight()+fm.getAscent()-fm.getDescent())/2);g2.dispose();
     }
   }
 }
 JLabel lbl(String s,float size,Color c,boolean bold){
   JLabel l=new JLabel(s);l.setFont(l.getFont().deriveFont(bold?Font.BOLD:Font.PLAIN,size));
   l.setForeground(c);return l;
 }
 JTextField field(JTextField t,String hint){
   t.setOpaque(false);t.setBorder(new EmptyBorder(10,14,10,14));
   t.setFont(t.getFont().deriveFont(15f));t.setForeground(TEXT);t.setCaretColor(BLUE);
   if(t instanceof HintField hf)hf.hint=hint;
   if(t instanceof HintPassword hp)hp.hint=hint;
   return t;
 }
 GlassPanel fieldBox(JComponent inner){
   GlassPanel g=new GlassPanel(new BorderLayout(),22,SEARCH);g.add(inner);return g;
 }
 Main(boolean demo,String shot){
   f.setDefaultCloseOperation(3);f.setSize(1120,720);
   f.setMinimumSize(new Dimension(900,580));f.setLocationRelativeTo(null);
   screens.setOpaque(false);
   screens.add(loginScreen(),"login");screens.add(chatScreen(),"chat");
   search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
     public void insertUpdate(javax.swing.event.DocumentEvent e){renderChats();}
     public void removeUpdate(javax.swing.event.DocumentEvent e){renderChats();}
     public void changedUpdate(javax.swing.event.DocumentEvent e){renderChats();}});
   root.add(screens);f.add(root);f.setVisible(true);
   engine.start(AppCredentials.API_ID,AppCredentials.API_HASH,this);
   if(demo)engine.sendCode("");
   if(shot!=null){
     javax.swing.Timer t=new javax.swing.Timer(900,e->{
       try{
         BufferedImage img=new BufferedImage(f.getWidth(),f.getHeight(),
           BufferedImage.TYPE_INT_ARGB);
         Graphics2D g=img.createGraphics();f.getContentPane().printAll(g);g.dispose();
         ImageIO.write(img,"png",new File(shot));System.out.println("shot "+shot);
       }catch(Exception ex){ex.printStackTrace();}
       System.exit(0);
     });t.setRepeats(false);t.start();
   }
 }
 JPanel loginScreen(){
   JPanel wrap=new JPanel(new GridBagLayout());wrap.setOpaque(false);
   GlassPanel card=new GlassPanel(28,PANEL);
   card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
   card.setBorder(new EmptyBorder(26,34,22,34));
   card.setPreferredSize(new Dimension(440,620));
   Avatar av=new Avatar("Link Loop",72);av.setAlignmentX(.5f);
   av.setMinimumSize(new Dimension(72,72));av.setMaximumSize(new Dimension(72,72));
   card.add(av);card.add(Box.createVerticalStrut(14));
   JLabel title=lbl("LinkLoopChat",28,TEXT,true);title.setAlignmentX(.5f);card.add(title);
   JLabel sub=lbl("Accedi con il tuo numero Telegram",14,SUB,false);
   sub.setAlignmentX(.5f);card.add(Box.createVerticalStrut(4));card.add(sub);
   card.add(Box.createVerticalStrut(14));
   status.setFont(status.getFont().deriveFont(13f));status.setForeground(SUB);
   status.setAlignmentX(.5f);status.setMaximumSize(new Dimension(370,52));
   card.add(status);card.add(Box.createVerticalStrut(10));
   addStep(card,phone,"Numero di telefono","Invia codice",
     e->engine.sendPhone(phone.getText()));
   addStep(card,code,"Codice ricevuto via Telegram",null,null);
   addStep(card,password,"Password 2FA (se richiesta)","Accedi",
     e->{if(!new String(password.getPassword()).isEmpty())
            engine.sendPassword(new String(password.getPassword()));
          else engine.sendCode(code.getText());});
   GlassButton preview=new GlassButton("Guarda l'anteprima",false);
   preview.setAlignmentX(.5f);preview.addActionListener(e->engine.sendCode(""));
   card.add(Box.createVerticalStrut(8));card.add(preview);
   JLabel note=lbl("<html><div style='text-align:center;width:270px'>"
     +"Client non ufficiale Nexiquar. Le credenziali dell'app sono integrate: "
     +"ti servono solo numero e codice.</div></html>",11.5f,SUB,false);
   note.setAlignmentX(.5f);card.add(Box.createVerticalStrut(12));card.add(note);
   wrap.add(card);return wrap;
 }
 void addStep(JPanel card,JTextField a,String hint,String btn,ActionListener act){
   GlassPanel fa=fieldBox(field(a,hint));fa.setMaximumSize(new Dimension(372,48));
   card.add(fa);card.add(Box.createVerticalStrut(10));
   if(btn!=null){
     GlassButton gb=new GlassButton(btn,true);gb.setAlignmentX(.5f);
     gb.addActionListener(act);card.add(gb);card.add(Box.createVerticalStrut(12));
   }
 }
 JPanel chatScreen(){
   JPanel p=new JPanel(new BorderLayout());p.setOpaque(false);
   // Lista chat (Telegram Desktop)
   JPanel left=new JPanel(new BorderLayout(0,8));left.setOpaque(false);
   left.setBorder(new EmptyBorder(12,10,10,10));
   left.setPreferredSize(new Dimension(372,600));
   JPanel lh=new JPanel();lh.setOpaque(false);
   lh.setLayout(new BoxLayout(lh,BoxLayout.Y_AXIS));
   JPanel titleRow=new JPanel(new BorderLayout());titleRow.setOpaque(false);
   titleRow.add(lbl("LinkLoopChat",24f,TEXT,true));
   GlassButton dots=new GlassButton("⋮",false);
   dots.addActionListener(e->settingsDialog());
   titleRow.add(dots,BorderLayout.EAST);lh.add(titleRow);
   lh.add(Box.createVerticalStrut(8));
   GlassPanel searchBox=fieldBox(field(search,"🔍   Cerca chat"));
   searchBox.setMaximumSize(new Dimension(400,48));lh.add(searchBox);
   left.add(lh,BorderLayout.NORTH);
   chatRows.setOpaque(false);chatRows.setLayout(new BoxLayout(chatRows,BoxLayout.Y_AXIS));
   JScrollPane cs=new JScrollPane(chatRows);cs.setOpaque(false);
   cs.getViewport().setOpaque(false);cs.setBorder(null);
   cs.getVerticalScrollBar().setUnitIncrement(16);cs.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
   left.add(cs);
   GlassPanel lb=new GlassPanel(new GridLayout(1,4,6,0),30,BAR);
   lb.setBorder(new EmptyBorder(6,8,6,8));
   String[] tabs={"Chat","Contatti","Impostazioni","Profilo"};
   for(String t:tabs){
     GlassButton b=new GlassButton(t,t.endsWith("Chat"));
     b.setFont(b.getFont().deriveFont(Font.BOLD,10f));
     b.setBorder(new EmptyBorder(8,4,8,4));
     b.addActionListener(e->{if(t.endsWith("Profilo"))profileDialog();
       else if(t.endsWith("Impostazioni"))settingsDialog();
       else if(t.endsWith("Contatti"))contactsDialog();});
     lb.add(b);
   }
   left.add(lb,BorderLayout.SOUTH);
   p.add(left,BorderLayout.WEST);
   // Conversazione
   JPanel right=new JPanel(new BorderLayout(0,8));right.setOpaque(false);
   right.setBorder(new EmptyBorder(10,0,10,10));
   GlassPanel header=new GlassPanel(new BorderLayout(10,0),26,BAR);
   header.setBorder(new EmptyBorder(8,14,8,14));
   header.add(new Avatar("Messaggi salvati",44),BorderLayout.WEST);
   JPanel rt=new JPanel();rt.setOpaque(false);
   rt.setLayout(new BoxLayout(rt,BoxLayout.Y_AXIS));
   chatTitle.setFont(chatTitle.getFont().deriveFont(Font.BOLD,16.5f));
   chatTitle.setForeground(TEXT);
   chatSub.setFont(chatSub.getFont().deriveFont(12.5f));chatSub.setForeground(SUB);
   rt.add(chatTitle);rt.add(chatSub);header.add(rt);
   JPanel tools=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));tools.setOpaque(false);
   GlassButton bs=new GlassButton("🔍",false);bs.addActionListener(e->searchMessages());
   GlassButton bp=new GlassButton("⋮",false);bp.addActionListener(e->profileDialog());
   tools.add(bs);tools.add(bp);header.add(tools,BorderLayout.EAST);
   JPanel north=new JPanel(new BorderLayout(0,6));north.setOpaque(false);
   north.add(header,BorderLayout.NORTH);
   GlassPanel pinBox=new GlassPanel(new BorderLayout(),14,BAR);
   pinBox.setBorder(new EmptyBorder(6,12,6,12));
   pinned.setFont(pinned.getFont().deriveFont(12.5f));pinned.setForeground(SUB);
   pinBox.add(pinned);north.add(pinBox,BorderLayout.SOUTH);
   right.add(north,BorderLayout.NORTH);
   bubbleBox.setOpaque(false);bubbleBox.setLayout(new BoxLayout(bubbleBox,BoxLayout.Y_AXIS));
   bubbleBox.setBorder(new EmptyBorder(8,16,8,8));
   bubbleScroll=new JScrollPane(bubbleBox);bubbleScroll.setOpaque(false);
   bubbleScroll.getViewport().setOpaque(false);bubbleScroll.setBorder(null);
   bubbleScroll.getVerticalScrollBar().setUnitIncrement(16);bubbleScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
   right.add(bubbleScroll);
   // Composer Liquid Glass a pillola
   GlassPanel composer=new GlassPanel(new BorderLayout(6,0),26,BAR);
   composer.setBorder(new EmptyBorder(6,8,6,8));
   JPanel cbtns=new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));cbtns.setOpaque(false);
   GlassButton emoji=new GlassButton("☺",false);
   emoji.addActionListener(e->emojiMenu(emoji));
   GlassButton attach=new GlassButton("Allega",false);
   attach.addActionListener(e->attachMenu(attach));
   cbtns.add(emoji);cbtns.add(attach);composer.add(cbtns,BorderLayout.WEST);
   composer.add(fieldBox(field(msg,"Messaggio")));
   JPanel east=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,0));east.setOpaque(false);
   GlassButton mic=new GlassButton("Vocale",false);mic.addActionListener(e->voice(mic));
   GlassButton send=new GlassButton("➤",true);
   ActionListener doSend=e->{
     String t=msg.getText().trim();if(t.isEmpty())return;
     addBubble(replyTo==null?t:"↩ "+replyTo+"\n"+t,true);
     replyTo=null;msg.setText("");engine.sendMessage(current,t);
   };
   send.addActionListener(doSend);msg.addActionListener(doSend);
   east.add(mic);east.add(send);composer.add(east,BorderLayout.EAST);
   right.add(composer,BorderLayout.SOUTH);
   p.add(right);
   return p;
 }
 void bubbleMenu(JComponent b,String text,MouseEvent e){
   JPopupMenu m=new JPopupMenu();
   JMenu react=new JMenu("Reagisci");
   for(String r:new String[]{"👍","❤️","😂","🔥","👏","😮"}){
     JMenuItem i=new JMenuItem(r);
     i.addActionListener(x->addBubble(r+"  reazione al messaggio",true));react.add(i);
   }
   m.add(react);
   JMenuItem rep=new JMenuItem("Rispondi");
   rep.addActionListener(x->{replyTo=text;msg.requestFocus();});m.add(rep);
   JMenuItem ed=new JMenuItem("Modifica");
   ed.addActionListener(x->{String v=JOptionPane.showInputDialog(f,"Modifica messaggio",text);
     if(v!=null&&!v.isBlank())addBubble(v+"  (modificato)",true);});m.add(ed);
   JMenuItem pin=new JMenuItem("Fissa in alto");
   pin.addActionListener(x->pinned.setText("📌 "+text));m.add(pin);
   JMenuItem cp=new JMenuItem("Copia");
   cp.addActionListener(x->Toolkit.getDefaultToolkit().getSystemClipboard()
     .setContents(new java.awt.datatransfer.StringSelection(text),null));m.add(cp);
   JMenuItem del=new JMenuItem("Elimina");
   del.addActionListener(x->{Container par=b.getParent();
     if(par!=null){bubbleBox.remove(par);bubbleBox.revalidate();bubbleBox.repaint();}});
   m.add(del);m.show(b,e.getX(),e.getY());
 }
 void attachMenu(JComponent anchor){
   JPopupMenu m=new JPopupMenu();
   String[][] items={{"☁️ Nexiquar Drive","drive"},{"🖼 Foto","foto"},
     {"🎬 Video","video"},{"📄 Documento","documento"},{"🎵 Audio","audio"},
     {"📍 Posizione","posizione"},{"📊 Sondaggio","sondaggio"},{"👤 Contatto","contatto"}};
   for(String[] it:items){
     JMenuItem i=new JMenuItem(it[0]);
     i.addActionListener(x->attach(it[1]));m.add(i);
   }
   m.show(anchor,0,-m.getPreferredSize().height);
 }
 void attach(String kind){
   if(kind.equals("drive")){
     String[] opts={"Scegli un file dal dispositivo","Apri Nexiquar Drive nel browser","Annulla"};
     int c=JOptionPane.showOptionDialog(f,
       "Allega da Nexiquar Drive: scegli un file scaricato da Drive oppure apri Drive per scaricarlo.",
       "Nexiquar Drive",0,JOptionPane.INFORMATION_MESSAGE,null,opts,opts[0]);
     if(c==1){try{Desktop.getDesktop().browse(
       new java.net.URI("https://nexicloud.netlify.app/drive"));}catch(Exception ex){}}
     else if(c==0)pickFile("Nexiquar Drive");
     return;
   }
   if(kind.equals("posizione")){addBubble("📍 Posizione condivisa\nApri in mappa (anteprima)",true);return;}
   if(kind.equals("contatto")){addBubble("👤 Contatto condiviso (anteprima)",true);return;}
   if(kind.equals("sondaggio")){
     String q=JOptionPane.showInputDialog(f,"Domanda del sondaggio","Quale opzione preferisci?");
     if(q==null)return;
     String a=JOptionPane.showInputDialog(f,"Opzioni separate da virgola","Sì, No");
     if(a==null)return;
     addBubble("📊 Sondaggio: "+q+"\n"+a.replace(",","  ·  ")
       +"\nTocca un'opzione per votare (anteprima)",true);return;
   }
   pickFile(switch(kind){case "foto"->"Foto";case "video"->"Video";
     case "audio"->"Audio";default->"Documento";});
 }
 void pickFile(String label){
   JFileChooser fc=new JFileChooser();fc.setDialogTitle("Allega "+label);
   if(fc.showOpenDialog(f)==JFileChooser.APPROVE_OPTION){
     File file=fc.getSelectedFile();
     addBubble(label+": "+file.getName()+"\n"
       +Math.max(1,file.length()/1024)+" KB · pronto per l'invio",true);
   }
 }
 void emojiMenu(JComponent anchor){
   JPopupMenu m=new JPopupMenu();
   JPanel grid=new JPanel(new GridLayout(0,6,2,2));
   for(String e:new String[]{"😀","😂","❤️","👍","🔥","🎉","😮","😢","🙏","👏","🤔","😎"}){
     JButton b=new JButton(e);
     b.addActionListener(x->{msg.setText(msg.getText()+e);m.setVisible(false);});
     grid.add(b);
   }
   m.add(grid);m.addSeparator();
   JMenuItem st=new JMenuItem("Sticker");
   st.addActionListener(x->addBubble("Sticker Nexiquar (anteprima)",true));m.add(st);
   JMenuItem gif=new JMenuItem("GIF");
   gif.addActionListener(x->addBubble("GIF (anteprima)",true));m.add(gif);
   m.show(anchor,0,-m.getPreferredSize().height);
 }
 void voice(GlassButton mic){
   recording=!recording;mic.setText(recording?"Stop":"Vocale");
   if(!recording)addBubble("🎤 Messaggio vocale · 0:07  ▶",true);
 }
 void searchMessages(){
   String q=JOptionPane.showInputDialog(f,"Cerca nei messaggi di questa chat");
   if(q==null||q.isBlank())return;
   search.setText(q);
   addBubble("Ricerca: \""+q+"\" — risultati evidenziati in anteprima",false);
 }
 void profileDialog(){
   JOptionPane.showMessageDialog(f,
     "LinkLoopChat\nClient Telegram non ufficiale Nexiquar\n\n"
     +"Profilo, foto, username e bio si sincronizzeranno con Telegram tramite TDLib.",
     "Profilo",JOptionPane.INFORMATION_MESSAGE);
 }
 void contactsDialog(){
   JOptionPane.showMessageDialog(f,
     "Contatti\nI tuoi contatti Telegram appariranno qui dopo l'accesso.",
     "Contatti",JOptionPane.INFORMATION_MESSAGE);
 }
 void settingsDialog(){
   String[] opts={"Notifiche: attive","Privacy e sicurezza",
     "Aspetto: Liquid Glass Nexiquar Store","Lingua: Italiano",
     "Archiviazione e dati","Account e accesso"};
   int c=JOptionPane.showOptionDialog(f,"Impostazioni LinkLoopChat","Impostazioni",
     0,JOptionPane.PLAIN_MESSAGE,null,opts,opts[2]);
   if(c==5)cards.show(screens,"login");
 }
 void renderChats(){
   chatRows.removeAll();
   String q=search.getText().trim().toLowerCase();
   for(String[] c:chatData){
     if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
     boolean sel=c[0].equals(current);
     GlassPanel row=new GlassPanel(new BorderLayout(10,0),24,sel?SELECTED:PANEL);
     row.setBorder(new EmptyBorder(10,12,10,12));
     row.setMaximumSize(new Dimension(350,78));
     row.add(new Avatar(c[0].equals("archived")?"Chat archiviate":c[1],56),BorderLayout.WEST);
     JPanel t=new JPanel();t.setOpaque(false);
     t.setLayout(new BoxLayout(t,BoxLayout.Y_AXIS));
     JPanel top=new JPanel(new BorderLayout());top.setOpaque(false);
     top.add(lbl(c[1],15f,TEXT,true));
     if(c.length>3&&!c[3].isEmpty())
       top.add(lbl(c[3],11.5f,sel?TEXT:SUB,false),BorderLayout.EAST);
     t.add(top);t.add(Box.createVerticalStrut(3));
     JPanel bot=new JPanel(new BorderLayout());bot.setOpaque(false);
     String prev=c[2].length()>30?c[2].substring(0,30)+"…":c[2];
     bot.add(lbl(prev,13f,sel?new Color(0xD6,0xE4,0xF0):SUB,false));
     if(c.length>4&&!c[4].isEmpty()){
       JLabel badge=new JLabel(c[4],SwingConstants.CENTER);
       badge.setOpaque(true);badge.setBackground(UNREAD);badge.setForeground(Color.WHITE);
       badge.setFont(badge.getFont().deriveFont(Font.BOLD,11f));
       badge.setBorder(new EmptyBorder(1,7,1,7));
       bot.add(badge,BorderLayout.EAST);
     }
     t.add(bot);row.add(t);
     row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     row.addMouseListener(new MouseAdapter(){
       public void mouseClicked(MouseEvent e){
         current=c[0];chatTitle.setText(c[1]);chatSub.setText(c[2]);
         renderChats();engine.openChat(c[0]);
       }
       public void mouseEntered(MouseEvent e){if(!sel){row.base=HOVER;row.repaint();}}
       public void mouseExited(MouseEvent e){if(!sel){row.base=PANEL;row.repaint();}}
     });
     chatRows.add(row);chatRows.add(Box.createVerticalStrut(8));
   }
   chatRows.revalidate();chatRows.repaint();
 }
 void addBubble(String text,boolean mine){
   JPanel line=new JPanel(new FlowLayout(mine?FlowLayout.RIGHT:FlowLayout.LEFT,0,3));
   line.setOpaque(false);line.setMaximumSize(new Dimension(2000,90));
   GlassPanel b=new GlassPanel(16,mine?BUBBLE_OUT:BUBBLE_IN);
   b.setLayout(new BoxLayout(b,BoxLayout.Y_AXIS));
   b.setBorder(new EmptyBorder(8,12,7,12));
   JLabel t=new JLabel("<html><div style='width:255px'>"
     +escape(text).replace("\n","<br>")+"</div></html>");
   t.setFont(t.getFont().deriveFont(14.5f));t.setForeground(TEXT);
   b.add(t);
   b.add(lbl(mine?"✓✓ anteprima":"anteprima",10.5f,
     mine?new Color(0xB8,0xD4,0xEC):SUB,false));
   b.addMouseListener(new MouseAdapter(){
     public void mousePressed(MouseEvent e){
       if(e.isPopupTrigger()||SwingUtilities.isRightMouseButton(e))
         bubbleMenu(b,text,e);
     }});
   line.add(b);bubbleBox.add(line);bubbleBox.revalidate();
   SwingUtilities.invokeLater(()->{
     JScrollBar bar=bubbleScroll.getVerticalScrollBar();
     bar.setValue(bar.getMaximum());
   });
 }
 static String escape(String s){
   return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
 }
 public void onState(TelegramEngine.State s,String m){
   SwingUtilities.invokeLater(()->{
     status.setText("<html><div style='text-align:center;width:270px'>"
       +escape(m)+"</div></html>");
     if(s==TelegramEngine.State.READY)cards.show(screens,"chat");
   });
 }
 public void onChats(java.util.List<String[]> c){
   SwingUtilities.invokeLater(()->{chatData=new ArrayList<>(c);renderChats();});
 }
 public void onMessages(String chat,java.util.List<String> m){
   SwingUtilities.invokeLater(()->{
     if(!chat.equals(current))return;
     if(m.size()==1&&bubbleBox.getComponentCount()>0)return;
     bubbleBox.removeAll();
     for(String x:m)addBubble(x,x.startsWith("Tu: "));
     bubbleBox.revalidate();bubbleBox.repaint();
   });
 }
 public static void main(String[]a){
   boolean demo=Arrays.asList(a).contains("--demo");String shot=null;
   for(String s:a)if(s.startsWith("--shot="))shot=s.substring(7);
   final String fs=shot;
   SwingUtilities.invokeLater(()->new Main(demo,fs));
 }
}
