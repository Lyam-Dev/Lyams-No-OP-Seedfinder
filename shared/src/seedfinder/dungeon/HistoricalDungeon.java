package seedfinder.dungeon;

import java.util.*;
import java.util.function.BooleanSupplier;
import seedfinder.math.PopulationSeed;

/** Inverts the coordinate and floor observations of Java-Random dungeon
 * placement. Coordinates are expressed at the spawner, not at a chunk corner. */
public final class HistoricalDungeon {
    private HistoricalDungeon() {}
    public static Set<Long> recover(int minor, int x,int y,int z,int[] floor,
                                    boolean extraSurfaceFeature,BooleanSupplier cancelled) {
        if(minor<8||minor>17||y<0||y>=256)return Collections.emptySet();
        boolean chunkPopulation=minor<13;
        int originX=x-(chunkPopulation?8:0),originZ=z-(chunkPopulation?8:0);
        int tileX=Math.floorDiv(originX,16),tileZ=Math.floorDiv(originZ,16);
        DungeonFloor.Order axes=minor<15?DungeonFloor.Order.X_Y_Z:DungeonFloor.Order.X_Z_Y;
        DungeonLattice.Result inverted=DungeonFloor.recoverCalls(
            Math.floorMod(originX,16),y,Math.floorMod(originZ,16),256,axes,2,
            floor,0,100_000_000L,129,cancelled);
        if(inverted.status!=DungeonLattice.Status.COMPLETE||inverted.states.size()>128)
            return Collections.emptySet();
        int featureOffset=minor<16?20003:30002+(extraSurfaceFeature?1:0);
        int maxHistory=chunkPopulation?200:40;
        int stride=chunkPopulation?1:5;
        PopulationSeed.Oddization odd=chunkPopulation?PopulationSeed.Oddization.TRUNCATE_THEN_ODD:PopulationSeed.Oddization.BITWISE_ODD;
        int px=chunkPopulation?tileX:16*tileX,pz=chunkPopulation?tileZ:16*tileZ;
        Set<Long> results=new HashSet<>(),populations=new HashSet<>();
        // Different observations may lead to the same previous RNG state.
        // Only invert each population once.
        for(long state:inverted.states)for(int offset=0;offset<maxHistory;offset+=stride){
            if(cancelled.getAsBoolean())return Collections.emptySet();
            long initial=DungeonLattice.externalSeed(DungeonLattice.rewind(state,offset));
            populations.add(chunkPopulation?initial:initial-featureOffset);
        }
        for(long population:populations){
            if(cancelled.getAsBoolean())return Collections.emptySet();
            results.addAll(PopulationSeed.recover(population,px,pz,odd,cancelled));
            if(results.size()>20000)return Collections.emptySet();
        }
        return cancelled.getAsBoolean()?Collections.emptySet():results;
    }
}
