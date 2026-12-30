import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import seedfinder.modern.VanillaSurvey;
public class BiomeSurveyTest {
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  var s=new VanillaSurvey();
  long expected=984586234124335L;
  boolean block=VanillaSurvey.blockCoordinates();
  for(int i=0;i<16;i++){
   int x=(i*927-3862),z=(i*151-3074),y=(i%4)*32+8;
   if(!block){x>>=2;y>>=2;z>>=2;}
   s.record(new VanillaSurvey.Reading(x,y,z,VanillaSurvey.predict(expected,x,y,z)));
  }
  var snap=s.snapshot();
  if(!snap.ready()||!snap.matches(expected)||snap.matches(expected+1))throw new AssertionError("Biome evidence did not discriminate");
  System.out.println("Modern biome observations PASS: "+snap.count()+" coordinate system "+(block?"block":"quart"));
 }
}
