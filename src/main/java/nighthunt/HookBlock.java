package nighthunt;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.*;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.*;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.*;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import java.util.*;

public class HookBlock extends HorizontalFacingBlock {
    public static final MapCodec<HookBlock> CODEC = createCodec(HookBlock::new);
    public static final BooleanProperty BUSY = BooleanProperty.of("busy");
    private static final Map<BlockPos, UUID> HUNG = new HashMap<>();
    private static final Map<BlockPos, Long> UNTIL = new HashMap<>();
    public HookBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(BUSY, false));
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, BUSY); }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (HUNG.containsValue(player.getUuid())) return ActionResult.SUCCESS;
        if (state.get(BUSY)) {
            if (Roles.get(player.getUuid()) == Roles.Role.MURDERER) return ActionResult.SUCCESS;
            release(world, pos, state);
            player.sendMessage(Text.literal("Знято з гака"), true);
            return ActionResult.SUCCESS;
        }
        UUID carried = Carry.carried(player.getUuid());
        PlayerEntity target = carried == null ? null : world.getPlayerByUuid(carried);
        if (Roles.get(player.getUuid()) != Roles.Role.MURDERER || target == null) return ActionResult.SUCCESS;
        Carry.drop(player.getUuid());
        HUNG.put(pos.toImmutable(), target.getUuid());
        UNTIL.put(pos.toImmutable(), world.getTime() + 400);
        world.setBlockState(pos, state.with(BUSY, true));
        world.scheduleBlockTick(pos, this, 1);
        world.playSound(null, pos, SoundEvents.BLOCK_CHAIN_PLACE, SoundCategory.BLOCKS, 2f, 0.7f);
        return ActionResult.SUCCESS;
    }
    private static void release(World world, BlockPos pos, BlockState state) {
        HUNG.remove(pos);
        UNTIL.remove(pos);
        world.setBlockState(pos, state.with(BUSY, false));
    }
    @Override protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        if (!state.get(BUSY)) return;
        UUID id = HUNG.get(pos);
        PlayerEntity player = id == null ? null : world.getPlayerByUuid(id);
        if (player == null || !player.isAlive() || world.getTime() >= UNTIL.get(pos)) { release(world, pos, state); return; }
        BlockPos at = pos.offset(state.get(FACING));
        player.requestTeleport(at.getX() + 0.5, pos.getY() + 0.3, at.getZ() + 0.5);
        player.sendMessage(Text.literal("Ти на гаку: " + (UNTIL.get(pos) - world.getTime()) / 20 + " с"), true);
        world.scheduleBlockTick(pos, this, 1);
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
