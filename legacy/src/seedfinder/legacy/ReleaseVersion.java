package seedfinder.legacy;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Numeric Java release identifier, independent of any generation library. */
public final class ReleaseVersion implements Comparable<ReleaseVersion> {
    public static final ReleaseVersion v1_8=new ReleaseVersion(1,8,0), v1_9=new ReleaseVersion(1,9,0),
      v1_11=new ReleaseVersion(1,11,0), v1_13=new ReleaseVersion(1,13,0),
      v1_14=new ReleaseVersion(1,14,0), v1_15=new ReleaseVersion(1,15,0),
      v1_16=new ReleaseVersion(1,16,0), v1_17_1=new ReleaseVersion(1,17,1);
    public final int major,minor,patch;
    private ReleaseVersion(int major,int minor,int patch){this.major=major;this.minor=minor;this.patch=patch;}
    public static ReleaseVersion fromString(String value){
        if(value==null)return null;
        Matcher m=Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:[-+].*)?$").matcher(value);
        if(!m.matches())return null;
        try{return new ReleaseVersion(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),m.group(3)==null?0:Integer.parseInt(m.group(3)));}
        catch(NumberFormatException ex){return null;}
    }
    public int compareTo(ReleaseVersion v){int a=Integer.compare(major,v.major);if(a==0)a=Integer.compare(minor,v.minor);return a==0?Integer.compare(patch,v.patch):a;}
    public boolean isOlderThan(ReleaseVersion v){return compareTo(v)<0;}
    public boolean isNewerThan(ReleaseVersion v){return compareTo(v)>0;}
    public boolean isNewerOrEqualTo(ReleaseVersion v){return compareTo(v)>=0;}
    @Override public boolean equals(Object o){return o instanceof ReleaseVersion&&compareTo((ReleaseVersion)o)==0;}
    @Override public int hashCode(){return Objects.hash(major,minor,patch);}
    @Override public String toString(){return major+"."+minor+(patch==0?"":"."+patch);}
}
