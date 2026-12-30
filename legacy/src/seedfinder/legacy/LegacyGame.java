package seedfinder.legacy;
import java.lang.reflect.*;
import java.util.*;
import seedfinder.shared.ChatTheme;

/** Client-side only. Gen2 and Fabric intermediary bindings; never creates or requests chunks. */
final class LegacyGame {
 final boolean early,preFlatten,oldDimension;
 final ReleaseVersion v;
 Field emptyChunk,worldField,playerField,guiField,px,py,pz,dimensionField,hashField,biomeId;
 Method connection,mx,my,mz,manager,loaded,has,sections,empty,sectionState,blockOf,key,meta,worldKey,dimensionId,biomeAt,biomeRegistry,registryGet,biomeKey,biomeAccess,chat,overlay,particle;
 Object full,blockRegistry,biomeReg,biomeRegKey,green; Method sectionContains;Object spawnerState;
 Constructor<?> pos,text;
 Method chatParser;
 final IdentityHashMap<Object,String> stateNames=new IdentityHashMap<>();
 Object client,world,player,cache;
 LegacyGame(String version)throws Exception{
  v=LegacyEngine.version(version);early=v.isOlderThan(ReleaseVersion.v1_14);preFlatten=v.isOlderThan(ReleaseVersion.v1_13);oldDimension=v.isOlderThan(ReleaseVersion.v1_16);
  Class<?> mc=early?Class.forName("net.minecraft.client.Minecraft"):c("310");
  Class<?> w=early?g("64041439"):c("1937"),cw=early?g("34399650"):c("638"),ent=early?g("42232651"):c("1297"),p=early?g("57778754"):c("746");
  Class<?> ch=early?g("14917579"):c("2818"),sec=early?g("56057114"):c("2826"),state=early?g("15815210"):c("2680"),bl=early?g("81592558"):c("2248"),bp=early?g("32594356"):c("2338");
  Class<?> tx=early?g("95231345"):c("2561"),gui=early?g("97866173"):c("329");
  connection=m(mc,early?"m_55181026":"method_1562");
  worldField=f(mc,early?"f_26407825":"field_1687");playerField=f(mc,early?"f_28396371":"field_1724");guiField=f(mc,early?"f_28235293":"field_1705");
  if(early||v.isOlderThan(ReleaseVersion.v1_15)){px=f(ent,early?"f_78826675":"field_5987");py=f(ent,early?"f_31030949":"field_6010");pz=f(ent,early?"f_97691941":"field_6035");}
  else{mx=m(ent,"method_23317");my=m(ent,"method_23318");mz=m(ent,"method_23321");}
  if(early){
   manager=optional(cw,new String[]{"m_22599638","m_42764957"});if(manager==null)manager=m(w,"m_42764957");
   Class<?> cm=g("30731159");emptyChunk=optionalField(cm,"f_72950434");if(v.isOlderThan(ReleaseVersion.v1_9)){has=m(cm,"m_25376265",int.class,int.class);loaded=m(cm,"m_63148559",int.class,int.class);}
   else if(preFlatten){loaded=optional(cm,new String[]{"m_63148559"},int.class,int.class);if(loaded==null){has=optional(cm,new String[]{"m_25376265","m_08962061"},int.class,int.class);loaded=m(cm,"m_67651830",int.class,int.class);if(has==null)throw new NoSuchMethodException("loaded chunk guard");}}
   else loaded=m(cm,"m_67651830",int.class,int.class,boolean.class,boolean.class);
   sections=m(ch,"m_38475086");empty=m(sec,"m_34742482");sectionState=m(sec,"m_37951978",int.class,int.class,int.class);
   blockOf=m(state,"m_41958956");
   if(preFlatten){blockRegistry=f(bl,"f_83036452").get(null);key=m(blockRegistry.getClass(),"m_55287479",Object.class);meta=m(bl,"m_14593609",state);}
   else{Class<?> r=g("62513004");blockRegistry=f(r,"f_19176306").get(null);key=m(r,"m_55287479",Object.class);}
   dimensionField=f(ent,"f_11819711");if(dimensionField.getType()!=int.class)dimensionId=m(dimensionField.getType(),"m_93342100");
   biomeAt=m(w,"m_25174963",bp);Class<?> b=g("28105876");
   if(preFlatten){biomeId=optionalField(b,"f_37435859");if(biomeId==null){biomeReg=f(b,"f_36624742").get(null);biomeKey=m(biomeReg.getClass(),"m_71125592",Object.class);}}
   else{Class<?> r=g("62513004");biomeReg=f(r,"f_54813919").get(null);biomeKey=m(r,"m_55287479",Object.class);}
   chat=optional(p,new String[]{"m_83523863"},tx,boolean.class);if(chat==null)chat=m(p,"m_83523863",tx);
   overlay=m(gui,"m_38264039",tx,boolean.class);text=g("69136080").getConstructor(String.class);
   // Older clients have a different particle API; bind best available optional signature.
   try{
    if(preFlatten){Class<?> pt=g("53395757");green=f(pt,"f_29923449").get(null);particle=m(w,"m_59203117",pt,boolean.class,double.class,double.class,double.class,double.class,double.class,double.class,int[].class);}
    else{Class<?> pt=g("82419528");green=f(g("77152992"),"f_17914195").get(null);particle=m(w,"m_59203117",pt,boolean.class,double.class,double.class,double.class,double.class,double.class,double.class);}
   }catch(Exception ignored){}
  }else{
   Class<?> cm=c("631"),status=c("2806");manager=m(cw,"method_2935");loaded=m(cm,"method_2857",int.class,int.class,status,boolean.class);full=f(status,"field_12803").get(null);
   sections=m(ch,"method_12006");empty=m(sec,"method_12261");sectionState=m(sec,"method_12254",int.class,int.class,int.class);
   blockOf=optional(state,new String[]{"method_26204","method_11614"});if(blockOf==null)throw new NoSuchMethodException("getBlock");
   Class<?> r=c("2378");blockRegistry=f(r,"field_11146").get(null);key=m(r,"method_10221",Object.class);
   if(oldDimension){dimensionField=f(ent,"field_6026");dimensionId=m(dimensionField.getType(),"method_12484");}
   else worldKey=m(w,"method_27983");
   if(v.isOlderThan(ReleaseVersion.v1_15)){biomeAt=m(w,"method_8310",bp);biomeReg=f(r,"field_11153").get(null);biomeKey=m(r,"method_10221",Object.class);}
   else{
    Class<?> b=c("4543");biomeAccess=m(w,"method_22385");biomeAt=m(b,"method_22393",bp);hashField=f(b,"field_20641");
    if(v.isOlderThan(ReleaseVersion.v1_16)){biomeReg=f(r,"field_11153").get(null);}
    else{biomeRegistry=m(cw,"method_30349");registryGet=m(c("5455"),"method_30530",c("5321"));biomeRegKey=f(r,"field_25114").get(null);}
    biomeKey=m(r,"method_10221",Object.class);
   }
   chat=m(p,"method_7353",tx,boolean.class);overlay=m(gui,"method_1758",tx,boolean.class);text=c("2585").getConstructor(String.class);
   try{Class<?> particleType=c("2394");green=f(c("2398"),"field_11211").get(null);particle=m(w,"method_8466",particleType,boolean.class,double.class,double.class,double.class,double.class,double.class,double.class);}catch(Exception ignored){}
  }
  try {
   Class<?> serializer=early?Class.forName("net.minecraft.unmapped.C_95231345$C_25179823"):Class.forName("net.minecraft.class_2561$class_2562");
   chatParser=m(serializer,early?"m_70186969":"method_10877",String.class);
  }catch(Exception ignored){}
  pos=bp.getConstructor(int.class,int.class,int.class);
  if(!early){
   sectionContains=optional(sec,new String[]{"method_19523"},java.util.function.Predicate.class);
   // 1.14 uses an exact BlockState query instead of a predicate.
   if(sectionContains==null)try{
    sectionContains=m(sec,"method_19523",state);Object spawner=f(c("2246"),"field_10260").get(null);
    spawnerState=m(bl,"method_9564").invoke(spawner);
    if(!"spawner".equals(state(spawnerState)))sectionContains=null;
   }catch(Exception e){sectionContains=null;}
  }
 }
 static Class<?> c(String id)throws ClassNotFoundException{return Class.forName("net.minecraft.class_"+id);}
 static Class<?> g(String id)throws ClassNotFoundException{return Class.forName("net.minecraft.unmapped.C_"+id);}
 static Field f(Class<?> k,String n)throws Exception{for(Class<?> a=k;a!=null;a=a.getSuperclass())try{Field f=a.getDeclaredField(n);f.setAccessible(true);return f;}catch(NoSuchFieldException ignored){}throw new NoSuchFieldException(k+"."+n);}
 static Field optionalField(Class<?> k,String n){try{return f(k,n);}catch(Exception e){return null;}}
 static Method m(Class<?> k,String n,Class<?>... types)throws Exception{try{Method m=k.getMethod(n,types);m.setAccessible(true);return m;}catch(NoSuchMethodException e){for(Class<?> a=k;a!=null;a=a.getSuperclass())try{Method m=a.getDeclaredMethod(n,types);m.setAccessible(true);return m;}catch(NoSuchMethodException ignored){}throw e;}}
 static Method optional(Class<?> k,String[] names,Class<?>... types){for(String n:names)try{return m(k,n,types);}catch(Exception ignored){}return null;}
 void bind(Object mc)throws Exception{client=mc;world=worldField.get(mc);player=playerField.get(mc);cache=world==null?null:manager.invoke(world);}
 double x()throws Exception{return px!=null?px.getDouble(player):((Number)mx.invoke(player)).doubleValue();}
 double y()throws Exception{return py!=null?py.getDouble(player):((Number)my.invoke(player)).doubleValue();}
 double z()throws Exception{return pz!=null?pz.getDouble(player):((Number)mz.invoke(player)).doubleValue();}
 Object connection()throws Exception{return connection.invoke(client);}
 int dimension()throws Exception{
  if(worldKey!=null){String k=worldKey.invoke(world).toString();return k.contains("minecraft:overworld")?0:k.contains("minecraft:the_end")?1:k.contains("minecraft:the_nether")?-1:Integer.MIN_VALUE;}
  Object d=dimensionField.get(player);return dimensionId==null?((Number)d).intValue():((Number)dimensionId.invoke(d)).intValue();
 }
 boolean overworld()throws Exception{return dimension()==0;}
 Object chunk(int x,int z)throws Exception{
  if(cache==null)return null;
  if(has!=null&&!(Boolean)has.invoke(cache,x,z))return null;
  if(early){Object ch=loaded.getParameterCount()==2?loaded.invoke(cache,x,z):loaded.invoke(cache,x,z,false,false);return emptyChunk!=null&&ch==emptyChunk.get(cache)?null:ch;}
  return loaded.invoke(cache,x,z,full,false);
 }
 Object[] sections(Object c)throws Exception{return (Object[])sections.invoke(c);}
 boolean nonempty(Object sec)throws Exception{return sec!=null&&!(Boolean)empty.invoke(sec);}
 String state(Object s)throws Exception{
  String n=stateNames.get(s);if(n!=null)return n;
  Object block=blockOf.invoke(s);Object id=key.invoke(blockRegistry,block);
  if(id==null)return "";
  int metadata=meta==null?0:((Number)meta.invoke(block,s)).intValue();
  n=LegacyPatterns.runtimeGroup(id.toString(),metadata);stateNames.put(s,n);return n;
 }
 boolean mayContainSpawner(Object sec)throws Exception{
  if(sectionContains==null)return true;
  if(spawnerState!=null)return (Boolean)sectionContains.invoke(sec,spawnerState);
  return (Boolean)sectionContains.invoke(sec,(java.util.function.Predicate<Object>)s->{try{return "spawner".equals(state(s));}catch(Exception ex){return false;}});
 }
 boolean mayContainWarpedStem(Object sec)throws Exception{
  if(sectionContains==null||spawnerState!=null)return true;
  return (Boolean)sectionContains.invoke(sec,(java.util.function.Predicate<Object>)s->{try{return "warped_stem".equals(state(s));}catch(Exception ex){return false;}});
 }
 String section(Object sec,int x,int y,int z)throws Exception{return sec==null?"air":state(sectionState.invoke(sec,x,y,z));}
 Long hash(){if(hashField==null||world==null)return null;try{return hashField.getLong(biomeAccess.invoke(world));}catch(Exception e){return null;}}
 String biome(int x,int z)throws Exception{
  Object b=biomeAt.invoke(biomeAccess==null?world:biomeAccess.invoke(world),pos.newInstance(x,64,z));
  Object id=biomeId!=null?biomeId.get(b):biomeKey.invoke(biomeRegistry==null?biomeReg:registryGet.invoke(biomeRegistry.invoke(world),biomeRegKey),b);
  if(id instanceof Number)return BiomeNames.fromNumber(((Number)id).intValue());
  return id==null?null:BiomeNames.canonical(id.toString());
 }
 Object themedText(String s,ChatTheme.Tone tone,String command)throws Exception{
  if(chatParser!=null)try{return chatParser.invoke(null,ChatTheme.legacyJson(s,tone,command));}catch(Exception ignored){}
  return text.newInstance(command==null?s:s+" — "+command);
 }
 void tell(String s,boolean hud){send(themedMessage(s),hud);}
 private Object themedMessage(String s){try{return themedText(s,ChatTheme.tone(s),null);}catch(Exception ignored){return null;}}
 void choice(String label,String command){try{send(themedText(label,ChatTheme.choice(command),command),false);}catch(Exception ignored){tell(label+" — "+command,false);}}
 private void send(Object t,boolean hud){try{
  if(t==null||player==null)return;
  if(hud)overlay.invoke(guiField.get(client),t,false);
  else if(chat.getParameterCount()==1)chat.invoke(player,t);else chat.invoke(player,t,false);
 }catch(Exception ignored){}}
 void point(double x,double y,double z)throws Exception{if(early&&preFlatten)particle.invoke(world,green,true,x,y,z,0d,0d,0d,new int[0]);else particle.invoke(world,green,true,x,y,z,0d,0d,0d);}
 void mark(int x,int y,int z){if(particle==null||green==null||world==null)return;try{
  // Small green footprint and four vertical edges, not one marker per chunk.
  for(int i=0;i<=16;i+=2)for(int[] q:new int[][]{{i,0},{i,16},{0,i},{16,i}})
   point(x+q[0],y+.2,z+q[1]);
  for(int i=1;i<=5;i++)for(int[] q:new int[][]{{0,0},{0,16},{16,0},{16,16}})
   point(x+q[0],y+i,z+q[1]);
 }catch(Exception ignored){}}
}
