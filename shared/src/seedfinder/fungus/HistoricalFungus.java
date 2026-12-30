package seedfinder.fungus;

import java.util.*;
import java.util.function.BooleanSupplier;
import seedfinder.dungeon.DungeonLattice;
import seedfinder.math.PopulationSeed;

/** Java-Random Nether vegetation population recovery (1.16–1.17).
 * The multilayer placement modifier builds its coordinate list before
 * generating any giant plants. A terrain-independent necessary condition is
 * that the known roots occur in that list. No guessed success/failure draw
 * count is assigned to the earlier fungus shapes. */
public final class HistoricalFungus {
 private HistoricalFungus(){}
 public static Set<Long> featureStarts(long beforeShape,int attemptsPerLayer,int maxLayers,int maxHistory,int requiredRoot,Set<Integer> otherRoots,BooleanSupplier stop){
  if(attemptsPerLayer<1||maxLayers<1||maxHistory<1||requiredRoot<0||requiredRoot>255)throw new IllegalArgumentException("Placement limits");
  Set<Long> result=new HashSet<>();
  int corroboration=Math.min(3,otherRoots.size());
  long candidate=beforeShape;
  for(int history=0;history<=maxHistory;history++){
   if(stop.getAsBoolean())return Collections.emptySet();
   if(history>=attemptsPerLayer*2){
    Random random=new Random(DungeonLattice.externalSeed(candidate));
    boolean present=false;Set<Integer> matches=new HashSet<>();
    for(int layer=1;layer<=maxLayers&&layer*attemptsPerLayer*2<=history;layer++){
     for(int j=0;j<attemptsPerLayer;j++){
      int xy=random.nextInt(16)*16+random.nextInt(16);
      if(xy==requiredRoot)present=true;
      if(otherRoots.contains(xy))matches.add(xy);
     }
     if(present&&matches.size()>=corroboration){result.add(candidate);break;}
    }
   }
   candidate=DungeonLattice.rewind(candidate,1);
  }
  return result;
 }
 public static Set<Long> recover(long shapeState,int chunkX,int chunkZ,int salt,int root,Set<Integer> roots,BooleanSupplier stop){
  // Limit the initial search to well-supported chunks. Player modifications
  // and multiply obstructed fungi are not reliable positive evidence.
  if(roots.size()<3)return Collections.emptySet();
  Set<Long> positions=featureStarts(shapeState,8,12,4096,root,roots,stop);
  if(positions.size()>2000)return Collections.emptySet();
  Set<Long> lower=new HashSet<>();
  for(long state:positions){
   if(stop.getAsBoolean())return Collections.emptySet();
   lower.addAll(PopulationSeed.recover(DungeonLattice.externalSeed(state)-salt,chunkX*16,chunkZ*16,PopulationSeed.Oddization.BITWISE_ODD,stop));
   if(lower.size()>20000)return Collections.emptySet();
  }
  return lower;
 }
}
