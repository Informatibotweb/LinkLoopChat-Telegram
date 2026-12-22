package app.nexiquar.linkloopchat;
import javax.swing.*;import javax.swing.border.*;import java.awt.*;import java.awt.event.*;
import java.awt.geom.*;import java.awt.image.BufferedImage;import java.io.*;import java.nio.file.*;
import java.nio.file.attribute.*;import java.util.*;import javax.imageio.ImageIO;

/** LinkLoopChat — client Telegram non ufficiale Nexiquar (desktop Linux/Windows).
 *  Interfaccia in vero Liquid Glass, stesso motore grafico del Nexiquar Store:
 *  aurora colorata dietro tutto, ogni pannello campiona il backdrop, lo sfoca
 *  davvero (bitmap ridotta + box blur, ingrandita bilineare), lo rifrange con
 *  uno zoom verso il centro e aggiunge tinta, speculare e rim light.
 *  Il motore TDLib si collega tramite TelegramEngine quando esisteranno
 *  api_id/api_hash propri; nessuna credenziale è inclusa nell'app. */
public class Main implements TelegramEngine.Listener{
 static final Color TEXT=new Color(0x1B,0x1B,0x2B),SUB=new Color(0x4A,0x4A,0x63),
   BLUE=new Color(0x00,0x71,0xE3);
 JFrame f=new JFrame("LinkLoopChat");
 AuroraPanel root=new AuroraPanel(new BorderLayout());
 CardLayout cards=new CardLayout();JPanel screens=new JPanel(cards);
 JLabel status=new JLabel(" "),chatTitle=new JLabel("Messaggi salvati"),chatSub=new JLabel("Anteprima LinkLoopChat"),pinned=new JLabel("Nessun messaggio fissato"); String replyTo=null; boolean recording=false;
 JTextField apiId=new HintField(),phone=new JTextField("+39"),code=new HintField(),msg=new HintField(),search=new HintField();
 JPasswordField apiHash=new HintPassword(),password=new HintPassword();
 JPanel chatRows=new JPanel(),bubbleBox=new JPanel();
 JScrollPane bubbleScroll;
 java.util.List<String[]> chatData=new ArrayList<>();
 String current="saved";TelegramEngine engine=new PendingTdlibEngine();
 Properties cfg=new Properties();
 Path cfgPath=Paths.get(System.getProperty("user.home"),".config","linkloopchat","telegram.properties");
 static BufferedImage blurredAurora;static AuroraPanel rootRef;

 // ================= VERO LIQUID GLASS (come Nexiquar Store) =================
 static void drawAurora(Graphics2D g,int w,int h){
   g.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.38f,.72f,1f},
     new Color[]{new Color(0xEE,0xF1,0xF6),new Color(0xE8,0xEF,0xF5),new Color(0xF2,0xEE,0xF4),new Color(0xEA,0xF2,0xEF)}));
   g.fillRect(0,0,w,h);
   Object[][] blobs={{.08f,.05f,.62f,new Color(0x3D,0x5A,0x99)},{.95f,.10f,.55f,new Color(0x2E,0x7D,0xB8)},
     {.88f,.48f,.58f,new Color(0x6B,0x5B,0x95)},{.05f,.62f,.55f,new Color(0x2E,0x8B,0x7A)},
     {.45f,.95f,.65f,new Color(0x8A,0x7D,0x6B)},{.55f,.30f,.42f,new Color(0x35,0x4F,0x7A)}};
   for(Object[] b:blobs){
     float cx=(float)b[0]*w,cy=(float)b[1]*h,r=(float)b[2]*Math.max(w,h);Color col=(Color)b[3];
     g.setPaint(new RadialGradientPaint(cx,cy,r,new float[]{0f,.55f,1f},
       new Color[]{new Color(col.getRed(),col.getGreen(),col.getBlue(),92),
                   new Color(col.getRed(),col.getGreen(),col.getBlue(),42),
                   new Color(col.getRed(),col.getGreen(),col.getBlue(),0)}));
     g.fillOval((int)(cx-r),(int)(cy-r),(int)(2*r),(int)(2*r));
   }
 }
 static class AuroraPanel extends JPanel{
   AuroraPanel(LayoutManager lm){super(lm);}
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g;
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     drawAurora(g2,getWidth(),getHeight());
   }
 }
 static void makeBlurredAurora(int w,int h){
   if(w<=0||h<=0)return;int s=6;
   BufferedImage small=new BufferedImage(Math.max(1,w/s),Math.max(1,h/s),BufferedImage.TYPE_INT_ARGB);
   Graphics2D g=small.createGraphics();g.scale(1.0/s,1.0/s);drawAurora(g,w,h);g.dispose();
   for(int pass=0;pass<2;pass++){
     BufferedImage out=new BufferedImage(small.getWidth(),small.getHeight(),BufferedImage.TYPE_INT_ARGB);int rad=3;
     for(int y=0;y<small.getHeight();y++)for(int x=0;x<small.getWidth();x++){
       long a=0,r=0,gr=0,b=0;int n=0;
       for(int k=-rad;k<=rad;k++){
         int xx=pass==0?Math.min(small.getWidth()-1,Math.max(0,x+k)):x;
         int yy=pass==0?y:Math.min(small.getHeight()-1,Math.max(0,y+k));
         int c=small.getRGB(xx,yy);a+=(c>>>24)&255;r+=(c>>16)&255;gr+=(c>>8)&255;b+=c&255;n++;
       }
       out.setRGB(x,y,(int)(a/n)<<24|(int)(r/n)<<16|(int)(gr/n)<<8|(int)(b/n));
     }
     small=out;
   }
   blurredAurora=small;
 }
 /** Pannello in vetro: backdrop campionato+sfocato+rifratto, tinta, speculare, rim, ombra. */
 static class GlassPanel extends JPanel{
   final int radius,mode; // 0 chiaro, 1 vivido, 2 solo-selezionato, 3 bolla propria blu
   boolean selected=false;
   GlassPanel(LayoutManager lm,int radius,int mode){super(lm);this.radius=radius;this.mode=mode;setOpaque(false);}
   GlassPanel(int radius,int mode){this(null,radius,mode);}
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
     int w=getWidth(),h=getHeight();
     if(mode==2&&!selected){g2.dispose();super.paintComponent(g);return;}
     g2.setColor(new Color(70,50,180,38));
     g2.fill(new RoundRectangle2D.Float(3,6,w-4,h-4,radius*2,radius*2));
     g2.clip(new RoundRectangle2D.Float(2,2,w-4,h-4,radius*2,radius*2));
     if((mode==0||mode==2)&&blurredAurora!=null&&rootRef!=null){
       Point pt=SwingUtilities.convertPoint(this,0,0,rootRef);int s=6;double zoom=.055;
       double sx=(pt.x+w*zoom)/s,sy=(pt.y+h*zoom)/s,sw=w*(1-2*zoom)/s,sh=h*(1-2*zoom)/s;
       g2.drawImage(blurredAurora,0,0,w,h,(int)sx,(int)sy,(int)(sx+sw),(int)(sy+sh),null);
     }
     Color top,bottom;
     if(mode==1){top=new Color(0x6A,0x3D,0xE8,92);bottom=new Color(0x00,0x7E,0xC7,92);}
     else if(mode==3){top=new Color(0x2E,0x9B,0xFF,238);bottom=new Color(0x00,0x5F,0xD6,238);}
     else if(mode==2){top=new Color(0xBF,0xE2,0xFF,150);bottom=new Color(0x8F,0xC8,0xFF,120);}
     else{top=new Color(255,255,255,132);bottom=new Color(240,248,255,92);}
     g2.setPaint(new GradientPaint(0,0,top,0,h,bottom));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,mode==0?125:88),0,(int)(h*.62),new Color(255,255,255,0)));
     g2.fillRect(0,0,w,h);
     g2.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(255,255,255,46),new Color(255,255,255,0),new Color(180,220,255,30)}));
     g2.fillRect(0,0,w,h);g2.dispose();
     Graphics2D g3=(Graphics2D)g.create();
     g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g3.setStroke(new BasicStroke(1.3f));
     g3.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(190,240,255,235),new Color(255,255,255,200),new Color(205,180,255,170)}));
     g3.draw(new RoundRectangle2D.Float(2.6f,2.6f,w-5.2f,h-5.2f,radius*2,radius*2));
     g3.dispose();super.paintComponent(g);
   }
 }
 /** Bottone pillola in vetro. */
 static class GlassButton extends JButton{
   final boolean solid;
   GlassButton(String t,boolean solid){
     super(t);this.solid=solid;setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);
     setFocusPainted(false);setForeground(solid?Color.WHITE:BLUE);
     setFont(getFont().deriveFont(Font.BOLD,14f));setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     setBorder(new EmptyBorder(9,22,9,22));
   }
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
     int w=getWidth(),h=getHeight();
     g2.setColor(new Color(40,90,220,44));g2.fill(new RoundRectangle2D.Float(2,4,w-4,h-4,h,h));
     g2.clip(new RoundRectangle2D.Float(1,1,w-2,h-3,h,h));
     if(!solid&&blurredAurora!=null&&rootRef!=null){
       Point pt=SwingUtilities.convertPoint(this,0,0,rootRef);int s=6;
       g2.drawImage(blurredAurora,0,0,w,h,(int)((pt.x+w*.06)/s),(int)((pt.y+h*.06)/s),
         (int)((pt.x+w*.94)/s),(int)((pt.y+h*.94)/s),null);
     }
     Color top=solid?new Color(0x2E,0x9B,0xFF,240):new Color(255,255,255,158);
     Color bottom=solid?new Color(0x00,0x5F,0xD6,240):new Color(235,246,255,112);
     if(!isEnabled()){top=new Color(200,205,220,170);bottom=top;}
     g2.setPaint(new GradientPaint(0,0,top,0,h,bottom));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,solid?92:132),0,(int)(h*.65),new Color(255,255,255,0)));
     g2.fillRect(0,0,w,h);g2.dispose();
     Graphics2D g3=(Graphics2D)g.create();
     g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g3.setStroke(new BasicStroke(1.2f));
     g3.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(200,242,255,230),new Color(255,255,255,195),new Color(205,180,255,170)}));
     g3.draw(new RoundRectangle2D.Float(1.6f,1.6f,w-3.2f,h-4.2f,h,h));g3.dispose();
     super.paintComponent(g);
   }
 }
 /** Avatar circolare con iniziali e gradiente. */
 static class Avatar extends JComponent{
   final String initials;final Color c1,c2;final int size;
   Avatar(String name,int size){
     this.size=size;setPreferredSize(new Dimension(size,size));
     String[] p=name.trim().split("\\s+");
     initials=(p[0].substring(0,1)+(p.length>1?p[1].substring(0,1):"")).toUpperCase(Locale.ITALIAN);
     Color[][] pal={{new Color(0x3D,0x5A,0x99),new Color(0x2E,0x7D,0xB8)},
       {new Color(0x6B,0x5B,0x95),new Color(0x8A,0x7D,0x6B)},
       {new Color(0x2E,0x8B,0x7A),new Color(0x00,0x89,0xC7)},
       {new Color(0x35,0x4F,0x7A),new Color(0xC2,0x18,0x5B)}};
     Color[] c=pal[Math.abs(name.hashCode())%pal.length];c1=c[0];c2=c[1];
   }
   protected void paintComponent(Graphics g){
     Graphics2D g2=(Graphics2D)g.create();
     g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g2.setPaint(new GradientPaint(0,0,c1,size,size,c2));g2.fillOval(1,1,size-2,size-2);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,120),0,size/2,new Color(255,255,255,0)));
     g2.fillOval(1,1,size-2,size-2);
     g2.setColor(Color.WHITE);g2.setFont(getFont().deriveFont(Font.BOLD,size*0.38f));
     FontMetrics fm=g2.getFontMetrics();
     g2.drawString(initials,(size-fm.stringWidth(initials))/2,(size+fm.getAscent()-fm.getDescent())/2);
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
       g2.drawString(hint,15,(getHeight()+fm.getAscent()-fm.getDescent())/2);g2.dispose();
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
       g2.drawString(hint,15,(getHeight()+fm.getAscent()-fm.getDescent())/2);g2.dispose();
     }
   }
 }
 // ================= UI =================
 JLabel lbl(String s,float size,Color c,boolean bold){
   JLabel l=new JLabel(s);l.setFont(l.getFont().deriveFont(bold?Font.BOLD:Font.PLAIN,size));l.setForeground(c);return l;
 }
 JTextField field(JTextField t,String hint){
   t.setOpaque(false);t.setBorder(new EmptyBorder(10,14,10,14));
   t.setFont(t.getFont().deriveFont(15f));t.setForeground(TEXT);t.setCaretColor(BLUE);
   if(t instanceof HintField hf)hf.hint=hint;
   if(t instanceof HintPassword hp)hp.hint=hint;
   return t;
 }
 GlassPanel fieldBox(JComponent inner){
   GlassPanel g=new GlassPanel(new BorderLayout(),18,0);g.add(inner);return g;
 }
 Main(boolean demo,String shot){
   load();rootRef=root;
   f.setDefaultCloseOperation(3);f.setSize(1120,720);f.setMinimumSize(new Dimension(900,580));
   f.setLocationRelativeTo(null);
   root.setBorder(new EmptyBorder(14,14,14,14));
   root.addComponentListener(new ComponentAdapter(){
     public void componentResized(ComponentEvent e){makeBlurredAurora(root.getWidth(),root.getHeight());root.repaint();}
   });
   screens.setOpaque(false);
   screens.add(loginScreen(),"login");screens.add(chatScreen(),"chat"); search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){renderChats();}public void removeUpdate(javax.swing.event.DocumentEvent e){renderChats();}public void changedUpdate(javax.swing.event.DocumentEvent e){renderChats();}});
   root.add(screens);f.add(root);
   apiId.setText(cfg.getProperty("api_id",""));apiHash.setText(cfg.getProperty("api_hash",""));
   makeBlurredAurora(1120,720);
   f.setVisible(true);start();
   if(demo)engine.sendCode("");
   if(shot!=null){
     javax.swing.Timer t=new javax.swing.Timer(900,e->{
       try{
         BufferedImage img=new BufferedImage(f.getWidth(),f.getHeight(),BufferedImage.TYPE_INT_ARGB);
         Graphics2D g=img.createGraphics();f.getContentPane().printAll(g);g.dispose();
         ImageIO.write(img,"png",new File(shot));System.out.println("shot "+shot);
       }catch(Exception ex){ex.printStackTrace();}
       System.exit(0);
     });t.setRepeats(false);t.start();
   }
 }
 JPanel loginScreen(){
   JPanel wrap=new JPanel(new GridBagLayout());wrap.setOpaque(false);
   GlassPanel card=new GlassPanel(30,0);card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
   card.setBorder(new EmptyBorder(22,30,20,30));card.setPreferredSize(new Dimension(470,660));
   JPanel head=new JPanel();head.setOpaque(false);head.setLayout(new BoxLayout(head,BoxLayout.Y_AXIS));
   Avatar av=new Avatar("Link Loop",50);av.setAlignmentX(.5f);av.setMinimumSize(new Dimension(50,50));av.setMaximumSize(new Dimension(50,50));head.add(av);
   JLabel title=lbl("LinkLoopChat",30,TEXT,true);title.setAlignmentX(.5f);head.add(Box.createVerticalStrut(10));head.add(title);
   JLabel sub=lbl("Client Telegram non ufficiale Nexiquar",14,SUB,false);sub.setAlignmentX(.5f);head.add(sub);
   card.add(head);card.add(Box.createVerticalStrut(12));
   status.setFont(status.getFont().deriveFont(13.5f));status.setForeground(SUB);
   status.setAlignmentX(.5f);status.setMaximumSize(new Dimension(400,46));card.add(status);card.add(Box.createVerticalStrut(8));
   addStep(card,"1 · Credenziali API (solo su questo dispositivo)",apiId,"api_id",apiHash,"api_hash",
     "Salva credenziali",e->{save();start();});
   addStep(card,"2 · Numero Telegram",phone,"+39 …",null,null,
     "Invia codice",e->engine.sendPhone(phone.getText()));
   addStep(card,"3 · Codice ricevuto via Telegram",code,"Codice",password,"Password 2FA (se richiesta)",
     "Conferma e apri le chat",e->{
       if(!new String(password.getPassword()).isEmpty())engine.sendPassword(new String(password.getPassword()));
       else engine.sendCode(code.getText());
     });
   GlassButton preview=new GlassButton("Guarda l'anteprima dell'interfaccia",false);
   preview.setAlignmentX(.5f);preview.addActionListener(e->engine.sendCode(""));
   card.add(Box.createVerticalStrut(6));card.add(preview);
   wrap.add(card);
   JScrollPane sp=new JScrollPane(wrap);sp.setOpaque(false);sp.getViewport().setOpaque(false);
   sp.setBorder(null);sp.getVerticalScrollBar().setUnitIncrement(16);
   JPanel outer=new JPanel(new BorderLayout());outer.setOpaque(false);outer.add(sp);return outer;
 }
 void addStep(JPanel card,String label,JTextField a,String hintA,JTextField b,String hintB,
              String btn,ActionListener act){
   JPanel lr=new JPanel(new FlowLayout(FlowLayout.LEFT,0,0));lr.setOpaque(false);
   lr.setMaximumSize(new Dimension(420,22));lr.add(lbl(label,13.5f,TEXT,true));
   card.add(lr);card.add(Box.createVerticalStrut(5));
   GlassPanel fa=fieldBox(field(a,hintA));fa.setMaximumSize(new Dimension(420,46));card.add(fa);
   if(b!=null){card.add(Box.createVerticalStrut(8));
     GlassPanel fb=fieldBox(field(b,hintB));fb.setMaximumSize(new Dimension(420,46));card.add(fb);}
   card.add(Box.createVerticalStrut(10));
   GlassButton gb=new GlassButton(btn,true);gb.setAlignmentX(.5f);gb.addActionListener(act);card.add(gb);
   card.add(Box.createVerticalStrut(11));
 }
 JPanel chatScreen(){
   JPanel p=new JPanel(new BorderLayout(14,0));p.setOpaque(false);
   // Colonna chat
   GlassPanel left=new GlassPanel(new BorderLayout(0,10),28,0);
   left.setBorder(new EmptyBorder(16,14,14,14));left.setPreferredSize(new Dimension(340,600));
   JPanel lh=new JPanel(new BorderLayout(10,0));lh.setOpaque(false);
   lh.add(new Avatar("Link Loop",46),BorderLayout.WEST);
   JPanel lt=new JPanel();lt.setOpaque(false);lt.setLayout(new BoxLayout(lt,BoxLayout.Y_AXIS));
   lt.add(lbl("LinkLoopChat",20,TEXT,true));lt.add(lbl("Client Telegram Nexiquar",12.5f,SUB,false));
   lh.add(lt);left.add(lh,BorderLayout.NORTH);
   JPanel mid=new JPanel(new BorderLayout(0,10));mid.setOpaque(false);
   mid.add(fieldBox(field(search,"Cerca chat…")),BorderLayout.NORTH);
   chatRows.setOpaque(false);chatRows.setLayout(new BoxLayout(chatRows,BoxLayout.Y_AXIS));
   JScrollPane cs=new JScrollPane(chatRows);cs.setOpaque(false);cs.getViewport().setOpaque(false);
   cs.setBorder(null);cs.getVerticalScrollBar().setUnitIncrement(16);
   mid.add(cs);left.add(mid);
   JPanel lb=new JPanel(new GridLayout(1,3,6,0));lb.setOpaque(false);
   GlassButton back=new GlassButton("Account",false);back.addActionListener(e->cards.show(screens,"login"));
   GlassButton prof=new GlassButton("Profilo",false);prof.addActionListener(e->profileDialog());
   GlassButton set=new GlassButton("Opzioni",false);set.addActionListener(e->settingsDialog());
   for(GlassButton b:new GlassButton[]{back,prof,set})b.setFont(b.getFont().deriveFont(Font.BOLD,12f));lb.add(back);lb.add(prof);lb.add(set);left.add(lb,BorderLayout.SOUTH);
   p.add(left,BorderLayout.WEST);
   // Conversazione
   GlassPanel right=new GlassPanel(new BorderLayout(0,10),28,0);
   right.setBorder(new EmptyBorder(14,16,14,16));
   JPanel rh=new JPanel(new BorderLayout(10,0));rh.setOpaque(false);
   rh.add(new Avatar("Messaggi salvati",46),BorderLayout.WEST);
   JPanel rt=new JPanel();rt.setOpaque(false);rt.setLayout(new BoxLayout(rt,BoxLayout.Y_AXIS));
   chatTitle.setFont(chatTitle.getFont().deriveFont(Font.BOLD,18f));chatTitle.setForeground(TEXT);
   chatSub.setFont(chatSub.getFont().deriveFont(12.5f));chatSub.setForeground(SUB);
   rt.add(chatTitle);rt.add(chatSub);rh.add(rt);
   JPanel tools=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));tools.setOpaque(false);
   GlassButton bs=new GlassButton("Cerca",false);bs.addActionListener(e->searchMessages());
   GlassButton bp=new GlassButton("Profilo",false);bp.addActionListener(e->profileDialog());
   tools.add(bs);tools.add(bp);rh.add(tools,BorderLayout.EAST);
   JPanel north=new JPanel(new BorderLayout(0,8));north.setOpaque(false);north.add(rh,BorderLayout.NORTH);
   GlassPanel pinBox=new GlassPanel(new BorderLayout(),16,0);pinBox.setBorder(new EmptyBorder(7,12,7,12));
   pinned.setFont(pinned.getFont().deriveFont(12.5f));pinned.setForeground(SUB);pinBox.add(pinned);
   north.add(pinBox,BorderLayout.SOUTH);right.add(north,BorderLayout.NORTH);
   bubbleBox.setOpaque(false);bubbleBox.setLayout(new BoxLayout(bubbleBox,BoxLayout.Y_AXIS));
   bubbleBox.setBorder(new EmptyBorder(8,4,8,4));
   bubbleScroll=new JScrollPane(bubbleBox);bubbleScroll.setOpaque(false);
   bubbleScroll.getViewport().setOpaque(false);bubbleScroll.setBorder(null);
   bubbleScroll.getVerticalScrollBar().setUnitIncrement(16);
   right.add(bubbleScroll);
   JPanel composer=new JPanel(new BorderLayout(8,0));composer.setOpaque(false);
   JPanel cbtns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0));cbtns.setOpaque(false);
   GlassButton attach=new GlassButton("Allega",false);attach.addActionListener(e->attachMenu(attach));
   GlassButton emoji=new GlassButton("Emoji",false);emoji.addActionListener(e->emojiMenu(emoji));
   cbtns.add(attach);cbtns.add(emoji);composer.add(cbtns,BorderLayout.WEST);
   composer.add(fieldBox(field(msg,"Scrivi un messaggio…")));
   GlassButton send=new GlassButton("Invia",true);
   ActionListener doSend=e->{
     String t=msg.getText().trim();if(t.isEmpty())return;
     addBubble(replyTo==null?t:""+replyTo+"\n"+t,true);replyTo=null;msg.setText("");engine.sendMessage(current,t);
   };
   send.addActionListener(doSend);msg.addActionListener(doSend);
   JPanel east=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));east.setOpaque(false);
   GlassButton mic=new GlassButton("Vocale",false);mic.addActionListener(e->voice(mic));
   east.add(mic);east.add(send);composer.add(east,BorderLayout.EAST);right.add(composer,BorderLayout.SOUTH);
   p.add(right);
   return p;
 }

 void bubbleMenu(JComponent b,String text,MouseEvent e){
   JPopupMenu m=new JPopupMenu();
   JMenu react=new JMenu("Reagisci");for(String r:new String[]{"","️","","","",""}){JMenuItem i=new JMenuItem(r);i.addActionListener(x->addBubble(r+"  reazione al messaggio",true));react.add(i);}m.add(react);
   JMenuItem rep=new JMenuItem("Rispondi");rep.addActionListener(x->{replyTo=text;msg.setText("");msg.requestFocus();status.setText("Rispondi a: "+text);});m.add(rep);
   JMenuItem ed=new JMenuItem("Modifica");ed.addActionListener(x->{String v=JOptionPane.showInputDialog(f,"Modifica messaggio",text);if(v!=null&&!v.isBlank())addBubble(v+"  (modificato)",true);});m.add(ed);
   JMenuItem pin=new JMenuItem("Fissa in alto");pin.addActionListener(x->pinned.setText(""+text));m.add(pin);
   JMenuItem cp=new JMenuItem("Copia");cp.addActionListener(x->Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text),null));m.add(cp);
   JMenuItem del=new JMenuItem("Elimina");del.addActionListener(x->{Container par=b.getParent();if(par!=null){bubbleBox.remove(par);bubbleBox.revalidate();bubbleBox.repaint();}});m.add(del);
   m.show(b,e.getX(),e.getY());
 }
 void attachMenu(JComponent anchor){
   JPopupMenu m=new JPopupMenu();
   String[][] items={{"Nexiquar Drive","drive"},{"Foto","foto"},{"Video","video"},{"Documento","documento"},{"Audio","audio"},{"Posizione","posizione"},{"Sondaggio","sondaggio"},{"Contatto","contatto"}};
   for(String[] it:items){JMenuItem i=new JMenuItem(it[0]);i.addActionListener(x->attach(it[1]));m.add(i);}
   m.show(anchor,0,-m.getPreferredSize().height);
 }
 void attach(String kind){
   if(kind.equals("drive")){
     String[] opts={"Scegli un file dal dispositivo","Apri Nexiquar Drive nel browser","Annulla"};
     int c=JOptionPane.showOptionDialog(f,"Allega da Nexiquar Drive: scegli un file scaricato da Drive oppure apri Drive per scaricarlo.","Nexiquar Drive",0,JOptionPane.INFORMATION_MESSAGE,null,opts,opts[0]);
     if(c==1){try{Desktop.getDesktop().browse(new java.net.URI("https://nexicloud.netlify.app/drive"));}catch(Exception ex){}}
     else if(c==0)pickFile("Nexiquar Drive");
     return;
   }
   if(kind.equals("posizione")){addBubble("Posizione condivisa\nApri in mappa (anteprima)",true);return;}
   if(kind.equals("contatto")){addBubble("Contatto condiviso (anteprima)",true);return;}
   if(kind.equals("sondaggio")){
     String q=JOptionPane.showInputDialog(f,"Domanda del sondaggio","Quale opzione preferisci?");if(q==null)return;
     String a=JOptionPane.showInputDialog(f,"Opzioni separate da virgola","Sì, No");if(a==null)return;
     addBubble("Sondaggio: "+q+"\n"+a.replace(",","  ·  ")+"\nTocca un'opzione per votare (anteprima)",true);return;
   }
   pickFile(switch(kind){case "foto"->"Foto";case "video"->"Video";case "audio"->"Audio";default->"Documento";});
 }
 void pickFile(String label){
   JFileChooser fc=new JFileChooser();fc.setDialogTitle("Allega "+label);
   if(fc.showOpenDialog(f)==JFileChooser.APPROVE_OPTION){File file=fc.getSelectedFile();
     addBubble(label+": "+file.getName()+"\n"+Math.max(1,file.length()/1024)+" KB · pronto per l'invio",true);}
 }
 void emojiMenu(JComponent anchor){
   JPopupMenu m=new JPopupMenu();JPanel grid=new JPanel(new GridLayout(0,6,2,2));
   for(String e:new String[]{"","","️","","","","","","","","",""}){JButton b=new JButton(e);b.addActionListener(x->{msg.setText(msg.getText()+e);m.setVisible(false);});grid.add(b);}
   m.add(grid);m.addSeparator();
   JMenuItem st=new JMenuItem("Sticker");st.addActionListener(x->addBubble("Sticker Nexiquar (anteprima)",true));m.add(st);
   JMenuItem gif=new JMenuItem("GIF");gif.addActionListener(x->addBubble("GIF (anteprima)",true));m.add(gif);
   m.show(anchor,0,-m.getPreferredSize().height);
 }
 void voice(GlassButton mic){
   recording=!recording;mic.setText(recording?"Stop vocale":"Vocale");
   if(!recording)addBubble("Messaggio vocale · 0:07  ",true);
 }
 void searchMessages(){
   String q=JOptionPane.showInputDialog(f,"Cerca nei messaggi di questa chat");if(q==null||q.isBlank())return;
   search.setText(q);addBubble("Ricerca: \""+q+"\" — risultati evidenziati in anteprima",false);
 }
 void profileDialog(){
   JOptionPane.showMessageDialog(f,"LinkLoopChat\nClient Telegram non ufficiale Nexiquar\n\nProfilo, foto, username e bio si sincronizzeranno con Telegram tramite TDLib.","Profilo",JOptionPane.INFORMATION_MESSAGE);
 }
 void settingsDialog(){
   String[] opts={"Notifiche: attive","Privacy e sicurezza","Aspetto: Liquid Glass professionale","Lingua: Italiano","Archiviazione e dati","Account e accesso"};
   int c=JOptionPane.showOptionDialog(f,"Impostazioni LinkLoopChat","Impostazioni",0,JOptionPane.PLAIN_MESSAGE,null,opts,opts[2]);
   if(c==5)cards.show(screens,"login");
 }
 void renderChats(){
   chatRows.removeAll();
   String q=search.getText().trim().toLowerCase(); for(String[] c:chatData){ if(!q.isEmpty()&&!(c[1]+" "+c[2]).toLowerCase().contains(q))continue;
     GlassPanel row=new GlassPanel(new BorderLayout(10,0),22,2);
     row.selected=c[0].equals(current);
     row.setBorder(new EmptyBorder(10,12,10,12));
     row.setMaximumSize(new Dimension(320,74));
     row.add(new Avatar(c[1],50),BorderLayout.WEST);
     JPanel t=new JPanel();t.setOpaque(false);t.setLayout(new BoxLayout(t,BoxLayout.Y_AXIS));
     t.add(lbl(c[1],15.5f,TEXT,true));
     JLabel prev=lbl(c[2],13f,SUB,false);t.add(prev);row.add(t);
     row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
     row.addMouseListener(new MouseAdapter(){
       public void mouseClicked(MouseEvent e){current=c[0];chatTitle.setText(c[1]);chatSub.setText(c[2]);renderChats();engine.openChat(c[0]);}
     });
     chatRows.add(row);chatRows.add(Box.createVerticalStrut(6));
   }
   chatRows.revalidate();chatRows.repaint();
 }
 void addBubble(String text,boolean mine){
   JPanel line=new JPanel(new FlowLayout(mine?FlowLayout.RIGHT:FlowLayout.LEFT,0,3));
   line.setOpaque(false);line.setMaximumSize(new Dimension(2000,80));
   GlassPanel b=new GlassPanel(20,mine?3:0);
   b.setLayout(new BoxLayout(b,BoxLayout.Y_AXIS));
   b.setBorder(new EmptyBorder(9,14,8,14));
   JLabel t=new JLabel("<html><div style='width:290px'>"+escape(text)+"</div></html>");
   t.setFont(t.getFont().deriveFont(14.5f));t.setForeground(mine?Color.WHITE:TEXT);
   b.add(t);
   JLabel meta=lbl(mine?"Tu · anteprima":"LinkLoopChat · anteprima",10.5f,
     mine?new Color(255,255,255,205):SUB,false);
   b.add(meta);
   b.addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent e){if(e.isPopupTrigger()||SwingUtilities.isRightMouseButton(e))bubbleMenu(b,text,e);}});
   line.add(b);bubbleBox.add(line);
   bubbleBox.revalidate();
   SwingUtilities.invokeLater(()->{
     JScrollBar bar=bubbleScroll.getVerticalScrollBar();bar.setValue(bar.getMaximum());
   });
 }
 static String escape(String s){
   return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
 }
 void start(){
   int id=0;try{id=Integer.parseInt(apiId.getText().trim());}catch(Exception ignored){}
   engine.start(id,new String(apiHash.getPassword()),this);
 }
 void load(){
   try{if(Files.exists(cfgPath))try(InputStream in=Files.newInputStream(cfgPath)){cfg.load(in);}}
   catch(Exception ignored){}
 }
 void save(){
   try{
     Files.createDirectories(cfgPath.getParent());
     cfg.setProperty("api_id",apiId.getText().trim());
     cfg.setProperty("api_hash",new String(apiHash.getPassword()).trim());
     try(OutputStream o=Files.newOutputStream(cfgPath)){cfg.store(o,"LinkLoopChat local credentials - do not share");}
     try{Files.setPosixFilePermissions(cfgPath,EnumSet.of(PosixFilePermission.OWNER_READ,PosixFilePermission.OWNER_WRITE));}
     catch(Exception ignored){}
   }catch(Exception e){status.setText("Salvataggio non riuscito");}
 }
 public void onState(TelegramEngine.State s,String m){
   SwingUtilities.invokeLater(()->{
     status.setText("<html><div style='text-align:center;width:330px'>"+escape(m)+"</div></html>");
     if(s==TelegramEngine.State.READY)cards.show(screens,"chat");
   });
 }
 public void onChats(java.util.List<String[]> c){
   SwingUtilities.invokeLater(()->{chatData=new ArrayList<>(c);renderChats();});
 }
 public void onMessages(String chat,java.util.List<String> m){
   SwingUtilities.invokeLater(()->{
     if(!chat.equals(current))return;
     // In anteprima l'engine rimanda l'ultimo messaggio inviato: non duplicarlo.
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
