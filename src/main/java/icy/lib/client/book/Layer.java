package icy.lib.client.book;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.GsonHelper;

import java.util.List;
import java.util.Map;
import java.util.Set;

abstract class Layer {
    static final int PASS = 0;
    static final int BLOCK = 1;
    static final int DONE = 2;

    private final Map<String, Set<String>> when;
    private final Map<String, Set<String>> unless;
    final float[] hover;
    final float[] press;

    Layer(JsonObject o) {
        this.when = Json.when(o, "when");
        this.unless = Json.when(o, "unless");
        this.hover = Json.floats(o, "hover", null);
        this.press = Json.floats(o, "press", null);
    }

    static Layer read(JsonObject o) {
        String type = GsonHelper.getAsString(o, "type");
        return switch (type) {
            case "image" -> new ImageLayer(o);
            case "button" -> new ButtonLayer(o);
            case "choice" -> new ChoiceLayer(o);
            case "list" -> new ListLayer(o);
            case "text" -> new TextLayer(o);
            case "items" -> new ItemsLayer(o);
            case "recipe" -> new RecipeLayer(o);
            case "bar" -> new BarLayer(o);
            case "entity" -> new EntityLayer(o);
            default -> throw new JsonParseException("unknown layer type " + type);
        };
    }

    boolean shown(BookScreen s) {
        if (!matches(s, when)) {
            return false;
        }
        for (Map.Entry<String, Set<String>> e : unless.entrySet()) {
            if (e.getValue().contains(s.get(e.getKey()))) {
                return false;
            }
        }
        return true;
    }

    static boolean matches(BookScreen s, Map<String, Set<String>> all) {
        for (Map.Entry<String, Set<String>> e : all.entrySet()) {
            if (!e.getValue().contains(s.get(e.getKey()))) {
                return false;
            }
        }
        return true;
    }

    void settle(BookScreen s) {}

    String hoverPart(BookScreen s, double ax, double ay) {
        return null;
    }

    float[] nudge(BookScreen s, String part, float[] hov, float[] prs) {
        float dx = 0f;
        float dy = 0f;
        if (hov != null) {
            float t = s.eased(this, "hover|" + part, s.hovered(this, part));
            dx += hov[0] * t;
            dy += hov[1] * t;
        }
        if (prs != null) {
            float t = s.pressing(this, part);
            dx += prs[0] * t;
            dy += prs[1] * t;
        }
        return new float[]{dx, dy};
    }

    abstract void render(BookScreen s, GuiGraphicsExtractor g);

    int click(BookScreen s, double ax, double ay) {
        return PASS;
    }

    void drag(BookScreen s, double dx) {}

    boolean scroll(BookScreen s, double ax, double ay, int notches) {
        return false;
    }

    void outline(BookScreen s, GuiGraphicsExtractor g) {}

    void domain(List<Entry> entries, Map<String, Set<String>> out) {}

    void names(Map<String, Set<String>> domain, Set<String> need, Set<String> maybe) {}

    void scales(Set<Float> out) {}
}
