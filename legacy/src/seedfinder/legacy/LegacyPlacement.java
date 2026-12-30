package seedfinder.legacy;

import seedfinder.shared.MixedSearch;
import java.util.Random;

/** Vanilla positive structure start constraints for the pre-1.18 generators.
 * Uses only public placement parameters, signed region coordinates and Java Random. */
public final class LegacyPlacement {
 final String type; final int spacing,separation,salt; final MixedSearch.Kind kind;final ReleaseVersion version;
 private LegacyPlacement(String type,int spacing,int separation,int salt,MixedSearch.Kind kind,ReleaseVersion version){
  this.type=type;this.spacing=spacing;this.separation=separation;this.salt=salt;this.kind=kind;this.version=version;
 }
 public static LegacyPlacement of(String t,ReleaseVersion v){
  boolean modernScattered=v.isNewerOrEqualTo(ReleaseVersion.v1_13),aquatic=modernScattered,nether=v.isNewerOrEqualTo(ReleaseVersion.v1_16);
  int space=0,sep=0,salt=0;MixedSearch.Kind kind=MixedSearch.Kind.UNIFORM;
  switch(t){
   case "desert_temple":space=32;sep=8;salt=14357617;break;
   case "jungle_temple":space=32;sep=8;salt=modernScattered?14357619:14357617;break;
   case "swamp_hut":space=32;sep=8;salt=modernScattered?14357620:14357617;break;
   case "igloo":if(v.isOlderThan(ReleaseVersion.v1_9))break;space=32;sep=8;salt=modernScattered?14357618:14357617;break;
   case "village":space=32;sep=8;salt=10387312;break;
   case "monument":space=32;sep=5;salt=10387313;kind=MixedSearch.Kind.TRIANGULAR;break;
   case "mansion":if(v.isOlderThan(ReleaseVersion.v1_11))break;space=80;sep=20;salt=10387319;kind=MixedSearch.Kind.TRIANGULAR;break;
   case "end_city":if(v.isOlderThan(ReleaseVersion.v1_9))break;space=20;sep=11;salt=10387313;kind=MixedSearch.Kind.TRIANGULAR;break;
   case "shipwreck":if(!aquatic)break;space=nether?24:v.equals(ReleaseVersion.v1_13)?15:16;sep=nether?4:8;salt=165745295;break;
   case "ocean_ruin":if(!aquatic)break;space=nether?20:16;sep=8;salt=14357621;break;
   case "buried_treasure":if(!aquatic)break;space=1;sep=0;salt=10387320;kind=MixedSearch.Kind.TREASURE;break;
   case "pillager_outpost":if(v.isOlderThan(ReleaseVersion.v1_14))break;space=32;sep=8;salt=165745296;break;
   case "ruined_portal":if(!nether)break;space=40;sep=15;salt=34222645;break;
   case "fortress":case "bastion":if(!nether)break;space=v.equals(ReleaseVersion.v1_16)?30:27;sep=4;salt=30084232;break;
  }
  if(space==0)throw new IllegalArgumentException("Unavailable structure on "+v+": "+t);
  return new LegacyPlacement(t,space,sep,salt,kind,v);
 }
 private long base(int rx,int rz){return 341873128712L*rx+132897987541L*rz+salt;}
 public Observation at(int x,int z){return new Observation(this,x,z);}
 public Observation start(long seed,int rx,int rz){
  if(kind==MixedSearch.Kind.TREASURE){Observation o=at(rx,rz);return o.matches(seed)?o:null;}
  Random rng=new Random(seed+base(rx,rz));int n=spacing-separation;
  int a=rng.nextInt(n);if(kind==MixedSearch.Kind.TRIANGULAR)a=(a+rng.nextInt(n))/2;
  int b=rng.nextInt(n);if(kind==MixedSearch.Kind.TRIANGULAR)b=(b+rng.nextInt(n))/2;
  Observation o=at(rx*spacing+a,rz*spacing+b);return o.matches(seed)?o:null;
 }
 public static final class Observation {
  final LegacyPlacement placement;public final int x,z,rx,rz;final MixedSearch.Rule rule;
  Observation(LegacyPlacement p,int x,int z){
   placement=p;this.x=x;this.z=z;rx=Math.floorDiv(x,p.spacing);rz=Math.floorDiv(z,p.spacing);
   long base=p.base(rx,rz);int bound=p.spacing-p.separation;
   rule=p.kind==MixedSearch.Kind.TREASURE
    ?new MixedSearch.Rule(p.type,p.kind,base,0,0,0,((long)Math.ceil((double)0.01f*(1<<24)))<<24)
    :new MixedSearch.Rule(p.type,p.kind,base,bound,Math.floorMod(x,p.spacing),Math.floorMod(z,p.spacing),0);
  }
  public boolean matches(long seed){
   if(!rule.matches(seed))return false;
   String t=placement.type;
   if(t.equals("fortress")||t.equals("bastion")){
    Random rng=new Random(seed+rule.base);rng.nextInt(rule.bound);rng.nextInt(rule.bound);
    return (rng.nextInt(5)<2)==t.equals("fortress");
   }
   if(t.equals("pillager_outpost")){
    Random rng=new Random(seed^(long)(x>>4)^(long)((z>>4)<<4));rng.nextInt();
    if(rng.nextInt(5)!=0)return false;
    if(placement.version.isNewerOrEqualTo(ReleaseVersion.v1_16)){
     // Generated village candidate positions exclude outposts within ten chunks.
     for(int i=Math.floorDiv(x-10,32);i<=Math.floorDiv(x+10,32);i++)
      for(int j=Math.floorDiv(z-10,32);j<=Math.floorDiv(z+10,32);j++){
       rng.setSeed(seed+341873128712L*i+132897987541L*j+10387312);
       int vx=i*32+rng.nextInt(24),vz=j*32+rng.nextInt(24);
       if(Math.abs(vx-x)<=10&&Math.abs(vz-z)<=10)return false;
      }
    }
   }
   return true;
  }
  String regionKey(){return placement.salt+":"+rx+":"+rz;}
 }
}
