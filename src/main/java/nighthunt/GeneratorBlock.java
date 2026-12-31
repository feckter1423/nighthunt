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

public class GeneratorBlock extends HorizontalFacingBlock {
    public static final MapCodec<GeneratorBlock> CODEC = createCodec(GeneratorBlock::new);
    public static final int MAX = 80;
    public static final IntProperty PROGRESS = IntProperty.of("progress", 0, MAX);
    public GeneratorBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(PROGRESS, 0));
    }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, PROGRESS); }
    @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) return ActionResult.SUCCESS;
        int p = state.get(PROGRESS);
        if (p >= MAX) { player.sendMessage(Text.literal("Генератор уже полагоджено"), true); return ActionResult.SUCCESS; }
        world.setBlockState(pos, state.with(PROGRESS, p + 1));
        player.sendMessage(Text.literal("Ремонт: " + (p + 1) * 100 / MAX + "%"), true);
        world.playSound(null, pos, p + 1 == MAX ? SoundEvents.BLOCK_BEACON_ACTIVATE : SoundEvents.BLOCK_PISTON_EXTEND,
                SoundCategory.BLOCKS, p + 1 == MAX ? 2f : 0.3f, 1f);
        return ActionResult.SUCCESS;
    }

    @Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return CODEC; }
    @Override public BlockState getPlacementState(ItemPlacementContext ctx) {
        return getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite());
    }
}
