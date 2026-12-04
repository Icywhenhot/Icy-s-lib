package icy.lib.client.book;

import icy.lib.IcyBooks;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import icy.lib.IcysLib;
import icy.lib.client.anim.Anim;
import icy.lib.client.draw.Gfx;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Quaternionf;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class BookScreen extends Screen {
    private static final Map<ResourceLocation, Map<String, String>> remembered = new HashMap<>();
    private static final Set<String> overflowWarned = new HashSet<>();
    private static final int OPEN_MS = 220;
    private static final float RISE = 6f;
    private static final int PRESS_MS = 180;
    public static boolean debug;

    final ResourceLocation id;
    Book book;
    final Anim.Lift lift = new Anim.Lift();
    private final Map<String, String> state;
    private final Map<String, List<FormattedCharSequence>> wrapped = new HashMap<>();
    private final long openedAt = Util.getMillis();
    private int k = 1;
    private float unit = 1f;
    private int originX;
    private int originY;
    private double ax;
    private double ay;
    private double wheel;
    private ItemStack tooltip = ItemStack.EMPTY;
    private Component tip;
    private Layer hoverLayer;
    private String hoverPart;
    private final Map<String, Long> pressed = new HashMap<>();
    private final Map<Layer, Integer> drawnAt = new HashMap<>();
    private int frame;
    private int rise;
    private Layer grabbed;

    private BookScreen(Book book) {
        super(Component.empty());
        this.id = book.id;
        this.book = book;
        this.state = new HashMap<>(remembered.getOrDefault(book.id, Map.of()));
    }

    public static void open(ResourceLocation id) {
        Minecraft mc = Minecraft.getInstance();
        Book b = BookLoader.get(id);
        if (b == null) {
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("icys_lib.book.missing", id.toString()), false);
            }
            return;
        }
        mc.setScreen(new BookScreen(b));
    }

    @Override
    protected void init() {
        fit();
    }

    private void fit() {
        Window w = minecraft.getWindow();
        int fbW = w.getWidth();
        int fbH = w.getHeight();
        double gs = w.getGuiScale();
        int step = book.step;
        int cw = book.width + book.bleed[0] + book.bleed[2];
        int ch = book.height + book.bleed[1] + book.bleed[3];
        int pad = (int) Math.ceil(8 * gs);
        int fitK = (int) Math.min((fbW - 2 * pad) / (cw * book.zoom), (fbH - 2 * pad) / (ch * book.zoom));
        int want = (int) Math.ceil(gs * book.size - 1.0e-6);
        k = (want + step - 1) / step * step;
        if (k > fitK) {
            k = fitK / step * step;
        }
        k = Math.max(k, Math.min(step, Math.max(1, fitK)));
        unit = k * book.zoom;
        originX = Math.round((fbW - cw * unit) / 2f + book.bleed[0] * unit);
        originY = Math.round((fbH - ch * unit) / 2f + book.bleed[1] * unit);
    }

    void reloaded(Book fresh) {
        if (fresh == null) {
            onClose();
            return;
        }
        book = fresh;
        wrapped.clear();
        fit();
    }

    Map<String, String> state() {
        return state;
    }

    void grab(Layer l) {
        grabbed = l;
    }

    void entity(GuiGraphics g, LivingEntity e, int[] area, float yaw, float tilt, float fill, float lower, float partial) {
        float gs = (float) minecraft.getWindow().getGuiScale();
        int x0 = Math.round((originX + area[0] * unit) / gs);
        int y0 = Math.round((originY + rise + area[1] * unit) / gs);
        int x1 = Math.round((originX + (area[0] + area[2]) * unit) / gs);
        int y1 = Math.round((originY + rise + (area[1] + area[3]) * unit) / gs);
        float high = Math.max(0.1f, e.getBbHeight() * 1.3f);
        float wide = Math.max(0.1f, e.getBbWidth() * 2.2f);
        int size = Math.max(1, (int) Math.min((y1 - y0) * fill / high, (x1 - x0) * fill / wide));
        Quaternionf camera = new Quaternionf().rotateX(tilt * Mth.DEG_TO_RAD);
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI).mul(camera);
        float drop = lower * unit / gs;
        float body = e.yBodyRot;
        float oldBody = e.yBodyRotO;
        float head = e.yHeadRot;
        float oldHead = e.yHeadRotO;
        float pitch = e.getXRot();
        float oldPitch = e.xRotO;
        var dispatcher = minecraft.getEntityRenderDispatcher();
        Quaternionf oldCamera = dispatcher.cameraOrientation();

        g.flush();
        g.enableScissor(x0, y0, x1, y1);
        g.pose().pushPose();
        try {
            e.yBodyRot = e.yBodyRotO = e.yHeadRot = e.yHeadRotO = 180f + yaw;
            e.setXRot(0f);
            e.xRotO = 0f;
            g.pose().setIdentity();
            g.pose().translate((x0 + x1) / 2f, (y0 + y1) / 2f + e.getBbHeight() * size / 2f + drop, 50);
            g.pose().scale(size, size, -size);
            g.pose().mulPose(pose);
            Lighting.setupForEntityInInventory();
            dispatcher.overrideCameraOrientation(camera.conjugate());
            dispatcher.setRenderShadow(false);
            RenderSystem.runAsFancy(() -> dispatcher.render(e, 0, 0, 0, e.getYRot(), partial,
                    g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT));
            g.flush();
        } finally {
            dispatcher.setRenderShadow(true);
            dispatcher.overrideCameraOrientation(oldCamera);
            Lighting.setupFor3DItems();
            g.pose().popPose();
            g.disableScissor();
            e.yBodyRot = body;
            e.yBodyRotO = oldBody;
            e.yHeadRot = head;
            e.yHeadRotO = oldHead;
            e.setXRot(pitch);
            e.xRotO = oldPitch;
        }
    }

    String raw(String key) {
        return state.get(key);
    }

    String get(String key) {
        return state.getOrDefault(key, "");
    }

    void set(String key, String value) {
        state.put(key, value);
    }

    int scrolled(String key) {
        String raw = state.get("scroll:" + key);
        return raw == null ? 0 : Integer.parseInt(raw);
    }

    void scrollTo(String key, int n) {
        state.put("scroll:" + key, Integer.toString(n));
    }

    String fill(String raw) {
        return Template.fill(raw, this::get);
    }

    String lang(String text, String fallback) {
        String key = fill(text);
        if (fallback != null && !I18n.exists(key)) {
            return fill(fallback);
        }
        return key;
    }

    private static String tag(Layer l, String part) {
        return System.identityHashCode(l) + ":" + part;
    }

    boolean hovered(Layer l, String part) {
        return l == hoverLayer && part.equals(hoverPart);
    }

    float eased(Layer l, String part, boolean on) {
        return lift.get(tag(l, part), on, 1f);
    }

    float toward(Layer l, float target) {
        Integer last = drawnAt.put(l, frame);
        if (last == null || last != frame - 1) {
            lift.drop(tag(l, "bar"));
        }
        return lift.get(tag(l, "bar"), target > 0f, target);
    }

    float settled(Layer l, String part) {
        return lift.peek(tag(l, part));
    }

    void press(Layer l, String part) {
        pressed.put(tag(l, part), Util.getMillis());
    }

    float pressing(Layer l, String part) {
        String t = tag(l, part);
        Long at = pressed.get(t);
        if (at == null) {
            return 0f;
        }
        float f = (Util.getMillis() - at) / (float) PRESS_MS;
        if (f >= 1f) {
            pressed.remove(t);
            return 0f;
        }
        return Mth.sin(f * Mth.PI);
    }

    private void hover() {
        hoverLayer = null;
        hoverPart = null;
        for (int i = book.layers.size() - 1; i >= 0; i--) {
            Layer l = book.layers.get(i);
            if (!l.shown(this)) {
                continue;
            }
            String part = l.hoverPart(this, ax, ay);
            if (part != null) {
                hoverLayer = l;
                hoverPart = part;
                return;
            }
        }
    }

    float snap(float v) {
        return Math.round(v * unit) / unit;
    }

    private void pointer() {
        Window w = minecraft.getWindow();
        double fx = minecraft.mouseHandler.xpos() * w.getWidth() / w.getScreenWidth();
        double fy = minecraft.mouseHandler.ypos() * w.getHeight() / w.getScreenHeight();
        ax = (fx - originX) / unit;
        ay = (fy - originY) / unit;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        pointer();
        frame++;
        lift.beginFrame(0.06f);
        tooltip = ItemStack.EMPTY;
        tip = null;
        IcyBooks.fillState(id, state);
        for (Layer l : book.layers) {
            if (l.shown(this)) {
                l.settle(this);
            }
        }
        hover();

        float gs = (float) minecraft.getWindow().getGuiScale();
        float t = Anim.easeOutCubic((Util.getMillis() - openedAt) / (float) OPEN_MS);
        rise = Math.round((1f - t) * RISE * unit);
        Gfx.push(g);
        Gfx.move(g, originX / gs, (originY + rise) / gs);
        Gfx.scale(g, unit / gs);
        for (Layer l : book.layers) {
            if (l.shown(this)) {
                l.render(this, g);
            }
        }
        if (debug) {
            for (Layer l : book.layers) {
                if (l.shown(this)) {
                    l.outline(this, g);
                }
            }
        }
        Gfx.pop(g);

        if (!tooltip.isEmpty()) {
            Gfx.tooltip(g, font, tooltip, mouseX, mouseY);
        } else if (tip != null) {
            Gfx.tooltip(g, font, tip, mouseX, mouseY);
        }
        if (debug) {
            Gfx.text(g, font, Mth.floor(ax) + ", " + Mth.floor(ay) + "  k=" + k, 4, 4, 0xFFFFFFFF);
        }
    }

    void blit(GuiGraphics g, Piece p, int[] r, float x, float y) {
        blit(g, p, r, x, y, 1f);
    }

    void blit(GuiGraphics g, Piece p, int[] r, float x, float y, float scale) {
        if (r[2] <= 0 || r[3] <= 0) {
            return;
        }
        Gfx.push(g);
        Gfx.move(g, snap(x), snap(y));
        Gfx.scale(g, scale);
        Gfx.blit(g, p.texture, 0, 0, r[0], r[1], r[2], r[3], p.texW, p.texH);
        Gfx.pop(g);
    }

    void stretch(GuiGraphics g, Piece p, int[] r, float x, float y, float width) {
        if (r[2] <= 0 || r[3] <= 0 || width <= 0) {
            return;
        }
        Gfx.push(g);
        Gfx.move(g, snap(x), snap(y));
        Gfx.scale(g, width / r[2], 1f);
        Gfx.blit(g, p.texture, 0, 0, r[0], r[1], r[2], r[3], p.texW, p.texH);
        Gfx.pop(g);
    }

    float crisp(float scale) {
        return Math.max(1, (int) (unit * scale + 1.0e-4f)) / unit;
    }

    float bend(float x, float y, float unit) {
        return Math.round(book.bend.at(x, y) / unit) * unit;
    }

    void item(GuiGraphics g, ItemStack stack, float x, float y, float size, boolean tip) {
        float drawn = 16f * crisp(size / 16f);
        float off = (size - drawn) / 2f;
        Gfx.push(g);
        Gfx.move(g, x + off, y + off);
        Gfx.scale(g, drawn / 16f);
        Gfx.item(g, stack, 0, 0);
        Gfx.pop(g);
        if (tip && ax >= x && ax < x + size && ay >= y && ay < y + size) {
            tooltip = stack;
        }
    }

    void tip(String key, float x, float y, float w, float h) {
        if (ax >= x && ax < x + w && ay >= y && ay < y + h) {
            tip = Component.translatable(key);
        }
    }

    void icon(GuiGraphics g, Piece p, float x, float y, float size) {
        float sc = crisp(size / p.texW);
        float off = (size - p.texW * sc) / 2f;
        blit(g, p, new int[]{0, 0, p.texW, p.texH}, x + off, y + off, sc);
    }

    private List<FormattedCharSequence> wrap(String key, int fw) {
        return wrapped.computeIfAbsent(key + "|" + fw, kk -> font.split(Component.translatable(key), fw));
    }

    private List<FormattedCharSequence> wrap(String key, int fw, int[] notch, float s) {
        if (notch == null) {
            return wrap(key, fw);
        }
        int cut = Math.round((notch[0] + notch[1]) / s);
        return wrapped.computeIfAbsent(key + "|" + fw + "|" + cut + "|" + notch[2], kk -> {
            List<FormattedCharSequence> out = new ArrayList<>();
            for (String para : Component.translatable(key).getString().split("\n", -1)) {
                String line = "";
                for (String word : para.split(" ")) {
                    String next = line.isEmpty() ? word : line + " " + word;
                    int room = out.size() < notch[2] ? fw - cut : fw;
                    if (!line.isEmpty() && font.width(next) > room) {
                        out.add(FormattedCharSequence.forward(line, Style.EMPTY));
                        line = word;
                    } else {
                        line = next;
                    }
                }
                out.add(FormattedCharSequence.forward(line, Style.EMPTY));
            }
            return out;
        });
    }

    int lineCount(String key, int w, float scale) {
        return lineCount(key, w, scale, null);
    }

    float textWidth(String key, float scale) {
        float s = scale > 0 ? scale : book.textScale;
        return font.width(Component.translatable(key)) * s;
    }

    int lineCount(String key, int w, float scale, int[] notch) {
        float s = scale > 0 ? scale : book.textScale;
        return wrap(key, Math.round(w / s), notch, s).size();
    }

    int lineRoom(int h, float scale) {
        float s = scale > 0 ? scale : book.textScale;
        return Math.max(1, Math.round(h / s) / font.lineHeight);
    }

    void text(GuiGraphics g, String key, int x, int y, int w, int h, String align, String valign, Integer color, float scale, boolean bent) {
        text(g, key, x, y, w, h, align, valign, color, scale, bent, null);
    }

    void text(GuiGraphics g, String key, int x, int y, int w, int h, String align, String valign, Integer color, float scale, boolean bent, int[] notch) {
        int count = lineCount(key, w, scale, notch);
        int max = lineRoom(h, scale);
        if (count > max && overflowWarned.add(book.id + " " + key)) {
            IcysLib.LOGGER.warn("text {} in book {} has {} lines, room for {}", key, book.id, count, max);
        }
        text(g, key, x, y, w, h, align, valign, color, scale, bent, 0, notch);
    }

    void text(GuiGraphics g, String key, int x, int y, int w, int h, String align, String valign, Integer color, float scale, boolean bent, int skip, int[] notch) {
        float s = scale > 0 ? scale : book.textScale;
        int fw = Math.round(w / s);
        int fh = Math.round(h / s);
        List<FormattedCharSequence> lines = wrap(key, fw, notch, s);
        int count = Math.min(lines.size() - skip, lineRoom(h, scale));
        int top = valign.equals("middle") ? (fh - count * font.lineHeight + 1) / 2 : 0;
        int col = color != null ? color : book.textColor;
        int[] inks = color == null ? book.wear : null;
        Gfx.push(g);
        Gfx.move(g, x, y);
        Gfx.scale(g, s);
        for (int i = 0; i < count; i++) {
            FormattedCharSequence line = lines.get(skip + i);
            int lw = font.width(line);
            boolean notched = notch != null && skip + i < notch[2];
            int from = notched ? Math.round(notch[0] / s) : 0;
            int room = notched ? fw - from - Math.round(notch[1] / s) : fw;
            int lx = from + switch (align) {
                case "center" -> (room - lw) / 2;
                case "right" -> room - lw;
                default -> 0;
            };
            int ly = top + i * font.lineHeight;
            boolean curve = bent && book.bend.on();
            if (!curve && inks == null) {
                Gfx.text(g, font, line, lx, ly, col, book.textShadow);
                continue;
            }
            float mid = y + (ly + font.lineHeight / 2f) * s;
            int[] cur = {lx};
            int seed = key.hashCode() * 31 + skip + i;
            line.accept((idx, style, cp) -> {
                FormattedCharSequence glyph = FormattedCharSequence.codepoint(cp, style);
                int adv = font.width(glyph);
                int dy = curve ? Math.round(bend(x + (cur[0] + adv / 2f) * s, mid, s) / s) : 0;
                int ink = inks == null ? col : inks[Math.floorMod(Mth.murmurHash3Mixer(seed * 131 + idx), inks.length)];
                Gfx.text(g, font, glyph, cur[0], ly + dy, ink, book.textShadow);
                cur[0] += adv;
                return true;
            });
        }
        Gfx.pop(g);
    }

    void box(GuiGraphics g, float[] r) {
        if (r == null) {
            return;
        }
        int x0 = Math.round(r[0] * unit);
        int y0 = Math.round(r[1] * unit);
        int x1 = Math.round((r[0] + r[2]) * unit);
        int y1 = Math.round((r[1] + r[3]) * unit);
        int col = 0xFFFF40FF;
        Gfx.push(g);
        Gfx.scale(g, 1f / unit);
        Gfx.fill(g, x0, y0, x1, y0 + 1, col);
        Gfx.fill(g, x0, y1 - 1, x1, y1, col);
        Gfx.fill(g, x0, y0, x0 + 1, y1, col);
        Gfx.fill(g, x1 - 1, y0, x1, y1, col);
        Gfx.pop(g);
    }

    void click(String sound) {
        if (sound == null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
            return;
        }
        SoundEvent evt = SoundEvent.createVariableRangeEvent(ResourceLocation.parse(sound));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(evt, 1f));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        pointer();
        for (int i = book.layers.size() - 1; i >= 0; i--) {
            Layer l = book.layers.get(i);
            if (l.shown(this) && l.click(this, ax, ay) != Layer.PASS) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (grabbed != null && button == 0) {
            float gs = (float) minecraft.getWindow().getGuiScale();
            grabbed.drag(this, dx * gs / unit);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        grabbed = null;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        wheel += scrollY;
        int notches = (int) wheel;
        wheel -= notches;
        if (notches == 0) {
            return false;
        }
        pointer();
        for (int i = book.layers.size() - 1; i >= 0; i--) {
            Layer l = book.layers.get(i);
            if (l.shown(this) && l.scroll(this, ax, ay, notches)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (FabricLoader.getInstance().isDevelopmentEnvironment() && keyCode == GLFW.GLFW_KEY_R) {
            BookLoader.reloadNow();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        remembered.put(id, new HashMap<>(state));
    }
}
