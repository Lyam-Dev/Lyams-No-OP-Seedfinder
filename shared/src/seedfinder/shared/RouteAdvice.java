package seedfinder.shared;

/** Guidance by world-generation era, not by the installed loader. */
public final class RouteAdvice {
    private RouteAdvice() {}
    public static final String QUESTION = "Do you have access to a Nether portal?";
    public static final String NETHER = "[Yes] Nether (often faster)";
    public static final String OVERWORLD = "[No] Overworld only";
    public static final String NETHER_HINT = "Nether is usually faster with a supported GPU. CPU search may take longer.";
    public static final String HISTORICAL_NETHER = "[Yes] Nether (warped forests)";
    public static final String HISTORICAL_HINT = "Overworld recommended. Nether recovery needs suitable warped fungi.";
    public static final String OLD = "Overworld recommended: this version predates modern Nether bedrock recovery (1.18+).";
    public static final String INPUT = "Click a choice, or type /seedfinder start nether or /seedfinder start overworld.";
}
