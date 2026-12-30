import seedfinder.dungeon.*;
import java.util.Random;
public class BoundedDrawTest {
 public static void main(String[] args) {
  int rejects=0, checks=0;
  for(int bound:new int[]{1,2,3,7,16,63,128,255,256,384,1073741825,Integer.MAX_VALUE}) {
   for(long seed=0;seed<100;seed++) {
    Random oracle=new Random(seed); long state=DungeonLattice.internalState(seed);
    for(int i=0;i<100;i++) {
     BoundedDraw.Result r=BoundedDraw.next(state,bound);
     if(r.value!=oracle.nextInt(bound)) throw new AssertionError("bound="+bound);
     state=r.state; rejects+=r.draws-1; checks++;
    }
   }
  }
  if(rejects==0) throw new AssertionError("no rejection exercised");
  System.out.println("PASS "+checks+" bounded draws; "+rejects+" rejected samples");
 }
}
