package icy.lib;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(IcysLib.MOD_ID)
public final class IcysLib {
    public static final String MOD_ID = "icys_lib";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DataComponentType<ResourceLocation> BOOK = DataComponentType.<ResourceLocation>builder()
            .persistent(ResourceLocation.CODEC)
            .networkSynchronized(ResourceLocation.STREAM_CODEC)
            .build();

    public IcysLib(IEventBus bus) {
        bus.addListener(RegisterEvent.class, event -> event.register(Registries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "book"), () -> BOOK));
    }
}
