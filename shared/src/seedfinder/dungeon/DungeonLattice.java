package seedfinder.dungeon;

import java.math.BigInteger;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.LongPredicate;

/**
 * Independent Java Random state recovery from observations of high bits.
 * No game, seedfinding, or native dependencies. State means the internal
 * 48-bit state immediately BEFORE the first draw (not the external seed).
 *
 * Each observation constrains s[t] = a^t*s[0] + c[t] mod 2^48.
 * A scaled integer lattice describes the selected state coordinates; the
 * observation box is enclosed in a sphere. Integer basis reduction followed
 * by sphere enumeration yields candidates, all verified by exact modular
 * arithmetic against every observation. Non-exact observations (e.g. mossy
 * floor blocks) are used as filters, not mistaken for exact RNG values.
 */
public strictfp final class DungeonLattice {
    public static final long MASK=(1L<<48)-1, MOD=1L<<48;
    public static final long MULT=25214903917L, ADD=11, INVERSE=246154705703781L;
    private static final BigInteger BIG_MOD=BigInteger.valueOf(MOD);
    private DungeonLattice() {}

    public static final class Observation {
        public final int step,bits,min,max;
        public Observation(int step,int bits,int min,int max) {
            if(step<=0||bits<1||bits>30||min<0||max<min||max>=(1<<bits))
                throw new IllegalArgumentException("Invalid observation");
            this.step=step;this.bits=bits;this.min=min;this.max=max;
        }
        public static Observation exact(int step,int bits,int value) {
            return new Observation(step,bits,value,value);
        }
    }
    public enum Status { COMPLETE, CANCELLED, NODE_LIMIT, CANDIDATE_LIMIT, INSUFFICIENT_EVIDENCE, NUMERICAL_FAILURE }
    public static final class Result {
        public final Status status;
        public final Set<Long> states;
        public final long nodes;
        public final int dimension, exactBits;
        Result(Status status, Set<Long> states,long nodes,int dimension,int bits) {
            this.status=status;this.states=Collections.unmodifiableSet(new LinkedHashSet<>(states));
            this.nodes=nodes;this.dimension=dimension;this.exactBits=bits;
        }
    }
    public static long externalSeed(long state){return (state^MULT)&MASK;}
    public static long internalState(long seed){return (seed^MULT)&MASK;}
    // Exponentiate the affine map modulo 2^48. Overflow is intentional.
    private static long[] jump(int steps, boolean backwards) {
        long a=backwards?INVERSE:MULT,c=backwards?(-ADD*INVERSE)&MASK:ADD;
        long A=1,C=0;
        for(int n=steps;n!=0;n>>>=1) {
            if((n&1)!=0){C=(a*C+c)&MASK;A=(a*A)&MASK;}
            c=(a*c+c)&MASK;a=(a*a)&MASK;
        }
        return new long[]{A,C};
    }
    public static long advance(long s,int steps) {
        if(steps<0)throw new IllegalArgumentException("Negative step");
        long[] j=jump(steps,false);return (s*j[0]+j[1])&MASK;
    }

    public static long rewind(long state,int steps) {
        if(steps<0)throw new IllegalArgumentException("Negative step");
        long[] j=jump(steps,true);return (state*j[0]+j[1])&MASK;
    }
    /** Conservative integer information in a contiguous high-bit interval. */
    private static int information(Observation o){
        long bucketCount=(long)o.max-o.min+1;
        long ratio=(1L<<o.bits)/bucketCount;
        return 63-Long.numberOfLeadingZeros(ratio);
    }

    public static Result recover(Collection<Observation> observations,long maxNodes,int maxCandidates,BooleanSupplier cancelled) {
        return recoverFiltered(observations,maxNodes,maxCandidates,cancelled,seed->true);
    }
    private static Result recoverFiltered(Collection<Observation> observations,long maxNodes,int maxCandidates,BooleanSupplier cancelled,LongPredicate filter) {
        if(maxNodes<=0||maxCandidates<=0||cancelled==null)throw new IllegalArgumentException("Invalid search limits");
        ArrayList<Observation> all=new ArrayList<>(observations);
        all.sort(Comparator.comparingInt(o->o.step));
        for(int i=1;i<all.size();i++)if(all.get(i-1).step==all.get(i).step)throw new IllegalArgumentException("Duplicate draw index");
        ArrayList<Observation> informative=new ArrayList<>();
        for(Observation o:all)if(information(o)>0)informative.add(o);
        // Use interval width, not raw next(bits) width, to scale each axis.
        // Exact observations are the single-bucket special case.
        informative.sort(Comparator.<Observation>comparingInt(DungeonLattice::information).reversed().thenComparingInt(o->o.step));
        ArrayList<Observation> chosen=new ArrayList<>();int bits=0;
        for(Observation o:informative){
            chosen.add(o);bits+=information(o);
            if(bits>=56||chosen.size()==24)break;
        }
        if(cancelled.getAsBoolean())return new Result(Status.CANCELLED,Collections.emptySet(),0,chosen.size(),bits);
        if(bits<36||chosen.size()<2)return new Result(Status.INSUFFICIENT_EVIDENCE,Collections.emptySet(),0,chosen.size(),bits);
        chosen.sort(Comparator.comparingInt(o->o.step));
        final int n=chosen.size(), anchor=chosen.get(0).step;
        BigInteger[][] rows=new BigInteger[n][n];
        for(BigInteger[] row:rows)Arrays.fill(row,BigInteger.ZERO);
        BigInteger[] target2=new BigInteger[n];
        for(int i=0;i<n;i++){
            Observation o=chosen.get(i);long[] affine=jump(o.step-anchor,false);
            long scale=1L<<information(o);
            // Use s[anchor] as the free integer variable. Every coordinate
            // may independently add a multiple of M to represent its residue.
            rows[0][i]=BigInteger.valueOf(affine[0]).multiply(BigInteger.valueOf(scale));
            if(i>0)rows[i][i]=BIG_MOD.multiply(BigInteger.valueOf(scale));
            long low=(long)o.min<<(48-o.bits);
            long width=((long)o.max-o.min+1)<<(48-o.bits);
            target2[i]=BigInteger.valueOf(2*(low-affine[1])+width-1).multiply(BigInteger.valueOf(scale));
        }
        try {
            Gram gram=reduce(rows,cancelled);
            if(gram==null)return new Result(Status.CANCELLED,Collections.emptySet(),0,n,bits);
            ExactProjection projection=new ExactProjection(rows,target2);
            if(cancelled.getAsBoolean())return new Result(Status.CANCELLED,Collections.emptySet(),0,n,bits);
            Search search=new Search(rows,projection,information(chosen.get(0)),anchor,all,maxNodes,maxCandidates,cancelled,filter);
            search.walk(n-1,0);
            return new Result(search.status,search.found,search.nodes,n,bits);
        }catch(ArithmeticException e){
            return new Result(Status.NUMERICAL_FAILURE,Collections.emptySet(),0,n,bits);
        }
    }


    /**
     * Long schedules need not recursively traverse thousands of draws. The
     * designated non-power-of-two call, if any, consumes exactly two LCG
     * steps; every other call consumes one. Verify the whole schedule at
     * every candidate, including the bounded calls not used as lattice axes.
     */
    public static Result recoverSchedule(List<Draw> draws,int rejectedIndex,long maxNodes,int maxCandidates,BooleanSupplier cancelled){
        if(rejectedIndex<-1||rejectedIndex>=draws.size())throw new IllegalArgumentException("Invalid rejection location");
        List<Observation> obs=new ArrayList<>();
        int step=0;
        for(int i=0;i<draws.size();i++){
            Draw d=draws.get(i);
            boolean power=(d.bound&(d.bound-1))==0;
            if(i==rejectedIndex&&power)throw new IllegalArgumentException("Power-of-two call cannot reject");
            step+=i==rejectedIndex?2:1;
            if(power&&d.bound>1&&d.bound<=(1<<30)&&d.min<=d.max)
                obs.add(new Observation(step,Integer.numberOfTrailingZeros(d.bound),d.min,d.max));
        }
        return recoverFiltered(obs,maxNodes,maxCandidates,cancelled,initial->{
            long state=initial;
            for(int i=0;i<draws.size();i++){
                Draw d=draws.get(i);
                BoundedDraw.Result r=BoundedDraw.next(state,d.bound);
                if(r.value<d.min||r.value>d.max||r.draws!=(i==rejectedIndex?2:1))return false;
                state=r.state;
            }
            return true;
        });
    }

    /** Sequential bounded draws. Unobserved draws use the full value range. */
    public static final class Draw {
        public final int bound,min,max;
        public Draw(int bound,int min,int max) {
            if(bound<=0||min<0||max<min||max>=bound)throw new IllegalArgumentException("Invalid bounded draw");
            this.bound=bound;this.min=min;this.max=max;
        }
    }
    /** Enumerate fixed schedules for rejection counts, then verify the actual
     * sequential Java draws. Completeness is conditional on the rejection cap. */
    public static Result recoverBounded(List<Draw> draws,int rejectionCap,long maxNodes,int maxCandidates,BooleanSupplier cancelled) {
        if(rejectionCap<0||maxNodes<=0||maxCandidates<=0)throw new IllegalArgumentException("Invalid limits");
        return boundedBranch(draws,rejectionCap,0,0,new ArrayList<Observation>(),maxNodes,maxCandidates,cancelled);
    }
    private static Result boundedBranch(List<Draw> draws,int cap,int index,int step,List<Observation> obs,long budget,int limit,BooleanSupplier cancelled) {
        if(cancelled.getAsBoolean())return new Result(Status.CANCELLED,Collections.emptySet(),0,0,0);
        if(index==draws.size()) {
            return recoverFiltered(obs,budget,limit,cancelled,initial->{
                long state=initial;
                for(Draw d:draws) {
                    BoundedDraw.Result v=BoundedDraw.next(state,d.bound);state=v.state;
                    if(v.value<d.min||v.value>d.max||v.draws-1>cap)return false;
                }
                return true;
            });
        }
        Draw d=draws.get(index);boolean power=(d.bound&(d.bound-1))==0;
        Set<Long> found=new LinkedHashSet<>();long nodes=0;int dim=0,bits=0;
        for(int skipped=0;skipped<=(power?0:cap);skipped++) {
            int next=step+skipped+1;
            boolean add=power&&d.bound>1&&d.bound<=(1<<30);
            if(add)obs.add(new Observation(next,Integer.numberOfTrailingZeros(d.bound),d.min,d.max));
            Result r=boundedBranch(draws,cap,index+1,next,obs,budget-nodes,limit,cancelled);
            if(add)obs.remove(obs.size()-1);
            nodes+=r.nodes;dim=r.dimension;bits=r.exactBits;
            for(long state:r.states){found.add(state);if(found.size()>=limit)break;}
            if(found.size()>=limit)return new Result(Status.CANDIDATE_LIMIT,found,nodes,dim,bits);
            if(r.status!=Status.COMPLETE)return new Result(r.status,found,nodes,dim,bits);
            if(nodes>=budget)return new Result(Status.NODE_LIMIT,found,nodes,dim,bits);
        }
        return new Result(Status.COMPLETE,found,nodes,dim,bits);
    }

    private static final class Gram {
        final double[][] orth,mu;
        final double[] norm;
        Gram(BigInteger[][] basis) {
            int n=basis.length;orth=new double[n][n];mu=new double[n][n];norm=new double[n];
            for(int i=0;i<n;i++){
                for(int j=0;j<n;j++)orth[i][j]=basis[i][j].doubleValue()/MOD;
                for(int j=0;j<i;j++){
                    double m=dot(orth[i],orth[j])/norm[j];mu[i][j]=m;
                    for(int k=0;k<n;k++)orth[i][k]-=m*orth[j][k];
                }
                norm[i]=dot(orth[i],orth[i]);
                if(!(norm[i]>0)||!Double.isFinite(norm[i]))throw new ArithmeticException("Degenerate floating basis");
            }
        }
        static double dot(double[] a,double[] b){double sum=0;for(int i=0;i<a.length;i++)sum+=a[i]*b[i];return sum;}
    }
    /**
     * Size-reduce integer rows, swapping adjacent rows whenever the
     * projected lengths violate delta=0.99. Row operations are exact;
     * Gram-Schmidt projections guide the choice of operations only.
     */
    private static Gram reduce(BigInteger[][] rows,BooleanSupplier cancelled) {
        // Shorten the modular slope row before constructing Gram-Schmidt;
        // this does not change the lattice.
        for(int j=1;j<rows.length;j++){
            BigInteger d=rows[j][j],q=rows[0][j].add(d.shiftRight(1)).divide(d);
            rows[0][j]=rows[0][j].subtract(q.multiply(d));
        }
        // Start with diagonal rows, putting the thin slope direction last;
        // this avoids losing the tiny first-coordinate projection to rounding.
        BigInteger[] first=rows[0];
        System.arraycopy(rows,1,rows,0,rows.length-1);rows[rows.length-1]=first;
        Gram g=new Gram(rows);
        int k=1,iterations=0;
        while(k<rows.length){
            if((iterations++&127)==0&&cancelled.getAsBoolean())return null;
            if(iterations>150000)throw new ArithmeticException("Reduction limit");
            for(int j=k-1;j>=0;j--){
                double m=g.mu[k][j];
                if(Math.abs(m)<=0.50000001)continue;
                if(!Double.isFinite(m)||Math.abs(m)>9e15)throw new ArithmeticException("Unsafe row coefficient");
                long q=Math.round(m);
                if(q==0)continue;
                BigInteger factor=BigInteger.valueOf(q);
                for(int c=0;c<rows.length;c++)rows[k][c]=rows[k][c].subtract(factor.multiply(rows[j][c]));
                g=new Gram(rows);
            }
            double m=g.mu[k][k-1];
            if(g.norm[k]>=(0.99-m*m)*g.norm[k-1])k++;
            else{
                BigInteger[] t=rows[k];rows[k]=rows[k-1];rows[k-1]=t;
                g=new Gram(rows);k=Math.max(1,k-1);
            }
        }
        return g;
    }

    // All reductions above are exact row operations. Compute the FINAL
    // Gram factorization rationally, so sphere pruning is not dependent on
    // the numerical accuracy of the LLL heuristic.
    private static final class Fraction {
        final BigInteger n,d;
        Fraction(BigInteger n,BigInteger d){
            if(d.signum()==0)throw new ArithmeticException("Zero denominator");
            if(n.signum()==0){this.n=BigInteger.ZERO;this.d=BigInteger.ONE;return;}
            if(d.signum()<0){n=n.negate();d=d.negate();}
            BigInteger gcd=n.gcd(d);this.n=n.divide(gcd);this.d=d.divide(gcd);
        }
        Fraction(BigInteger n){this(n,BigInteger.ONE);}
        Fraction sub(Fraction b){return new Fraction(n.multiply(b.d).subtract(b.n.multiply(d)),d.multiply(b.d));}
        Fraction mul(Fraction b){return new Fraction(n.multiply(b.n),d.multiply(b.d));}
        Fraction div(Fraction b){return new Fraction(n.multiply(b.d),d.multiply(b.n));}
        int compareTo(double x){
            return new BigDecimal(n).compareTo(new BigDecimal(x).multiply(new BigDecimal(d)));
        }
        double[] interval(){
            if(n.signum()==0)return new double[]{0,0};
            double v=new BigDecimal(n).divide(new BigDecimal(d),MathContext.DECIMAL128).doubleValue();
            if(!Double.isFinite(v))throw new ArithmeticException("Projection overflow");
            double lo=v,hi=v;
            while(compareTo(lo)<0)lo=Math.nextDown(lo);
            while(compareTo(hi)>0)hi=Math.nextUp(hi);
            return new double[]{lo,hi};
        }
    }
    private static BigInteger integerDot(BigInteger[] a,BigInteger[] b){
        BigInteger sum=BigInteger.ZERO;
        for(int i=0;i<a.length;i++)sum=sum.add(a[i].multiply(b[i]));
        return sum;
    }
    private static final class ExactProjection {
        final double[][] muLo,muHi;
        final double[] normLo,centerLo,centerHi;
        ExactProjection(BigInteger[][] b,BigInteger[] target2){
            int n=b.length;muLo=new double[n][n];muHi=new double[n][n];
            normLo=new double[n];centerLo=new double[n];centerHi=new double[n];
            Fraction[][] mu=new Fraction[n][n];Fraction[] diagonal=new Fraction[n],dotTarget=new Fraction[n];
            Fraction normScale=new Fraction(BIG_MOD.multiply(BIG_MOD)),two=new Fraction(BigInteger.valueOf(2));
            // LDL^T decomposition of the exact Gram matrix, no square roots.
            for(int i=0;i<n;i++){
                for(int j=0;j<i;j++){
                    Fraction f=new Fraction(integerDot(b[i],b[j]));
                    for(int k=0;k<j;k++)f=f.sub(mu[i][k].mul(mu[j][k]).mul(diagonal[k]));
                    mu[i][j]=f.div(diagonal[j]);double[] v=mu[i][j].interval();muLo[i][j]=v[0];muHi[i][j]=v[1];
                }
                Fraction d=new Fraction(integerDot(b[i],b[i]));
                Fraction t=new Fraction(integerDot(b[i],target2));
                for(int j=0;j<i;j++){
                    d=d.sub(mu[i][j].mul(mu[i][j]).mul(diagonal[j]));
                    t=t.sub(mu[i][j].mul(dotTarget[j]));
                }
                if(d.n.signum()<=0)throw new ArithmeticException("Singular Gram matrix");
                diagonal[i]=d;dotTarget[i]=t;
                normLo[i]=d.div(normScale).interval()[0];
                if(!(normLo[i]>0))throw new ArithmeticException("Projection underflow");
                double[] center=t.div(d.mul(two)).interval();centerLo[i]=center[0];centerHi[i]=center[1];
            }
        }
    }

    private static final class Search {
        final ExactProjection g;
        final long[] coefficients, firstCoord;
        final Observation[] checks;final long[] mul,add;
        final long inverseMul,inverseAdd,maxNodes;final int maxCandidates;
        final BooleanSupplier cancelled;final LongPredicate filter;final double radius;
        final Set<Long> found=new LinkedHashSet<>();
        long nodes;
        Status status=Status.COMPLETE;
        Search(BigInteger[][] rows,ExactProjection g,int firstBits,int anchor,List<Observation> all,
               long maxNodes,int maxCandidates,BooleanSupplier cancelled,LongPredicate filter) {
            this.filter=filter;this.g=g;this.maxNodes=maxNodes;this.maxCandidates=maxCandidates;this.cancelled=cancelled;
            int n=rows.length;coefficients=new long[n];firstCoord=new long[n];
            for(int i=0;i<n;i++){
                firstCoord[i]=rows[i][0].shiftRight(firstBits).longValue()&MASK;
            }
            // Box half-width is strictly below 1/2 in every scaled coordinate.
            // Directed rounding below conservatively encloses the exact sphere.
            radius=n*0.25;
            long[] back=jump(anchor,true);inverseMul=back[0];inverseAdd=back[1];
            // Reject quickly using exact observations before looser filters.
            ArrayList<Observation> ordered=new ArrayList<>(all);
            ordered.sort(Comparator.<Observation>comparingInt(DungeonLattice::information).reversed());
            checks=ordered.toArray(new Observation[0]);mul=new long[checks.length];add=new long[checks.length];
            for(int i=0;i<checks.length;i++){
                long[] j=jump(checks[i].step,false);mul[i]=j[0];add[i]=j[1];
            }
        }
        void walk(int k,double used) {
            if(status!=Status.COMPLETE)return;
            if(++nodes>maxNodes){status=Status.NODE_LIMIT;return;}
            if((nodes&1023)==1&&cancelled.getAsBoolean()){status=Status.CANCELLED;return;}
            if(k<0){verify();return;}
            double centerLo=g.centerLo[k],centerHi=g.centerHi[k];
            for(int j=k+1;j<coefficients.length;j++){
                long z=coefficients[j];if(z==0)continue;
                double prodLo=Math.nextDown(z*(z>0?g.muLo[j][k]:g.muHi[j][k]));
                double prodHi=Math.nextUp(z*(z>0?g.muHi[j][k]:g.muLo[j][k]));
                centerLo=Math.nextDown(centerLo-prodHi);centerHi=Math.nextUp(centerHi-prodLo);
            }
            double remaining=Math.nextUp(radius-used);
            if(remaining<0)return;
            double reach=Math.nextUp(Math.sqrt(Math.nextUp(remaining/g.normLo[k])));
            double lower=Math.nextDown(centerLo-reach),upper=Math.nextUp(centerHi+reach);
            if(!Double.isFinite(lower)||!Double.isFinite(upper)||Math.max(Math.abs(lower),Math.abs(upper))>9e15){
                status=Status.NUMERICAL_FAILURE;return;
            }
            long low=(long)Math.ceil(lower),high=(long)Math.floor(upper);
            if(low>high)return;
            long near=Math.max(low,Math.min(high,Math.round(centerLo+(centerHi-centerLo)*0.5)));
            for(long d=0;status==Status.COMPLETE;d++){
                boolean any=false;
                long left=near-d,right=near+d;
                if(left>=low){visit(k,used,centerLo,centerHi,left);any=true;}
                if(d!=0&&right<=high){visit(k,used,centerLo,centerHi,right);any=true;}
                if(!any)break;
            }
        }
        void visit(int k,double used,double centerLo,double centerHi,long z) {
            coefficients[k]=z;
            double distance=z<centerLo?Math.max(0,Math.nextDown(centerLo-z)):
                            z>centerHi?Math.max(0,Math.nextDown(z-centerHi)):0;
            double product=Math.nextDown(Math.nextDown(distance*distance)*g.normLo[k]);
            double next=Math.max(0,Math.nextDown(used+product));
            if(next<=radius)walk(k-1,next);
        }
        void verify(){
            long anchorState=0;
            for(int i=0;i<coefficients.length;i++)anchorState+=coefficients[i]*firstCoord[i];
            long initial=(anchorState*inverseMul+inverseAdd)&MASK;
            for(int i=0;i<checks.length;i++){
                Observation o=checks[i];int v=(int)(((mul[i]*initial+add[i])&MASK) >>> (48-o.bits));
                if(v<o.min||v>o.max)return;
            }
            if(!filter.test(initial))return;
            found.add(initial);
            if(found.size()>=maxCandidates)status=Status.CANDIDATE_LIMIT;
        }
    }
}
