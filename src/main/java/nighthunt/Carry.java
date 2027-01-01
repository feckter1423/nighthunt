package nighthunt;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.util.*;

// вбивця несе вижившого; Shift вбивці відпускає
public final class Carry {
    private static final Map<UUID, UUID> CARRIED = new HashMap<>(); // вбивця -> виживший

    public static UUID carried(UUID murderer) { return CARRIED.get(murderer); }
    public static void take(UUID murderer, UUID survivor) { CARRIED.put(murderer, survivor); }
    public static void drop(UUID murderer) { CARRIED.remove(murderer); }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Iterator<Map.Entry<UUID, UUID>> it = CARRIED.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, UUID> e = it.next();
                ServerPlayerEntity m = server.getPlayerManager().getPlayer(e.getKey());
                ServerPlayerEntity s = server.getPlayerManager().getPlayer(e.getValue());
                if (m == null || s == null || !m.isAlive() || !s.isAlive()
                        || m.getServerWorld() != s.getServerWorld() || m.isSneaking()) { it.remove(); continue; }
                s.requestTeleport(m.getX(), m.getY() + 1.9, m.getZ());
                s.sendMessage(Text.literal("Тебе несуть"), true);
            }
        });
    }
}
