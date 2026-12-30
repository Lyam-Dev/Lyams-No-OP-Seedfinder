package seedfinder.modern;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.*;
public class DecoratorSurveyTest {
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  var lookup=VanillaSurvey.worldLookup();
  var source=MultiNoiseBiomeSource.createFromPreset(lookup.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
  var survey=new DecoratorSurvey(lookup,source);
  if(survey.schedule().size()!=5)throw new AssertionError("Missing feature index "+survey.schedule());
  long seed=8675309123456L;
  for(var kind:new DecoratorSurvey.Kind[]{DecoratorSurvey.Kind.WELL,DecoratorSurvey.Kind.GATEWAY}){
   var salt=survey.schedule().get(kind);
   int chance=kind==DecoratorSurvey.Kind.WELL?1000:700;
   boolean found=false;
   for(int cx=-4000;cx<4000;cx++){
    int x=cx*16,z=576;
    var r=new WorldgenRandom(new XoroshiroRandomSource(0));
    r.setFeatureSeed(r.setDecorationSeed(seed,x,z),salt.index(),salt.step());
    if(r.nextFloat()>=1.0f/chance)continue;
    int xx=x+r.nextInt(16),zz=z+r.nextInt(16);
    var hit=new DecoratorSurvey.Hit(kind,xx,70,zz);
    if(!survey.matches(seed,hit)||survey.matches(seed+1,hit))throw new AssertionError(kind+" feature mismatch");
    found=true;break;
   }
   if(!found)throw new AssertionError("No generated example "+kind);
  }
  System.out.println("PASS actual vanilla feature schedule, both rare-feature coordinate checks: "+survey.schedule());
 }
}
