package icy.lib.client.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import icy.lib.IcyBooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;

import java.util.LinkedHashMap;
import java.util.Map;

class ButtonLayer extends ImageLayer {
    private final String action;
    private final String sound;
    private final Map<String, String> set;
    private final Map<String, Integer> add;

    ButtonLayer(JsonObject o) {
        super(o);
        this.action = GsonHelper.getAsString(o, "action", null);
        if (action != null && !action.equals("close") && Identifier.tryParse(action) == null) {
            throw new JsonParseException("unknown button action " + action);
        }
        this.set = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "set", new JsonObject()).entrySet()) {
            set.put(e.getKey(), e.getValue().getAsString());
        }
        this.add = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "add", new JsonObject()).entrySet()) {
            add.put(e.getKey(), e.getValue().getAsInt());
        }
        if (action == null && set.isEmpty() && add.isEmpty()) {
            throw new JsonParseException("button needs an action, set or add");
        }
        this.sound = GsonHelper.getAsString(o, "sound", null);
    }

    @Override
    int click(BookScreen s, double ax, double ay) {
        if (!sprite.hit(s, ax, ay, 0, 0)) {
            return PASS;
        }
        s.click(sound);
        s.press(this, "");
        set.forEach(s::set);
        add.forEach((key, by) -> s.set(key, Integer.toString(number(s.get(key)) + by)));
        if (action == null) {
            return DONE;
        }
        if (action.equals("close")) {
            s.onClose();
        } else {
            IcyBooks.run(Identifier.parse(action));
        }
        return DONE;
    }

    private static int number(String raw) {
        try {
            return raw.isEmpty() ? 0 : Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    void outline(BookScreen s, GuiGraphicsExtractor g) {
        s.box(g, sprite.box(s, 0, 0));
    }
}
