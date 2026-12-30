import seedfinder.shared.SupplementalEvidence;
import seedfinder.shared.RouteAdvice;
import seedfinder.math.SeedMath;
import java.util.*;
public class SupplementalEvidenceTest{
 public static void main(String[] args){
  Random r=new Random(348573293L);
  for(int i=0;i<20;i++){
   long seed=r.nextLong();SupplementalEvidence e=new SupplementalEvidence();
   int[] h=SeedMath.getPillarHeights(SeedMath.fromStructureSeed(seed));
   if(!e.setPillars(h)||!e.matches(seed))throw new AssertionError("known pillar seed");
   int bad=0;
   for(int n=0;n<128;n++){long other=r.nextLong();if(!e.matches(other))bad++;}
   if(bad<120)throw new AssertionError("pillar filtering");
   int x,z;do{x=r.nextInt(1000)-500;z=r.nextInt(1000)-500;}while(!SeedMath.slime(seed,x,z));
   if(!e.addSlime(x,z)||e.addSlime(x,z)||!e.matches(seed))throw new AssertionError("positive slime and dedup");
   e.clearPillars();e.clearSlimes();if(!e.matches(seed)||!e.matches(0))throw new AssertionError("clear");
  }
  Set<String> centers=new HashSet<>();for(int i=0;i<10;i++)centers.add(Arrays.toString(SupplementalEvidence.center(i,false)));
  if(centers.size()!=10)throw new AssertionError("pillar ring");
  if(!Arrays.equals(SupplementalEvidence.parseHeights("76 79 82 85 88 91 94 97 100 103"), new int[]{76,79,82,85,88,91,94,97,100,103}))throw new AssertionError("parse");
  try{SupplementalEvidence.parseHeights("76 79 82 85 88 91 94 97 100 100");throw new AssertionError("duplicate");}catch(IllegalArgumentException expected){}
  if(!RouteAdvice.NETHER.contains("often faster")||!RouteAdvice.NETHER_HINT.contains("GPU")||!RouteAdvice.OLD.contains("1.18+"))throw new AssertionError("route guidance");
  System.out.println("PASS 20 pillar and slime fixtures, 2560 decoy checks, ten centers, validation, route advice");
 }
}
