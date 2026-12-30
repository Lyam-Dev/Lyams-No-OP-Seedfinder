package seedfinder.shared;
import java.util.stream.Collectors;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;

/** Searches the lower 48 bits. Modular prefixes exploit even random-spread
 * bounds; an inverse LCG enumerates only first-draw states consistent with
 * the strongest anchor (especially rare buried treasure). */
public final class MixedSearch {
 public static final long MASK=(1L<<48)-1, MOD=1L<<48, MULT=25214903917L, INV=246154705703781L;
 public static final long BUDGET=1_200_000_000L;
 public enum Kind {UNIFORM,TRIANGULAR,TREASURE}
 public static final class Rule {
public final String name;
public final Kind kind;
public final long base;
public final int bound;
public final int x;
public final int z;
public final long threshold;
public Rule(String name,Kind kind,long base,int bound,int x,int z,long threshold) {this.name=name;this.kind=kind;this.base=base;this.bound=bound;this.x=x;this.z=z;this.threshold=threshold;}
public String name(){return name;}
public Kind kind(){return kind;}
public long base(){return base;}
public int bound(){return bound;}
public int x(){return x;}
public int z(){return z;}
public long threshold(){return threshold;}
@Override public boolean equals(Object obj){if(!(obj instanceof Rule))return false;Rule o=(Rule)obj;return Objects.equals(name,o.name)&&kind==o.kind&&base==o.base&&bound==o.bound&&x==o.x&&z==o.z&&threshold==o.threshold;}
@Override public int hashCode(){return Objects.hash(name,kind,base,bound,x,z,threshold);}

  int modulus(){return bound>0&&(bound&(bound-1))!=0?Integer.lowestOneBit(bound):1;}
  public boolean valid(){return kind==Kind.TREASURE?threshold>0&&threshold<MOD:bound>0&&x>=0&&x<bound&&z>=0&&z<bound;}
  public double info(){return kind==Kind.TREASURE?Math.log(MOD/(double)threshold)/Math.log(2):2*Math.log(bound)/Math.log(2);}
  long first(long seed){return next((seed+base)^MULT);}
  /** Exact full Java Random nextInt, including rejection. */
  public boolean matches(long seed){
   long s=first(seed);
   if(kind==Kind.TREASURE)return s<threshold;
   long v=draw(s,bound);int a=(int)(v>>>48);s=next(v&MASK);
   v=draw(s,bound);int b=(int)(v>>>48);
   if(kind==Kind.UNIFORM)return a==x&&b==z;
   if((a+b)/2!=x)return false;
   v=draw(next(v&MASK),bound);int c=(int)(v>>>48);
   v=draw(next(v&MASK),bound);return (c+(int)(v>>>48))/2==z;
  }
  boolean prefixMatches(long p){
   int mod=modulus();if(mod<=1)return true;
   long s=first(p);int a=(int)(s>>>17)&(mod-1);s=next(s);int b=(int)(s>>>17)&(mod-1);
   if(kind==Kind.UNIFORM)return a==(x&(mod-1))&&b==(z&(mod-1));
   if(kind!=Kind.TRIANGULAR||mod<4)return true;
   if(((a+b-2*x)&(mod-1))>1)return false;
   s=next(s);int c=(int)(s>>>17)&(mod-1);s=next(s);int d=(int)(s>>>17)&(mod-1);
   return ((c+d-2*z)&(mod-1))<=1;
  }
 }
 static long next(long s){return (s*MULT+11)&MASK;}
 static long previous(long s){return ((s-11)*INV)&MASK;}
 static long draw(long state,int n){
  if((n&(n-1))==0)return state|(((long)n*(state>>>17)>>>31)<<48);
  while(true){int r=(int)(state>>>17),v=r%n;if(r-v+(n-1)>=0)return state|((long)v<<48);state=next(state);}
 }
 public static final class Span {
public final long start;
public final long step;
public final long count;
public Span(long start,long step,long count) {this.start=start;this.step=step;this.count=count;}
public long start(){return start;}
public long step(){return step;}
public long count(){return count;}
}
 public static final class Plan {
public final List<Rule> rules;
public final Rule anchor;
public final Rule secondInterval;
public final int bits;
public final List<Span> spans;
public final long work;
public final int prefixes;
public final double information;
public Plan(List<Rule> rules,Rule anchor,Rule secondInterval,int bits,List<Span> spans,long work,int prefixes,double information) {this.rules=rules;this.anchor=anchor;this.secondInterval=secondInterval;this.bits=bits;this.spans=spans;this.work=work;this.prefixes=prefixes;this.information=information;}
public List<Rule> rules(){return rules;}
public Rule anchor(){return anchor;}
public Rule secondInterval(){return secondInterval;}
public int bits(){return bits;}
public List<Span> spans(){return spans;}
public long work(){return work;}
public int prefixes(){return prefixes;}
public double information(){return information;}
}
 public static final class Status {
public final String phase;
public final long done;
public final long total;
public final int prefixes;
public final double information;
public Status(String phase,long done,long total,int prefixes,double information) {this.phase=phase;this.done=done;this.total=total;this.prefixes=prefixes;this.information=information;}
public String phase(){return phase;}
public long done(){return done;}
public long total(){return total;}
public int prefixes(){return prefixes;}
public double information(){return information;}
public int percent(){return total<=0?0:(int)Math.min(100,done*100.0/total);}}
 private static double anchorCost(Rule r,int bits){
  if(r.kind==Kind.TREASURE)return r.threshold/(double)MOD;
  if(r.kind==Kind.UNIFORM)return (double)r.modulus()/r.bound;
  return 1;
 }
 static boolean interval(Rule r){return r.kind==Kind.TREASURE||(r.kind==Kind.UNIFORM&&(r.bound&(r.bound-1))==0);}
 static long intervalLow(Rule r){return r.kind==Kind.TREASURE?0:(MOD/r.bound)*r.x;}
 static long intervalHigh(Rule r){return r.kind==Kind.TREASURE?r.threshold:intervalLow(r)+MOD/r.bound;}
 static Span span(Rule anchor,long prefix,int bits){
  long stride=1L<<bits, low=anchor.first(prefix)&(stride-1),start=low,upper=MOD;
  if(anchor.kind==Kind.TREASURE)upper=anchor.threshold;
  else if(anchor.kind==Kind.UNIFORM){
   int n=anchor.bound;
   if((n&(n-1))==0){
    long width=MOD/n, lower=width*anchor.x;upper=lower+width;
    start=lower+((low-lower)&(stride-1));
   }else{
    int m=1<<(bits-17), period=n/Integer.lowestOneBit(n);
    // gcd(m,n) may be smaller than the full power-of-two divisor.
    period=n/Math.min(m,Integer.lowestOneBit(n));
    int t=0;while(t<period&&((low>>>17)+(long)m*t)%n!=anchor.x)t++;
    if(t==period)return new Span(0,1,0);
    start=low+stride*t;stride*=period;
    upper=((1L<<31)-((1L<<31)%n))<<17;
   }
  }
  return new Span(start,stride,start>=upper?0:1+(upper-1-start)/stride);
 }
 public static Plan plan(Collection<Rule> input,BooleanSupplier stop,Consumer<Status> status){
  // A structure set can make only one start attempt per region. Conflicting
  // reports for the same region are ambiguous, not two separate constraints.
  List<Rule> unique=input.stream().filter(Objects::nonNull).filter(Rule::valid).distinct().collect(Collectors.toList());
  Set<String> conflicts=new HashSet<String>();Map<String,Rule> byRegion=new HashMap<String,Rule>();
  for(Rule r:unique){String key=r.name+":"+r.base;Rule prev=byRegion.putIfAbsent(key,r);if(prev!=null&&!prev.equals(r))conflicts.add(key);}
  List<Rule> rules=unique.stream().filter(r->!conflicts.contains(r.name+":"+r.base))
      .sorted(Comparator.comparingDouble(Rule::info).reversed()).collect(Collectors.toList());
  double info=rules.stream().mapToDouble(Rule::info).sum();
  if(info<50||rules.size()<5)return new Plan(rules,null,null,17,Collections.emptyList(),Long.MAX_VALUE,0,info);
  int bits=17;
  for(Rule r:rules)if(r.kind!=Kind.TREASURE)bits=Math.max(bits,17+Integer.numberOfTrailingZeros(r.modulus()));
  bits=Math.min(21,bits);
  final int b=bits;
  List<Rule> intervals=rules.stream().filter(MixedSearch::interval).sorted(Comparator.comparingLong(r->intervalHigh(r)-intervalLow(r))).collect(Collectors.toList());
  boolean intersection=intervals.size()>=2;
  Rule anchor=intersection?intervals.get(0):rules.stream().min(Comparator.comparingDouble(r->anchorCost(r,b))).get();
  Rule second=intersection?intervals.get(1):null;
  List<Rule> prefixRules=rules.stream().filter(r->r.modulus()>1).sorted(Comparator.comparingInt(Rule::modulus).reversed()).collect(Collectors.toList());
  ArrayList<Span> spans=new ArrayList<>();long work=0;int prefixes=0;
  for(long p=0;p<(1L<<b);p++){
   if((p&16383)==0){if(stop.getAsBoolean())return new Plan(rules,anchor,second,b,Collections.emptyList(),0,0,info);status.accept(new Status("Planning",p,1L<<b,prefixes,info));}
   boolean ok=true;for(Rule r:prefixRules)if(!r.prefixMatches(p)){ok=false;break;}
   if(!ok)continue;
   prefixes++;Span s=intersection?new Span(p,1L<<b,1L<<(35-b)):span(anchor,p,b);work+=s.count;
   if(work>BUDGET)return new Plan(rules,anchor,second,b,Collections.emptyList(),work,prefixes,info);
   if(s.count>0)spans.add(s);
  }
  return new Plan(rules,anchor,second,b,new ArrayList<>(spans),work,prefixes,info);
 }
 // At a fixed lower 35 bits, Java's multiplier xor affects only those
 // bits. Every region's first state changes by the identical high-13
 // rotation. Two rare first-draw intervals can be intersected directly
 // without walking every candidate produced by the first treasure.
 static final int HIGH_MASK=8191,HIGH_MOD=8192;
 static long arc(Rule r,long low){
  long state=r.first(low),fraction=state&((1L<<35)-1);
  long min=(intervalLow(r)-fraction+(1L<<35)-1)>>35;
  long max=(intervalHigh(r)-1-fraction)>>35;
  min=Math.max(0,min);max=Math.min(HIGH_MASK,max);
  if(max<min)return 0;
  int start=(int)((min-(state>>>35))&HIGH_MASK);
  return ((long)start<<16)|(max-min+1);
 }
 static void testArc(long low,long a,long b,Rule[] checks,Set<Long> hits){
  int start=(int)(a>>>16),len=(int)a&65535,other=(int)(b>>>16),n=(int)b&65535;
  if(len==0||n==0)return;
  int shift=(other-start)&HIGH_MASK;
  testRange(low,start,shift,Math.min(len,shift+n),checks,hits);
  if(shift+n>HIGH_MOD)testRange(low,start,0,Math.min(len,shift+n-HIGH_MOD),checks,hits);
 }
 static void testRange(long low,int start,int from,int to,Rule[] checks,Set<Long> hits){
  for(int k=from;k<to;k++){
   long hi=(((start+k)&HIGH_MASK)*INV)&HIGH_MASK;
   long seed=low|(hi<<35);
   boolean match=true;for(Rule r:checks)if(!r.matches(seed)){match=false;break;}
   if(match)hits.add(seed);
  }
 }
 private static final class Work {
public final long start;
public final long step;
public final long count;
public Work(long start,long step,long count) {this.start=start;this.step=step;this.count=count;}
public long start(){return start;}
public long step(){return step;}
public long count(){return count;}
}
 public static Set<Long> solve(Plan plan,BooleanSupplier stop,Consumer<Status> status){
  if(plan.anchor==null||plan.work>BUDGET||plan.spans.isEmpty())return Collections.emptySet();
  Rule anchor=plan.anchor;
  // Strong filters first; never allocate a random generator per candidate.
  Rule[] checks=plan.rules.stream().sorted(Comparator.comparingDouble(Rule::info).reversed()).toArray(Rule[]::new);
  
  ArrayList<Work> work=new ArrayList<>();
  for(Span s:plan.spans)for(long off=0;off<s.count;off+=262144)work.add(new Work(s.start+s.step*off,s.step,Math.min(262144,s.count-off)));
  Set<Long> hits=ConcurrentHashMap.<Long>newKeySet();AtomicLong done=new AtomicLong();
  int threads=Math.max(1,Math.min(16,Runtime.getRuntime().availableProcessors()-2));
  ForkJoinPool pool=new ForkJoinPool(threads);
  try{
   pool.submit(()->IntStream.range(0,work.size()).parallel().forEach(index->{
    Work w=work.get(index);long state=w.start,processed=0;
    for(long i=0;i<w.count;i++,state+=w.step){
     if((i&4095)==0&&stop.getAsBoolean())break;
     processed++;
     if(plan.secondInterval!=null){
      testArc(state,arc(anchor,state),arc(plan.secondInterval,state),checks,hits);
      continue;
     }
     long seed=((previous(state)^MULT)-anchor.base)&MASK;
     boolean match=true;
     for(Rule r:checks)if(!r.matches(seed)){match=false;break;}
     if(match)hits.add(seed);
    }
    long d=done.addAndGet(processed);status.accept(new Status("Searching",d,plan.work,plan.prefixes,plan.information));
   })).join();
  }finally{pool.shutdownNow();}
  return stop.getAsBoolean()?Collections.emptySet():new HashSet<>(hits);
 }
}
