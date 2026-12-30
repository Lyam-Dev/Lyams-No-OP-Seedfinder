import seedfinder.fungus.FungusEvidence;
import seedfinder.dungeon.DungeonLattice;
import java.util.*;
import static seedfinder.fungus.FungusEvidence.*;
public final class FungusEvidenceTest {
 static class Fixture{
  final int h;final boolean big;final int[][][] blocks;
  Fixture(long seed){
   Random r=new Random(seed);
   int n=4+r.nextInt(10);if(r.nextInt(12)==0)n*=2;h=n;big=r.nextFloat()<.06f;
   blocks=new int[h+1][9][9];int trunk=big?1:0;
   for(int x=-trunk;x<=trunk;x++)for(int z=-trunk;z<=trunk;z++)for(int y=0;y<h;y++)
    if(!big||x==0||z==0||r.nextFloat()<.1f)blocks[y][x+4][z+4]=STEM;
   int depth=Math.min(5+r.nextInt(1+h/3),h),start=h-depth;
   for(int y=start;y<=h;y++){
    int radius=y<h-r.nextInt(3)?2:1;
    if(depth>8&&y<start+4)radius=3;
    if(big)radius++;
    for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
     if(blocks[y][x+4][z+4]==STEM)continue;
     int edge=(Math.abs(x)==radius?1:0)+(Math.abs(z)==radius?1:0);
     boolean inner=edge==0&&y<h;
     if(y<start+3){
      if(!inner&&(y>0&&blocks[y-1][x+4][z+4]==WART||r.nextFloat()<.15))blocks[y][x+4][z+4]=WART;
     }else{
      float light=inner?.1f:edge==2?.01f:.0005f;
      float wart=inner?.2f:edge==2?.7f:.98f;
      if(r.nextFloat()<light)blocks[y][x+4][z+4]=LIGHT;
      else if(r.nextFloat()<wart){blocks[y][x+4][z+4]=WART;r.nextFloat();}
     }
    }
   }
  }
 }
 static boolean hasStrongSchedule(FungusEvidence e,long seed){
  try{
   java.lang.reflect.Field f=FungusEvidence.class.getDeclaredField("schedules");f.setAccessible(true);
   for(List<DungeonLattice.Draw> ds:(List<List<DungeonLattice.Draw>>)f.get(e)){
    long state=seed;boolean ok=true;ArrayList<Integer> scores=new ArrayList<>();
    for(DungeonLattice.Draw d:ds){
     seedfinder.dungeon.BoundedDraw.Result r=seedfinder.dungeon.BoundedDraw.next(state,d.bound);state=r.state;
     if(r.value<d.min||r.value>d.max){ok=false;break;}
     if((d.bound&(d.bound-1))==0)scores.add(63-Long.numberOfLeadingZeros((long)d.bound/(d.max-d.min+1)));
    }
    if(ok){scores.sort(Collections.reverseOrder());if(scores.stream().limit(24).mapToInt(Integer::intValue).sum()>=56)return true;}
   }
   return false;
  }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
 }
 public static void main(String[] args){
  Random seedRng=new Random(943233L);
  int big=0,small=0;long example=0;FungusEvidence candidate=null;
  for(int i=0;i<240;i++){
   long seed=seedRng.nextLong();Fixture f=new Fixture(seed);
   FungusEvidence e=new FungusEvidence(f.h,f.big,f.blocks);
   if(!e.matches(DungeonLattice.internalState(seed)))throw new AssertionError("draw model mismatch "+seed+" h="+f.h+" big="+f.big+" schedules="+e.hypothesisCount());
   if(e.matches(DungeonLattice.internalState(seed+1)))throw new AssertionError("decoy matches");
   if(f.big)big++;else small++;
   if(candidate==null&&e.hypothesisCount()<=4&&e.latticeInformation()>=56&&hasStrongSchedule(e,DungeonLattice.internalState(seed))){candidate=e;example=seed;}
  }
  System.out.println("PASS "+small+" ordinary and "+big+" giant fungus geometry fixtures, exact draw schedule and decoys");
  if(candidate==null)throw new AssertionError("no strong fixture");
  long t=System.nanoTime();
  FungusEvidence.Recovery got=candidate.recover(150_000_000L,512,()->false);
  System.out.printf("Fungus inverse: %s nodes=%d hits=%d %.3fs info=%.1f hypotheses=%d%n",got.status,got.nodes,got.states.size(),(System.nanoTime()-t)/1e9,candidate.information(),candidate.hypothesisCount());
  if(!got.states.contains(DungeonLattice.internalState(example)))throw new AssertionError("missing known fungus state");
  for(long seed:got.states)if(!candidate.matches(seed))throw new AssertionError("false candidate");
  System.out.println("PASS independently inverted known fungus RNG state");
 }
}
