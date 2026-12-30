package seedfinder.math;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.DigestException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Seed validation and inversion built from Java Random and SHA-256 primitives. */
public final class SeedMath {
    private static final long MASK48 = 0xffffffffffffL;
    private static final long MASK32 = 0xffffffffL;
    private static final long A = 0x5deece66dL, INVERSE = 0xdfe05bcb1365L;
    private SeedMath() {}

    private static final class Hasher {
        final MessageDigest digest;
        final byte[] input = new byte[8], output = new byte[32];
        Hasher() {
            try { digest = MessageDigest.getInstance("SHA-256"); }
            catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        }
        long hash(long seed) {
            for (int i=0;i<8;i++) input[i]=(byte)(seed >>> (8*i));
            digest.update(input);
            try { digest.digest(output,0,output.length); }
            catch (DigestException e) { throw new IllegalStateException(e); }
            long result=0;
            for (int i=0;i<8;i++) result |= (output[i]&255L) << (8*i);
            return result;
        }
    }
    private static final ThreadLocal<Hasher> HASHER = ThreadLocal.withInitial(Hasher::new);

    public static long toHash(long seed) { return HASHER.get().hash(seed); }
    public static List<Long> fromHash(long lower, long expected) {
        List<Long> matches=new ArrayList<>();
        Hasher hasher=HASHER.get();
        long low=lower&MASK48;
        for (long upper=0;upper<65536;upper++) {
            long candidate=(upper<<48)|low;
            if(hasher.hash(candidate)==expected) matches.add(candidate);
        }
        return matches;
    }

    private static long next(long state) { return (state*A+11)&MASK48; }
    private static long prev(long state) { return ((state-11)*INVERSE)&MASK48; }

    public static long fromStructureSeed(long seed) {
        // The pillar shuffle seed is the low sixteen bits of Random.nextLong().
        long second=next(next((seed^A)&MASK48));
        return (second>>>16)&65535L;
    }

    public static int[] getPillarHeights(long pillar) {
        int[] heights=new int[10];
        shuffleHeights(pillar,heights);
        return heights;
    }
    private static void shuffleHeights(long pillar,int[] heights) {
        for (int i=0;i<10;i++) heights[i]=76+3*i;
        Random rng=new Random(pillar);
        for (int n=10;n>1;n--) {
            int j=rng.nextInt(n), tmp=heights[n-1];
            heights[n-1]=heights[j];heights[j]=tmp;
        }
    }
    public static List<Long> fromPillarHeights(int[] heights) {
        List<Long> matches=new ArrayList<>();
        if(heights==null||heights.length!=10)return matches;
        int[] trial=new int[10];
        for(int p=0;p<65536;p++){
            shuffleHeights(p,trial);
            if(Arrays.equals(trial,heights))matches.add((long)p);
        }
        return matches;
    }

    // Sorted residues of the unknown sixteen low bits of the first LCG state.
    // A range query on this table solves the second draw's low-word condition.
    private static final class Residues {
        static final long[] VALUES = build();
        static final int[] OFFSETS = offsets();
        static int[] offsets() {
            int[] indices=new int[65537];int j=0;
            for(int i=0;i<indices.length;i++){
                while(j<VALUES.length && (VALUES[j]>>>32)<i)j++;
                indices[i]=j;
            }
            return indices;
        }
        static long[] build() {
            long[] table=new long[65536];
            for(int i=0;i<table.length;i++) table[i]=((A*i&MASK32)<<16)|i;
            Arrays.sort(table);
            return table;
        }
    }
    private static void collect(long min,long max,long shift,long b,long lower,List<Long> results,boolean initialSeeds) {
        long[] table=Residues.VALUES;
        int from=Residues.OFFSETS[(int)(min>>>16)],end=Residues.OFFSETS[(int)((max+65535L)>>>16)];
        for(int i=from;i<end;i++){
            long residue=table[i]>>>16;
            if(residue<min||residue>=max)continue;
            long second=(b<<16)|((shift+residue)&65535L);
            long first=prev(second);
            long candidate=((long)(int)(first>>>16)<<32)+(int)b;
            if((candidate&MASK48)==(lower&MASK48))results.add(initialSeeds?(prev(first)^A):candidate);
        }
    }
    private static List<Long> liftRandom(long lower,boolean initialSeeds) {
        long b=lower&MASK32;
        long a=(((lower>>>32)&65535L)+(b>=0x80000000L?1:0))&65535L;
        long shift=(A*(a<<16)+11)&MASK32;
        long min=(((b&65535L)<<16)-shift)&MASK32;
        long max=min+65536L;
        List<Long> out=new ArrayList<>(2);
        collect(min,Math.min(max,1L<<32),shift,b,lower,out,initialSeeds);
        if(max>(1L<<32))collect(0,max-(1L<<32),shift,b,lower,out,initialSeeds);
        return out;
    }

    public static List<Long> toRandomWorldSeeds(long lower) {
        return liftRandom(lower,false);
    }

    /** All 48-bit external seeds producing the specified low 48 bits of nextLong. */
    public static List<Long> invertRandomOutput(long lower) {
        return liftRandom(lower,true);
    }

    public static boolean slime(long worldSeed,int x,int z) {
        long mixed=(worldSeed+(long)(x*x*4987142)+(long)(x*5947611)
            +(long)(z*z)*4392871L+(long)(z*389711))^987234911L;
        return new Random(mixed).nextInt(10)==0;
    }
}
