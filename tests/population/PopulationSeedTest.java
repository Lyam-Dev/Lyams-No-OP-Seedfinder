import seedfinder.math.PopulationSeed;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
public final class PopulationSeedTest {
 private static final long MASK=(1L<<48)-1;
 private static long expected(long seed,int x,int z,boolean old){
  Random r=new Random(seed);
  long a=r.nextLong(), b=r.nextLong();
  if(old){a=a/2*2+1;b=b/2*2+1;}else{a|=1;b|=1;}
  return (seed^(a*x+b*z))&MASK;
 }
 public static void main(String[] args){
  Random rnd=new Random(253245L);
  int cases=0;
  for(PopulationSeed.Oddization mode:PopulationSeed.Oddization.values()){
   boolean old=mode==PopulationSeed.Oddization.TRUNCATE_THEN_ODD;
   for(int i=0;i<30000;i++){
    long seed=rnd.nextLong();int x=rnd.nextInt(),z=rnd.nextInt();
    if(PopulationSeed.forward(seed,x,z,mode)!=expected(seed,x,z,old))throw new AssertionError("forward");
   }
   for(int i=0;i<80;i++){
    long seed=rnd.nextLong()&MASK;
    int x=rnd.nextInt(4096)-2048,z=rnd.nextInt(4096)-2048;
    if(!old){x*=16;z*=16;}
    long pop=expected(seed,x,z,old);
    Set<Long> found=PopulationSeed.recover(pop,x,z,mode,()->false);
    if(!found.contains(seed))throw new AssertionError(mode+" missing "+seed+" "+x+" "+z+" got "+found);
    for(long s:found)if(expected(s,x,z,old)!=pop)throw new AssertionError("false positive");
    cases++;
   }
   for(int[] coords:new int[][]{{0,0},{-16,0},{0,16},{4096,0},{65536,0},{0,-131072},{-123456,789012}}){
    long seed=rnd.nextLong()&MASK;long pop=expected(seed,coords[0],coords[1],old);
    Set<Long> found=PopulationSeed.recover(pop,coords[0],coords[1],mode,()->false);
    if(!found.contains(seed))throw new AssertionError("coordinate edge "+mode+" "+Arrays.toString(coords)+" "+seed);
    for(long s:found)if(expected(s,coords[0],coords[1],old)!=pop)throw new AssertionError("edge false positive");
    cases++;
   }
  }
  AtomicInteger checks=new AtomicInteger();
  if(!PopulationSeed.recover(1,65536,0,PopulationSeed.Oddization.BITWISE_ODD,()->checks.incrementAndGet()>4).isEmpty())throw new AssertionError("cancel");
  System.out.println("PASS 60000 Java Random forward comparisons; "+cases+" full inverse fixtures; all candidates verified; cancellation");
 }
}
