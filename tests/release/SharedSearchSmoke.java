import seedfinder.shared.MixedSearch;
import seedfinder.shared.MixedSearch.*;
import java.util.*;
public class SharedSearchSmoke {
 static final long MASK=(1L<<48)-1;
 static Rule uniform(String name,long base,int n,long seed){
  Random r=new Random(seed+base);return new Rule(name,Kind.UNIFORM,base,n,r.nextInt(n),r.nextInt(n),0);
 }
 static Rule triangular(String name,long base,int n,long seed){
  Random r=new Random(seed+base);return new Rule(name,Kind.TRIANGULAR,base,n,(r.nextInt(n)+r.nextInt(n))/2,(r.nextInt(n)+r.nextInt(n))/2,0);
 }
 static Rule treasure(long base){return new Rule("treasure",Kind.TREASURE,base,0,0,0,((long)Math.ceil((double)0.01f*(1<<24)))<<24);}
 static long referenceHash(long seed){
  try{
   var input=java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(seed).array();
   var digest=java.security.MessageDigest.getInstance("SHA-256").digest(input);
   return java.nio.ByteBuffer.wrap(digest).order(java.nio.ByteOrder.LITTLE_ENDIAN).getLong();
  }catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
 }
 public static void main(String[] args){
  long seed=0x9f35f3bc2521L;
  Random rng=new Random(311);
  int parity=0;
  for(int i=0;i<10000;i++){
   long s=rng.nextLong()&MASK,b=rng.nextLong();
   int n=new int[]{12,16,20,22,24,25,26,27,32,60}[i%10];
   Rule u=uniform("u",b,n,s),t=triangular("t",b,n,s);
   if(!u.matches(s)||!t.matches(s))throw new AssertionError("generated placement rejected");
   Random r=new Random(s+1+b);
   boolean predicted=r.nextInt(n)==u.x()&&r.nextInt(n)==u.z();
   if(u.matches(s+1)!=predicted)throw new AssertionError("uniform parity");
   r=new Random(s+1+b);
   predicted=(r.nextInt(n)+r.nextInt(n))/2==t.x()&&(r.nextInt(n)+r.nextInt(n))/2==t.z();
   if(t.matches(s+1)!=predicted)throw new AssertionError("triangular parity");
   parity+=2;
  }
  List<Rule> mixed=new ArrayList<>();
  // Mixed inputs; only two of these are the old multiple-of-four uniform type.
  for(int i=0;i<2;i++)mixed.add(uniform("shipwreck",rng.nextLong(),20,seed));
  for(int i=0;i<4;i++)mixed.add(uniform("village",rng.nextLong(),26,seed));
  mixed.add(uniform("ancient_city",rng.nextLong(),16,seed));
  mixed.add(uniform("portal",rng.nextLong(),25,seed));
  mixed.add(triangular("monument",rng.nextLong(),27,seed));
  while(mixed.size()<11){long b=rng.nextLong();if(treasure(b).matches(seed))mixed.add(treasure(b));}
  long start=System.nanoTime();
  var plan=MixedSearch.plan(mixed,()->false,s->{});
  if(plan.spans().isEmpty()||plan.work()>MixedSearch.BUDGET||plan.secondInterval()==null)throw new AssertionError("no usable plan "+plan.work());
  var recovered=MixedSearch.solve(plan,()->false,s->{});
  if(!recovered.equals(Set.of(seed)))throw new AssertionError("wrong recovered seed "+recovered);
  System.out.printf("PASS: %,d Java Random parity checks; exact mixed 11-observation seed, %,d interval blocks in %.2fs%n",parity,plan.work(),(System.nanoTime()-start)/1e9);
  List<Rule> noTreasure=new ArrayList<>();
  for(int i=0;i<8;i++)noTreasure.add(uniform("shipwreck",rng.nextLong(),20,seed));
  var p2=MixedSearch.plan(noTreasure,()->false,s->{});
  var recovered2=MixedSearch.solve(p2,()->false,s->{});
  if(!recovered2.contains(seed))throw new AssertionError("uniform anchor missed seed "+p2.work());
  long full=(0x1A2BL<<48)|seed;
  List<seedfinder.bedrock.BedrockMath.Sample> samples=new ArrayList<>();
  for(int x=-40;x<40&&samples.size()<48;x++)for(int z=-40;z<40&&samples.size()<48;z++){
   var sample=new seedfinder.bedrock.BedrockMath.Sample(x,z,seedfinder.bedrock.BedrockMath.Layer.OVERWORLD);
   if(seedfinder.bedrock.BedrockMath.matchesOverworld(full,List.of(sample)))samples.add(sample);
  }
  long[] hashes=samples.stream().mapToLong(seedfinder.bedrock.BedrockMath.Sample::hash).toArray();
  Set<Long> worlds=java.util.concurrent.ConcurrentHashMap.newKeySet();long time=System.nanoTime();
  recovered2.parallelStream().forEach(lower->{for(long upper=0;upper<65536;upper++){
    long candidate=(upper<<48)|lower;if(seedfinder.bedrock.BedrockMath.matchesOverworldHashes(candidate,hashes))worlds.add(candidate);
  }});
  if(!worlds.contains(full))throw new AssertionError("bedrock lift missed true seed");
  int bedrockCount=worlds.size();
  long hash=referenceHash(full);
  worlds.removeIf(s->referenceHash(s)!=hash);
  if(!worlds.equals(Set.of(full)))throw new AssertionError("combined hash lift");
  System.out.printf("PASS: non-treasure anchor %,d states produced %d lower seeds; bedrock reduced to %d full candidates; hash reduced to one in %.2fs%n",p2.work(),recovered2.size(),bedrockCount,(System.nanoTime()-time)/1e9);
 }
}
