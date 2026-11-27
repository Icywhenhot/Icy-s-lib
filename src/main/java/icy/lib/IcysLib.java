package icy.lib;

import com.mojang.logging.LogUtils;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(IcysLib.MOD_ID)
public final class IcysLib {
    public static final String MOD_ID = "icys_lib";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Identifier>> BOOK =
            COMPONENTS.registerComponentType("book", b -> b
                    .persistent(Identifier.CODEC)
                    .networkSynchronized(Identifier.STREAM_CODEC));

    public IcysLib(IEventBus bus) {
        COMPONENTS.register(bus);
    }
}
