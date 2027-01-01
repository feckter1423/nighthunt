package nighthunt;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.text.*;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import java.util.*;

public class GeneratorBlock extends HorizontalFacingBlock {
    public static final MapCodec<GeneratorBlock> CODEC = createCodec(GeneratorBlock::new);
    // 1 крок = 4 тіки утримання кнопки, 450 кроків = 90 секунд
    public static final int MAX = 450;
    private static final int PENALTY = MAX / 10;
    private static final int BAR = 20, ZONE = 4, TICKS_PER_CELL = 2;
    public static final IntProperty PROGRESS = IntProperty.of("progress", 0, MAX);
    public static final BooleanProperty DONE = BooleanProperty.of("done");
    private static final Map<BlockPos, Check> CHECKS = new HashMap<>();

    private static final class Check {
        UUID player; long start; int zone; boolean wasSneaking;
    }

    public GeneratorBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(PROGRESS, 0).with(DONE, false));
    }

    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, PROGRESS, DONE);
    }

    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (state.get(DONE)) {
            player.sendMessage(Text.literal("Генератор уже полагоджено"), true);
            return ActionResult.SUCCESS;
        }
        if (!isNear(player, pos)) {
            player.sendMessage(Text.literal("Підійди впритул до генератора"), true);
            return ActionResult.SUCCESS;
        }
        if (Roles.get(player.getUuid()) == Roles.Role.MURDERER) {
            damage(world, pos.toImmutable(), player);
            return ActionResult.SUCCESS;
        }
        if (CHECKS.containsKey(pos)) return ActionResult.SUCCESS; // ремонт стоїть, поки триває перевірка
        int p = state.get(PROGRESS) + 1;
        world.setBlockState(pos, state.with(PROGRESS, p).with(DONE, p >= MAX));
        player.sendMessage(Text.literal("Ремонт: " + p * 100 / MAX + "%"), true);
        if (p >= MAX) {
            world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 2f, 1f);
        } else if (p == MAX * 3 / 10 || p == MAX * 6 / 10 || p == MAX * 9 / 10) {
            Check check = new Check();
            check.player = player.getUuid();
            check.start = world.getTime();
            check.zone = 8 + world.getRandom().nextInt(BAR - ZONE - 8);
            check.wasSneaking = player.isSneaking();
            CHECKS.put(pos.toImmutable(), check);
            world.playSound(null, pos, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.BLOCKS, 1f, 0.6f);
            world.scheduleBlockTick(pos, this, 1);
        } else if (p % 5 == 0) {
            world.playSound(null, pos, SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.BLOCKS, 0.3f, 1f);
        }
        return ActionResult.SUCCESS;
    }

    // удар триває 1.8 с і знімає 5%
    private static void damage(World world, BlockPos pos, PlayerEntity player) {
        if (world.getBlockState(pos).get(PROGRESS) == 0) {
            player.sendMessage(Text.literal("Тут нема чого ламати"), true);
            return;
        }
        Vault.action(world, player, 36, "Пошкоджуєш генератор",
                () -> {
                    BlockState s = world.getBlockState(pos);
                    return s.getBlock() instanceof GeneratorBlock && !s.get(DONE);
                },
                () -> {
                    BlockState s = world.getBlockState(pos);
                    world.setBlockState(pos, s.with(PROGRESS, Math.max(0, s.get(PROGRESS) - (MAX + 10) / 20)));
                    world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 1.5f, 0.5f);
                });
    }

    // гравець стоїть на одному з восьми сусідніх блоків
    private static boolean isNear(PlayerEntity player, BlockPos pos) {
        BlockPos p = player.getBlockPos();
        return Math.abs(p.getX() - pos.getX()) <= 1 && Math.abs(p.getZ() - pos.getZ()) <= 1
                && Math.abs(p.getY() - pos.getY()) <= 1;
    }

    @Override protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        Check check = CHECKS.get(pos);
        if (check == null) return;
        PlayerEntity player = world.getPlayerByUuid(check.player);
        int cell = (int) ((world.getTime() - check.start) / TICKS_PER_CELL);
        if (player == null || !isNear(player, pos) || cell >= BAR) { finish(false, state, world, pos, player); return; }
        boolean sneaking = player.isSneaking();
        if (sneaking && !check.wasSneaking) {
            finish(cell >= check.zone && cell < check.zone + ZONE, state, world, pos, player);
            return;
        }
        check.wasSneaking = sneaking;
        MutableText bar = Text.literal("SHIFT! ").formatted(Formatting.YELLOW);
        for (int i = 0; i < BAR; i++) {
            boolean inZone = i >= check.zone && i < check.zone + ZONE;
            Formatting color = i == cell ? Formatting.RED : inZone ? Formatting.GREEN : Formatting.DARK_GRAY;
            bar.append(Text.literal(i == cell ? "█" : "▌").formatted(color));
        }
        player.sendMessage(bar, true);
        world.scheduleBlockTick(pos, this, 1);
    }

    private static void finish(boolean success, BlockState state, ServerWorld world, BlockPos pos, PlayerEntity player) {
        CHECKS.remove(pos);
        if (!success) {
            world.setBlockState(pos, state.with(PROGRESS, Math.max(0, state.get(PROGRESS) - PENALTY)));
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 2f, 0.7f);
        }
        if (player != null)
            player.sendMessage(Text.literal(success ? "Вдало!" : "Провал! -10%")
                    .formatted(success ? Formatting.GREEN : Formatting.RED), true);
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }

    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
