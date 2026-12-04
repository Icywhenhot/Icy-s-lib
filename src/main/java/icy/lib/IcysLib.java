package icy.lib;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(IcysLib.MOD_ID)
public final class IcysLib {
    public static final String MOD_ID = "icys_lib";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DataComponentType<Identifier> BOOK = DataComponentType.<Identifier>builder()
            .persistent(Identifier.CODEC)
            .networkSynchronized(Identifier.STREAM_CODEC)
            .build();

    public IcysLib(IEventBus bus) {
        bus.addListener(RegisterEvent.class, event -> event.register(Registries.DATA_COMPONENT_TYPE,
                Identifier.fromNamespaceAndPath(MOD_ID, "book"), () -> BOOK));
    }
}
