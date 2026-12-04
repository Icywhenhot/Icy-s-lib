package icy.lib.client.book;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.Set;

class ImageLayer extends Layer {
    final Sprite sprite;
    private final String label;
    private final int[] labelArea;
    private final Integer labelColor;
    private final float labelScale;
    private final String labelAlign;
    private final Map<String, Set<String>> selected;
    private final float[] lift;
    private final int[] fit;

    ImageLayer(JsonObject o) {
        super(o);
        this.sprite = Sprite.read(o);
        JsonObject lbl = GsonHelper.getAsJsonObject(o, "label", null);
        this.label = lbl == null ? null : GsonHelper.getAsString(lbl, "text");
        this.labelArea = lbl == null ? null : Json.ints(lbl, "area", 4, null);
        this.labelColor = lbl == null ? null : Json.color(lbl, "color");
        this.labelScale = lbl == null ? 0f : GsonHelper.getAsFloat(lbl, "scale", 0f);
        this.labelAlign = lbl == null ? null : GsonHelper.getAsString(lbl, "align", "center");
        this.selected = Json.when(o, "selected");
        this.lift = Json.floats(o, "lift", null);
        JsonObject f = GsonHelper.getAsJsonObject(o, "fit", null);
        this.fit = f == null ? null : new int[]{GsonHelper.getAsInt(f, "pad", 6), GsonHelper.getAsInt(f, "edge", 4)};
        if (label != null && labelArea == null) {
            throw new JsonParseException("image label needs an area");
        }
        if (fit != null && label == null) {
            throw new JsonParseException("image fit needs a label to fit around");
        }
    }

    @Override
    void render(BookScreen s, GuiGraphicsExtractor g) {
        boolean on = !selected.isEmpty() && matches(s, selected);
        float[] d = nudge(s, "", on ? null : hover, press);
        if (lift != null) {
            float t = s.eased(this, "lift", on);
            d[0] += lift[0] * t;
            d[1] += lift[1] * t;
        }
        if (fit != null) {
            fitted(s, g, d);
            return;
        }
        sprite.draw(s, g, d[0], d[1]);
        if (label == null) {
            return;
        }
        float[] box = sprite.box(s, 0, 0);
        if (box == null) {
            return;
        }
        int x = Math.round(box[0] + d[0]) + labelArea[0];
        int y = Math.round(box[1] + d[1]) + labelArea[1];
        s.text(g, s.lang(label, null), x, y, labelArea[2], labelArea[3], labelAlign, "middle", labelColor, labelScale, false);
    }

    private void fitted(BookScreen s, GuiGraphicsExtractor g, float[] d) {
        Piece p = sprite.piece(s);
        float[] box = sprite.box(s, 0, 0);
        if (p == null || box == null) {
            return;
        }
        String key = s.lang(label, null);
        int edge = fit[1];
        int full = Math.round(box[2]);
        int want = (int) Math.ceil(s.textWidth(key, labelScale)) + 2 * fit[0];
        int w = Mth.clamp(want, 2 * edge + 1, full);
        int left = Math.round(box[0] + (full - w) / 2f + d[0]);
        int top = Math.round(box[1] + d[1]);
        int h = Math.round(box[3]);
        int u = p.x;
        int v = p.y;
        s.stretch(g, p, new int[]{u + full / 2, v, 1, h}, left + edge - 0.5f, top, w - 2 * edge + 1);
        s.blit(g, p, new int[]{u, v, edge, h}, left, top);
        s.blit(g, p, new int[]{u + full - edge, v, edge, h}, left + w - edge, top);
        s.text(g, key, left, top + labelArea[1], w, labelArea[3], "center", "middle", labelColor, labelScale, false);
    }

    @Override
    void scales(Set<Float> out) {
        if (labelScale > 0) {
            out.add(labelScale);
        }
    }

    @Override
    String hoverPart(BookScreen s, double ax, double ay) {
        return sprite.hit(s, ax, ay, 0, 0) ? "" : null;
    }

    @Override
    int click(BookScreen s, double ax, double ay) {
        return sprite.hit(s, ax, ay, 0, 0) ? BLOCK : PASS;
    }

    @Override
    void names(Map<String, Set<String>> domain, Set<String> need, Set<String> maybe) {
        sprite.names(domain, need, maybe);
    }
}
