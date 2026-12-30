package seedfinder.portable;
import java.util.Random;
import seedfinder.shared.MixedSearch;
/** Independent game-parameter placement and positive observation regression. */
public final class PortablePlacementTest {
 public static void main(String[] args) {
  var v=StructureSearch.version(args[0]);Random points=new Random(112);
  int checked=0;
  for(String t:StructureSearch.types(v)){
   var p=StructureSearch.feature(t,v);
   for(int j=0;j<1000;j++){
    int rx=points.nextInt(2000)-1000,rz=points.nextInt(2000)-1000;long seed=points.nextLong();
    var start=p.start(seed,rx,rz);
    if(p.kind()==MixedSearch.Kind.TREASURE){
     boolean expected=new Random(seed+341873128712L*rx+132897987541L*rz+10387320).nextFloat()<0.01f;
     if((start!=null)!=expected)throw new AssertionError(t);
    }
    if(start==null)continue;
    var rule=StructureSearch.rule(new StructureSearch.Observation(t,start.x(),start.z()),v);
    if(!rule.valid()||!rule.matches(seed))throw new AssertionError(t+" "+start);
    if(p.spacing()>1 && (Math.floorDiv(start.x(),p.spacing())!=rx||Math.floorDiv(start.z(),p.spacing())!=rz))throw new AssertionError("negative region "+t);
    checked++;
   }
  }
  if(!v.atLeast(19)&&StructureSearch.types(v).contains("ancient_city"))throw new AssertionError("Unavailable structure");
  if(!v.atLeast(21)&&StructureSearch.types(v).contains("trial_chambers"))throw new AssertionError("Unavailable structure");
  System.out.println("PASS "+args[0]+" "+checked+" positive placement constraints, including negative regions");
 }
}
