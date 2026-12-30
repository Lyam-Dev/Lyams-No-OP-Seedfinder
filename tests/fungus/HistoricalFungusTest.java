import java.util.*;
import seedfinder.dungeon.DungeonLattice;
import seedfinder.fungus.HistoricalFungus;
import seedfinder.math.PopulationSeed;
public class HistoricalFungusTest {
 public static void main(String[] args){
  long seed=4526538923871L;int cx=13,cz=-29,salt=80003;
  long deco=PopulationSeed.forward(seed,cx*16,cz*16,PopulationSeed.Oddization.BITWISE_ODD)+salt;
  long start=DungeonLattice.internalState(deco);
  Random random=new Random(deco);Set<Integer> roots=new HashSet<>();int required=-1;
  for(int i=0;i<24;i++){
   int k=random.nextInt(16)*16+random.nextInt(16);
   if(i<4)roots.add(k);if(i==0)required=k;
  }
  long state=start;for(int i=0;i<48+187;i++)state=(state*0x5deece66dL+11)&((1L<<48)-1);
  Set<Long> starts=HistoricalFungus.featureStarts(state,8,8,512,required,roots,()->false);
  if(!starts.contains(start))throw new AssertionError("No feature start");
  if(!PopulationSeed.recover(DungeonLattice.externalSeed(start)-salt,cx*16,cz*16,PopulationSeed.Oddization.BITWISE_ODD,()->false).contains(seed))throw new AssertionError("Missing population seed");
  System.out.println("PASS fungus multilayer reversal with preceding features: "+starts.size()+" coordinate-matching states");
 }
}
