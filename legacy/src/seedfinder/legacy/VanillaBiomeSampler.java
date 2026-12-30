package seedfinder.legacy;

import java.lang.reflect.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import seedfinder.math.SeedMath;

/**
 * Seed validation delegates world generation to the installed version of
 * Minecraft. No copied layered biome implementation or seedfinding library.
 * Does not create a world, request chunks, read private server state, or
 * distribute Minecraft game code. Intended for matching default world types.
 */
final class VanillaBiomeSampler {
    private static final Map<ReleaseVersion,VanillaBiomeSampler> bindings=new ConcurrentHashMap<>();
    static VanillaBiomeSampler forVersion(ReleaseVersion version){
        return bindings.computeIfAbsent(version,v->{try{return new VanillaBiomeSampler(v);}catch(Exception e){throw new IllegalStateException("Cannot bind vanilla biome sampler for "+v,e);}});
    }
    private final ReleaseVersion version;
    private final Method factory, sample, identifier, reset, reseed;
    private final Object worldType, options, registry, zoomer;
    private final Constructor<?> sourceCtor, accessCtor, position;
    private final Class<?> oldCache,storage;
    private final ThreadLocal<Object> earlyLayer=new ThreadLocal<>();

    private VanillaBiomeSampler(ReleaseVersion v)throws Exception{
        version=v;
        if(v.isOlderThan(ReleaseVersion.v1_13)){
            Class<?> layer=LegacyGame.g("29110342"), type=LegacyGame.g("61837504");
            worldType=LegacyGame.m(type,"m_54045659",String.class).invoke(null,"default");
            // 1.9 retains the string signature on some releases; discover
            // the actual signature rather than assume the minor cutoff.
            Method use=null;
            for(Method method:layer.getMethods())if(method.getName().equals("m_83130629")&&method.getParameterCount()==3){use=method;break;}
            if(use==null)throw new NoSuchMethodException("GenLayer initializer");
            factory=use;
            options=use.getParameterTypes()[2]==String.class?"":null;
            sample=LegacyGame.m(layer,"m_98846102",int.class,int.class,int.class,int.class);
            reseed=LegacyGame.m(layer,"m_42227607",long.class);
            oldCache=LegacyGame.g("99202435");reset=LegacyGame.m(oldCache,"m_03476834");
            identifier=null;registry=null;zoomer=null;sourceCtor=null;accessCtor=null;position=null;storage=null;
        }else if(v.isOlderThan(ReleaseVersion.v1_14)){
            Class<?> type=LegacyGame.g("61837504"), cfg=LegacyGame.g("78791783");
            worldType=LegacyGame.m(type,"m_54045659",String.class).invoke(null,"default");
            options=cfg.getConstructor().newInstance();
            factory=LegacyGame.m(LegacyGame.g("27649426"),"m_60938669",long.class,type,cfg);
            sample=LegacyGame.m(LegacyGame.g("29110342"),"m_98846102",int.class,int.class,int.class,int.class,LegacyGame.g("28105876"));
            Class<?> reg=LegacyGame.g("62513004");
            registry=LegacyGame.f(reg,"f_54813919").get(null);identifier=LegacyGame.m(reg,"m_55287479",Object.class);
            reset=null;reseed=null;oldCache=null;zoomer=null;sourceCtor=null;accessCtor=null;position=null;storage=null;
        }else if(v.isOlderThan(ReleaseVersion.v1_16)){
            Class<?> type=LegacyGame.c("1942"), cfg=LegacyGame.c("2906"), reg=LegacyGame.c("2378");
            worldType=LegacyGame.m(type,"method_8639",String.class).invoke(null,"default");
            options=cfg.getConstructor().newInstance();
            factory=LegacyGame.m(LegacyGame.c("3645"),"method_15843",long.class,type,cfg);
            sample=LegacyGame.m(LegacyGame.c("3642"),"method_16341",int.class,int.class);
            registry=LegacyGame.f(reg,"field_11153").get(null);identifier=LegacyGame.m(reg,"method_10221",Object.class);
            reset=null;reseed=null;oldCache=null;sourceCtor=null;
            if(v.isOlderThan(ReleaseVersion.v1_15)){zoomer=null;accessCtor=null;position=null;storage=null;}
            else {
                storage=LegacyGame.c("4543$class_4544");
                Class<?> access=LegacyGame.c("4543");
                zoomer=LegacyGame.f(LegacyGame.c("4547"),"field_20646").get(null);
                accessCtor=access.getConstructor(storage,long.class,LegacyGame.c("4545"));
                position=LegacyGame.c("2338").getConstructor(int.class,int.class,int.class);
            }
        }else{
            Class<?> reg=LegacyGame.c("2378"), source=LegacyGame.c("2088"), access=LegacyGame.c("4543");
            registry=LegacyGame.f(LegacyGame.c("5458"),"field_25933").get(null);
            identifier=LegacyGame.m(reg,"method_10221",Object.class);
            storage=LegacyGame.c("4543$class_4544");
            sourceCtor=source.getConstructor(long.class,boolean.class,boolean.class,reg);
            zoomer=LegacyGame.f(LegacyGame.c("4547"),"field_20646").get(null);
            accessCtor=access.getConstructor(storage,long.class,LegacyGame.c("4545"));
            position=LegacyGame.c("2338").getConstructor(int.class,int.class,int.class);
            sample=LegacyGame.m(access,"method_22393",LegacyGame.c("2338"));
            factory=null;worldType=null;options=null;reseed=null;reset=null;oldCache=null;
        }
    }

    /** Opens a single candidate sampler. Reuses expensive old layer objects. */
    Candidate open(long seed){
        try{
            if(oldCache!=null){
                Object layer=earlyLayer.get();
                if(layer==null){layer=Array.get(factory.invoke(null,seed,worldType,options),1);earlyLayer.set(layer);}
                else reseed.invoke(layer,seed);
                final Object instance=layer;
                return (x,z)->{
                    // IntCache is process-global in these game versions.
                    synchronized(oldCache){try{reset.invoke(null);int id=((int[])sample.invoke(instance,x,z,1,1))[0];return BiomeNames.fromNumber(id);}
                    catch(Exception e){throw new IllegalStateException("Vanilla biome draw",e);}}
                };
            }
            if(version.isOlderThan(ReleaseVersion.v1_14)){
                Object layer=Array.get(factory.invoke(null,seed,worldType,options),1);
                return (x,z)->name(Array.get(invoke(sample,layer,x,z,1,1,null),0));
            }
            if(version.isOlderThan(ReleaseVersion.v1_15)){
                Object layer=Array.get(factory.invoke(null,seed,worldType,options),1);
                return (x,z)->name(invoke(sample,layer,x,z));
            }
            if(version.isOlderThan(ReleaseVersion.v1_16)){
                Object layer=factory.invoke(null,seed,worldType,options);
                Object provider=Proxy.newProxyInstance(storage.getClassLoader(),new Class<?>[]{storage},(obj,m,args)->{
                    if(args!=null&&args.length==3&&args[0] instanceof Integer)return sample.invoke(layer,args[0],args[2]);
                    throw new UnsupportedOperationException(m.toString());
                });
                Object access=accessCtor.newInstance(provider,SeedMath.toHash(seed),zoomer);
                Method get=LegacyGame.m(access.getClass(),"method_22393",position.getDeclaringClass());
                return (x,z)->name(invoke(get,access,newPosition(x,z)));
            }
            Object source=sourceCtor.newInstance(seed,false,false,registry);
            Object access=accessCtor.newInstance(source,SeedMath.toHash(seed),zoomer);
            return (x,z)->name(invoke(sample,access,newPosition(x,z)));
        }catch(Exception e){throw new IllegalStateException("Vanilla biome generation failed for "+version,e);}
    }
    private Object newPosition(int x,int z){try{return position.newInstance(x,64,z);}catch(Exception e){throw new IllegalStateException(e);}}
    private static Object invoke(Method m,Object target,Object... args){try{return m.invoke(target,args);}catch(Exception e){throw new IllegalStateException("Vanilla biome query",e);}}
    private String name(Object biome){Object id=biome==null?null:invoke(identifier,registry,biome);return id==null?null:BiomeNames.canonical(id.toString());}
    interface Candidate{String at(int x,int z);}
}
