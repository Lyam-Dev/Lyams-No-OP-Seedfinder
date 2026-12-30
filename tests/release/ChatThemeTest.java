import java.lang.reflect.*;
import java.util.*;
import seedfinder.shared.ChatTheme;
import seedfinder.shared.RouteAdvice;

/** Checks real text objects and click event payloads from the supported game APIs. */
public final class ChatThemeTest {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 static Object invoke(Object o,String name)throws Exception{return o.getClass().getMethod(name).invoke(o);}
 static void field(Object o,String name,Object value)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);}
 static void legacy(String version)throws Exception{
  boolean early=version.equals("1.8.9")||version.equals("1.12.2")||version.equals("1.13.2");
  Class<?> serializer=Class.forName(early?"net.minecraft.unmapped.C_95231345$C_25179823":"net.minecraft.class_2561$class_2562");
  Method parse=serializer.getMethod(early?"m_70186969":"method_10877",String.class);
  Class<?> component=Class.forName(early?"net.minecraft.unmapped.C_95231345":"net.minecraft.class_2561");
  Method write=serializer.getMethod(early?"m_84093798":"method_10867",component);
  for(String route:new String[]{"nether","overworld"}){
   String cmd="/seedfinder start "+route;
   String string=ChatTheme.legacyJson(route.equals("nether")?RouteAdvice.NETHER:RouteAdvice.OVERWORLD,ChatTheme.choice(cmd),cmd);
   Object text=parse.invoke(null,string);
   String serialized=(String)write.invoke(null,text);
   check(serialized.contains(cmd)&&serialized.contains("run_command")&&serialized.contains("\"bold\":true")&&serialized.contains(route.equals("nether")?"green":"aqua"),serialized);
  }
  String escaped=(String)write.invoke(null,parse.invoke(null,ChatTheme.legacyJson("Seed found: \"123\"\n",ChatTheme.Tone.SUCCESS,null)));
  check(escaped.contains("green")&&escaped.contains("bold"),escaped);
 }
 static void portable(String version)throws Exception{
  boolean official=version.startsWith("26.");
  if(official){
   Class.forName("net.minecraft.SharedConstants").getMethod("tryDetectVersion").invoke(null);
   Class.forName("net.minecraft.server.Bootstrap").getMethod("bootStrap").invoke(null);
  }else if(version.equals("1.21.11")){
   Class.forName("net.minecraft.class_155").getMethod("method_36208").invoke(null);
   Class.forName("net.minecraft.class_2966").getMethod("method_12851").invoke(null);
  }
  Class<?> modType=Class.forName("seedfinder.portable.PortableMod");
  Object mod=modType.getConstructor().newInstance();
  field(mod,"official",official);
  if(!official){
   Class<?> resolver=Class.forName("net.fabricmc.loader.api.MappingResolver");
   Object mapping=Proxy.newProxyInstance(resolver.getClassLoader(),new Class<?>[]{resolver},(o,m,a)->{
    if(m.getName().equals("mapClassName"))return a[1];
    if(m.getName().equals("mapMethodName")||m.getName().equals("mapFieldName"))return a[2];
    throw new UnsupportedOperationException(m.getName());
   });
   field(mod,"mappings",mapping);
  }
  Class<?> component=Class.forName(official?"net.minecraft.network.chat.Component":"net.minecraft.class_2561");
  try{field(mod,"textLiteral",component.getMethod(official?"literal":"method_43470",String.class));}
  catch(NoSuchMethodException e){field(mod,"legacyText",Class.forName("net.minecraft.class_2585").getConstructor(String.class));}
  Method clickable=modType.getDeclaredMethod("clickable",String.class,String.class);clickable.setAccessible(true);
  Method styleMethod=component.getMethod(official?"getStyle":"method_10866");
  for(String route:new String[]{"nether","overworld"}){
   String cmd="/seedfinder start "+route;
   Object text=clickable.invoke(mod,route.equals("nether")?RouteAdvice.NETHER:RouteAdvice.OVERWORLD,cmd);
   Object style=styleMethod.invoke(text);
   check((Boolean)invoke(style,official?"isBold":"method_10984"),"Not bold "+style);
   Object color=invoke(style,official?"getColor":"method_10973");
   check(color!=null,"No color");
   Object event=invoke(style,official?"getClickEvent":"method_10970");
   check(event!=null&&event.toString().contains(cmd),"Wrong click action "+event);
  }
  Method styled=modType.getDeclaredMethod("themedText",String.class,ChatTheme.Tone.class);styled.setAccessible(true);
  Object style=styleMethod.invoke(styled.invoke(mod,"Seed found: 123",ChatTheme.Tone.SUCCESS));
  check((Boolean)invoke(style,official?"isBold":"method_10984"),"Result not bold");
 }
 public static void main(String[] args)throws Exception{
  check(ChatTheme.tone("Seed found: 123")==ChatTheme.Tone.SUCCESS,"Success");
  check(ChatTheme.tone("Explore new chunks")==ChatTheme.Tone.ACTION,"Action");
  check(ChatTheme.tone("Guide unavailable.")==ChatTheme.Tone.WARNING,"Warning");
  if(args[1].equals("legacy"))legacy(args[0]);else portable(args[0]);
  System.out.println("PASS "+args[0]+" native text: color, bold, both click events");
 }
}
