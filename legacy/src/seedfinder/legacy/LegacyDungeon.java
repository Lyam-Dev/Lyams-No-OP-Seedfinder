package seedfinder.legacy;

import seedfinder.dungeon.HistoricalDungeon;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Observations from intact dungeon rooms in loaded client chunks. */
final class LegacyDungeon {
 final int x,y,z;final int[] floor;final String biome;
 LegacyDungeon(int x,int y,int z,int[] floor,String biome){this.x=x;this.y=y;this.z=z;this.floor=floor;this.biome=biome;}
 static boolean floor(String n){return "cobblestone".equals(n)||"mossy_cobblestone".equals(n);}
 static LegacyDungeon inspect(int x,int y,int z,LegacyPatterns.Blocks b,String biome)throws Exception {
  if(y<2||y>100||!"spawner".equals(b.at(x,y,z)))return null;
  // Require a unique full 7x7, 7x9, 9x7 or 9x9 room, including roof/side walls.
  List<LegacyDungeon> possible=new ArrayList<>();
  for(int rx=3;rx<=4;rx++)for(int rz=3;rz<=4;rz++){
   int[] calls=new int[(2*rx+1)*(2*rz+1)];int i=0,plain=0,roof=0,wall=0;boolean complete=true;
   for(int dx=-rx;dx<=rx;dx++)for(int dz=-rz;dz<=rz;dz++){
    String f=b.at(x+dx,y-1,z+dz);
    if(!floor(f)){complete=false;break;}calls[i++]=f.equals("cobblestone")?0:1;if(f.equals("cobblestone"))plain++;
    if(Math.abs(dx)==rx||Math.abs(dz)==rz){if("cobblestone".equals(b.at(x+dx,y+3,z+dz)))roof++;if(floor(b.at(x+dx,y+1,z+dz)))wall++;}
   }
   if(!complete||i!=calls.length||plain<13||plain>24||roof<2*(rx+rz)||wall<2*(rx+rz))continue;
   // A floor entirely contained inside a larger intact floor is ambiguous.
   boolean beyond=false;
   for(int dz=-rz;dz<=rz;dz++)if(floor(b.at(x+rx+1,y-1,z+dz))&&floor(b.at(x-rx-1,y-1,z+dz)))beyond=true;
   for(int dx=-rx;dx<=rx;dx++)if(floor(b.at(x+dx,y-1,z+rz+1))&&floor(b.at(x+dx,y-1,z-rz-1)))beyond=true;
   if(!beyond)possible.add(new LegacyDungeon(x,y,z,calls,biome));
  }
  return possible.size()==1?possible.get(0):null;
 }
 Set<Long> recover(ReleaseVersion v,AtomicBoolean stop){
  return HistoricalDungeon.recover(v.minor,x,y,z,floor,
     "desert".equals(biome)||"swamp".equals(biome)||"swamp_hills".equals(biome),stop::get);
 }
}
