package seedfinder.dungeon;

import java.util.*;
import java.util.function.BooleanSupplier;

/** Converts observations to the mathematical draw schedule specified by
 * the caller. No world-generation version, population or biome assumptions. */
public final class DungeonFloor {
    private DungeonFloor(){}
    public enum Order { X_Y_Z, X_Z_Y }
    /** 0 = plain, 1 = mossy, 2 = unknown (one draw still consumed), 3 = absent floor (no draw). */
    public static DungeonLattice.Result recoverCalls(int x,int y,int z,int heightBound,Order order,int skippedDraws,int[] floor,int rejectionCap,long nodeLimit,int candidateLimit,BooleanSupplier cancelled) {
        if(order==null||skippedDraws<0||floor==null||floor.length==0)throw new IllegalArgumentException("Invalid floor");
        List<DungeonLattice.Draw> draws=new ArrayList<>();
        DungeonLattice.Draw dx=new DungeonLattice.Draw(16,x,x),dy=new DungeonLattice.Draw(heightBound,y,y),dz=new DungeonLattice.Draw(16,z,z);
        draws.add(dx);draws.add(order==Order.X_Y_Z?dy:dz);draws.add(order==Order.X_Y_Z?dz:dy);
        for(int i=0;i<skippedDraws;i++)draws.add(new DungeonLattice.Draw(2,0,1));
        for(int call:floor){
            if(call==3)continue;
            if(call<0||call>2)throw new IllegalArgumentException("Invalid floor call");
            draws.add(new DungeonLattice.Draw(4,call==1?1:0,call==0?0:3));
        }
        return DungeonLattice.recoverBounded(draws,rejectionCap,nodeLimit,candidateLimit,cancelled);
    }
    public static DungeonLattice.Result recoverBounded(int x,int y,int z,int heightBound,Order order,int skippedDraws,boolean[] plain,int rejectionCap,long nodeLimit,int candidateLimit,BooleanSupplier cancelled) {
        if(order==null||skippedDraws<0||plain==null||plain.length==0)throw new IllegalArgumentException("Invalid floor");
        List<DungeonLattice.Draw> draws=new ArrayList<>();
        DungeonLattice.Draw dx=new DungeonLattice.Draw(16,x,x),dy=new DungeonLattice.Draw(heightBound,y,y),dz=new DungeonLattice.Draw(16,z,z);
        draws.add(dx);draws.add(order==Order.X_Y_Z?dy:dz);draws.add(order==Order.X_Y_Z?dz:dy);
        for(int i=0;i<skippedDraws;i++)draws.add(new DungeonLattice.Draw(2,0,1));
        for(boolean p:plain)draws.add(new DungeonLattice.Draw(4,p?0:1,p?0:3));
        return DungeonLattice.recoverBounded(draws,rejectionCap,nodeLimit,candidateLimit,cancelled);
    }
    public static DungeonLattice.Result recover(int x,int y,int z,Order order,int skippedDraws,
           boolean[] plain,long nodeLimit,int candidateLimit,BooleanSupplier cancelled){
        if(x<0||x>15||z<0||z>15||y<0||y>255||order==null||skippedDraws<0||plain==null||plain.length==0||
           (long)skippedDraws+plain.length+3>Integer.MAX_VALUE)
            throw new IllegalArgumentException("Invalid floor observation");
        List<DungeonLattice.Observation> obs=new ArrayList<>();
        obs.add(DungeonLattice.Observation.exact(1,4,x));
        obs.add(DungeonLattice.Observation.exact(2,order==Order.X_Y_Z?8:4,order==Order.X_Y_Z?y:z));
        obs.add(DungeonLattice.Observation.exact(3,order==Order.X_Y_Z?4:8,order==Order.X_Y_Z?z:y));
        for(int i=0;i<plain.length;i++){
            int step=4+skippedDraws+i;
            obs.add(new DungeonLattice.Observation(step,2,plain[i]?0:1,plain[i]?0:3));
        }
        return DungeonLattice.recover(obs,nodeLimit,candidateLimit,cancelled);
    }
}
