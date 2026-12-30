package seedfinder.math;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Inversion of the Java Random population-seed equation, modulo 2^48.
 * Independently derived from the linear congruential recurrence and the
 * vanilla odd-multiplier population equation. No lattice or game libraries.
 *
 * Splitting the initial RNG state into 16 low bits and 32 high bits makes
 * the low 32 bits of each generated long affine in the high part.
 * Oddization changes only its lowest bits. Solve the resulting congruence
 * in the high part, then check the entire original 48-bit equation.
 */
public final class PopulationSeed {
    public enum Oddization { TRUNCATE_THEN_ODD, BITWISE_ODD }
    private static final long A=0x5deece66dL, MASK48=(1L<<48)-1;
    private static final long MASK32=0xffffffffL, DOMAIN32=1L<<32;
    private static final long A2=(A*A)&MASK32, A4=(A2*A2)&MASK32;
    private static final long UPPER_XOR=(A>>>16)&0xffffL;
    private static final long[] SECOND=new long[65536], FOURTH=new long[65536];
    static {
        for(int lo=0;lo<65536;lo++){
            long s=next(next(lo));
            SECOND[lo]=s>>>16;
            FOURTH[lo]=next(next(s))>>>16;
        }
    }
    private PopulationSeed(){}
    private static long next(long s){return (s*A+11)&MASK48;}
    private static long odd(long n,Oddization o){
        return o==Oddization.TRUNCATE_THEN_ODD?(n/2)*2+1:n|1L;
    }
    public static long forward(long seed,int x,int z,Oddization o){
        long s=next((seed^A)&MASK48), hi=s>>>16;
        s=next(s);
        long first=(hi<<32)+(int)(s>>>16);
        s=next(s); hi=s>>>16;
        s=next(s);
        long second=(hi<<32)+(int)(s>>>16);
        return (seed ^ (x*odd(first,o)+z*odd(second,o)))&MASK48;
    }
    /** Inverse for an odd integer modulo 2^32 by Newton doubling. */
    private static long inverse(long n){
        long q=1;
        for(int i=0;i<5;i++)q*=2-n*q;
        return q&MASK32;
    }
    private static long rhs(long target,int low,long high){
        return (target ^ ((low^A)&65535L) ^ (((high^UPPER_XOR)&65535L)<<16))&MASK32;
    }
    public static Set<Long> recover(long population,int x,int z,Oddization o,BooleanSupplier cancelled){
        if(cancelled.getAsBoolean())return Collections.emptySet();
        long target=population&MASK48;
        if(x==0&&z==0)return Collections.singleton(target);
        long coefficient=(x*A2+z*A4)&MASK32;
        int valuation=coefficient==0?32:Long.numberOfTrailingZeros(coefficient);
        long mask=valuation==32?MASK32:(1L<<valuation)-1;
        long inv=valuation<16?inverse(coefficient>>>valuation):0;
        long width=valuation<16?1L<<(32-valuation):65536;
        int checks=valuation<16?(32-valuation+15-valuation)/(16-valuation):valuation>16?(16+valuation-17)/(valuation-16):0;
        Set<Long> hits=new HashSet<>();
        for(int lo=0;lo<65536;lo++){
            if((lo&255)==0&&cancelled.getAsBoolean())return Collections.emptySet();
            long c2=SECOND[lo],c4=FOURTH[lo];
            long base=(x*c2+z*c4)&MASK32;
            long desired=rhs(target,lo,0);
            for(int parity=0;parity<2;parity++){
                boolean odd1=((c2+parity)&1)!=0,odd2=((c4+parity)&1)!=0;
                int variants1=o==Oddization.TRUNCATE_THEN_ODD&&odd1?2:1;
                int variants2=o==Oddization.TRUNCATE_THEN_ODD&&odd2?2:1;
                for(int j=0;j<variants1;j++)for(int k=0;k<variants2;k++){
                    int d1=odd1?2*j:1,d2=odd2?2*k:1;
                    long constant=(base+(long)x*d1+(long)z*d2)&MASK32;
                    long lowMask=mask&65535L;
                    if(((constant^desired)&lowMask)!=0)continue;
                    if(valuation<16){
                        // The right-hand side changes only at bit 16 and up.
                        // Each iteration fixes at least 16-v additional bits.
                        long high=0;
                        for(int n=0;n<checks;n++){
                            long delta=(rhs(target,lo,high)-constant)&MASK32;
                            high=((delta>>>valuation)*inv)&(width-1);
                        }
                        if((high&1)!=parity||((coefficient*high+constant)&MASK32)!=rhs(target,lo,high))continue;
                        if(!enumerate(hits,target,x,z,o,lo,high,width,cancelled))return Collections.emptySet();
                    }else if(valuation>16){
                        // The seed's own high-half bits now determine the
                        // low sixteen unknown bits before the population term.
                        long high=0;
                        for(int n=0;n<checks;n++){
                            long sum=(coefficient*high+constant)&MASK32;
                            high=((sum^target)>>>16^UPPER_XOR)&65535L;
                        }
                        if((high&1)!=parity||((coefficient*high+constant)&MASK32)!=rhs(target,lo,high))continue;
                        if(!enumerate(hits,target,x,z,o,lo,high,65536,cancelled))return Collections.emptySet();
                    }else{
                        // Equal valuations: both contributions depend on the
                        // same bit, so no fixed-point contraction is guaranteed.
                        // Exhaust the 16-bit overlap and forward-check survivors.
                        for(long high=parity;high<65536;high+=2){
                            if((high&1023)==parity&&cancelled.getAsBoolean())return Collections.emptySet();
                            if(((coefficient*high+constant)&MASK32)!=rhs(target,lo,high))continue;
                            if(!enumerate(hits,target,x,z,o,lo,high,65536,cancelled))return Collections.emptySet();
                        }
                    }
                }
            }
        }
        return hits;
    }
    private static boolean enumerate(Set<Long> hits,long target,int x,int z,Oddization o,int low,long high,long step,BooleanSupplier stop){
        int n=0;
        for(long h=high;h<DOMAIN32;h+=step){
            if((n++&1023)==0&&stop.getAsBoolean())return false;
            long seed=(((h<<16)|low)^A)&MASK48;
            if(forward(seed,x,z,o)==target)hits.add(seed);
        }
        return true;
    }
}
