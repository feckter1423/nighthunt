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

public class PalletBlock extends HorizontalFacingBlock {
    public static final MapCodec<PalletBlock> CODEC = createCodec(PalletBlock::new);
    public static final BooleanProperty DOWN = BooleanProperty.of("down");
    public PalletBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(DOWN, false));
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, DOWN); }
    static VoxelShape wall(Direction f, double height) {
        return f.getAxis() == Direction.Axis.Z ? createCuboidShape(0, 0, 6, 16, height, 10) : createCuboidShape(6, 0, 0, 10, height, 16);
    }
    // контур на весь блок: клікати можна з будь-якої сторони
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return VoxelShapes.fullCube();
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return state.get(DOWN) ? createCuboidShape(0, 0, 0, 16, 24, 16) : VoxelShapes.empty();
    }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        Roles.Role role = Roles.get(player.getUuid());
        if (role == null) {
            player.sendMessage(Text.literal("Обери роль: /nh survivor або /nh murderer"), true);
        } else if (!state.get(DOWN)) {
            if (role == Roles.Role.SURVIVOR) {
                world.setBlockState(pos, state.with(DOWN, true));
                world.playSound(null, pos, SoundEvents.BLOCK_WOOD_FALL, SoundCategory.BLOCKS, 2f, 0.6f);
            }
        } else if (role == Roles.Role.SURVIVOR) {
            Vault.pallet(world, pos, player);
        } else {
            Vault.smash(world, pos, player);
        }
        return ActionResult.SUCCESS;
    }
    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
