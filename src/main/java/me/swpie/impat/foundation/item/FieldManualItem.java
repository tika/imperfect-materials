package me.swpie.impat.foundation.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public final class FieldManualItem extends Item {
    private static Consumer<Player> clientOpener = player -> {};

    public FieldManualItem(Properties properties) {
        super(properties);
    }

    /** Registered by the client entrypoint so server-loadable code never references Screen classes. */
    public static void setClientOpener(Consumer<Player> opener) {
        clientOpener = opener;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            clientOpener.accept(player);
        }
        return InteractionResult.SUCCESS;
    }
}
