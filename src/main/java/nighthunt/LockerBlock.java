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

public class LockerBlock extends HorizontalFacingBlock {
    public static final MapCodec<LockerBlock> CODEC = createCodec(LockerBlock::new);
    public LockerBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING); }
    // порожня коробка: пройти крізь не можна, а всередині є місце
    private static final VoxelShape WALLS = VoxelShapes.union(
            createCuboidShape(0, 0, 0, 16, 24, 1), createCuboidShape(0, 0, 15, 16, 24, 16),
            createCuboidShape(0, 0, 1, 1, 24, 15), createCuboidShape(15, 0, 1, 16, 24, 15));
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return WALLS;
    }
    private static boolean inside(PlayerEntity player, BlockPos pos) {
        return player.getBlockPos().equals(pos);
    }
    private static void leave(BlockState state, World world, BlockPos pos, PlayerEntity player) {
        BlockPos out = pos.offset(state.get(FACING));
        if (!world.getBlockState(out).getCollisionShape(world, out).isEmpty()) return;
        player.requestTeleport(out.getX() + 0.5, pos.getY(), out.getZ() + 0.5);
        world.playSound(null, pos, SoundEvents.BLOCK_WOODEN_DOOR_OPEN, SoundCategory.BLOCKS, 1f, 1f);
    }
    @Override protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
        if (!world.isClient && entity instanceof PlayerEntity player)
            {
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 10, 0, false, false));
            if (player.isSneaking() && inside(player, pos)) leave(state, world, pos, player);
        }
    }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (inside(player, pos)) {
            leave(state, world, pos, player);
            return ActionResult.SUCCESS;
        }
        if (player.squaredDistanceTo(pos.toCenterPos()) > 4) {
            player.sendMessage(Text.literal("Підійди впритул"), true);
            return ActionResult.SUCCESS;
        }
        for (PlayerEntity other : world.getPlayers())
            if (other != player && inside(other, pos)) {
                player.sendMessage(Text.literal("Шафа зайнята"), true);
                return ActionResult.SUCCESS;
            }
        player.requestTeleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        world.playSound(null, pos, SoundEvents.BLOCK_WOODEN_DOOR_CLOSE, SoundCategory.BLOCKS, 1f, 1f);
        return ActionResult.SUCCESS;
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
