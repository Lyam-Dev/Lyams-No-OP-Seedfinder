package seedfinder.legacy;
import javax.swing.*;
import java.awt.*;
import java.util.concurrent.atomic.AtomicBoolean;
public final class LegacyWindow {
 private static JFrame frame;
 public static void open(String version){open(version,null);}
 public static void open(String version,Long hash){
  SwingUtilities.invokeLater(()->{
   if(frame!=null&&frame.isDisplayable()){frame.toFront();return;}
   frame=new JFrame("Lyam's No-OP seedfinder");
   frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
   JTextField v=new JTextField(version,8);
   JTextArea observations=new JTextArea("# structure TYPE CHUNK_X CHUNK_Z\n# biome NAME BLOCK_X BLOCK_Z\n# slime CHUNK_X CHUNK_Z (confirmed natural spawn)\n# lower KNOWN_48_BIT_SEED\n# hash KNOWN_HASH (1.15+)\n# pillars H1 H2 ... H10 (1.9+)\n",12,55);
   if(hash!=null)observations.append("hash "+hash+"\n");
   JTextArea output=new JTextArea(10,55);output.setEditable(false);
   JButton start=new JButton("Find seed"),stop=new JButton("Cancel");stop.setEnabled(false);
   AtomicBoolean cancel=new AtomicBoolean();
   JPanel top=new JPanel(new BorderLayout());top.add(new JLabel("World generation version: "),BorderLayout.WEST);top.add(v,BorderLayout.CENTER);
   JTextArea help=new JTextArea("1. Record multiple different exact structure start chunks (F3; not arbitrary chunks inside the structure).\n2. Record distinct Overworld biomes at separate block coordinates. Use vanilla biome names.\n3. Select Find seed. Villages, temples and later-version structures can be combined. More observations narrow the search. Results are candidates, not proof.");
   help.setEditable(false);help.setLineWrap(true);help.setWrapStyleWord(true);
   JPanel fields=new JPanel(new BorderLayout());fields.add(top,BorderLayout.NORTH);fields.add(help,BorderLayout.CENTER);
   JPanel buttons=new JPanel();buttons.add(start);buttons.add(stop);
   JPanel center=new JPanel(new GridLayout(2,1));center.add(new JScrollPane(observations));center.add(new JScrollPane(output));
   frame.add(fields,BorderLayout.NORTH);frame.add(center,BorderLayout.CENTER);frame.add(buttons,BorderLayout.SOUTH);
   start.addActionListener(a->{
    final LegacyEngine.Evidence evidence;
    try{evidence=LegacyEngine.parse(v.getText().trim(),observations.getText());}catch(Exception ex){output.append(ex.getMessage()+"\n");return;}
    cancel.set(false);start.setEnabled(false);stop.setEnabled(true);output.setText("");
    Thread worker=new Thread(()->{try{LegacyEngine.run(evidence,cancel,s->SwingUtilities.invokeLater(()->output.append(s+"\n")));}catch(Throwable e){SwingUtilities.invokeLater(()->output.append("Search error: "+e+"\n"));}finally{SwingUtilities.invokeLater(()->{start.setEnabled(true);stop.setEnabled(false);});}},"seedfinder-legacy");worker.setDaemon(true);worker.start();
   });stop.addActionListener(a->cancel.set(true));
   frame.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){cancel.set(true);}});
   frame.pack();frame.setLocationRelativeTo(null);frame.setVisible(true);
  });
 }
 public static void main(String[] args){
  if(args.length>=2){try{LegacyEngine.run(LegacyEngine.parse(args[0],new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[1])),java.nio.charset.StandardCharsets.UTF_8)),new AtomicBoolean(),System.out::println);}catch(Exception e){System.err.println(e);System.exit(1);}}
  else open(args.length==1?args[0]:"1.8.9");
 }
}
