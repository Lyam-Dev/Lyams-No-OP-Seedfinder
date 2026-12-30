package seedfinder.legacy;
import seedfinder.math.SeedMath;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
public class LegacyEvidencePipelineTest {
 public static void main(String[] args){
  long low=123456789012345L;
  int[] h=SeedMath.getPillarHeights(SeedMath.fromStructureSeed(low));
  StringBuilder input=new StringBuilder("pillars");for(int height:h)input.append(' ').append(height);
  Random r=new Random(1234);int x,z;do{x=r.nextInt(200)-100;z=r.nextInt(200)-100;}while(!SeedMath.slime(low,x,z));
  input.append("\nslime ").append(x).append(' ').append(z);
  LegacyEngine.Evidence e=LegacyEngine.parse("1.17.1",input.toString());
  e.lower=low;
  if(!LegacyEngine.lower(e,new AtomicBoolean(),s->{}).equals(Collections.singleton(low)))throw new AssertionError("expected seed missing");
  long decoy=low+1;while(LegacyEngine.matchesSlimes(decoy,e))decoy++;
  e.lower=decoy;
  if(!LegacyEngine.lower(e,new AtomicBoolean(),s->{}).isEmpty())throw new AssertionError("decoy accepted");
  System.out.println("PASS legacy pipeline confirmed pillar and slime observations constrain known lower seed");
 }
}
