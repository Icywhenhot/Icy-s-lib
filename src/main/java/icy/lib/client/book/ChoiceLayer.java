package icy.lib.client.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ChoiceLayer extends Layer {
    private final String key;
    private final String def;
    private final boolean toggle;
    private final boolean drawAll;
    private final float[] lift;
    private final String sound;
    private final Map<String, Opt> options = new LinkedHashMap<>();
    private final String category;
    private final Map<String, String> where;
    private final Sprite option;
    private final Sprite optionHighlight;
    private final List<String> clears = new ArrayList<>();
    private final String peek;
    private final Map<String, Opt> bound = new HashMap<>();

    private record Opt(Sprite sprite, Sprite highlight, float[] lift, float[] hover, float[] press, Icon icon) {}

    private static final class Icon {
        final String item;
        final int[] at;
        final int size;
        private ItemStack stack;

        Icon(JsonObject o) {
            this.item = GsonHelper.getAsString(o, "item");
            this.at = Json.ints(o, "at", 2, new int[]{0, 0});
            this.size = GsonHelper.getAsInt(o, "size", 16);
        }

        ItemStack stack() {
            if (stack == null) {
                Identifier rl = Identifier.tryParse(item);
                stack = rl == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
            }
            return stack;
        }
    }

    ChoiceLayer(JsonObject o) {
        super(o);
        this.key = GsonHelper.getAsString(o, "key");
        this.def = GsonHelper.getAsString(o, "default", null);
        this.toggle = GsonHelper.getAsBoolean(o, "toggle", false);
        String draw = GsonHelper.getAsString(o, "draw", "all");
        if (!draw.equals("all") && !draw.equals("selected")) {
            throw new JsonParseException("draw must be all or selected");
        }
        this.drawAll = draw.equals("all");
        this.lift = Json.floats(o, "lift", new float[]{0, 0});
        this.sound = GsonHelper.getAsString(o, "sound", null);
        this.category = GsonHelper.getAsString(o, "category", null);
        this.where = Json.where(o);
        this.option = Sprite.read(o, "option");
        this.optionHighlight = Sprite.read(o, "highlight");
        for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "options", new JsonObject()).entrySet()) {
            options.put(e.getKey(), opt(e.getValue()));
        }
        this.peek = GsonHelper.getAsString(o, "peek", null);
        if (o.has("clears")) {
            GsonHelper.getAsJsonArray(o, "clears").forEach(el -> clears.add(el.getAsString()));
        }
        if (category != null && option == null) {
            throw new JsonParseException("choice " + key + " reads " + category + " but has no option sprite");
        }
        if (category == null && options.isEmpty()) {
            throw new JsonParseException("choice " + key + " has no options");
        }
    }

    private Opt opt(JsonElement el) {
        Sprite sp = Sprite.read(el);
        if (!el.isJsonObject()) {
            return new Opt(sp, null, lift, hover, press, null);
        }
        JsonObject o = el.getAsJsonObject();
        return new Opt(sp, Sprite.read(o, "highlight"), Json.floats(o, "lift", lift),
                Json.floats(o, "hover", hover), Json.floats(o, "press", press),
                o.has("icon") ? new Icon(GsonHelper.getAsJsonObject(o, "icon")) : null);
    }

    private Map<String, Opt> options(BookScreen s) {
        if (category == null) {
            return options;
        }
        Map<String, Opt> out = new LinkedHashMap<>();
        for (Entry e : s.book.find(category, where, s::fill, Integer.MAX_VALUE)) {
            out.put(e.name, bound.computeIfAbsent(e.name, n -> new Opt(option.bind(key, n),
                    optionHighlight == null ? null : optionHighlight.bind(key, n), lift, hover, press, null)));
        }
        return out;
    }

    @Override
    void settle(BookScreen s) {
        Map<String, Opt> opts = options(s);
        String cur = s.raw(key);
        if (cur != null && (opts.containsKey(cur) || (toggle && cur.isEmpty()))) {
            return;
        }
        if (def != null && (opts.containsKey(def) || def.isEmpty())) {
            s.set(key, def);
        } else {
            s.set(key, toggle || opts.isEmpty() ? "" : opts.keySet().iterator().next());
        }
    }

    private float[] offset(BookScreen s, String value, Opt o, boolean on) {
        float t = s.eased(this, "on|" + value, on);
        float[] d = nudge(s, value, on ? null : o.hover, o.press);
        d[0] += o.lift[0] * t;
        d[1] += o.lift[1] * t;
        return d;
    }

    private float[] resting(BookScreen s, String value, Opt o) {
        float t = s.settled(this, "on|" + value);
        return new float[]{o.lift[0] * t, o.lift[1] * t};
    }

    @Override
    void render(BookScreen s, GuiGraphicsExtractor g) {
        String cur = s.get(key);
        if (peek != null) {
            for (String value : options(s).keySet()) {
                if (s.hovered(this, value)) {
                    s.set(peek, value);
                }
            }
        }
        for (Map.Entry<String, Opt> e : options(s).entrySet()) {
            String value = e.getKey();
            Opt o = e.getValue();
            boolean on = value.equals(cur);
            float[] d = offset(s, value, o, on);
            if (!drawAll && !on) {
                continue;
            }
            o.sprite.draw(s, g, d[0], d[1]);
            if (o.highlight != null && (on || s.hovered(this, value))) {
                o.highlight.draw(s, g, d[0], d[1]);
            }
            if (o.icon != null && !o.icon.stack().isEmpty()) {
                float[] b = o.sprite.box(s, d[0], d[1]);
                if (b != null) {
                    s.item(g, o.icon.stack(), b[0] + o.icon.at[0], b[1] + o.icon.at[1], o.icon.size, false);
                }
            }
        }
    }

    private String under(BookScreen s, double ax, double ay) {
        Map<String, Opt> opts = options(s);
        List<String> order = new ArrayList<>(opts.keySet());
        String cur = s.get(key);
        for (int i = order.size() - 1; i >= 0; i--) {
            String value = order.get(i);
            if (!drawAll && !value.equals(cur)) {
                continue;
            }
            float[] d = resting(s, value, opts.get(value));
            if (opts.get(value).sprite.hit(s, ax, ay, d[0], d[1])) {
                return value;
            }
        }
        return null;
    }

    @Override
    String hoverPart(BookScreen s, double ax, double ay) {
        return under(s, ax, ay);
    }

    @Override
    int click(BookScreen s, double ax, double ay) {
        String value = under(s, ax, ay);
        if (value == null) {
            return PASS;
        }
        boolean on = value.equals(s.get(key));
        s.press(this, value);
        if (on && !toggle) {
            if (!clears.isEmpty()) {
                clears.forEach(c -> s.set(c, ""));
                s.click(sound);
            }
            return DONE;
        }
        s.set(key, on ? "" : value);
        clears.forEach(c -> s.set(c, ""));
        s.click(sound);
        return DONE;
    }

    @Override
    void outline(BookScreen s, GuiGraphicsExtractor g) {
        for (Opt o : options(s).values()) {
            s.box(g, o.sprite.box(s, 0, 0));
        }
    }

    @Override
    void domain(List<Entry> entries, Map<String, Set<String>> out) {
        Set<String> vals = out.computeIfAbsent(key, k -> new LinkedHashSet<>());
        vals.addAll(options.keySet());
        if (category != null) {
            vals.add("");
            for (Entry e : entries) {
                if (e.category.equals(category)) {
                    vals.add(e.name);
                }
            }
        }
        if (toggle || (def != null && def.isEmpty())) {
            vals.add("");
        }
        if (peek != null) {
            Set<String> peeks = out.computeIfAbsent(peek, k -> new LinkedHashSet<>());
            peeks.add("");
            peeks.addAll(vals);
        }
    }

    @Override
    void names(Map<String, Set<String>> domain, Set<String> need, Set<String> maybe) {
        for (Opt o : options.values()) {
            o.sprite.names(domain, need, maybe);
            if (o.highlight != null) {
                o.highlight.names(domain, need, maybe);
            }
        }
        if (option != null) {
            option.names(domain, need, maybe);
        }
        if (optionHighlight != null) {
            optionHighlight.names(domain, need, maybe);
        }
    }
}
