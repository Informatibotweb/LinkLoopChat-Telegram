package app.nexiquar.linkloopchat;
import javax.swing.*;import java.awt.*;import java.io.*;import java.nio.file.*;import java.nio.file.attribute.*;import java.util.*;
public class Main implements TelegramEngine.Listener{
 JFrame f=new JFrame("LinkLoopChat");JPanel root=new JPanel(new BorderLayout());JLabel status=new JLabel("LinkLoopChat");
 JTextField apiId=new JTextField(),phone=new JTextField("+39"),code=new JTextField(),msg=new JTextField();JPasswordField apiHash=new JPasswordField(),password=new JPasswordField();
 DefaultListModel<String> chats=new DefaultListModel<>(),msgs=new DefaultListModel<>();JList<String> chatList=new JList<>(chats),msgList=new JList<>(msgs);
 TelegramEngine engine=new PendingTdlibEngine();String current="saved";Properties cfg=new Properties();Path cfgPath=Paths.get(System.getProperty("user.home"),".config","linkloopchat","telegram.properties");
 Main(){load();f.setDefaultCloseOperation(3);f.setSize(1050,680);f.setLocationRelativeTo(null);
  JPanel top=new JPanel(new BorderLayout());top.setBackground(new Color(37,99,255));status.setForeground(Color.WHITE);status.setFont(status.getFont().deriveFont(Font.BOLD,20f));status.setBorder(BorderFactory.createEmptyBorder(16,20,16,20));top.add(status);root.add(top,BorderLayout.NORTH);
  JPanel login=new JPanel(new GridLayout(0,2,10,10));login.setBorder(BorderFactory.createEmptyBorder(18,18,18,18));
  login.add(new JLabel("api_id"));login.add(apiId);login.add(new JLabel("api_hash"));login.add(apiHash);
  JButton save=new JButton("Salva credenziali locali");save.addActionListener(e->{save();start();});login.add(save);login.add(new JLabel("Mai incluse nell'app"));
  login.add(new JLabel("Numero Telegram"));login.add(phone);JButton bp=new JButton("Invia codice");bp.addActionListener(e->engine.sendPhone(phone.getText()));login.add(bp);login.add(new JLabel("Codice via Telegram"));
  login.add(code);JButton bc=new JButton("Conferma codice");bc.addActionListener(e->engine.sendCode(code.getText()));login.add(bc);
  login.add(new JLabel("Password 2FA (se richiesta)"));login.add(password);JButton bw=new JButton("Conferma password");bw.addActionListener(e->engine.sendPassword(new String(password.getPassword())));login.add(bw);login.add(new JLabel("Client non ufficiale Nexiquar"));
  JPanel left=new JPanel(new BorderLayout());left.add(login,BorderLayout.NORTH);left.add(new JScrollPane(chatList),BorderLayout.CENTER);left.setPreferredSize(new Dimension(430,600));
  JPanel right=new JPanel(new BorderLayout());right.add(new JScrollPane(msgList),BorderLayout.CENTER);JPanel send=new JPanel(new BorderLayout());send.add(msg);JButton bs=new JButton("Invia");bs.addActionListener(e->{if(!msg.getText().trim().isEmpty()){msgs.addElement("Tu: "+msg.getText());engine.sendMessage(current,msg.getText());msg.setText("");}});send.add(bs,BorderLayout.EAST);right.add(send,BorderLayout.SOUTH);
  root.add(new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,left,right));f.add(root);
  chatList.addListSelectionListener(e->{if(chatList.getSelectedValue()!=null)engine.openChat(chatList.getSelectedValue());});
  apiId.setText(cfg.getProperty("api_id",""));apiHash.setText(cfg.getProperty("api_hash",""));f.setVisible(true);start();}
 void start(){int id=0;try{id=Integer.parseInt(apiId.getText().trim());}catch(Exception ignored){}engine.start(id,new String(apiHash.getPassword()),this);}
 void load(){try{if(Files.exists(cfgPath))try(InputStream in=Files.newInputStream(cfgPath)){cfg.load(in);}}catch(Exception ignored){}}
 void save(){try{Files.createDirectories(cfgPath.getParent());cfg.setProperty("api_id",apiId.getText().trim());cfg.setProperty("api_hash",new String(apiHash.getPassword()).trim());try(OutputStream o=Files.newOutputStream(cfgPath)){cfg.store(o,"LinkLoopChat local credentials - do not share");}
  try{Files.setPosixFilePermissions(cfgPath,EnumSet.of(PosixFilePermission.OWNER_READ,PosixFilePermission.OWNER_WRITE));}catch(Exception ignored){}}catch(Exception e){status.setText("Salvataggio non riuscito");}}
 public void onState(TelegramEngine.State s,String m){SwingUtilities.invokeLater(()->status.setText(m));}
 public void onChats(java.util.List<String[]> c){SwingUtilities.invokeLater(()->{chats.clear();for(String[] x:c)chats.addElement(x[1]+" — "+x[2]);});}
 public void onMessages(String chat,java.util.List<String> m){SwingUtilities.invokeLater(()->{msgs.clear();for(String x:m)msgs.addElement(x);});}
 public static void main(String[]a){SwingUtilities.invokeLater(Main::new);}
}
