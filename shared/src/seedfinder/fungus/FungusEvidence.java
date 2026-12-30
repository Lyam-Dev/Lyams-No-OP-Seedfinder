package seedfinder.fungus;

import seedfinder.dungeon.BoundedDraw;
import seedfinder.dungeon.DungeonLattice;
import seedfinder.dungeon.DungeonLattice.Draw;
import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * Positive observations of an isolated naturally generated Java-Random
 * warped giant fungus (1.16–1.17). The cap dimensions and measured materials
 * constrain the feature's draw schedule. Coordinates are relative to the
 * trunk root; no Minecraft or external reversal dependencies.
 *
 * Placement obstruction and player edits can make an observation ambiguous.
 * Such geometry is rejected instead of making up random calls.
 */
public final class FungusEvidence {
    public static final int AIR=0,WART=1,LIGHT=2,STEM=3,OTHER=4;
    private static final int RADIUS=4,FLOAT=1<<24;
    private final int height;
    private final boolean big;
    private final int[][][] cells;
    private final List<List<Draw>> schedules;
    public FungusEvidence(int height,boolean big,int[][][] observed){
        if(height<4||height>26||observed.length!=height+1)throw new IllegalArgumentException("Invalid fungus height");
        this.height=height;this.big=big;
        cells=new int[observed.length][9][9];
        for(int y=0;y<observed.length;y++){
            if(observed[y].length!=9)throw new IllegalArgumentException("Invalid width");
            for(int x=0;x<9;x++){
                if(observed[y][x].length!=9)throw new IllegalArgumentException("Invalid width");
                for(int z=0;z<9;z++){
                    int b=observed[y][x][z];
                    if(b<AIR||b>OTHER)throw new IllegalArgumentException("Invalid material");
                    cells[y][x][z]=b;
                }
            }
        }
        schedules=derive();
    }
    private int at(int y,int x,int z){return y<0?OTHER:cells[y][x+4][z+4];}
    private static void any(List<Draw> out,int bound){out.add(new Draw(bound,0,bound-1));}
    private static void range(List<Draw> out,int bound,int lo,int hi){out.add(new Draw(bound,lo,hi));}
    private static void below(List<Draw> out,double probability,boolean yes){
        int split=(int)Math.ceil(probability*FLOAT);
        if(yes)range(out,FLOAT,0,split-1);else range(out,FLOAT,split,FLOAT-1);
    }
    private static double information(List<Draw> schedule){
        double n=0;
        for(Draw d:schedule)n+=Math.log((double)d.bound/(d.max-d.min+1))/Math.log(2);
        return n;
    }
    private static int latticeScore(List<Draw> schedule){
        int[] scores=new int[31];
        for(Draw d:schedule)if((d.bound&(d.bound-1))==0){
            long ratio=(long)d.bound/(d.max-d.min+1);
            scores[63-Long.numberOfLeadingZeros(ratio)]++;
        }
        int score=0,remaining=24;
        for(int i=scores.length-1;i>0&&remaining>0;i--){
            int n=Math.min(remaining,scores[i]);score+=i*n;remaining-=n;
        }
        return score;
    }
    public int latticeInformation(){int best=0;for(List<Draw> d:schedules)best=Math.max(best,latticeScore(d));return best;}
    public int hypothesisCount(){return schedules.size();}
    public double information(){double best=0;for(List<Draw> d:schedules)best=Math.max(best,information(d));return best;}
    private List<List<Draw>> derive(){
        ArrayList<List<Draw>> out=new ArrayList<>();
        int maxDepth=Math.min(height,5+height/3);
        for(int initial=4;initial<=13;initial++){
            boolean doubled=initial*2==height;
            if(initial!=height&&!doubled)continue;
            int minDepth=Math.min(5,height);
            for(int depth=minDepth;depth<=maxDepth;depth++){
                for(int a=1;a<=2;a++)for(int b=1;b<=2;b++){
                    List<Draw> schedule=deriveSchedule(initial,doubled,depth,a,b);
                    if(schedule!=null)out.add(Collections.unmodifiableList(schedule));
                }
            }
        }
        out.sort(Comparator.<List<Draw>>comparingDouble(FungusEvidence::information).reversed());
        return Collections.unmodifiableList(out);
    }
    private boolean isTrunk(int y,int x,int z){
        return y<height&&(big?Math.max(Math.abs(x),Math.abs(z))<=1:x==0&&z==0);
    }
    private List<Draw> deriveSchedule(int initial,boolean doubled,int depth,int beforeTop2,int beforeTop1){
        int start=height-depth;
        ArrayList<Draw> out=new ArrayList<>();
        range(out,10,initial-4,initial-4);
        range(out,12,doubled?0:1,doubled?0:11);
        below(out,0.06f,big);
        int trunk=big?1:0;
        for(int x=-trunk;x<=trunk;x++)for(int z=-trunk;z<=trunk;z++)for(int y=0;y<height;y++){
            int cell=at(y,x,z);
            if(big&&Math.abs(x)==1&&Math.abs(z)==1){
                if(cell==OTHER)return null;
                below(out,0.1f,cell==STEM);
            }else if(cell!=STEM)return null;
        }
        int depthBound=1+height/3;
        int firstDepth=Math.max(0,depth-5);
        int lastDepth=depth==height?depthBound-1:firstDepth;
        if(firstDepth>lastDepth||lastDepth>=depthBound)return null;
        range(out,depthBound,firstDepth,lastDepth);
        for(int y=0;y<=height;y++){
            int radius=0;
            if(y>=start){
                int base=y==height?1:y==height-1?beforeTop1:y==height-2?beforeTop2:2;
                if(y==height-1)range(out,3,base==2?0:1,base==2?0:2);
                else if(y==height-2)range(out,3,base==2?0:2,base==2?1:2);
                else any(out,3);
                if(depth>8&&y<start+4)base=3;
                radius=base+(big?1:0);
            }
            // Require unambiguous isolated cap material and stem location.
            for(int x=-RADIUS;x<=RADIUS;x++)for(int z=-RADIUS;z<=RADIUS;z++){
                int cell=at(y,x,z);int distance=Math.max(Math.abs(x),Math.abs(z));
                if(cell==STEM&&!isTrunk(y,x,z))return null;
                if((y<start||distance>radius)&&(cell==WART||cell==LIGHT))return null;
            }
            if(y<start)continue;
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
                int cell=at(y,x,z);
                if(cell==STEM)continue;
                boolean edgeX=Math.abs(x)==radius,edgeZ=Math.abs(z)==radius;
                boolean inner=!edgeX&&!edgeZ&&y<height;
                if(y<start+3&&inner){
                    if(cell==WART||cell==LIGHT)return null;
                    continue;
                }
                if(cell==OTHER)return null; // occupied material may change the draw count
                if(y<start+3){
                    if(cell==LIGHT)return null;
                    if(at(y-1,x,z)==WART){if(cell!=WART)return null;}
                    else below(out,0.15,cell==WART);
                }else{
                    float light=inner?0.1f:edgeX&&edgeZ?0.01f:0.0005f;
                    float wart=inner?0.2f:edgeX&&edgeZ?0.7f:0.98f;
                    below(out,light,cell==LIGHT);
                    if(cell!=LIGHT){
                        below(out,wart,cell==WART);
                        if(cell==WART)any(out,FLOAT); // warped hat still consumes the third float
                    }
                }
            }
        }
        return out;
    }
    public boolean matches(long initial){
        for(List<Draw> schedule:schedules){
            long state=initial;
            boolean ok=true;
            for(Draw d:schedule){
                BoundedDraw.Result r=BoundedDraw.next(state,d.bound);state=r.state;
                if(r.value<d.min||r.value>d.max){ok=false;break;}
            }
            if(ok)return true;
        }
        return false;
    }
    public static final class Recovery {
        public final Set<Long> states;public final DungeonLattice.Status status;public final long nodes;
        Recovery(Set<Long> states,DungeonLattice.Status status,long nodes){
            this.states=Collections.unmodifiableSet(new LinkedHashSet<>(states));this.status=status;this.nodes=nodes;
        }
    }
    public Recovery recover(long budget,int limit,BooleanSupplier stop){
        if(budget<=0||limit<=0)throw new IllegalArgumentException("Search limits");
        Set<Long> hits=new LinkedHashSet<>();long nodes=0;boolean allComplete=!schedules.isEmpty();
        DungeonLattice.Status incomplete=DungeonLattice.Status.INSUFFICIENT_EVIDENCE;
        // Most naturally generated features never reject their small bounded draws.
        // Test the ordinary schedule first, then allow one rejected sample as
        // a fallback for rare observations. Every candidate is fully verified.
        for(int pass=0;pass<2;pass++){
            if(pass==1&&!hits.isEmpty())break;
            for(List<Draw> schedule:schedules){
                if(latticeScore(schedule)<30){allComplete=false;continue;}
                for(int rejected=pass==0?-1:0;rejected<(pass==0?0:schedule.size());rejected++){
                    if(stop.getAsBoolean())return new Recovery(Collections.emptySet(),DungeonLattice.Status.CANCELLED,nodes);
                    if(rejected>=0&&(schedule.get(rejected).bound&(schedule.get(rejected).bound-1))==0)continue;
                    if(nodes>=budget)return new Recovery(hits,DungeonLattice.Status.NODE_LIMIT,nodes);
                    DungeonLattice.Result r=DungeonLattice.recoverSchedule(schedule,rejected,budget-nodes,limit,stop);
                    nodes+=r.nodes;
                    if(r.status==DungeonLattice.Status.CANCELLED)return new Recovery(Collections.emptySet(),r.status,nodes);
                    if(r.status!=DungeonLattice.Status.COMPLETE){allComplete=false;incomplete=r.status;}
                    for(long seed:r.states)if(matches(seed)){
                        hits.add(seed);if(hits.size()>=limit)return new Recovery(hits,DungeonLattice.Status.CANDIDATE_LIMIT,nodes);
                    }
                    if(r.status==DungeonLattice.Status.NODE_LIMIT||r.status==DungeonLattice.Status.CANDIDATE_LIMIT)
                        return new Recovery(hits,r.status,nodes);
                }
            }
        }
        return new Recovery(hits,allComplete?DungeonLattice.Status.COMPLETE:incomplete,nodes);
    }
}
