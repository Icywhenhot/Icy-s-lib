package icy.lib.client.book;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class ListLayer extends Layer {
    private final String key;
    private final String category;
    private final Map<String, String> where;
    private final int[] at;
    private final int[] step;
    private final int max;
    private final int columns;
    private final float scale;
    private final Sprite frame;
    private final Sprite selected;
    private final int[] iconAt;
    private final int iconSize;
    private final Sprite label;
    private final int[] labelAt;
    private final String labelText;
    private final int[] labelArea;
    private final Integer labelColor;
    private final String labelAlign;
    private final String sound;
    private final int shownRows;
    private final Scrollbar scrollbar;
    private final boolean empty;
    private final String captionText;
    private final String captionFallback;
    private final int[] captionArea;
    private final Integer captionColor;
    private final float captionScale;
    private final List<String> clears = new ArrayList<>();
    private final String pageKey;
    private final int pageSize;
    private final int pageFrom;
    private final int pageCount;
    private final List<Mark> marks = new ArrayList<>();
    private final Map<String, String> go = new LinkedHashMap<>();

    private record Mark(Sprite sprite, int[] slot, String key, String tip) {}

    ListLayer(JsonObject o) {
        super(o);
        this.key = GsonHelper.getAsString(o, "key");
        this.category = GsonHelper.getAsString(o, "category");
        this.where = Json.where(o);
        this.at = Json.ints(o, "at", 2, new int[]{0, 0});
        this.step = Json.ints(o, "step", 2, null);
        if (step == null) {
            throw new JsonParseException("list " + key + " needs a step");
        }
        this.max = GsonHelper.getAsInt(o, "max", Integer.MAX_VALUE);
        this.columns = GsonHelper.getAsInt(o, "columns", 0);
        this.scale = GsonHelper.getAsFloat(o, "scale", 1f);
        this.frame = Sprite.read(o, "frame");
        this.selected = Sprite.read(o, "selected");
        if (frame == null) {
            throw new JsonParseException("list " + key + " needs a frame");
        }
        JsonObject icon = GsonHelper.getAsJsonObject(o, "icon", new JsonObject());
        this.iconAt = Json.ints(icon, "at", 2, new int[]{0, 0});
        this.iconSize = GsonHelper.getAsInt(icon, "size", 16);
        JsonObject lbl = GsonHelper.getAsJsonObject(o, "label", null);
        if (lbl != null) {
            this.label = Sprite.read(lbl, "sprite");
            this.labelAt = Json.ints(lbl, "at", 2, new int[]{0, 0});
            this.labelText = GsonHelper.getAsString(lbl, "text", null);
            this.labelArea = Json.ints(lbl, "area", 4, null);
            this.labelColor = Json.color(lbl, "color");
            this.labelAlign = GsonHelper.getAsString(lbl, "align", "left");
        } else {
            this.label = null;
            this.labelAt = null;
            this.labelText = null;
            this.labelArea = null;
            this.labelColor = null;
            this.labelAlign = null;
        }
        this.sound = GsonHelper.getAsString(o, "sound", null);
        this.shownRows = GsonHelper.getAsInt(o, "rows", 0);
        if (shownRows > 0 && columns <= 0) {
            throw new JsonParseException("list " + key + " needs columns to scroll");
        }
        this.scrollbar = Scrollbar.read(o);
        this.empty = GsonHelper.getAsBoolean(o, "empty", false);
        JsonObject cap = GsonHelper.getAsJsonObject(o, "caption", null);
        this.captionText = cap == null ? null : GsonHelper.getAsString(cap, "text");
        this.captionFallback = cap == null ? null : GsonHelper.getAsString(cap, "fallback", null);
        this.captionArea = cap == null ? null : Json.ints(cap, "area", 4, null);
        this.captionColor = cap == null ? null : Json.color(cap, "color");
        this.captionScale = cap == null ? 0f : GsonHelper.getAsFloat(cap, "scale", 0f);
        if (captionText != null && captionArea == null) {
            throw new JsonParseException("list " + key + " caption needs an area");
        }
        if (o.has("clears")) {
            GsonHelper.getAsJsonArray(o, "clears").forEach(el -> clears.add(el.getAsString()));
        }
        JsonObject pg = GsonHelper.getAsJsonObject(o, "page", null);
        this.pageKey = pg == null ? null : GsonHelper.getAsString(pg, "key");
        this.pageSize = pg == null ? 0 : Math.max(1, GsonHelper.getAsInt(pg, "size"));
        this.pageFrom = pg == null ? 0 : GsonHelper.getAsInt(pg, "from", 0);
        this.pageCount = pg == null ? 0 : GsonHelper.getAsInt(pg, "count", pageSize);
        if (pageKey != null && shownRows > 0) {
            throw new JsonParseException("list " + key + " can't both page and scroll");
        }
        for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(o, "go", new JsonObject()).entrySet()) {
            go.put(e.getKey(), e.getValue().getAsString());
        }
        if (o.has("marks")) {
            for (JsonElement el : GsonHelper.getAsJsonArray(o, "marks")) {
                JsonObject m = el.getAsJsonObject();
                Sprite sp = Sprite.read(m, "sprite");
                int[] slot = Json.ints(m, "slot", 2, null);
                if (sp == null || slot == null) {
                    throw new JsonParseException("list " + key + " marks need a sprite and a slot");
                }
                marks.add(new Mark(sp, slot, GsonHelper.getAsString(m, "key", null), GsonHelper.getAsString(m, "tip", null)));
            }
        }
    }

    private int page(BookScreen s) {
        String raw = s.get(pageKey);
        try {
            return raw.isEmpty() ? 0 : Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int pages(int n) {
        return Math.max(1, (n + pageSize - 1) / pageSize);
    }

    private List<Entry> rows(BookScreen s) {
        return s.book.find(category, where, s::fill, max);
    }

    private int rowCount(int n) {
        return (n + columns - 1) / columns;
    }

    private int topRow(BookScreen s, int n) {
        return Mth.clamp(s.scrolled(key), 0, Math.max(0, rowCount(n) - shownRows));
    }

    private int first(BookScreen s, int n) {
        if (pageKey != null) {
            return Math.min(n, Mth.clamp(page(s), 0, pages(n) - 1) * pageSize + pageFrom);
        }
        return shownRows > 0 ? topRow(s, n) * columns : 0;
    }

    private int last(int first, int n) {
        if (pageKey != null) {
            return Math.min(n, first + pageCount);
        }
        return shownRows > 0 ? Math.min(n, first + shownRows * columns) : n;
    }

    private int x(int i) {
        return at[0] + step[0] * (columns > 0 ? i % columns : i);
    }

    private int y(int i) {
        return at[1] + step[1] * (columns > 0 ? i / columns : i);
    }

    @Override
    void settle(BookScreen s) {
        List<Entry> rows = rows(s);
        if (pageKey != null) {
            int total = pages(rows.size());
            int at = Mth.clamp(page(s), 0, total - 1);
            s.set(pageKey, Integer.toString(at));
            s.set(pageKey + "_prev", at > 0 ? "yes" : "");
            s.set(pageKey + "_next", at < total - 1 ? "yes" : "");
        }
        String cur = s.get(key);
        if (empty && cur.isEmpty()) {
            return;
        }
        for (Entry e : rows) {
            if (e.name.equals(cur)) {
                return;
            }
        }
        s.set(key, empty || rows.isEmpty() ? "" : rows.get(0).name);
    }

    @Override
    void render(BookScreen s, GuiGraphicsExtractor g) {
        List<Entry> rows = rows(s);
        String cur = s.get(key);
        float sc = s.crisp(scale);
        int first = first(s, rows.size());
        int last = last(first, rows.size());
        for (int i = first; i < last; i++) {
            Entry e = rows.get(i);
            float[] d = nudge(s, e.name, hover, press);
            float x = x(i - first) + d[0];
            float y = y(i - first) + d[1];
            boolean on = e.name.equals(cur);
            (on && selected != null ? selected : frame).drawAt(s, g, x, y, sc);
            if (!e.icon().isEmpty()) {
                s.item(g, e.icon(), x + iconAt[0] * sc, y + iconAt[1] * sc, iconSize * sc, false);
            } else if (e.iconTexture != null) {
                Piece p = s.book.piece(e.iconTexture);
                if (p != null) {
                    s.icon(g, p, x + iconAt[0] * sc, y + iconAt[1] * sc, iconSize * sc);
                }
            }
            if (captionText != null) {
                String cap = s.lang(captionText.replace("${name}", e.name),
                        captionFallback == null ? null : captionFallback.replace("${name}", e.name));
                s.text(g, cap, Math.round(x) + captionArea[0], Math.round(y) + captionArea[1], captionArea[2], captionArea[3],
                        "center", "top", captionColor, captionScale, true);
            }
            for (Mark m : marks) {
                float mx = x + m.slot[0] * sc;
                float my = y + m.slot[1] * sc;
                if (m.key == null || !s.get(m.key.replace("${name}", e.name)).isEmpty()) {
                    m.sprite.drawAt(s, g, mx, my, sc);
                }
                if (m.tip != null) {
                    float[] b = m.sprite.boxAt(s, mx, my, sc);
                    if (b != null) {
                        s.tip(m.tip.replace("${name}", e.name), b[0], b[1], b[2], b[3]);
                    }
                }
            }
            if (on && label != null) {
                int lx = Math.round(x) + labelAt[0];
                int ly = Math.round(y) + labelAt[1];
                label.drawAt(s, g, lx, ly, 1f);
                if (labelText != null && labelArea != null) {
                    s.text(g, s.fill(labelText), lx + labelArea[0], ly + labelArea[1], labelArea[2], labelArea[3],
                            labelAlign, "middle", labelColor, 0f, false);
                }
            }
        }
        if (shownRows > 0 && scrollbar != null) {
            scrollbar.render(g, topRow(s, rows.size()), shownRows, rowCount(rows.size()));
        }
    }

    @Override
    boolean scroll(BookScreen s, double ax, double ay, int notches) {
        if (pageKey != null) {
            float[] b = frame.boxAt(s, 0, 0, s.crisp(scale));
            if (b == null) {
                return false;
            }
            int n = Math.max(1, pageCount);
            float x1 = Math.max(x(0), x(n - 1)) + b[2];
            float y1 = Math.max(y(0), y(n - 1)) + b[3];
            if (ax < at[0] || ay < at[1] || ax >= x1 || ay >= y1) {
                return false;
            }
            int total = pages(rows(s).size());
            int to = Mth.clamp(page(s) - notches, 0, total - 1);
            if (to != page(s)) {
                s.set(pageKey, Integer.toString(to));
                s.click(sound);
            }
            return true;
        }
        if (shownRows <= 0) {
            return false;
        }
        boolean overgrid = ax >= at[0] && ay >= at[1] && ax < at[0] + step[0] * columns && ay < at[1] + step[1] * shownRows;
        if (!overgrid && (scrollbar == null || !scrollbar.over(ax, ay))) {
            return false;
        }
        int total = rowCount(rows(s).size());
        s.scrollTo(key, Mth.clamp(s.scrolled(key) - notches, 0, Math.max(0, total - shownRows)));
        return true;
    }

    private Entry under(BookScreen s, double ax, double ay) {
        List<Entry> rows = rows(s);
        int first = first(s, rows.size());
        int last = last(first, rows.size());
        for (int i = first; i < last; i++) {
            if (frame.hitAt(s, ax, ay, x(i - first), y(i - first), s.crisp(scale))) {
                return rows.get(i);
            }
        }
        return null;
    }

    private static String about(String raw, Entry e) {
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < raw.length()) {
            int open = raw.indexOf("${", i);
            int close = open < 0 ? -1 : raw.indexOf('}', open);
            if (close < 0) {
                out.append(raw, i, raw.length());
                break;
            }
            out.append(raw, i, open);
            String field = raw.substring(open + 2, close);
            out.append(field.equals("name") ? e.name : e.field(field));
            i = close + 1;
        }
        return out.toString();
    }

    @Override
    String hoverPart(BookScreen s, double ax, double ay) {
        Entry e = under(s, ax, ay);
        return e == null ? null : e.name;
    }

    @Override
    int click(BookScreen s, double ax, double ay) {
        Entry hit = under(s, ax, ay);
        if (hit == null) {
            return PASS;
        }
        String name = hit.name;
        s.press(this, name);
        if (!go.isEmpty()) {
            go.forEach((k, v) -> s.set(k, about(v, hit)));
            s.click(sound);
            return DONE;
        }
        if (!name.equals(s.get(key))) {
            s.set(key, name);
            clears.forEach(c -> s.set(c, ""));
            s.click(sound);
        }
        return DONE;
    }

    @Override
    void outline(BookScreen s, GuiGraphicsExtractor g) {
        List<Entry> rows = rows(s);
        int first = first(s, rows.size());
        int last = last(first, rows.size());
        for (int i = first; i < last; i++) {
            s.box(g, frame.boxAt(s, x(i - first), y(i - first), s.crisp(scale)));
        }
    }

    @Override
    void domain(List<Entry> entries, Map<String, Set<String>> out) {
        Set<String> vals = out.computeIfAbsent(key, k -> new LinkedHashSet<>());
        vals.add("");
        for (Entry e : entries) {
            if (e.category.equals(category)) {
                vals.add(e.name);
            }
        }
    }

    @Override
    void scales(Set<Float> out) {
        if (captionScale > 0) {
            out.add(captionScale);
        }
    }

    @Override
    void names(Map<String, Set<String>> domain, Set<String> need, Set<String> maybe) {
        frame.names(domain, need, maybe);
        if (selected != null) {
            selected.names(domain, need, maybe);
        }
        if (label != null) {
            label.names(domain, need, maybe);
        }
        for (Mark m : marks) {
            m.sprite.names(domain, need, maybe);
        }
    }
}
