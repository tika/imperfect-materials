package me.swpie.impat.foundation;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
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

    public static void register(IEventBus bus) {
        DATA_COMPONENTS.register(bus);
    }
}
