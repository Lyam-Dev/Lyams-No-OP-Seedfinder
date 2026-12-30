package seedfinder.modern;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Positive decorator evidence. All feature indices are derived from the
 * installed game's placement schedule, not from a copied version table. */
final class DecoratorSurvey {
    enum Kind {WELL,GATEWAY,DUNGEON,DEEP_DUNGEON,EMERALD}
    record Salt(int step,int index){}
    record Hit(Kind kind,int x,int y,int z){}
    private final Map<Kind,Salt> salts=new EnumMap<>(Kind.class);
    private final Map<Kind,List<Hit>> observations=new EnumMap<>(Kind.class);
    DecoratorSurvey(HolderLookup.Provider lookup,MultiNoiseBiomeSource source){
        Map<String,PlacedFeature> placed=new HashMap<>();
        lookup.lookupOrThrow(Registries.PLACED_FEATURE).listElements().forEach(h->{
            String key=h.unwrapKey().map(Object::toString).orElse("");
            for(String name:List.of("desert_well","end_gateway_return","monster_room","monster_room_deep","ore_emerald"))
                if(key.endsWith("minecraft:"+name+"]"))placed.put(name,h.value());
        });
        var names=Map.of(Kind.WELL,"desert_well",Kind.GATEWAY,"end_gateway_return",
           Kind.DUNGEON,"monster_room",Kind.DEEP_DUNGEON,"monster_room_deep",Kind.EMERALD,"ore_emerald");
        addSchedule(source,names,placed);
        addSchedule(TheEndBiomeSource.create(lookup.lookupOrThrow(Registries.BIOME)),names,placed);
        for(Kind k:Kind.values())observations.put(k,new ArrayList<>());
    }
    private void addSchedule(BiomeSource source,Map<Kind,String> names,Map<String,PlacedFeature> placed){
        var steps=FeatureSorter.buildFeaturesPerStep(List.copyOf(source.possibleBiomes()),h->h.value().getGenerationSettings().features(),true);
        for(int step=0;step<steps.size();step++){
            var features=steps.get(step).features();
            for(Kind k:Kind.values()){
                PlacedFeature feature=placed.get(names.get(k));if(feature==null)continue;
                int idx=features.indexOf(feature);
                if(idx>=0)salts.put(k,new Salt(step,idx));
            }
        }
    }
    private static boolean solidSand(BlockState s){return s.is(Blocks.SANDSTONE)||s.is(Blocks.SANDSTONE_SLAB);}
    private static boolean dungeonFloor(BlockState s){return s.is(Blocks.COBBLESTONE)||s.is(Blocks.MOSSY_COBBLESTONE);}
    private static BlockState at(LevelChunkSection[] sections,int min,int x,int y,int z){
        if(x<0||x>=16||z<0||z>=16||y<min||y>=min+sections.length*16)return Blocks.AIR.defaultBlockState();
        return sections[(y-min)>>4].getBlockState(x,y&15,z);
    }
    private void add(Kind kind,int x,int y,int z){
        if(!salts.containsKey(kind))return;
        List<Hit> list=observations.get(kind);Hit hit=new Hit(kind,x,y,z);
        if(list.size()<12&&!list.contains(hit)&&list.stream().noneMatch(p->(p.x>>4)==(x>>4)&&(p.z>>4)==(z>>4)))list.add(hit);
    }
    void capture(ChunkAccess chunk,int cx,int cz,int min,boolean end){
        var sections=chunk.getSections();
        for(int i=0;i<sections.length;i++){
            var section=sections[i];
            if(!section.maybeHas(s->end?s.is(Blocks.END_GATEWAY):s.is(Blocks.SPAWNER)||s.is(Blocks.EMERALD_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE)||s.is(Blocks.SANDSTONE_SLAB)))continue;
            for(int y=0;y<16;y++)for(int z=2;z<14;z++)for(int x=2;x<14;x++){
                var s=section.getBlockState(x,y,z);int by=min+i*16+y,bx=cx*16+x,bz=cz*16+z;
                if(end){
                    if(s.is(Blocks.END_GATEWAY)&&Math.max(Math.abs(bx),Math.abs(bz))>1024&&at(sections,min,x,by+2,z).is(Blocks.BEDROCK)&&at(sections,min,x,by-2,z).is(Blocks.BEDROCK))add(Kind.GATEWAY,bx,by,bz);
                }else if(s.is(Blocks.SPAWNER)){
                    int floor=0;for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)if(dungeonFloor(at(sections,min,x+dx,by-1,z+dz)))floor++;
                    if(floor>=23&&at(sections,min,x,by+3,z).isAir()==false)add(by<0?Kind.DEEP_DUNGEON:Kind.DUNGEON,bx,by,bz);
                }else if(s.is(Blocks.EMERALD_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE)){
                    add(Kind.EMERALD,bx,by,bz);
                }else if(s.is(Blocks.WATER)&&by>=50){
                    // Natural desert wells have a roof and four distinct supporting columns.
                    boolean looks=true;
                    for(int dx:new int[]{-1,1})for(int dz:new int[]{-1,1})for(int h=1;h<=3;h++)
                        if(!solidSand(at(sections,min,x+dx,by+h,z+dz)))looks=false;
                    if(looks&&solidSand(at(sections,min,x,by+4,z))&&solidSand(at(sections,min,x+2,by,z))&&solidSand(at(sections,min,x-2,by,z))&&solidSand(at(sections,min,x,by,z+2))&&solidSand(at(sections,min,x,by,z-2)))add(Kind.WELL,bx,by,bz);
                }
            }
        }
    }
    Map<Kind,Salt> schedule(){return Map.copyOf(salts);}
    List<Hit> snapshot(){return observations.values().stream().flatMap(List::stream).toList();}
    boolean matches(long seed,Hit hit){
        Salt salt=salts.get(hit.kind);if(salt==null)return false;
        WorldgenRandom r=new WorldgenRandom(new XoroshiroRandomSource(0));
        long population=r.setDecorationSeed(seed,hit.x&~15,hit.z&~15);
        r.setFeatureSeed(population,salt.index,salt.step);
        if(hit.kind==Kind.WELL||hit.kind==Kind.GATEWAY){
            int chance=hit.kind==Kind.WELL?1000:700;
            return r.nextFloat()<1.0f/chance&&r.nextInt(16)==(hit.x&15)&&r.nextInt(16)==(hit.z&15);
        }
        // Successful features consume a terrain-dependent number of random draws.
        // Search a bounded window, retaining only exact coordinate/height draws.
        // Ore can be displaced by its vein shape, so this is a ranking signal.
        if(hit.kind==Kind.EMERALD){
            int a=r.next(31),b=r.next(31),c=r.next(31);
            for(int n=0;n<4096;n++){
                int d=r.next(31),x=a>>>27,z=b>>>27,height=c%249+d%249-16;
                if(Math.abs(x-(hit.x&15))<=1&&Math.abs(z-(hit.z&15))<=1&&Math.abs(height-hit.y)<=1)return true;
                a=b;b=c;c=d;
            }
            return false;
        }
        int bound=hit.kind==Kind.DEEP_DUNGEON?58:320,base=hit.kind==Kind.DEEP_DUNGEON?-58:0;
        // Read raw 31-bit values in a rolling window rather than assume
        // every earlier placement succeeded or consumed an identical number.
        int a=r.next(31),b=r.next(31);
        for(int n=0;n<8192;n++){
            int c=r.next(31);
            if((a>>>27)==(hit.x&15)&&(b>>>27)==(hit.z&15)&&c<((1L<<31)/bound)*bound&&c%bound+base==hit.y)return true;
            a=b;b=c;
        }
        return false;
    }
}
