package nighthunt;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.util.*;

public final class Roles {
    public enum Role { SURVIVOR, MURDERER }
    private static final Map<UUID, Role> ROLES = new HashMap<>();

    public static Role get(UUID id) { return ROLES.get(id); }

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                CommandManager.literal("nh")
                        .then(command("survivor", Role.SURVIVOR, "Виживший"))
                        .then(command("murderer", Role.MURDERER, "Вбивця"))));
    }

    // /nh роль [гравець]
    private static LiteralArgumentBuilder<ServerCommandSource> command(String name, Role role, String title) {
        return CommandManager.literal(name)
                .executes(ctx -> set(ctx.getSource().getPlayerOrThrow(), role, title))
                .then(CommandManager.argument("player", EntityArgumentType.player())
                        .executes(ctx -> set(EntityArgumentType.getPlayer(ctx, "player"), role, title)));
    }

    private static int set(ServerPlayerEntity player, Role role, String title) {
        ROLES.put(player.getUuid(), role);
        player.sendMessage(Text.literal("Твоя роль: " + title), false);
        return 1;
    }
}
