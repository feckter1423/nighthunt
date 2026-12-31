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

public class GateBlock extends HorizontalFacingBlock {
    public static final MapCodec<GateBlock> CODEC = createCodec(GateBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.of("open");
    public static final int GENERATORS_REQUIRED = 1; // в повній грі буде 5
    public GateBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(OPEN, false));
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, OPEN); }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext ctx) {
        return state.get(OPEN) ? VoxelShapes.empty() : createCuboidShape(0, 0, 0, 16, 24, 16);
    }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        if (state.get(OPEN)) return ActionResult.SUCCESS;
        int done = 0;
        for (BlockPos p : BlockPos.iterate(pos.add(-48, -8, -48), pos.add(48, 8, 48))) {
            BlockState s = world.getBlockState(p);
            if (s.getBlock() instanceof GeneratorBlock && s.get(GeneratorBlock.PROGRESS) >= GeneratorBlock.MAX) done++;
        }
        if (done < GENERATORS_REQUIRED) {
            player.sendMessage(Text.literal("Немає живлення: " + done + "/" + GENERATORS_REQUIRED), true);
            return ActionResult.SUCCESS;
        }
        open(world, pos, 0);
        world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, SoundCategory.BLOCKS, 3f, 0.6f);
        return ActionResult.SUCCESS;
    }
    private void open(World world, BlockPos pos, int depth) {
        BlockState s = world.getBlockState(pos);
        if (depth > 16 || !s.isOf(this) || s.get(OPEN)) return;
        world.setBlockState(pos, s.with(OPEN, true));
        for (Direction d : Direction.values()) open(world, pos.offset(d), depth + 1);
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
