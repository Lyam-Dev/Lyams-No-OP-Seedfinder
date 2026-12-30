package seedfinder.bedrock;

import seedfinder.math.SeedMath;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

/** Positional vanilla bedrock model using Java RNG and xoroshiro128++ mathematics. */
public final class BedrockMath {
    private BedrockMath(){}
    public static final long MULT=0x5deece66dL, MOD=1L<<48, MASK=MOD-1;
    public static final int LOW_BITS=12;
    public static final long PREFIX_COUNT=MOD>>LOW_BITS;
    public static final String FLOOR="minecraft:bedrock_floor", ROOF="minecraft:bedrock_roof";
    // A positive rare-layer observation requires one of 3,355,444 float draws.
    private static final long RARE=3355444L<<24;
    private static final long ROOF_START=13421773L<<24;
    public enum Layer {
        NETHER_FLOOR(4,FLOOR,false), NETHER_ROOF(123,ROOF,true), OVERWORLD(-60,FLOOR,false);
        public final int y;
        public final String rule;
        public final boolean roof;
        Layer(int y,String rule,boolean roof){this.y=y;this.rule=rule;this.roof=roof;}
    }
    public record Sample(int x,int z,Layer layer) {
        public long hash(){return coordinateHash(x,layer.y,z);}
    }
    public static long coordinateHash(int x,int y,int z) {
        long mixed=(x*3129871) ^ (116129781L*z) ^ y;
        return ((42317861L*mixed+11)*mixed)>>16;
    }
    public static long next(long state){return (state*MULT+11)&MASK;}
    public static long prev(long state){return ((state-11)*0xdfe05bcb1365L)&MASK;}
    public static long nextLong(long seed) {
        long first=next(seed^MULT);
        long second=next(first);
        return ((first>>>16)<<32)+(int)(second>>>16);
    }
    public static long layerSeed(long seed,String rule){
        return nextLong(nextLong(seed)^rule.hashCode())&MASK;
    }
    public static List<Long> invertNextLong(long output){
        return SeedMath.invertRandomOutput(output);
    }
    public static Set<Long> invertLayer(long output,String rule){
        Set<Long> result=new HashSet<>();
        for(long keySeed:invertNextLong(output)){
            for(long seed:invertNextLong(keySeed^rule.hashCode())){
                if(layerSeed(seed,rule)==(output&MASK))result.add(seed);
            }
        }
        return result;
    }
    public static long low(Layer layer){return layer.roof?ROOF_START:0;}
    public static long high(Layer layer){return layer.roof?MASK:RARE-1;}
    public static boolean matchesLayer(long seed,Sample sample) {
        long draw=next(seed^sample.hash()^MULT);
        return draw>=low(sample.layer)&&draw<=high(sample.layer);
    }
    public static boolean matchesNether(long seed,List<Sample> samples) {
        long floor=0,roof=0;
        boolean floorComputed=false,roofComputed=false;
        for(Sample s:samples){
            if(s.layer==Layer.OVERWORLD)continue;
            if(s.layer.roof){
                if(!roofComputed){roof=layerSeed(seed,ROOF);roofComputed=true;}
                if(!matchesLayer(roof,s))return false;
            }else{
                if(!floorComputed){floor=layerSeed(seed,FLOOR);floorComputed=true;}
                if(!matchesLayer(floor,s))return false;
            }
        }
        return true;
    }
    private static final long STEP=0x9e3779b97f4a7c15L, KEY=0x6a09e667f3bcc909L;
    private static long avalanche(long n){
        n ^= n>>>30;n*=0xbf58476d1ce4e5b9L;
        n ^= n>>>27;n*=0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private static long output(long a,long b){return Long.rotateLeft(a+b,17)+a;}
    private static long secondOutput(long a,long b){
        long xor=a^b;
        return output(Long.rotateLeft(a,49)^xor^(xor<<21),Long.rotateLeft(xor,28));
    }
    private static long[] ruleKey(String rule){
        try{
            byte[] bytes=MessageDigest.getInstance("MD5").digest(rule.getBytes(StandardCharsets.UTF_8));
            long[] key=new long[2];
            for(int i=0;i<16;i++)key[i>>3]=(key[i>>3]<<8)|(bytes[i]&255L);
            return key;
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static final long[] FLOOR_KEY=ruleKey(FLOOR);
    public static boolean matchesOverworld(long seed,List<Sample> samples){
        long[] hashes=samples.stream().filter(s->s.layer==Layer.OVERWORLD).mapToLong(Sample::hash).toArray();
        return matchesOverworldHashes(seed,hashes);
    }
    public static boolean matchesOverworldHashes(long seed,long[] hashes){
        long a=avalanche(seed^KEY), b=avalanche((seed^KEY)+STEP);
        if((a|b)==0){a=STEP;b=KEY;}
        long c=output(a,b)^FLOOR_KEY[0],d=secondOutput(a,b)^FLOOR_KEY[1];
        if((c|d)==0){c=STEP;d=KEY;}
        a=output(c,d); b=secondOutput(c,d);
        for(long h:hashes){
            long x=a^h,y=b;
            if((x|y)==0){x=STEP;y=KEY;}
            if((output(x,y)>>>40)>=3355444L)return false;
        }
        return true;
    }
    public static boolean slime(long seed,int x,int z){return SeedMath.slime(seed,x,z);}

    /** Compatible with the GPU's prefix contract, with an independent CPU
     * search based on intersecting exact admissible suffix intervals. */
    public static final class Filter {
        public final long[] xors;
        public final long start,width;
        public final Layer layer;
        private static final int SUFFIX=1<<LOW_BITS;
        private final long[] rootXors;
        private final int[] suffixXors;
        private static final class Scratch {
            final long[] candidates=new long[SUFFIX/64];
            final long[] permitted=new long[SUFFIX/64];
        }
        private final ThreadLocal<Scratch> scratch=ThreadLocal.withInitial(Scratch::new);
        public Filter(List<Sample> input,Layer layer) {
            this.layer=layer;
            xors=input.stream().filter(s->s.layer==layer).distinct().limit(32).mapToLong(s->(s.hash()^MULT)&MASK).toArray();
            start=low(layer);width=high(layer)-start;
            rootXors=new long[xors.length];suffixXors=new int[xors.length];
            for(int i=0;i<xors.length;i++){rootXors[i]=xors[i]&~(SUFFIX-1L);suffixXors[i]=(int)(xors[i]&(SUFFIX-1));}
        }
        public boolean possible(long prefix,int bits){
            long max=(1L<<bits)-1;
            long unknown=MASK^max;
            for(long test:xors){
                long base=((prefix^(test&unknown))*MULT+11-start)&MASK;
                if(base>width && MOD-base>max*MULT)return false;
            }
            return true;
        }
        // Set each aligned dyadic block of [lo,hi] after applying the suffix xor.
        // XOR maps an aligned power-of-two interval to another aligned interval.
        private static void addRange(long[] words,int lo,int hi,int xor){
            while(lo<=hi){
                int count=Integer.highestOneBit(hi-lo+1);
                if(lo!=0)count=Math.min(count,Integer.lowestOneBit(lo));
                int from=(lo^xor)&~(count-1);
                if(count>=64){
                    Arrays.fill(words,from>>>6,(from+count)>>>6,-1L);
                }else words[from>>>6]|=((1L<<count)-1)<<(from&63);
                lo+=count;
            }
        }
        public void scanPrefix(long index,LongConsumer found){
            long root=index<<LOW_BITS,max=SUFFIX-1;
            // Cheap root feasibility first; most roots fail without allocating or dividing.
            for(long test:rootXors){
                long base=((root^test)*MULT+11-start)&MASK;
                if(base>width&&MOD-base>max*MULT)return;
            }
            Scratch s=scratch.get();
            Arrays.fill(s.candidates,-1L);
            for(int i=0;i<rootXors.length;i++){
                long base=((root^rootXors[i])*MULT+11-start)&MASK;
                Arrays.fill(s.permitted,0L);
                if(base<=width)addRange(s.permitted,0,(int)Math.min(max,(width-base)/MULT),suffixXors[i]);
                long lo=(MOD-base+MULT-1)/MULT;
                long hi=Math.min(max,(MOD+width-base)/MULT);
                if(lo<=hi)addRange(s.permitted,(int)lo,(int)hi,suffixXors[i]);
                long any=0;
                for(int k=0;k<s.candidates.length;k++)any|=(s.candidates[k]&=s.permitted[k]);
                if(any==0)return;
            }
            for(int w=0;w<s.candidates.length;w++){
                long hits=s.candidates[w];
                while(hits!=0){
                    int bit=Long.numberOfTrailingZeros(hits);
                    found.accept(root|((w<<6)+bit));
                    hits&=hits-1;
                }
            }
        }
        public void scanRange(long from,long to,AtomicBoolean cancelled,LongConsumer found,LongConsumer progress){
            long pending=0;
            for(long index=from;index<to&&!cancelled.get();index++){
                scanPrefix(index,found);
                if(++pending==65536){progress.accept(pending);pending=0;}
            }
            if(pending!=0)progress.accept(pending);
        }
    }
}
