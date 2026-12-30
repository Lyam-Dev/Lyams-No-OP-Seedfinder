import seedfinder.dungeon.*;
import java.util.*;
public class BoundedInversionTest {
 public static void main(String[] args) {
  long initial=0; int bound=1073741825;
  while(BoundedDraw.next(DungeonLattice.advance(initial,1),bound).draws!=2)initial++;
  Random r=new Random(DungeonLattice.externalSeed(initial));
  List<DungeonLattice.Draw> ds=new ArrayList<>();
  for(int b:new int[]{65536,bound,65536,65536,65536,37}) {int v=r.nextInt(b);ds.add(new DungeonLattice.Draw(b,v,v));}
  DungeonLattice.Result result=DungeonLattice.recoverBounded(ds,2,2000000,100,()->false);
  if(result.status!=DungeonLattice.Status.COMPLETE||!result.states.equals(Collections.singleton(initial)))throw new AssertionError(result.status+" "+result.states);
  System.out.println("PASS bounded inversion with mid-sequence rejection and bound 37");
 }
}
