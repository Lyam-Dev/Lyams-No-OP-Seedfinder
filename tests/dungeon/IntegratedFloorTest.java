import java.util.*;
import seedfinder.dungeon.*;
public final class IntegratedFloorTest {
 public static void main(String[] args){
  for(DungeonFloor.Order order:DungeonFloor.Order.values()){
   int height=384, heightCall=order==DungeonFloor.Order.X_Y_Z?2:3;
   // Force a rejected 31-bit value at the height call, independently of inversion.
   long rejected=((1L<<31)-1)<<17;
   long initial=DungeonLattice.rewind(rejected,heightCall);
   Random rng=new Random(DungeonLattice.externalSeed(initial));
   int x=rng.nextInt(16),y,z;
   if(order==DungeonFloor.Order.X_Y_Z){y=rng.nextInt(height);z=rng.nextInt(16);}
   else{z=rng.nextInt(16);y=rng.nextInt(height);}
   BoundedDraw.Result check=BoundedDraw.next(DungeonLattice.advance(initial,heightCall-1),height);
   if(check.draws<2||check.value!=y)throw new AssertionError("No rejection");
   rng.nextInt(2);rng.nextInt(2);
   int[] floor=new int[121];int plain=0;
   for(int i=0;i<floor.length;i++){if(i%19==0){floor[i]=3;continue;}floor[i]=rng.nextInt(4)==0?0:1;if(i%17==0)floor[i]=2;if(floor[i]==0)plain++;}
   DungeonLattice.Result r=DungeonFloor.recoverCalls(x,y,z,height,order,2,floor,2,100_000_000L,4096,()->false);
   if(r.status!=DungeonLattice.Status.COMPLETE||!r.states.contains(initial))throw new AssertionError(order+" "+r.status+" "+r.states.size()+" plain="+plain);
   if(DungeonLattice.advance(DungeonLattice.rewind(initial,200),200)!=initial)throw new AssertionError("rewind");
   System.out.println("PASS caller floor schedule "+order+" height=384 rejected draws="+(check.draws-1)+" includes unknown and absent cells; candidates="+r.states.size());
  }
 }
}
