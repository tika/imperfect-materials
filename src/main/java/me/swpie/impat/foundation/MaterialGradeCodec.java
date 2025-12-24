package me.swpie.impat.foundation;

import com.mojang.serialization.Codec;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

public final class MaterialGradeCodec {
    private MaterialGradeCodec() {}

    // Requires: MaterialGrade implements StringRepresentable
    public static final Codec<MaterialGrade> CODEC =
            StringRepresentable.fromEnum(MaterialGrade::values);

    // Stream codec for networking
    public static final StreamCodec<FriendlyByteBuf, MaterialGrade> STREAM_CODEC =
            NeoForgeStreamCodecs.enumCodec(MaterialGrade.class);
}
