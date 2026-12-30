// Positive observation intersection in the 12 unknown low bits.
// Each work item chooses its smallest exact allowed suffix domain and verifies
// only those suffixes. No recursive stack, local storage or GPU-specific features.
#define PERIOD 281474976710656UL
#define MASK48 (PERIOD-1UL)
#define A 25214903917UL
#define SUFFIX 4096UL

typedef struct { ulong first_lo, first_hi, wrap_lo, wrap_hi; } Domain;

static Domain allowed(ulong base, ulong width) {
    Domain d = {0, 0, 0, 0}; // half-open intervals, in suffix-XOR space
    if (base <= width) {
        d.first_hi = min(SUFFIX, (width-base)/A+1UL);
    }
    // The maximum suffix product is less than one period, so at most one wrap.
    ulong distance = PERIOD-base;
    if (distance <= (SUFFIX-1UL)*A) {
        d.wrap_lo = (distance+A-1UL)/A;
        d.wrap_hi = min(SUFFIX, (distance+width)/A+1UL);
        if (d.wrap_hi < d.wrap_lo) d.wrap_hi = d.wrap_lo;
    }
    return d;
}

__kernel void search(ulong offset, __global const ulong *tests, int count,
                     ulong start, ulong width, __global ulong *results,
                     volatile __global unsigned int *resultCount, unsigned int capacity) {
    if (count <= 0) return;
    ulong root = (offset+(ulong)get_global_id(0))*SUFFIX;
    ulong anchor_base = 0;
    int anchor = 0;
    // First reject blocks which cannot possibly enter the interval. This
    // fast path uses only shifts, comparisons and integer multiplication.
    for (int i=0; i<count; ++i) {
        ulong base = (((root^(tests[i]&~(SUFFIX-1UL)))*A+11UL)-start)&MASK48;
        if (base>width && PERIOD-base>(SUFFIX-1UL)*A) return;
        // Keep the first surviving constraint to establish a valid domain.
        if (i==0) anchor_base=base;
    }
    Domain best=allowed(anchor_base,width);
    ulong best_count=best.first_hi-best.first_lo+best.wrap_hi-best.wrap_lo;
    if (best_count==0) return;
    // Tighten the domain only after the cheap all-observation root check.
    for (int i=1; i<count && best_count>1UL; ++i) {
        ulong base=(((root^(tests[i]&~(SUFFIX-1UL)))*A+11UL)-start)&MASK48;
        Domain d=allowed(base,width);
        ulong n=d.first_hi-d.first_lo+d.wrap_hi-d.wrap_lo;
        if (n==0) return;
        if (n<best_count){best=d;best_count=n;anchor=i;}
    }
    ulong key=tests[anchor]&(SUFFIX-1UL);
    for (int interval=0; interval<2; ++interval) {
        ulong lo=interval==0?best.first_lo:best.wrap_lo;
        ulong hi=interval==0?best.first_hi:best.wrap_hi;
        for (ulong i=lo;i<hi;++i) {
            ulong seed=root|(i^key);
            bool match=true;
            for (int j=0;j<count;++j) {
                if (j==anchor) continue;
                ulong value=(((seed^tests[j])*A+11UL)-start)&MASK48;
                if (value>width){match=false;break;}
            }
            if (match){
                uint slot=atomic_inc(resultCount);
                if(slot<capacity) results[slot]=seed;
            }
        }
    }
}
