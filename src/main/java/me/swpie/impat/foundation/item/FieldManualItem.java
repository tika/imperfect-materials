package me.swpie.impat.foundation.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class FieldManualItem extends Item {
    private static Runnable clientOpener = () -> {};

    public FieldManualItem(Properties properties) {
        super(properties);
    }

    /** Registered by the client entrypoint so server-loadable code never references Screen classes. */
    public static void setClientOpener(Runnable opener) {
        clientOpener = opener;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            clientOpener.run();
        }
        return InteractionResult.SUCCESS;
    }
}
