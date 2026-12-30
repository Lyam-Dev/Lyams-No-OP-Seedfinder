package seedfinder.portable;

import seedfinder.shared.MixedSearch;
import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.Collectors;

/** Positive start-location constraints from vanilla structure-set placement parameters.
 * No dependency on a world-generation simulator is needed for this calculation. */
public final class StructureSearch {
 public record Observation(String type,int x,int z){}
 public record Placement(String family,int spacing,int separation,int salt,MixedSearch.Kind kind) {
  public Placement {
   if(spacing<=0||separation<0||spacing<=separation)throw new IllegalArgumentException("Invalid placement");
  }
  public MixedSearch.Rule rule(int x,int z) {
   int rx=Math.floorDiv(x,spacing),rz=Math.floorDiv(z,spacing);
   long base=341873128712L*rx+132897987541L*rz+salt;
   int bound=spacing-separation;
   if(kind==MixedSearch.Kind.TREASURE) {
    // legacy_type_2 uses a fixed salt and compares a 24-bit nextFloat with 0.01F
    return new MixedSearch.Rule(family,kind,base,0,0,0,((long)Math.ceil((double)0.01f*(1<<24)))<<24);
   }
   return new MixedSearch.Rule(family,kind,base,bound,Math.floorMod(x,spacing),Math.floorMod(z,spacing),0);
  }
  public Observation start(long seed,int rx,int rz){
   if(kind==MixedSearch.Kind.TREASURE){var o=new Observation(family,rx,rz);return rule(rx,rz).matches(seed)?o:null;}
   Random r=new Random(seed+341873128712L*rx+132897987541L*rz+salt);
   int b=spacing-separation;
   int x=kind==MixedSearch.Kind.TRIANGULAR?(r.nextInt(b)+r.nextInt(b))/2:r.nextInt(b);
   int z=kind==MixedSearch.Kind.TRIANGULAR?(r.nextInt(b)+r.nextInt(b))/2:r.nextInt(b);
   return new Observation(family,rx*spacing+x,rz*spacing+z);
  }
 }
 private static final Map<String,String> SETS=Map.ofEntries(
  Map.entry("desert_temple","desert_pyramids"),Map.entry("jungle_temple","jungle_temples"),Map.entry("swamp_hut","swamp_huts"),
  Map.entry("igloo","igloos"),Map.entry("shipwreck","shipwrecks"),Map.entry("village","villages"),Map.entry("ocean_ruin","ocean_ruins"),
  Map.entry("ruined_portal","ruined_portals"),Map.entry("pillager_outpost","pillager_outposts"),Map.entry("ancient_city","ancient_cities"),
  Map.entry("trial_chambers","trial_chambers"),Map.entry("monument","ocean_monuments"),Map.entry("mansion","woodland_mansions"),
  Map.entry("end_city","end_cities"),Map.entry("fortress","nether_complexes"),Map.entry("bastion","nether_complexes"),
  Map.entry("trail_ruins","trail_ruins"),Map.entry("nether_fossil","nether_fossils"),Map.entry("abandoned_camp","abandoned_camp"));
 private static final Map<String,Placement> CACHE=new HashMap<>();
 private static final Set<String> TYPES=new LinkedHashSet<>(Arrays.asList("desert_temple","jungle_temple","swamp_hut","igloo","shipwreck","buried_treasure","monument","village","ocean_ruin","ruined_portal","mansion","pillager_outpost","ancient_city","trial_chambers","end_city","fortress","bastion","trail_ruins","nether_fossil","abandoned_camp"));
 public static List<String> types(GameVersion v){List<String> result=new ArrayList<>();for(String type:TYPES)try{feature(type,v);result.add(type);}catch(IllegalArgumentException ignored){}return result;}
 private static Placement load(String name,GameVersion v){
  String family=(name.equals("bastion")||name.equals("fortress"))?"nether_complexes":name;
  if(name.equals("buried_treasure"))return new Placement(name,1,0,10387320,MixedSearch.Kind.TREASURE);
  String path=SETS.get(name);
  if(path!=null)try(var in=StructureSearch.class.getClassLoader().getResourceAsStream("data/minecraft/worldgen/structure_set/"+path+".json")){
   if(in!=null){
    var placement=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("placement");
    if(placement.get("type").getAsString().endsWith(":random_spread")){
     var kind=placement.has("spread_type")&&placement.get("spread_type").getAsString().equals("triangular")?MixedSearch.Kind.TRIANGULAR:MixedSearch.Kind.UNIFORM;
     return new Placement(family,placement.get("spacing").getAsInt(),placement.get("separation").getAsInt(),placement.get("salt").getAsInt(),kind);
    }
   }
  }catch(Exception ignored){}
  // Built-in registration values for versions before structure-set JSON was shipped.
  int[] cfg=switch(name){
   case "village"->new int[]{34,8,10387312};case "ruined_portal"->new int[]{40,15,34222645};
   case "shipwreck"->new int[]{24,4,165745295};case "ocean_ruin"->new int[]{20,8,14357621};
   case "pillager_outpost"->new int[]{32,8,165745296};case "ancient_city"->v.atLeast(19)?new int[]{24,8,20083232}:null;
   case "trial_chambers"->v.atLeast(21)?new int[]{34,12,94251327}:null;
   case "desert_temple"->new int[]{32,8,14357617};case "igloo"->new int[]{32,8,14357618};
   case "jungle_temple"->new int[]{32,8,14357619};case "swamp_hut"->new int[]{32,8,14357620};
   case "monument"->new int[]{32,5,10387313};case "mansion"->new int[]{80,20,10387319};case "end_city"->new int[]{20,11,10387313};
   case "fortress","bastion"->new int[]{27,4,30084232};
   default->null;
  };
  if(cfg==null)throw new IllegalArgumentException("Unavailable structure: "+name);
  return new Placement(family,cfg[0],cfg[1],cfg[2],Set.of("monument","mansion","end_city").contains(name)?MixedSearch.Kind.TRIANGULAR:MixedSearch.Kind.UNIFORM);
 }
 public static synchronized Placement feature(String type,GameVersion version){return CACHE.computeIfAbsent(version+":"+type,k->load(type,version));}
 public static GameVersion version(String v){return GameVersion.parse(v);}
 public static MixedSearch.Rule rule(Observation o,GameVersion v){try{return feature(o.type,v).rule(o.x,o.z);}catch(IllegalArgumentException e){return null;}}
 static List<MixedSearch.Rule> rules(Collection<Observation> obs,GameVersion v){
  return obs.stream().map(o->rule(o,v)).filter(Objects::nonNull).filter(MixedSearch.Rule::valid).distinct().collect(Collectors.toList());
 }
 public static double bits(Collection<Observation> observations,GameVersion version){
  return rules(observations,version).stream().mapToDouble(MixedSearch.Rule::info).sum();
 }
 public static Set<Long> search(Collection<Observation> obs,GameVersion v,AtomicBoolean stop,AtomicLong progress,java.util.function.Consumer<String> report){
  var plan=MixedSearch.plan(rules(obs,v),stop::get,s->{progress.set(s.percent());report.accept("Planning");});
  if(stop.get())return Set.of();
  if(plan.anchor==null||plan.work>MixedSearch.BUDGET){report.accept("Need more independent structures");return Set.of();}
  if(plan.spans.isEmpty()){report.accept("Conflicting structure evidence");return Set.of();}
  report.accept("Searching structures");progress.set(0);
  var result=MixedSearch.solve(plan,stop::get,s->progress.accumulateAndGet(s.percent(),Math::max));
  report.accept(result.isEmpty()?"No matching placements":"Structure search finished");
  return result;
 }
 public static Set<Long> refine(Collection<Long> candidates,Collection<Observation> obs,GameVersion v){
  // Re-plan conflict resolution without enumerating candidates; only consistent regions participate.
  var r=rules(obs,v);
  Map<String,MixedSearch.Rule> seen=new HashMap<>();Set<String> conflict=new HashSet<>();
  for(var rule:r){String k=rule.name+":"+rule.base;var prev=seen.putIfAbsent(k,rule);if(prev!=null&&!prev.equals(rule))conflict.add(k);}
  List<MixedSearch.Rule> checks=r.stream().filter(rule->!conflict.contains(rule.name+":"+rule.base)).toList();
  return candidates.stream().filter(seed->checks.stream().allMatch(rule->rule.matches(seed))).collect(Collectors.toSet());
 }
}
