import java.util.*;
import java.util.concurrent.atomic.*;
import seedfinder.bedrock.*;
import seedfinder.bedrock.BedrockMath.*;
/** Exercises native calls through a test-only OpenCL protocol fixture; does not benchmark real GPU hardware. */
public final class GpuBindingTest {
 public static void main(String[] args)throws Exception{
  long secret=(12345L<<12)|321;
  for(Layer layer:List.of(Layer.NETHER_FLOOR,Layer.NETHER_ROOF)){
   List<Sample> samples=new ArrayList<>();
   for(int i=0;samples.size()<12;i++){var s=new Sample(i*7,i*17,layer);if(BedrockMath.matchesLayer(secret,s))samples.add(s);}
   var filter=new Filter(samples,layer);
   Set<Long> expected=new HashSet<>(),actual=new HashSet<>();
   for(long i=12343;i<12348;i++)filter.scanPrefix(i,expected::add);
   AtomicLong progress=new AtomicLong();
   GpuSearch.search(filter,12343,12348,new AtomicBoolean(),actual::add,progress::addAndGet);
   if(!actual.equals(expected)||!actual.contains(secret)||progress.get()!=5)throw new AssertionError("GPU host contract "+layer+" "+actual+" vs "+expected);
  }
  System.out.println("PASS direct OpenCL host calls and exact CPU/GPU-fixture parity (floor and roof)");
 }
}
