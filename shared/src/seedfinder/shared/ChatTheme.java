package seedfinder.shared;

import java.util.Locale;

/** A shared, readable presentation palette for every client edition. */
public final class ChatTheme {
    private ChatTheme() {}
    public enum Tone {
        NORMAL("white",0xffffff,false),
        INFO("aqua",0x55ffff,false),
        ACTION("yellow",0xffff55,false),
        SUCCESS("green",0x55ff55,true),
        WARNING("red",0xff5555,false),
        QUESTION("aqua",0x55ffff,true),
        YES("green",0x55ff55,true),
        NO("aqua",0x55ffff,true);
        public final String color;
        public final int rgb;
        public final boolean bold;
        Tone(String color,int rgb,boolean bold){this.color=color;this.rgb=rgb;this.bold=bold;}
    }
    public static Tone tone(String text) {
        String s=text.toLowerCase(Locale.ROOT);
        if(s.startsWith("seed found")||s.contains(" found (")||s.contains("seed recovered"))return Tone.SUCCESS;
        if(s.startsWith("guide unavailable")||s.startsWith("seedfinder:")||s.startsWith("could not")||s.startsWith("error")||s.contains("does not match")||s.contains("do not match")||s.startsWith("duplicate or invalid"))return Tone.WARNING;
        if(s.equals(RouteAdvice.QUESTION.toLowerCase(Locale.ROOT)))return Tone.QUESTION;
        if(s.startsWith("explore")||s.startsWith("find ")||s.startsWith("return ")||s.startsWith("need ")||s.startsWith("wait ")||s.startsWith("gold portal")||s.contains("selected")||s.startsWith("overworld recommended"))return Tone.ACTION;
        if(s.startsWith("scanning")||s.startsWith("search")||s.startsWith("checking")||s.startsWith("validat")||s.startsWith("recorded")||s.startsWith("rescan")||s.startsWith("seedfinder started")||s.startsWith("stopped")||s.startsWith("seedfinder stopped")||s.startsWith("biomes ")||s.startsWith("surveyed "))return Tone.INFO;
        return Tone.NORMAL;
    }
    public static Tone choice(String command){return command.endsWith(" nether")?Tone.YES:Tone.NO;}
    /** Legacy clients support this native JSON text format, including click events. */
    public static String legacyJson(String text,Tone tone,String command){
        return "{\"text\":"+quote(text)+",\"color\":"+quote(tone.color)+",\"bold\":"+tone.bold+
            (command==null?"":",\"clickEvent\":{\"action\":\"run_command\",\"value\":"+quote(command)+"}")+"}";
    }
    private static String quote(String value){
        StringBuilder b=new StringBuilder("\"");
        for(int i=0;i<value.length();i++){
            char c=value.charAt(i);
            if(c=='"'||c=='\\')b.append('\\').append(c);
            else if(c<32)b.append(String.format(Locale.ROOT,"\\u%04x",(int)c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
}
