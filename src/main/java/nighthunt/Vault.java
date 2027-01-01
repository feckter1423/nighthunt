package nighthunt;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.minecraft.world.World;
import java.util.*;

public final class Vault {
    private static final int FAST = 10, SLOW = 30;          // 0.5 та 1.5 секунди
    private static final int LIMIT = 3, BLOCK_TICKS = 600;  // 3 стрибки -> 30 секунд блоку
    private static final Map<UUID, Integer> LAST_SPRINT = new HashMap<>();
    private static final Map<UUID, Move> MOVES = new HashMap<>();
    private static final Map<GlobalPos, Integer> COUNT = new HashMap<>();
    private static final Map<GlobalPos, Long> BLOCKED = new HashMap<>();

    private static final class Move {
        Vec3d from, to; int time, total; ServerWorld world; String label; Runnable done; java.util.function.BooleanSupplier valid;
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // біг запам'ятовуємо, бо впритул до вікна гра вже вимикає спринт
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList())
                if (p.isSprinting()) LAST_SPRINT.put(p.getUuid(), server.getTicks());
            Iterator<Map.Entry<UUID, Move>> it = MOVES.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Move> e = it.next();
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(e.getKey());
                Move m = e.getValue();
                if (p == null || !p.isAlive() || p.getServerWorld() != m.world) { it.remove(); continue; }
                double t = (double) ++m.time / m.total;
                Vec3d at = m.from.lerp(m.to, t);
                double jump = m.done == null ? Math.sin(Math.PI * t) * 0.6 : 0;
                p.requestTeleport(at.x, at.y + jump, at.z);
                if (m.done != null) {
                    if (!m.valid.getAsBoolean()) { it.remove(); continue; }
                    p.sendMessage(Text.literal(m.label + ": " + m.time * 100 / m.total + "%"), true);
                    if (m.time >= m.total) m.done.run();
                }
                if (m.time >= m.total) it.remove();
            }
        });
    }

    private static BlockPos target(World world, BlockPos pos, PlayerEntity player, Direction facing) {
        Direction.Axis axis = facing.getAxis();
        double side = axis == Direction.Axis.X ? player.getX() - (pos.getX() + 0.5) : player.getZ() - (pos.getZ() + 0.5);
        double along = axis == Direction.Axis.X ? player.getZ() - (pos.getZ() + 0.5) : player.getX() - (pos.getX() + 0.5);
        if (Math.abs(side) > 0.75 || Math.abs(along) > 0.6 || Math.abs(player.getY() - pos.getY()) > 0.6) {
            player.sendMessage(Text.literal("Підійди впритул"), true);
            return null;
        }
        Direction dir = Direction.from(axis, side > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
        BlockPos to = pos.offset(dir);
        if (!world.getBlockState(to).getCollisionShape(world, to).isEmpty()
                || !world.getBlockState(to.up()).getCollisionShape(world, to.up()).isEmpty()) return null;
        return to;
    }

    private static final int PALLET = 22, SMASH = 46; // 1.1 та 2.3 секунди

    // перелізти через скинуту палетку з будь-якої сторони
    public static void pallet(World world, BlockPos pos, PlayerEntity player) {
        if (MOVES.containsKey(player.getUuid())) return;
        double dx = player.getX() - (pos.getX() + 0.5), dz = player.getZ() - (pos.getZ() + 0.5);
        if (!near(pos, player)) return;
        Direction dir = Math.abs(dx) > Math.abs(dz)
                ? (dx > 0 ? Direction.WEST : Direction.EAST)
                : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
        BlockPos to = pos.offset(dir);
        if (!world.getBlockState(to).getCollisionShape(world, to).isEmpty()
                || !world.getBlockState(to.up()).getCollisionShape(world, to.up()).isEmpty()) return;
        Move m = new Move();
        m.world = (ServerWorld) world;
        m.from = player.getPos();
        m.to = new Vec3d(to.getX() + 0.5, pos.getY(), to.getZ() + 0.5);
        m.total = PALLET;
        MOVES.put(player.getUuid(), m);
        world.playSound(null, pos, SoundEvents.BLOCK_WOOD_STEP, SoundCategory.PLAYERS, 1f, 1f);
    }

    // вбивця стоїть на місці, поки ламає палетку
    public static void smash(World world, BlockPos pos, PlayerEntity player) {
        if (!near(pos, player)) return;
        BlockPos at = pos.toImmutable();
        action(world, player, SMASH, "Ламаєш палетку",
                () -> world.getBlockState(at).getBlock() instanceof PalletBlock,
                () -> world.breakBlock(at, false));
        world.playSound(null, pos, SoundEvents.BLOCK_WOOD_HIT, SoundCategory.BLOCKS, 2f, 0.6f);
    }

    public static boolean busy(UUID id) { return MOVES.containsKey(id); }

    // дія на місці: прогрес, потім результат
    public static void action(World world, PlayerEntity player, int ticks, String label,
                              java.util.function.BooleanSupplier valid, Runnable done) {
        if (MOVES.containsKey(player.getUuid())) return;
        Move m = new Move();
        m.world = (ServerWorld) world;
        m.from = m.to = player.getPos();
        m.total = ticks;
        m.label = label;
        m.valid = valid;
        m.done = done;
        MOVES.put(player.getUuid(), m);
    }

    private static boolean near(BlockPos pos, PlayerEntity player) {
        double dx = Math.abs(player.getX() - (pos.getX() + 0.5)), dz = Math.abs(player.getZ() - (pos.getZ() + 0.5));
        if (Math.max(dx, dz) <= 1.05 && Math.min(dx, dz) <= 0.8 && Math.abs(player.getY() - pos.getY()) <= 0.6) return true;
        player.sendMessage(Text.literal("Підійди впритул"), true);
        return false;
    }

    public static void window(World world, BlockPos pos, PlayerEntity player, Direction facing) {
        if (MOVES.containsKey(player.getUuid())) return;
        GlobalPos key = GlobalPos.create(world.getRegistryKey(), pos.toImmutable());
        long left = BLOCKED.getOrDefault(key, 0L) - world.getTime();
        if (left > 0) {
            player.sendMessage(Text.literal("Вікно заблоковане: " + (left + 19) / 20 + " с"), true);
            return;
        }
        BlockPos to = target(world, pos, player, facing);
        if (to == null) return;
        {
            Integer last = LAST_SPRINT.get(player.getUuid());
            Move m = new Move();
            m.world = (ServerWorld) world;
            m.from = player.getPos();
            m.to = new Vec3d(to.getX() + 0.5, pos.getY(), to.getZ() + 0.5);
            boolean running = player.isSprinting() || (last != null && m.world.getServer().getTicks() - last <= 8);
            m.total = running ? FAST : SLOW;
            MOVES.put(player.getUuid(), m);
        }
        world.playSound(null, pos, SoundEvents.BLOCK_WOOD_STEP, SoundCategory.PLAYERS, 1f, 1f);
        int n = COUNT.merge(key, 1, Integer::sum);
        if (n >= LIMIT) {
            COUNT.remove(key);
            BLOCKED.put(key, world.getTime() + BLOCK_TICKS);
        }
    }
}
