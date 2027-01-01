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

public final class Vault {
    public static void over(World world, BlockPos pos, PlayerEntity player, Direction facing) {
        Direction.Axis axis = facing.getAxis();
        double side = axis == Direction.Axis.X ? player.getX() - (pos.getX() + 0.5) : player.getZ() - (pos.getZ() + 0.5);
        // перестрибнути можна тільки впритул і стоячи навпроти
        double along = axis == Direction.Axis.X ? player.getZ() - (pos.getZ() + 0.5) : player.getX() - (pos.getX() + 0.5);
        if (Math.abs(side) > 0.75 || Math.abs(along) > 0.6 || Math.abs(player.getY() - pos.getY()) > 0.6) {
            player.sendMessage(net.minecraft.text.Text.literal("Підійди впритул"), true);
            return;
        }
        Direction dir = Direction.from(axis, side > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
        BlockPos to = pos.offset(dir);
        if (!world.getBlockState(to).getCollisionShape(world, to).isEmpty()
                || !world.getBlockState(to.up()).getCollisionShape(world, to.up()).isEmpty()) return;
        player.requestTeleport(to.getX() + 0.5, pos.getY(), to.getZ() + 0.5);
        world.playSound(null, pos, SoundEvents.BLOCK_WOOD_STEP, SoundCategory.PLAYERS, 1f, 1f);
    }
}
