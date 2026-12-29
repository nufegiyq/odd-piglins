package pigs;
import java.util.*;
import org.geysermc.event.subscribe.Subscribe;
import org.geysermc.geyser.api.entity.custom.CustomEntityDefinition;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.event.java.ServerSpawnEntityEvent;
import org.geysermc.geyser.api.event.lifecycle.*;
import org.geysermc.geyser.api.extension.Extension;
import org.geysermc.geyser.api.util.Identifier;

/** Shows Bedrock players each new piglin's or hoglin's own body, and lets the plugin tell it what has changed. Looks 0-7 piglins, 8-9 brute, 10-14 hoglins and zoglin. */
public class PigsExtension implements Extension {
    private static final String[] KIND = {"piglin", "brute", "hoglin"}; private static final int[][] RANGE = {{0, 7}, {8, 9}, {10, 14}};
    private final Map<String, CustomEntityDefinition> body = new HashMap<>(); { for (String k : KIND) body.put(k, CustomEntityDefinition.of(Identifier.of("oddpiglins:" + k))); }

    @Subscribe public void onDefine(GeyserDefineEntitiesEvent e) { body.values().forEach(e::register); logger().info("piglin bodies registered"); }
    @Subscribe public void onProperties(GeyserDefineEntityPropertiesEvent e) {
        var p = System.getProperties();
        for (int i = 0; i < 3; i++) {
            Identifier id = Identifier.of("oddpiglins:" + KIND[i]); String k = "oddpiglins." + KIND[i] + ".";
            p.put(k + "look", e.registerIntegerProperty(id, Identifier.of("piglins:look"), RANGE[i][0], RANGE[i][1], RANGE[i][0])); for (String n : new String[]{"angry", "blow", "gold"}) p.put(k + n, e.registerBooleanProperty(id, Identifier.of("piglins:" + n), false));
        }
        logger().info("piglin properties registered");
    }
    @Subscribe public void onSpawn(ServerSpawnEntityEvent e) {
        if (System.getProperties().get("oddpiglins.ids") instanceof Map<?, ?> ids && ids.get(e.uuid()) instanceof int[] v) { e.definition(body.get(KIND[v[0] < 8 ? 0 : v[0] < 10 ? 1 : 2])); e.preSpawnConsumer(z -> z.override(GeyserEntityDataTypes.SCALE, 1f)); }
    }
}
