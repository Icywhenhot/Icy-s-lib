package icy.lib;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

public final class IcyBooks {
    private static Consumer<Identifier> opener = id -> {};
    private static final Map<Identifier, Runnable> actions = new HashMap<>();
    private static final Map<Identifier, Preview> previews = new HashMap<>();
    private static final Map<Identifier, List<Consumer<Map<String, String>>>> states = new HashMap<>();
    private static final Map<Identifier, DoubleSupplier> zooms = new HashMap<>();

    private IcyBooks() {}

    public static void open(Identifier book) {
        opener.accept(book);
    }

    public static void bindOpener(Consumer<Identifier> fn) {
        opener = fn;
    }

    public static void action(Identifier id, Runnable fn) {
        actions.put(id, fn);
    }

    public static void preview(Identifier id, Preview fn) {
        previews.put(id, fn);
    }

    public static Preview preview(Identifier id) {
        return previews.get(id);
    }

    public static void state(Identifier book, Consumer<Map<String, String>> fn) {
        states.computeIfAbsent(book, k -> new ArrayList<>()).add(fn);
    }

    public static void fillState(Identifier book, Map<String, String> state) {
        for (Consumer<Map<String, String>> fn : states.getOrDefault(book, List.of())) {
            fn.accept(state);
        }
    }

    public static void zoom(Identifier book, DoubleSupplier fn) {
        zooms.put(book, fn);
    }

    public static DoubleSupplier zoom(Identifier book) {
        return zooms.get(book);
    }

    public interface Preview {
        void style(Entity entity, Map<String, String> state);

        default void tick(Entity entity, Map<String, String> state) {}
    }

    public static boolean run(Identifier id) {
        Runnable fn = actions.get(id);
        if (fn == null) {
            return false;
        }
        fn.run();
        return true;
    }
}
