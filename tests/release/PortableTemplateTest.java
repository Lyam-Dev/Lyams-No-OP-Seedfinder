package seedfinder.portable;
import java.util.*;
public final class PortableTemplateTest {
 public static void main(String[] args)throws Exception{
  var model=StructureSearch.version(args[0]);
  var scanner=new TemplateScanner(model);
  if(scanner.templates<25)throw new AssertionError("Template count "+scanner.templates);
  int passed=0;
  for(String type:scanner.families){
   boolean success=false;
   outer:for(var entry:scanner.index.entrySet())for(var fp:entry.getValue()){
    if(!fp.type().equals(type))continue;
    var feature=StructureSearch.feature(type,model);var start=feature.start(12345L,2,3);
    if(start==null)continue;
    var expected=new StructureSearch.Observation(type,start.x(),start.z());
    var origin=new TemplateScanner.Pos(start.x()<<4,64,start.z()<<4);
    var anchor=origin.add(fp.anchor());int cx=anchor.x()>>4,cz=anchor.z()>>4,min=0;
    Map<TemplateScanner.Pos,String> blocks=new HashMap<>();
    for(var m:fp.marks())blocks.put(origin.add(m.pos()),m.group());
    int sec=anchor.y()>>4;
    var access=new TemplateScanner.Access(){
     public Object[] sections(){Object[] a=new Object[16];for(int i=0;i<16;i++)a[i]=i;return a;}
     public int minY(){return 0;}
     public boolean couldContain(Object section){return (int)section==sec;}
     public String groupAt(Object section,int x,int y,int z){return groupAt((cx<<4)+x,((int)section<<4)+y,(cz<<4)+z);}
     public String groupAt(int x,int y,int z){return blocks.getOrDefault(new TemplateScanner.Pos(x,y,z),"");}
    };
    if(scanner.scan(cx,cz,access).stream().anyMatch(f->f.observation().equals(expected))){
     blocks.clear();blocks.put(anchor,entry.getKey().group());
     if(!scanner.scan(cx,cz,access).isEmpty())throw new AssertionError("Decoy accepted "+type);
     success=true;break outer;
    }
   }
   if(!success)throw new AssertionError("No matching template fixture "+type);
   passed++;
  }
  System.out.println("PASS "+args[0]+" "+scanner.templates+" local templates, "+scanner.index.size()+" signatures; "+passed+" families accepted exact synthetic starts and rejected single-anchor decoys.");
 }
}
