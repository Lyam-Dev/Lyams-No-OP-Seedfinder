package seedfinder.legacy;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import seedfinder.fungus.*;
import static seedfinder.fungus.FungusEvidence.*;

/** Observes only isolated, intact warped giant fungi on natural nylium. */
final class LegacyFungus {
 final int x,z;
 final FungusEvidence geometry;
 LegacyFungus(int x,int z,FungusEvidence e){this.x=x;this.z=z;geometry=e;}
 static boolean root(int x,int y,int z,LegacyPatterns.Blocks b)throws Exception{
  return "warped_stem".equals(b.at(x,y,z))&&"warped_nylium".equals(b.at(x,y-1,z));
 }
 static LegacyFungus inspect(int x,int y,int z,LegacyPatterns.Blocks b)throws Exception {
  if(!root(x,y,z,b))return null;
  int height=0;
  while(height<=26&&"warped_stem".equals(b.at(x,y+height,z)))height++;
  if(height<4||height>26)return null;
  boolean big=true;
  for(int[] d:new int[][]{{-1,0},{1,0},{0,-1},{0,1}})if(!"warped_stem".equals(b.at(x+d[0],y,z+d[1])))big=false;
  int[][][] cells=new int[height+1][9][9];
  for(int h=0;h<=height;h++)for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
   String n=b.at(x+dx,y+h,z+dz);if(n==null)return null;
   cells[h][dx+4][dz+4]="warped_stem".equals(n)?STEM:"warped_wart_block".equals(n)?WART:"shroomlight".equals(n)?LIGHT:n.endsWith("air")?AIR:OTHER;
  }
  FungusEvidence geometry=new FungusEvidence(height,big,cells);
  return geometry.hypothesisCount()>0&&geometry.latticeInformation()>=30?new LegacyFungus(x,z,geometry):null;
 }
 Set<Long> recover(Set<Integer> roots,AtomicBoolean stop){
  FungusEvidence.Recovery r=geometry.recover(150_000_000L,128,stop::get);
  Set<Long> result=new HashSet<>();
  for(long state:r.states){
   result.addAll(HistoricalFungus.recover(state,x>>4,z>>4,80003,(x&15)*16+(z&15),roots,stop::get));
   if(result.size()>20000)return Collections.emptySet();
  }
  return result;
 }
}
