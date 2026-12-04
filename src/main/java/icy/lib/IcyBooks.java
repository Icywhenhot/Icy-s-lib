package icy.lib;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class IcyBooks {
    private static Consumer<ResourceLocation> opener = id -> {};
    private static final Map<ResourceLocation, Runnable> actions = new HashMap<>();
    private static final Map<ResourceLocation, Preview> previews = new HashMap<>();
    private static final Map<ResourceLocation, List<Consumer<Map<String, String>>>> states = new HashMap<>();

    private IcyBooks() {}

    public static void open(ResourceLocation book) {
        opener.accept(book);
    }

    public static void bindOpener(Consumer<ResourceLocation> fn) {
        opener = fn;
    }

    public static void action(ResourceLocation id, Runnable fn) {
        actions.put(id, fn);
    }

    public static void preview(ResourceLocation id, Preview fn) {
        previews.put(id, fn);
    }

    public static Preview preview(ResourceLocation id) {
        return previews.get(id);
    }

    public static void state(ResourceLocation book, Consumer<Map<String, String>> fn) {
        states.computeIfAbsent(book, k -> new ArrayList<>()).add(fn);
    }

    public static void fillState(ResourceLocation book, Map<String, String> state) {
        for (Consumer<Map<String, String>> fn : states.getOrDefault(book, List.of())) {
            fn.accept(state);
        }
    }

    public interface Preview {
        void style(Entity entity, Map<String, String> state);

        default void tick(Entity entity, Map<String, String> state) {}
    }

    public static boolean run(ResourceLocation id) {
        Runnable fn = actions.get(id);
        if (fn == null) {
            return false;
        }
        fn.run();
        return true;
    }
}
