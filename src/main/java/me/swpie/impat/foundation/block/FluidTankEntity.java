package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * 16,000 mB (16-bucket) fluid tank with NeoForge {@link ResourceHandler} capability
 * and automatic gravity-equalization into stacked Fluid Tanks below.
 */
public final class FluidTankEntity extends BlockEntity {
    public static final int CAPACITY_MB = 16_000;
    private static final int BUCKET_MB = 1_000;

    private final FluidStacksResourceHandler handler = new FluidStacksResourceHandler(1, CAPACITY_MB) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            setChanged();
            if (level instanceof ServerLevel server) {
                syncState(server, worldPosition, getBlockState());
            }
        }
    };

    public FluidTankEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.FLUID_TANK_ENTITY.get(), pos, state);
    }

    public ResourceHandler<FluidResource> fluidHandler() {
        return handler;
    }

    public int waterAmount() {
        FluidStack stack = handler.getResource(0).toStack(handler.getAmountAsInt(0));
        return stack.is(Fluids.WATER) ? stack.getAmount() : 0;
    }

    public int insertWater(int mb) {
        if (mb <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = handler.insert(FluidResource.of(Fluids.WATER), mb, tx);
            tx.commit();
            return inserted;
        }
    }

    public int extractWater(int mb) {
        if (mb <= 0) return 0;
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = handler.extract(FluidResource.of(Fluids.WATER), mb, tx);
            tx.commit();
            return extracted;
        }
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return false;

        if (held.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            Fluid incoming = bucket.content;
            FluidResource res = FluidResource.of(incoming);
            int curAmt = handler.getAmountAsInt(0);
            if (curAmt > 0 && !handler.getResource(0).equals(res)) {
                inspect(player);
                return true;
            }
            if (CAPACITY_MB - curAmt < BUCKET_MB) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.fluid_tank.full", curAmt, CAPACITY_MB));
                return true;
            }
            try (Transaction tx = Transaction.openRoot()) {
                handler.insert(res, BUCKET_MB, tx);
                tx.commit();
            }
            if (!player.isCreative()) {
                held.consume(1, player);
                player.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET), false);
            }
            server.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.85F, 1.0F);
            inspect(player);
            return true;
        }

        if (held.is(Items.BUCKET) && handler.getAmountAsInt(0) >= BUCKET_MB) {
            Fluid stored = handler.getResource(0).getFluid();
            ItemStack filledBucket = new ItemStack(stored.getBucket());
            if (filledBucket.isEmpty()) return false;
            try (Transaction tx = Transaction.openRoot()) {
                handler.extract(handler.getResource(0), BUCKET_MB, tx);
                tx.commit();
            }
            if (!player.isCreative()) {
                held.consume(1, player);
                player.getInventory().placeItemBackInInventory(filledBucket, false);
            }
            server.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.85F, 1.0F);
            inspect(player);
            return true;
        }
        return false;
    }

    void inspect(ServerPlayer player) {
        int amt = handler.getAmountAsInt(0);
        Fluid f = amt > 0 ? handler.getResource(0).getFluid() : Fluids.WATER;
        Component name = f.getFluidType().getDescription();
        player.sendOverlayMessage(Component.literal(name.getString() + " · " + amt + " / " + CAPACITY_MB + " mB"));
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        // Gravity-drain into a stacked Fluid Tank directly below (vertical multi-block tank column!)
        int amount = waterAmount();
        if (amount > 0 && level.getBlockEntity(pos.below()) instanceof FluidTankEntity lower) {
            int room = CAPACITY_MB - lower.waterAmount();
            if (room > 0) {
                int move = Math.min(amount, Math.min(room, 500));
                int pulled = extractWater(move);
                if (pulled > 0) lower.insertWater(pulled);
            }
        }
    }

    private int visualLevel() {
        int mb = handler.getAmountAsInt(0);
        if (mb <= 0) return 0;
        return Math.clamp((mb + 3999) / 4000, 1, 4);
    }

    private int visualFluidKind() {
        if (handler.getAmountAsInt(0) <= 0) return 0;
        Fluid f = handler.getResource(0).getFluid();
        if (f == ModFluids.CRUDE_OIL.get()) return 1;
        if (f == ModFluids.NAPHTHA.get() || f == ModFluids.SULFURIC_ACID_FLUID.get()) return 2;
        if (f == ModFluids.LIQUID_LATEX.get()) return 3;
        return 0;
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        int lvl = visualLevel();
        int kind = visualFluidKind();
        if (state.is(ImperfectMaterials.FLUID_TANK.get())
                && (state.getValue(FluidTankBlock.LEVEL) != lvl || state.getValue(FluidTankBlock.FLUID_KIND) != kind)) {
            server.setBlock(pos,
                    state.setValue(FluidTankBlock.LEVEL, lvl).setValue(FluidTankBlock.FLUID_KIND, kind),
                    Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        int amt = handler.getAmountAsInt(0);
        out.putInt("water_mb", amt);
        if (amt > 0) {
            Fluid f = handler.getResource(0).getFluid();
            int fid = f == ModFluids.CRUDE_OIL.get() ? 1
                    : f == ModFluids.NAPHTHA.get() ? 2
                    : f == ModFluids.SULFURIC_ACID_FLUID.get() ? 3
                    : f == ModFluids.LIQUID_LATEX.get() ? 4 : 0;
            out.putInt("fluid_id", fid);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        int saved = Math.clamp(in.getIntOr("water_mb", 0), 0, CAPACITY_MB);
        int fid = in.getIntOr("fluid_id", 0);
        Fluid f = switch (fid) {
            case 1 -> ModFluids.CRUDE_OIL.get();
            case 2 -> ModFluids.NAPHTHA.get();
            case 3 -> ModFluids.SULFURIC_ACID_FLUID.get();
            case 4 -> ModFluids.LIQUID_LATEX.get();
            default -> Fluids.WATER;
        };
        handler.set(0, FluidResource.of(f), saved);
    }
}
