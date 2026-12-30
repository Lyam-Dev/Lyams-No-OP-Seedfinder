package seedfinder.legacy;

import java.util.*;

/** Stable names used when comparing old numeric chunk biomes with registry IDs. */
final class BiomeNames {
    private static final Map<String,String> aliases=new HashMap<>();
    private static final Map<Integer,String> numbers=new HashMap<>();
    static {
        String[] basic={"ocean","plains","desert","mountains","forest","taiga","swamp","river","nether_wastes","the_end","frozen_ocean","frozen_river","snowy_tundra","snowy_mountains","mushroom_fields","mushroom_field_shore","beach","desert_hills","wooded_hills","taiga_hills","mountain_edge","jungle","jungle_hills","jungle_edge","deep_ocean","stone_shore","snowy_beach","birch_forest","birch_forest_hills","dark_forest","snowy_taiga","snowy_taiga_hills","giant_tree_taiga","giant_tree_taiga_hills","wooded_mountains","savanna","savanna_plateau","badlands","wooded_badlands_plateau","badlands_plateau"};
        for(int i=0;i<basic.length;i++)numbers.put(i,basic[i]);
        String[] variants={"sunflower_plains","desert_lakes","gravelly_mountains","flower_forest","taiga_mountains","swamp_hills"};
        for(int i=0;i<variants.length;i++)numbers.put(129+i,variants[i]);
        numbers.put(140,"ice_spikes");numbers.put(149,"modified_jungle");numbers.put(151,"modified_jungle_edge");numbers.put(155,"tall_birch_forest");numbers.put(156,"tall_birch_hills");numbers.put(157,"dark_forest_hills");numbers.put(158,"snowy_taiga_mountains");numbers.put(160,"giant_spruce_taiga");numbers.put(161,"giant_spruce_taiga_hills");numbers.put(162,"modified_gravelly_mountains");numbers.put(163,"shattered_savanna");numbers.put(164,"shattered_savanna_plateau");numbers.put(165,"eroded_badlands");numbers.put(166,"modified_wooded_badlands_plateau");numbers.put(167,"modified_badlands_plateau");
        String[][] equivalent={
          {"extreme_hills","mountains"},{"hell","nether_wastes"},{"sky","the_end"},{"swampland","swamp"},
          {"ice_flats","snowy_tundra"},{"ice_mountains","snowy_mountains"},{"mushroom_island","mushroom_fields"},
          {"mushroom_island_shore","mushroom_field_shore"},{"forest_hills","wooded_hills"},{"smaller_extreme_hills","mountain_edge"},
          {"stone_beach","stone_shore"},{"cold_beach","snowy_beach"},{"roofed_forest","dark_forest"},{"taiga_cold","snowy_taiga"},
          {"taiga_cold_hills","snowy_taiga_hills"},{"redwood_taiga","giant_tree_taiga"},{"redwood_taiga_hills","giant_tree_taiga_hills"},
          {"extreme_hills_with_trees","wooded_mountains"},{"savanna_rock","savanna_plateau"},{"mesa","badlands"},
          {"mesa_rock","wooded_badlands_plateau"},{"mesa_clear_rock","badlands_plateau"},
          {"mutated_plains","sunflower_plains"},{"mutated_desert","desert_lakes"},{"mutated_extreme_hills","gravelly_mountains"},
          {"mutated_forest","flower_forest"},{"mutated_taiga","taiga_mountains"},{"mutated_swampland","swamp_hills"},
          {"mutated_ice_flats","ice_spikes"},{"mutated_jungle","modified_jungle"},{"mutated_jungle_edge","modified_jungle_edge"},
          {"mutated_birch_forest","tall_birch_forest"},{"mutated_birch_forest_hills","tall_birch_hills"},{"mutated_roofed_forest","dark_forest_hills"},
          {"mutated_taiga_cold","snowy_taiga_mountains"},{"mutated_redwood_taiga","giant_spruce_taiga"},
          {"mutated_redwood_taiga_hills","giant_spruce_taiga_hills"},{"mutated_extreme_hills_with_trees","modified_gravelly_mountains"},
          {"mutated_savanna","shattered_savanna"},{"mutated_savanna_rock","shattered_savanna_plateau"},{"mutated_mesa","eroded_badlands"},
          {"mutated_mesa_rock","modified_wooded_badlands_plateau"},{"mutated_mesa_clear_rock","modified_badlands_plateau"}
        };
        for(String[] pair:equivalent)aliases.put(pair[0],pair[1]);
    }
    static String fromNumber(int id){return numbers.get(id);}
    static String canonical(String n){if(n==null)return null;String s=n.toLowerCase(Locale.ROOT).replace("minecraft:","");return aliases.containsKey(s)?aliases.get(s):s;}
}
