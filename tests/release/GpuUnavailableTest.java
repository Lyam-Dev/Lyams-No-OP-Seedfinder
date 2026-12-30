import java.util.*;
import java.util.concurrent.atomic.*;
import seedfinder.bedrock.*;
import seedfinder.bedrock.BedrockMath.*;
public final class GpuUnavailableTest {
 public static void main(String[] args)throws Exception{
  var layer=Layer.NETHER_FLOOR;var filter=new Filter(List.of(new Sample(3,7,layer)),layer);
  try{GpuSearch.search(filter,0,1,new AtomicBoolean(),v->{},v->{});System.out.println("GPU driver available");}
  catch(IllegalStateException|UnsatisfiedLinkError e){System.out.println("PASS GPU unavailability returned to caller: "+e.getMessage());}
 }
}
