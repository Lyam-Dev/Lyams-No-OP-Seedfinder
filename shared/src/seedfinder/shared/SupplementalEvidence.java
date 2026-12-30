package seedfinder.shared;

import seedfinder.math.SeedMath;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Positive seed evidence, independently checkable without a biome simulator.
 * End observations must describe all ten original central-island pillars.
 * Slime observations must be confirmed by the player (not moving slimes).
 */
public final class SupplementalEvidence {
    private final Set<Long> slimes=ConcurrentHashMap.newKeySet();
    private volatile Set<Long> pillars=Collections.emptySet();
    public boolean addSlime(int x,int z){return slimes.add(((long)x<<32)|(z&0xffffffffL));}
    public int slimeCount(){return slimes.size();}
    public int pillarCount(){return pillars.size();}
    public boolean setPillars(int[] heights){
        Set<Long> matches=new HashSet<>(SeedMath.fromPillarHeights(heights));
        if(matches.isEmpty())return false;
        pillars=Collections.unmodifiableSet(matches);
        return true;
    }
    public void clearSlimes(){slimes.clear();}
    public void clearPillars(){pillars=Collections.emptySet();}
    public boolean matches(long seed){
        Set<Long> p=pillars;
        if(!p.isEmpty()&&!p.contains(SeedMath.fromStructureSeed(seed)))return false;
        for(long k:slimes)if(!SeedMath.slime(seed,(int)(k>>32),(int)k))return false;
        return true;
    }
    /** Vanilla ring starts west of the origin, with ten equal angular steps. */
    public static int[] center(int i,boolean round){
        if(i<0||i>=10)throw new IllegalArgumentException("pillar index");
        double a=-Math.PI+Math.PI*i/5.0;
        double x=42*Math.cos(a),z=42*Math.sin(a);
        return new int[]{round?(int)Math.round(x):(int)Math.floor(x),round?(int)Math.round(z):(int)Math.floor(z)};
    }
    public static int[] parseHeights(String raw){
        String[] words=raw.trim().split("\\s+");
        if(words.length!=10)throw new IllegalArgumentException("Enter ten cap heights, west first around the End ring.");
        int[] h=new int[10];boolean[] seen=new boolean[10];
        for(int i=0;i<10;i++){
            h[i]=Integer.parseInt(words[i]);
            int n=h[i]-76;
            if(n<0||n>27||n%3!=0||seen[n/3])throw new IllegalArgumentException("Heights must be the ten different vanilla cap heights (76, 79, ... 103).");
            seen[n/3]=true;
        }
        return h;
    }
}
