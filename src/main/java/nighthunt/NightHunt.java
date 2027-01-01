package nighthunt;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.*;

public class NightHunt implements ModInitializer {
    private static final List<Item> ITEMS = new ArrayList<>();

    @Override public void onInitialize() {
        Vault.init();
        Roles.init();
        Carry.init();
        add("generator", new GeneratorBlock(settings()));
        add("pallet", new PalletBlock(settings()));
        add("window", new WindowBlock(settings()));
        add("locker", new LockerBlock(settings()));
        add("hook", new HookBlock(settings()));
        add("gate", new GateBlock(settings()));
        Registry.register(Registries.ITEM_GROUP, Identifier.of("nighthunt", "main"), FabricItemGroup.builder()
                .displayName(Text.literal("Нічне полювання"))
                .icon(() -> new ItemStack(ITEMS.get(0)))
                .entries((context, entries) -> ITEMS.forEach(entries::add))
                .build());
    }

    private static AbstractBlock.Settings settings() {
        return AbstractBlock.Settings.create().strength(2f).nonOpaque();
    }

    private static void add(String name, Block block) {
        Identifier id = Identifier.of("nighthunt", name);
        Registry.register(Registries.BLOCK, id, block);
        ITEMS.add(Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings())));
    }
}
