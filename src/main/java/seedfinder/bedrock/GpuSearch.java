package seedfinder.bedrock;

import com.sun.jna.Function;
import com.sun.jna.IntegerType;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongConsumer;

/** OpenCL 1.2 host binding using the JNA runtime supplied by Minecraft.
 * This module calls the platform driver directly; it contains no bundled JNI bridge. */
public final class GpuSearch {
    private static final int PTR=Native.POINTER_SIZE, SIZE=Native.SIZE_T_SIZE;
    private static final int CAPACITY=32768;
    private static final long GPU=4, READ_ONLY=4, WRITE_ONLY=2, READ_WRITE=1, COPY_HOST_PTR=32;
    private GpuSearch(){}
    public static final class SizeT extends IntegerType {
        public SizeT(){this(0);}
        public SizeT(long value){super(SIZE,value,true);}
    }
    private static final class Region extends Memory implements AutoCloseable {
        private static final java.lang.invoke.MethodHandle BASE_CLOSE;
        static {
            java.lang.invoke.MethodHandle h=null;
            try{h=java.lang.invoke.MethodHandles.lookup().findSpecial(Memory.class,"close",java.lang.invoke.MethodType.methodType(void.class),Region.class);}
            catch(NoSuchMethodException|IllegalAccessException ignored){}
            BASE_CLOSE=h;
        }
        Region(long bytes){super(bytes);}
        @Override public void close(){
            if(BASE_CLOSE==null){super.dispose();return;}
            try{BASE_CLOSE.invokeExact(this);}catch(Throwable e){throw new IllegalStateException("Memory release failed",e);}
        }
    }
    private static Region cell(long size){return new Region(size);}
    private static SizeT size(long n){return new SizeT(n);}
    private static void sendSize(Memory p,long n){if(SIZE==8)p.setLong(0,n);else p.setInt(0,(int)n);}
    private static final class Driver {
        final NativeLibrary library;
        final Map<String,Function> functions=new HashMap<>();
        Driver(){
            library=NativeLibrary.getInstance("OpenCL");
        }
        Function method(String name){
            return functions.computeIfAbsent(name,n->library.getFunction(n,Platform.isWindows()&&PTR==4?Function.ALT_CONVENTION:Function.C_CONVENTION));
        }
        int code(String name,Object... args){return method(name).invokeInt(args);}
        void check(String name,Object... args){int result=code(name,args);if(result!=0)throw new IllegalStateException(name+" failed ("+result+")");}
        Pointer handle(String name,Memory error,Object... args){
            error.setInt(0,0);Object[] a=java.util.Arrays.copyOf(args,args.length+1);a[args.length]=error;
            Pointer result=method(name).invokePointer(a);int code=error.getInt(0);
            if(code!=0||result==null)throw new IllegalStateException(name+" failed ("+code+")");
            return result;
        }
        void release(String name,Pointer p){if(p!=null)try{code(name,p);}catch(Throwable ignored){}}
        Pointer gpu(){
            try(Region count=cell(4);Region info=cell(4)){
                check("clGetPlatformIDs",0,null,count);
                int platforms=count.getInt(0);
                if(platforms<=0||platforms>1024)throw new IllegalStateException("No OpenCL platform");
                Pointer best=null;long score=-1;
                try(Region ids=cell((long)PTR*platforms)){
                    check("clGetPlatformIDs",platforms,ids,null);
                    for(int i=0;i<platforms;i++){
                        Pointer platform=ids.getPointer((long)i*PTR);
                        int status=code("clGetDeviceIDs",platform,GPU,0,null,count);
                        if(status!=0)continue;int devices=count.getInt(0);
                        if(devices<=0||devices>1024)continue;
                        try(Region list=cell((long)PTR*devices)){
                            if(code("clGetDeviceIDs",platform,GPU,devices,list,null)!=0)continue;
                            for(int j=0;j<devices;j++){
                                Pointer dev=list.getPointer((long)j*PTR);
                                if(code("clGetDeviceInfo",dev,0x1002,size(4),info,null)!=0)continue;
                                int units=info.getInt(0);
                                if(code("clGetDeviceInfo",dev,0x100c,size(4),info,null)!=0)continue;
                                long power=(long)units*info.getInt(0);
                                if(power>score){score=power;best=dev;}
                            }
                        }
                    }
                }
                if(best==null)throw new IllegalStateException("No OpenCL GPU");
                return best;
            }
        }
        void arg(Pointer kernel,int index,Memory data,long bytes){check("clSetKernelArg",kernel,index,size(bytes),data);}
        void pointerArg(Pointer kernel,int index,Pointer value,Memory cell){cell.setPointer(0,value);arg(kernel,index,cell,PTR);}
    }
    public static void search(BedrockMath.Filter filter,long from,long to,AtomicBoolean cancel,LongConsumer found,LongConsumer progress)throws Exception{
        if(from<0||to>BedrockMath.PREFIX_COUNT||from>to)throw new IllegalArgumentException("Invalid prefix range");
        if(from==to||cancel.get())return;
        if(filter.xors.length==0)throw new IllegalArgumentException("No observations");
        Driver d=new Driver();Pointer device=d.gpu(),context=null,queue=null,program=null,kernel=null,tests=null,output=null,counter=null;
        try(Region error=cell(4);Region dev=cell(PTR);Region scalar=cell(8);Region ptr=cell(PTR);
            Region count=cell(4);Region global=cell(SIZE);Region evidence=cell(8L*filter.xors.length);Region matches=cell(8L*CAPACITY)){
            dev.setPointer(0,device);
            context=d.handle("clCreateContext",error,null,1,dev,null,null);
            queue=d.handle("clCreateCommandQueue",error,context,device,0L);
            byte[] bytes;
            try(InputStream in=GpuSearch.class.getResourceAsStream("/assets/seedfinder/bedrock.cl")){
                if(in==null)throw new IllegalStateException("Missing OpenCL kernel");
                bytes=in.readAllBytes();
            }
            try(Region text=cell(bytes.length+1L);Region strings=cell(PTR)){
                text.write(0,bytes,0,bytes.length);text.setByte(bytes.length,(byte)0);strings.setPointer(0,text);
                program=d.handle("clCreateProgramWithSource",error,context,1,strings,null);
            }
            d.check("clBuildProgram",program,1,dev,"-cl-std=CL1.2",null,null);
            kernel=d.handle("clCreateKernel",error,program,"search");
            evidence.write(0,filter.xors,0,filter.xors.length);
            tests=d.handle("clCreateBuffer",error,context,READ_ONLY|COPY_HOST_PTR,size(evidence.size()),evidence);
            output=d.handle("clCreateBuffer",error,context,WRITE_ONLY,size(matches.size()),null);
            counter=d.handle("clCreateBuffer",error,context,READ_WRITE,size(4),null);
            d.pointerArg(kernel,1,tests,ptr);
            scalar.setInt(0,filter.xors.length);d.arg(kernel,2,scalar,4);
            scalar.setLong(0,filter.start);d.arg(kernel,3,scalar,8);
            scalar.setLong(0,filter.width);d.arg(kernel,4,scalar,8);
            d.pointerArg(kernel,5,output,ptr);d.pointerArg(kernel,6,counter,ptr);
            scalar.setInt(0,CAPACITY);d.arg(kernel,7,scalar,4);
            long batch=1L<<22;
            while(from<to&&!cancel.get()){
                long n=Math.min(batch,to-from);
                count.setInt(0,0);d.check("clEnqueueWriteBuffer",queue,counter,1,size(0),size(4),count,0,null,null);
                scalar.setLong(0,from);d.arg(kernel,0,scalar,8);
                sendSize(global,n);d.check("clEnqueueNDRangeKernel",queue,kernel,1,null,global,null,0,null,null);
                d.check("clEnqueueReadBuffer",queue,counter,1,size(0),size(4),count,0,null,null);
                long hits=Integer.toUnsignedLong(count.getInt(0));
                if(hits>CAPACITY){if(batch<=1)throw new IllegalStateException("GPU results exceed buffer");batch/=2;continue;}
                if(hits>0){
                    d.check("clEnqueueReadBuffer",queue,output,1,size(0),size(hits*8),matches,0,null,null);
                    for(int i=0;i<hits&&!cancel.get();i++){
                        long state=matches.getLong(i*8L);
                        if(state>=from*4096L&&state<(from+n)*4096L&&filter.possible(state,0))found.accept(state);
                    }
                }
                from+=n;progress.accept(n);
            }
        }finally{
            d.release("clReleaseMemObject",counter);d.release("clReleaseMemObject",output);d.release("clReleaseMemObject",tests);
            d.release("clReleaseKernel",kernel);d.release("clReleaseProgram",program);d.release("clReleaseCommandQueue",queue);d.release("clReleaseContext",context);
        }
    }
}
