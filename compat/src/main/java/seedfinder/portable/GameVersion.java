package seedfinder.portable;
/** Numeric release selection; calendar-version releases follow 1.x releases. */
public record GameVersion(int major,int minor,int patch) {
 public static GameVersion parse(String v) {
  var m=java.util.regex.Pattern.compile("^(\\d+)\\.(\\d+)(?:\\.(\\d+))?").matcher(v);
  if(!m.find())throw new IllegalArgumentException("Unrecognized game release: "+v);
  return new GameVersion(Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),m.group(3)==null?0:Integer.parseInt(m.group(3)));
 }
 public boolean atLeast(int oldMinor){return major>1||major==1&&minor>=oldMinor;}
}
