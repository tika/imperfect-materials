package me.swpie.impat.foundation;

import com.mojang.serialization.Codec;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ImperfectMaterials.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MaterialGrade>> GRADE =
            DATA_COMPONENTS.register("grade", () ->
                    DataComponentType.<MaterialGrade>builder()
                            .persistent(MaterialGradeCodec.CODEC)
                            .networkSynchronized(MaterialGradeCodec.STREAM_CODEC)
                            .build()
            );

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> PURITY =
            DATA_COMPONENTS.register("purity", () -> DataComponentType.<Float>builder()
                    .persistent(Codec.floatRange(0.0F, 1.0F))
                    .networkSynchronized(ByteBufCodecs.FLOAT)
                    .build());

    public static void register(IEventBus bus) {
        DATA_COMPONENTS.register(bus);
    }
}
