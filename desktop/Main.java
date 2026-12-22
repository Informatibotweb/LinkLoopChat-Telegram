package app.nexiquar.linkloopchat;
import javax.swing.*;import javax.swing.border.*;import java.awt.*;import java.awt.event.*;
import java.awt.geom.*;import java.awt.image.BufferedImage;import java.io.*;import java.util.*;
import javax.imageio.ImageIO;

/** LinkLoopChat desktop (Linux/Windows) — client Telegram non ufficiale Nexiquar.
 *  Grafica del Telegram ufficiale (tema darkblue del codice libero Android,
 *  GPLv2, DrKLO/Telegram) con la nuova interfaccia Liquid Glass: barre e
 *  composer in vetro scuro sfocato con rim light, come nello screenshot.
 *  Accesso solo numero + codice: api_id/api_hash sono integrati nell'app da
 *  Nexiquar (AppCredentials, iniettati in build dopo lo sblocco Telegram),
 *  l'utente non va mai su my.telegram.org. Motore TDLib via TelegramEngine. */
public class Main implements TelegramEngine.Listener{
 // Palette ufficiale Telegram darkblue (night/darkblue .attheme, GPLv2)
 static final Color BG=new Color(0x17,0x21,0x2B),PANEL=new Color(0x1D,0x27,0x33),
   BAR=new Color(0x24,0x2D,0x39),SEARCH=new Color(0x24,0x2F,0x3D),
   TEXT=new Color(0xF5,0xF5,0xF5),SUB=new Color(0x7D,0x8B,0x99),
   BLUE=new Color(0x2A,0xAB,0xEE),UNREAD=new Color(0x64,0xB5,0xEF),
   BUBBLE_IN=new Color(0x23,0x2E,0x3B),BUBBLE_OUT=new Color(0x3E,0x61,0x8A),
   SELECTED=new Color(0x2B,0x52,0x78),HOVER=new Color(0x20,0x2B,0x36);
 JFrame f=new JFrame("LinkLoopChat");
 JPanel root=new JPanel(new BorderLayout());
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

 /** Vetro scuro Liquid Glass: gradiente traslucido, speculare, rim light. */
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
     Color top=new Color(base.getRed(),base.getGreen(),base.getBlue(),215);
     Color bot=new Color(Math.max(0,base.getRed()-14),Math.max(0,base.getGreen()-14),
       Math.max(0,base.getBlue()-14),225);
     g2.setPaint(new GradientPaint(0,0,top,0,h,bot));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,44),0,(int)(h*.55),
       new Color(255,255,255,0)));
     g2.fillRect(0,0,w,h);
     g2.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(120,200,255,34),new Color(255,255,255,0),new Color(150,140,255,26)}));
     g2.fillRect(0,0,w,h);g2.dispose();
     Graphics2D g3=(Graphics2D)g.create();
     g3.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
     g3.setStroke(new BasicStroke(1.1f));
     g3.setPaint(new LinearGradientPaint(0,0,w,h,new float[]{0f,.5f,1f},
       new Color[]{new Color(170,220,255,150),new Color(255,255,255,70),new Color(190,180,255,110)}));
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
     Color top=solid?new Color(0x37,0xA8,0xE8,242):new Color(0x2A,0x38,0x48,205);
     Color bot=solid?new Color(0x1B,0x7F,0xC4,242):new Color(0x1E,0x2A,0x38,220);
     g2.setPaint(new GradientPaint(0,0,top,0,h,bot));g2.fillRect(0,0,w,h);
     g2.setPaint(new GradientPaint(0,0,new Color(255,255,255,solid?70:44),0,(int)(h*.6),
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
   root.setBackground(BG);screens.setOpaque(false);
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
   JPanel wrap=new JPanel(new GridBagLayout());wrap.setBackground(BG);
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
   JPanel p=new JPanel(new BorderLayout());p.setBackground(BG);
   // Lista chat (Telegram Desktop)
   JPanel left=new JPanel(new BorderLayout(0,8));left.setBackground(PANEL);
   left.setBorder(new EmptyBorder(12,10,10,10));
   left.setPreferredSize(new Dimension(340,600));
   JPanel lh=new JPanel(new BorderLayout(10,0));lh.setOpaque(false);
   GlassButton menu=new GlassButton("☰",false);
   menu.addActionListener(e->settingsDialog());
   lh.add(menu,BorderLayout.WEST);
   lh.add(fieldBox(field(search,"Cerca chat")));
   left.add(lh,BorderLayout.NORTH);
   chatRows.setOpaque(false);chatRows.setLayout(new BoxLayout(chatRows,BoxLayout.Y_AXIS));
   JScrollPane cs=new JScrollPane(chatRows);cs.setOpaque(false);
   cs.getViewport().setOpaque(false);cs.setBorder(null);
   cs.getVerticalScrollBar().setUnitIncrement(16);cs.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
   left.add(cs);
   JPanel lb=new JPanel(new GridLayout(1,4,6,0));lb.setOpaque(false);
   String[] tabs={"Chat","Contatti","Impostazioni","Profilo"};
   for(String t:tabs){
     GlassButton b=new GlassButton(t,t.equals("Chat"));
     b.setFont(b.getFont().deriveFont(Font.BOLD,10.5f));
     b.setBorder(new EmptyBorder(8,4,8,4));
     b.addActionListener(e->{if(t.equals("Profilo"))profileDialog();
       else if(t.equals("Impostazioni"))settingsDialog();
       else if(t.equals("Contatti"))contactsDialog();});
     lb.add(b);
   }
   left.add(lb,BorderLayout.SOUTH);
   p.add(left,BorderLayout.WEST);
   // Conversazione
   JPanel right=new JPanel(new BorderLayout(0,8));right.setBackground(BG);
   right.setBorder(new EmptyBorder(0,0,10,10));
   GlassPanel header=new GlassPanel(new BorderLayout(10,0),0,BAR);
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
     "Aspetto: Telegram ufficiale + Liquid Glass","Lingua: Italiano",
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
     JPanel row=new JPanel(new BorderLayout(10,0));
     row.setBackground(sel?SELECTED:PANEL);
     row.setBorder(new EmptyBorder(8,10,8,10));
     row.setMaximumSize(new Dimension(330,72));
     row.add(new Avatar(c[1],52),BorderLayout.WEST);
     JPanel t=new JPanel();t.setOpaque(false);
     t.setLayout(new BoxLayout(t,BoxLayout.Y_AXIS));
     JPanel top=new JPanel(new BorderLayout());top.setOpaque(false);
     top.add(lbl(c[1],15f,TEXT,true));
     if(c.length>3&&!c[3].isEmpty())
       top.add(lbl(c[3],11.5f,sel?TEXT:SUB,false),BorderLayout.EAST);
     t.add(top);t.add(Box.createVerticalStrut(3));
     JPanel bot=new JPanel(new BorderLayout());bot.setOpaque(false);
     String prev=c[2].length()>34?c[2].substring(0,34)+"…":c[2];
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
       public void mouseEntered(MouseEvent e){if(!sel)row.setBackground(HOVER);}
       public void mouseExited(MouseEvent e){if(!sel)row.setBackground(PANEL);}
     });
     chatRows.add(row);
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
