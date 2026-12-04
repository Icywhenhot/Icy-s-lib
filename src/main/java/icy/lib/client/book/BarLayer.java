package icy.lib.client.book;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.Set;

class BarLayer extends Layer {
    private final Sprite fill;
    private final String category;
    private final String entry;
    private final String field;
    private final float top;

    BarLayer(JsonObject o) {
        super(o);
        this.fill = Sprite.read(o);
        this.category = GsonHelper.getAsString(o, "category");
        this.entry = GsonHelper.getAsString(o, "entry");
        this.field = GsonHelper.getAsString(o, "field");
        this.top = GsonHelper.getAsFloat(o, "top");
    }

    private float target(BookScreen s) {
        Entry e = s.book.entry(category, s.fill(entry));
        if (e == null) {
            return 0f;
        }
        String raw = e.field(field);
        if (raw.isEmpty()) {
            return 0f;
        }
        return Mth.clamp(Float.parseFloat(raw) / top, 0f, 1f);
    }

    @Override
    void render(BookScreen s, GuiGraphicsExtractor g) {
        float t = s.toward(this, target(s));
        Piece p = fill.piece(s);
        if (p == null) {
            return;
        }
        int w = Math.round(p.w * t);
        if (w > 0) {
            s.blit(g, p, new int[]{p.x, p.y, w, p.h}, p.x, p.y);
        }
    }

    @Override
    void names(Map<String, Set<String>> domain, Set<String> need, Set<String> maybe) {
        fill.names(domain, need, maybe);
    }
}
