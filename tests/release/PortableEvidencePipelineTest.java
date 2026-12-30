import seedfinder.math.SeedMath;
import seedfinder.shared.SupplementalEvidence;
import java.lang.reflect.*;
import java.util.*;
public class PortableEvidencePipelineTest{
 @SuppressWarnings("unchecked")
 public static void main(String[] args)throws Exception{
  Class<?> c=Class.forName("seedfinder.portable.PortableMod$Session");
  Constructor<?> ctor=c.getDeclaredConstructor();ctor.setAccessible(true);Object s=ctor.newInstance();
  Field f=c.getDeclaredField("extra");f.setAccessible(true);SupplementalEvidence e=(SupplementalEvidence)f.get(s);
  long full=-98765432101234567L,low=full&((1L<<48)-1);
  if(!e.setPillars(SeedMath.getPillarHeights(SeedMath.fromStructureSeed(full))))throw new AssertionError();
  long decoy=low+1;while(e.matches(decoy))decoy++;
  Field a=c.getDeclaredField("structures"),b=c.getDeclaredField("worlds");a.setAccessible(true);b.setAccessible(true);
  Set<Long> lower=(Set<Long>)a.get(s),worlds=(Set<Long>)b.get(s);
  lower.add(low);lower.add(decoy);worlds.add(full);worlds.add(decoy);
  Method changed=c.getDeclaredMethod("evidenceChanged");changed.setAccessible(true);changed.invoke(s);
  if(!lower.equals(Set.of(low))||!worlds.equals(Set.of(full)))throw new AssertionError("candidate filter");
  worlds.clear();
  Field hash=c.getDeclaredField("hash");hash.setAccessible(true);hash.setLong(s,SeedMath.toHash(full));
  Method lift=c.getDeclaredMethod("doLift",long.class,List.class);lift.setAccessible(true);
  lift.invoke(s,decoy,List.of());if(!worlds.isEmpty())throw new AssertionError("reject decoy during lift");
  lift.invoke(s,low,List.of());if(!worlds.equals(Set.of(full)))throw new AssertionError("real seed not lifted "+worlds);
  System.out.println("PASS portable pipeline lower/full candidate filtering and exact hash lift with pillar evidence");
 }
}
