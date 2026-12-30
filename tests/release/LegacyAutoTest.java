package seedfinder.legacy;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import seedfinder.math.PopulationSeed;

public class LegacyAutoTest {
 static String k(int x,int y,int z){return x+","+y+","+z;}
 public static void main(String[] args)throws Exception{
  ReleaseVersion v=LegacyEngine.version(args[0]);LegacyPatterns p=new LegacyPatterns(v);
  int pass=0;
  for(String type:p.families){
   boolean found=false;
   outer:for(Map<String,List<LegacyPatterns.Pattern>> entry:p.index.values())for(List<LegacyPatterns.Pattern> list:entry.values())for(LegacyPatterns.Pattern pattern:list){
    if(!pattern.type.equals(type))continue;
    int sx=-7,sz=11,ox=(sx-pattern.ox)*16,oz=(sz-pattern.oz)*16,oy=pattern.lo==pattern.hi?pattern.lo:64;
    if(oy<pattern.lo||oy>pattern.hi)continue;
    Map<String,String> blocks=new HashMap<>();
    for(LegacyPatterns.Mark m:pattern.marks)blocks.put(k(ox+m.x,oy+m.y,oz+m.z),m.name);
    int ax=ox+pattern.anchor.x,ay=oy+pattern.anchor.y,az=oz+pattern.anchor.z;
    Set<String> hits=new HashSet<>();
    p.scanSection(ax>>4,az>>4,ay>>4,(x,y,z)->blocks.getOrDefault(k(x,y,z),"air"),(t,x,z,y)->hits.add(t+":"+x+":"+z));
    if(hits.contains(type+":"+sx+":"+sz)){
     blocks.clear();blocks.put(k(ax,ay,az),pattern.anchor.name);hits.clear();
     p.scanSection(ax>>4,az>>4,ay>>4,(x,y,z)->blocks.getOrDefault(k(x,y,z),"air"),(t,x,z,y)->hits.add(t+":"+x+":"+z));
     if(!hits.isEmpty())throw new AssertionError("single anchor accepted "+type);
     found=true;break outer;
    }
   }
   if(!found)throw new AssertionError("No exact fixture for "+type);
   pass++;
  }
  System.out.println("PASS "+args[0]+": "+pass+" detector families, "+p.templates+" actual local templates, exact-origin fixtures and decoy rejection.");
  if(args.length>1){
   final long known=123456789012345L;
   int cx=13,cz=-21;
   int salt=v.isOlderThan(ReleaseVersion.v1_16)?20003:30002;
   Random rng=new Random(PopulationSeed.forward(known,cx*16,cz*16,PopulationSeed.Oddization.BITWISE_ODD)+salt);
   int x=rng.nextInt(16),z,y;
   if(v.isOlderThan(ReleaseVersion.v1_15)){y=rng.nextInt(256);z=rng.nextInt(16);}else{z=rng.nextInt(16);y=rng.nextInt(256);}
   rng.nextInt(2);rng.nextInt(2);
   int[] floor=new int[81];int plain=0;for(int i=0;i<floor.length;i++){floor[i]=rng.nextInt(4)==0?0:1;if(floor[i]==0)plain++;}
   LegacyDungeon dungeon=new LegacyDungeon(cx*16+x,y,cz*16+z,floor,"plains");
   Set<Long> lower=dungeon.recover(v,new AtomicBoolean());
   if(!lower.contains(known))throw new AssertionError("Missing known dungeon seed: "+plain+" plain, "+lower.size()+" seeds");
   System.out.println("PASS dungeon floor reversal: "+plain+" RNG outputs, known lower-48 seed included in "+lower.size()+" candidates.");
  }
 }
}
