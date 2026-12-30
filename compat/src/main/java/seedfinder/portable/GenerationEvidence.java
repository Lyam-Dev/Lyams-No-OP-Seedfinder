package seedfinder.portable;

import java.util.function.BooleanSupplier;

/** Optional version-specific bindings to the installed game's generation APIs. */
public interface GenerationEvidence {
    interface Snapshot {
        int count();
        boolean ready();
        boolean matches(long seed) throws Exception;
        default int featureCount(){return 0;}
        default int featureScore(long seed){return 0;}
    }
    void capture(Object chunk,int cx,int cz,int min,String dimension) throws Exception;
    Snapshot snapshot();
    static GenerationEvidence create() {
        try {
            return (GenerationEvidence)Class.forName("seedfinder.modern.VanillaSurvey").getConstructor().newInstance();
        } catch (ClassNotFoundException e) {
            return new GenerationEvidence() {
                public void capture(Object c,int x,int z,int y,String d) {}
                public Snapshot snapshot(){return new Snapshot(){
                    public int count(){return 0;}
                    public boolean ready(){return false;}
                    public boolean matches(long seed){return true;}
                };}
            };
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Generation binding failed",e);
        }
    }
}
