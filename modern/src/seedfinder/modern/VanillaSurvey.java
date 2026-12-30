package seedfinder.modern;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
import seedfinder.portable.GenerationEvidence;

/** Samples only biome records actually delivered to the client. Candidate
 * evaluation calls the installed Minecraft's own vanilla generator. */
public final class VanillaSurvey implements GenerationEvidence {
    public record Reading(int x,int y,int z,String biome) {}
    private final List<Reading> samples=new ArrayList<>();
    private final Set<Long> tiles=new HashSet<>();
    private DecoratorSurvey decorators;
    private static final class Binding {
        final boolean blockBiomes;
        final Method read,create,resolve,query,sampler;
        final Constructor<?> manager;
        final HolderLookup.Provider registries;
        final MultiNoiseBiomeSource source;
        final NoiseGeneratorSettings settings;
        Binding() throws Exception {
            Method r; boolean block;
            try {r=ChunkAccess.class.getMethod("getNoiseBiome",int.class,int.class,int.class);block=false;}
            catch(NoSuchMethodException e){r=ChunkAccess.class.getMethod("getBiome",int.class,int.class,int.class);block=true;}
            read=r;blockBiomes=block;
            registries=worldLookup();
            source=MultiNoiseBiomeSource.createFromPreset(registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
            settings=registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
            create=Arrays.stream(RandomState.class.getMethods())
                .filter(m->Modifier.isStatic(m.getModifiers())&&m.getReturnType()==RandomState.class&&m.getParameterCount()==3)
                .filter(m->m.getParameterTypes()[0]==NoiseGeneratorSettings.class||m.getParameterTypes()[2]==NoiseGeneratorSettings.class)
                .findFirst().orElseThrow();
            Method resolver=null;
            try{resolver=BiomeSource.class.getMethod("createUncachedResolver",RandomState.class);}catch(NoSuchMethodException ignored){}
            resolve=resolver;
            if(resolve!=null){
                sampler=null;
                manager=block?BiomeManager.class.getConstructor(resolve.getReturnType(),long.class):null;
                query=(block?BiomeManager.class:resolve.getReturnType()).getMethod(block?"getBiome":"getNoiseBiome",int.class,int.class,int.class);
            }else{
                sampler=RandomState.class.getMethod("sampler");
                manager=null;
                query=BiomeSource.class.getMethod("getNoiseBiome",int.class,int.class,int.class,sampler.getReturnType());
            }
        }
        Object open(long seed) throws Exception {
            Object noise=registries.lookupOrThrow(Registries.NOISE);
            RandomState state=(RandomState)(create.getParameterTypes()[0]==NoiseGeneratorSettings.class
                ?create.invoke(null,settings,noise,seed):create.invoke(null,noise,seed,settings));
            if(resolve==null)return sampler.invoke(state);
            Object resolver=resolve.invoke(source,state);
            return blockBiomes?manager.newInstance(resolver,BiomeManager.obfuscateSeed(seed)):resolver;
        }
        String at(Object resolver,int x,int y,int z) throws Exception {
            return name(resolve==null?query.invoke(source,x,y,z,resolver):query.invoke(resolver,x,y,z));
        }
        static String name(Object h){return ((Holder<?>)h).unwrapKey().map(Object::toString).orElse("");}
    }
    static HolderLookup.Provider worldLookup() throws Exception {
        for(String method:List.of("createWorldLookup","createLookup")){
            try{return (HolderLookup.Provider)VanillaRegistries.class.getMethod(method).invoke(null);}
            catch(NoSuchMethodException ignored){}
        }
        throw new NoSuchMethodException("Vanilla world registry factory");
    }
    private static volatile Binding active;
    private static Binding binding() throws Exception {
        Binding b=active;if(b!=null)return b;
        synchronized(VanillaSurvey.class){if(active==null)active=new Binding();return active;}
    }
    public static String predict(long seed,int x,int y,int z) throws Exception {
        Binding b=binding();return b.at(b.open(seed),x,y,z);
    }
    public static boolean blockCoordinates() throws Exception {return binding().blockBiomes;}
    @Override public synchronized void capture(Object chunk,int cx,int cz,int min,String dimension) throws Exception {
        boolean overworld=dimension.equals("minecraft:overworld"),end=dimension.equals("minecraft:the_end");
        if(!overworld&&!end)return;
        Binding b=binding();
        if(decorators==null)decorators=new DecoratorSurvey(b.registries,b.source);
        if(decorators.snapshot().size()<60)decorators.capture((ChunkAccess)chunk,cx,cz,min,end);
        if(!overworld||samples.size()>=48)return;
        // A sample per 64x64 region limits spatial correlation, with a mixture
        // of cave and surface levels. These are raw stored biome coordinates.
        long tile=((long)(cx>>2)<<32)^((cz>>2)&0xffffffffL);
        if(tiles.contains(tile))return;
        int x=(cx<<4)+8,z=(cz<<4)+8;
        int y=switch(Math.floorMod(cx*17+cz*31,4)){case 0->-16;case 1->32;case 2->80;default->120;};
        if(!b.blockBiomes){x>>=2;y>>=2;z>>=2;}
        String id=Binding.name(b.read.invoke(chunk,x,y,z));
        if(!id.isEmpty()){samples.add(new Reading(x,y,z,id));tiles.add(tile);}
    }
    public synchronized void record(Reading r) {
        if(samples.size()<48&&!r.biome.isEmpty()&&!samples.contains(r))samples.add(r);
    }
    @Override public synchronized Snapshot snapshot() {
        // Try unusual biomes first, as they tend to reject more wrong candidates.
        Map<String,Integer> counts=new HashMap<>();
        for(Reading r:samples)counts.merge(r.biome,1,Integer::sum);
        List<Reading> ordered=new ArrayList<>(samples);
        ordered.sort(Comparator.comparingInt(r->counts.get(r.biome)));
        List<Reading> fixed=List.copyOf(ordered);
        DecoratorSurvey validator=decorators;
        List<DecoratorSurvey.Hit> features=validator==null?List.of():validator.snapshot();
        return new Snapshot(){
            public int count(){return fixed.size();}
            public int featureCount(){return features.size();}
            public int featureScore(long seed){
                int points=0;
                for(var hit:features)if(validator.matches(seed,hit))points+=switch(hit.kind()){
                    case WELL,GATEWAY->16;case DUNGEON,DEEP_DUNGEON->3;case EMERALD->1;
                };
                return points;
            }
            public boolean ready(){return fixed.size()>=12&&counts.size()>=3;}
            public boolean matches(long seed)throws Exception {
                Binding b=binding();Object resolver=b.open(seed);
                for(Reading r:fixed)if(!r.biome.equals(b.at(resolver,r.x,r.y,r.z)))return false;
                return true;
            }
        };
    }
}
