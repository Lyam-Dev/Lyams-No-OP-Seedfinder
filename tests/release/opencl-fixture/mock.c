#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
#include <string.h>
typedef uint64_t u64;
typedef struct {size_t size;unsigned char data[];} Buf;
typedef struct {u64 offset,start,width;Buf *tests,*output,*counter;int count;unsigned capacity;} Kernel;
static int token;
int clGetPlatformIDs(unsigned n,void **ids,unsigned *count){if(count)*count=1;if(n&&ids)ids[0]=&token;return 0;}
int clGetDeviceIDs(void*p,u64 type,unsigned n,void**ids,unsigned*count){if(count)*count=1;if(n&&ids)ids[0]=&token;return 0;}
int clGetDeviceInfo(void*d,unsigned key,size_t n,void*out,size_t*len){if(n!=4)return -1;*(unsigned*)out=8;return 0;}
void* clCreateContext(void*p,unsigned n,void**ds,void*cb,void*u,int*e){*e=0;return &token;}
void* clCreateCommandQueue(void*p,void*d,u64 flags,int*e){*e=0;return &token;}
void* clCreateProgramWithSource(void*p,unsigned n,const char**src,const size_t*l,int*e){*e=!src||!strstr(src[0],"__kernel")?-1:0;return &token;}
int clBuildProgram(void*p,unsigned n,void**d,const char*o,void*cb,void*u){return 0;}
void* clCreateKernel(void*p,const char*s,int*e){*e=strcmp(s,"search");return calloc(1,sizeof(Kernel));}
void* clCreateBuffer(void*c,u64 flags,size_t n,void*src,int*e){Buf*b=calloc(1,sizeof(Buf)+n);b->size=n;if(src)memcpy(b->data,src,n);*e=0;return b;}
int clSetKernelArg(Kernel*k,unsigned i,size_t n,const void*d){
 void* out=NULL;size_t expected=0;
 switch(i){case 0:out=&k->offset;expected=8;break;case 1:out=&k->tests;expected=sizeof(void*);break;
 case 2:out=&k->count;expected=4;break;case 3:out=&k->start;expected=8;break;case 4:out=&k->width;expected=8;break;
 case 5:out=&k->output;expected=sizeof(void*);break;case 6:out=&k->counter;expected=sizeof(void*);break;case 7:out=&k->capacity;expected=4;break;}
 if(!out||n!=expected)return -2;
 memcpy(out,d,n);return 0;
}
int clEnqueueWriteBuffer(void*q,Buf*b,unsigned blocking,size_t o,size_t n,const void*p,unsigned ne,void*el,void*e){if(o+n>b->size)return -3;memcpy(b->data+o,p,n);return 0;}
int clEnqueueReadBuffer(void*q,Buf*b,unsigned blocking,size_t o,size_t n,void*p,unsigned ne,void*el,void*e){if(o+n>b->size)return -3;memcpy(p,b->data+o,n);return 0;}
int clEnqueueNDRangeKernel(void*q,Kernel*k,unsigned dims,const size_t*offset,const size_t*global,const size_t*local,unsigned ne,void*el,void*e){
 if(dims!=1||global[0]>8192)return -4;
 uint32_t *hits=(uint32_t*)k->counter->data;u64*tests=(u64*)k->tests->data,*out=(u64*)k->output->data;
 // Exhaustive reference, deliberately not the production pruning algorithm.
 for(u64 a=k->offset*4096;a<(k->offset+global[0])*4096;a++){
  int ok=1;for(int j=0;j<k->count;j++)if((((a^tests[j])*25214903917ULL+11-k->start)&281474976710655ULL)>k->width){ok=0;break;}
  if(ok){unsigned slot=(*hits)++;if(slot<k->capacity)out[slot]=a;}
 }
 return 0;
}
int clReleaseMemObject(void*p){free(p);return 0;}
int clReleaseKernel(void*p){free(p);return 0;}
int clReleaseProgram(void*p){return 0;}
int clReleaseCommandQueue(void*p){return 0;}
int clReleaseContext(void*p){return 0;}
