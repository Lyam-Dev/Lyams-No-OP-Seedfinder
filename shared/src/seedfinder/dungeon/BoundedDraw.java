package seedfinder.dungeon;

/** Exact bounded Java LCG draw, including rejected samples. */
public final class BoundedDraw {
    private BoundedDraw() {}
    public static final class Result {
        public final long state;
        public final int value, draws;
        Result(long state, int value, int draws) {
            this.state=state; this.value=value; this.draws=draws;
        }
    }
    public static Result next(long state, int bound) {
        if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
        long limit=(1L<<31)-((1L<<31)%bound);
        int draws=0;
        while(true) {
            state=DungeonLattice.advance(state,1);
            draws++;
            long sample=state>>>17;
            if ((bound & (bound-1))==0)
                return new Result(state,(int)((sample*bound)>>>31),draws);
            if(sample<limit) return new Result(state,(int)(sample%bound),draws);
        }
    }
}
