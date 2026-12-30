#include <stdio.h>
#include <stdint.h>
#include <stdbool.h>
#include <stdlib.h>
#include <string.h>
typedef uint64_t ulong;
typedef unsigned uint;
#define __kernel
#define __global
static ulong gid;
static ulong get_global_id(int i){return gid;}
static ulong min(ulong x,ulong y){return x<y?x:y;}
static uint atomic_inc(volatile uint *p){return (*p)++;}
#include "../../../src/main/resources/assets/seedfinder/bedrock.cl"
static ulong state=0x1234abcd;
static ulong rnd(void){state^=state<<13;state^=state>>7;state^=state<<17;return state;}
int main(void){
 unsigned checked=0,hits=0;
 for(int k=0;k<5000;k++){
  ulong tests[32],actual[4096];uint n=0;
  ulong root=(rnd()&((1UL<<36)-1))*4096;
  ulong start=k%2?13421773UL<<24:0,width=k%2?MASK48-start:(3355444UL<<24)-1;
  int count=k%33;if(count==0)count=1;
  for(int j=0;j<count;j++)tests[j]=rnd()&MASK48;
  if(k%3==0){ // choose evidence guaranteed consistent with a particular suffix
   ulong target=root|(rnd()&4095);
   for(int j=0;j<count;j++)while((((target^tests[j])*A+11-start)&MASK48)>width)tests[j]=rnd()&MASK48;
  }
  gid=0;search(root/4096,tests,count,start,width,actual,&n,4096);
  bool selected[4096]={0};
  if(n>4096)return 1;
  for(uint j=0;j<n;j++){if((actual[j]&~4095UL)!=root||selected[actual[j]&4095])return 2;selected[actual[j]&4095]=true;}
  for(ulong s=0;s<4096;s++){
   bool valid=true;for(int j=0;j<count;j++)if(((((root|s)^tests[j])*A+11-start)&MASK48)>width){valid=false;break;}
   if(valid!=selected[s]){fprintf(stderr,"Mismatch trial %d, suffix %lu\n",k,s);return 3;}
   checked++;if(valid)hits++;
  }
 }
 printf("PASS %u exhaustive suffix decisions, %u positives\n",checked,hits);return 0;
}
