import seedfinder.dungeon.*;
import java.util.*;

public final class DungeonLatticeTest {
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static void fixture(long seed,DungeonFloor.Order order,int skip,int size) {
        Random rng=new Random(seed);
        int x=rng.nextInt(16),y,z;
        if(order==DungeonFloor.Order.X_Y_Z){y=rng.nextInt(256);z=rng.nextInt(16);}
        else{z=rng.nextInt(16);y=rng.nextInt(256);}
        for(int i=0;i<skip;i++)rng.nextInt(2);
        boolean[] floor=new boolean[size];int plain=0;
        for(int i=0;i<size;i++){floor[i]=rng.nextInt(4)==0;if(floor[i])plain++;}
        long before=System.nanoTime();
        DungeonLattice.Result result=DungeonFloor.recover(x,y,z,order,skip,floor,20_000_000L,4096,()->false);
        double sec=(System.nanoTime()-before)/1e9;
        System.out.printf(Locale.ROOT,"seed=%d order=%s floor=%d plain=%d bits=%d dimension=%d nodes=%d status=%s candidates=%d time=%.3fs%n",
            seed,order,size,plain,result.exactBits,result.dimension,result.nodes,result.status,result.states.size(),sec);
        check(result.status==DungeonLattice.Status.COMPLETE,"complete search");
        check(result.states.contains(DungeonLattice.internalState(seed)),"known seed recovered");
        for(long s:result.states){
            Random verify=new Random(DungeonLattice.externalSeed(s));
            check(verify.nextInt(16)==x,"x");
            if(order==DungeonFloor.Order.X_Y_Z){check(verify.nextInt(256)==y,"y");check(verify.nextInt(16)==z,"z");}
            else{check(verify.nextInt(16)==z,"z");check(verify.nextInt(256)==y,"y");}
            for(int i=0;i<skip;i++)verify.nextInt(2);
            for(boolean p:floor)check((verify.nextInt(4)==0)==p,"floor verification");
        }
    }
    static void exactConstraints(){
        Random r=new Random(23456789012345L);
        List<DungeonLattice.Observation> obs=new ArrayList<>();
        for(int i=1;i<=5;i++)obs.add(DungeonLattice.Observation.exact(i,16,r.nextInt(65536)));
        DungeonLattice.Result good=DungeonLattice.recover(obs,2_000_000,32,()->false);
        check(good.status==DungeonLattice.Status.COMPLETE&&good.states.equals(Collections.singleton(DungeonLattice.internalState(23456789012345L))),"exact 16-bit observations");
        DungeonLattice.Observation last=obs.get(4);
        obs.set(4,DungeonLattice.Observation.exact(last.step,last.bits,(last.min+1)&65535));
        DungeonLattice.Result bad=DungeonLattice.recover(obs,2_000_000,32,()->false);
        check(bad.status==DungeonLattice.Status.COMPLETE&&bad.states.isEmpty(),"contradictory evidence");
        check(DungeonLattice.recover(obs,1,32,()->false).status==DungeonLattice.Status.NODE_LIMIT,"node limit");
        obs.set(4,last);
        check(DungeonLattice.recover(obs,2_000_000,1,()->false).status==DungeonLattice.Status.CANDIDATE_LIMIT,"candidate limit");
        // The search must not assume observations begin at the first draw.
        long seed=-123456789L; Random skip=new Random(seed);
        List<DungeonLattice.Observation> distant=new ArrayList<>();
        int at=0;
        for(int i=0;i<5;i++){
            for(int j=0;j<13+i;j++){skip.nextInt();at++;}
            distant.add(DungeonLattice.Observation.exact(++at,16,skip.nextInt(65536)));
        }
        DungeonLattice.Result gaps=DungeonLattice.recover(distant,2_000_000,32,()->false);
        check(gaps.status==DungeonLattice.Status.COMPLETE&&gaps.states.equals(Collections.singleton(DungeonLattice.internalState(seed))),"skipped observations and inverse jump");
        System.out.println("PASS exact intervals, contradiction, search limits, nonconsecutive draw indices");
    }
    static void completeSetOracle(){
        long[] seeds={0,1,-1,Long.MIN_VALUE,Long.MAX_VALUE,123456789012345L};
        long compared=0;
        for(long seed:seeds){
            Random r=new Random(seed);
            int first=r.nextInt(1<<28),second=r.nextInt(1<<12);
            r.nextInt();
            int third=r.nextInt(16);
            List<DungeonLattice.Observation> observations=Arrays.asList(
                DungeonLattice.Observation.exact(1,28,first),
                DungeonLattice.Observation.exact(2,12,second),
                new DungeonLattice.Observation(4,4,third&~3,(third&~3)+3));
            Set<Long> expected=new HashSet<>();
            long begin=(long)first<<20;
            // Enumerate every state in the first observed interval. Java
            // Random itself is the output oracle, not the lattice engine.
            Random oracle=new Random();
            for(long i=begin;i<begin+(1L<<20);i++){
                long before=((i-11)*246154705703781L)&((1L<<48)-1);
                oracle.setSeed(before^25214903917L);
                if(oracle.nextInt(1<<28)!=first)throw new AssertionError("oracle first");
                if(oracle.nextInt(1<<12)!=second)continue;
                oracle.nextInt();int v=oracle.nextInt(16);
                if((v&~3)==(third&~3))expected.add(before);
            }
            DungeonLattice.Result actual=DungeonLattice.recover(observations,2_000_000,10000,()->false);
            check(actual.status==DungeonLattice.Status.COMPLETE,"oracle complete");
            check(expected.equals(actual.states),"exact candidate set mismatch for "+seed);
            compared+=1L<<20;
        }
        System.out.println("PASS exhaustive candidate-set parity: "+compared+" states across "+seeds.length+" seeds");
    }
    static void rangeOracle(){
        long tested=0;
        for(long seed:new long[]{0,1,-1,734501277395L}){
            Random r=new Random(seed);
            int a=r.nextInt(1<<30),b=r.nextInt(1<<16),c=r.nextInt(1<<12);
            int lo=a-a%3,hi=Math.min((1<<30)-1,lo+2);
            int blo=b-b%5,bhi=Math.min(65535,blo+4);
            int clo=c-c%7,chi=Math.min(4095,clo+6);
            List<DungeonLattice.Observation> observations=Arrays.asList(
                new DungeonLattice.Observation(1,30,lo,hi),
                new DungeonLattice.Observation(2,16,blo,bhi),
                new DungeonLattice.Observation(3,12,clo,chi));
            Set<Long> expected=new HashSet<>();
            Random oracle=new Random();
            for(long state=(long)lo<<18,end=(long)(hi+1)<<18;state<end;state++){
                long before=((state-11)*246154705703781L)&((1L<<48)-1);
                oracle.setSeed(before^25214903917L);oracle.nextInt(1<<30);
                int q=oracle.nextInt(1<<16),t=oracle.nextInt(1<<12);
                if(q>=blo&&q<=bhi&&t>=clo&&t<=chi)expected.add(before);
                tested++;
            }
            DungeonLattice.Result actual=DungeonLattice.recover(observations,5_000_000L,1000,()->false);
            check(actual.status==DungeonLattice.Status.COMPLETE&&actual.states.equals(expected),"non-power-of-two interval parity "+seed);
        }
        System.out.println("PASS arbitrary-width high-bit intervals: "+tested+" exhaustive states");
    }
    public static void main(String[] args) {
        fixture(123456789012345L,DungeonFloor.Order.X_Y_Z,2,81);
        fixture(-98765432101234567L,DungeonFloor.Order.X_Z_Y,2,81);
        fixture(1234,DungeonFloor.Order.X_Z_Y,0,81);
        fixture(14,DungeonFloor.Order.X_Y_Z,2,63);
        fixture(14,DungeonFloor.Order.X_Z_Y,2,49);
        fixture(0,DungeonFloor.Order.X_Y_Z,2,49);
        Random samples=new Random(20261229L);
        for(int i=0;i<8;i++)fixture(samples.nextLong(),i%2==0?DungeonFloor.Order.X_Y_Z:DungeonFloor.Order.X_Z_Y,2,81);
        exactConstraints();
        completeSetOracle();
        rangeOracle();
        check(DungeonFloor.recover(1,2,3,DungeonFloor.Order.X_Y_Z,2,new boolean[81],1000,1000,()->false).status==DungeonLattice.Status.INSUFFICIENT_EVIDENCE,"insufficient");
        check(DungeonFloor.recover(1,2,3,DungeonFloor.Order.X_Y_Z,2,new boolean[81],1000,1000,()->true).status==DungeonLattice.Status.CANCELLED,"cancel");
        System.out.println("PASS dungeon lattice fixtures");
    }
}
