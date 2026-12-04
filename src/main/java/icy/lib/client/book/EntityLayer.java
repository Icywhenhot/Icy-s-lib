package icy.lib.client.book;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import icy.lib.IcyBooks;
import icy.lib.IcysLib;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashSet;
import java.util.Set;

class EntityLayer extends Layer {
    private static final long TICK_MS = 50;
    private static final int MAX_CATCH_UP = 5;
    private static final float DEGREES_PER_PIXEL = 1.2f;

    private final int[] area;
    private final String entity;
    private final Identifier preview;
    private final float yaw;
    private final float tilt;
    private final float fill;
    private final float lower;
    private final Set<String> broken = new HashSet<>();
    private LivingEntity shown;
    private String shownId;
    private long lastTick;
    private float turn;

    EntityLayer(JsonObject o) {
        super(o);
        this.area = Json.ints(o, "area", 4, null);
        if (area == null) {
            throw new JsonParseException("entity needs an area");
        }
        this.entity = GsonHelper.getAsString(o, "entity");
        String styler = GsonHelper.getAsString(o, "preview", null);
        this.preview = styler == null ? null : Identifier.tryParse(styler);
        this.yaw = GsonHelper.getAsFloat(o, "yaw", -30f);
        this.tilt = GsonHelper.getAsFloat(o, "tilt", 10f);
        this.fill = GsonHelper.getAsFloat(o, "fill", 0.85f);
        this.lower = GsonHelper.getAsFloat(o, "lower", 0f);
    }

    private LivingEntity made(String id) {
        if (id.equals(shownId)) {
            return shown;
        }
        shownId = id;
        shown = null;
        turn = 0f;
        lastTick = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || broken.contains(id)) {
            return null;
        }
        Identifier rl = Identifier.tryParse(id);
        EntityType<?> type = rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).orElse(null);
        if (type == null) {
            fail(id, "unknown entity type", null);
            return null;
        }
        try {
            Entity e = type.create(mc.level, EntitySpawnReason.LOAD);
            if (!(e instanceof LivingEntity living)) {
                fail(id, "not a living entity", null);
                return null;
            }
            living.setId(-1);
            living.setOnGround(true);
            living.setCustomNameVisible(false);
            shown = living;
        } catch (RuntimeException ex) {
            fail(id, "could not be built", ex);
        }
        return shown;
    }

    private void fail(String id, String why, Exception ex) {
        broken.add(id);
        if (ex == null) {
            IcysLib.LOGGER.warn("book preview {}: {}", id, why);
        } else {
            IcysLib.LOGGER.warn("book preview {}: {}", id, why, ex);
        }
    }

    @Override
    void render(BookScreen s, GuiGraphicsExtractor g) {
        String id = s.fill(entity);
        LivingEntity e = made(id);
        if (e == null) {
            return;
        }
        IcyBooks.Preview p = preview == null ? null : IcyBooks.preview(preview);
        long now = Util.getMillis();
        long tick = now / TICK_MS;
        if (lastTick == 0) {
            lastTick = tick;
        }
        int steps = (int) Math.min(tick - lastTick, MAX_CATCH_UP);
        lastTick = tick;
        try {
            for (int i = 0; i < steps; i++) {
                e.tickCount++;
                if (p != null) {
                    p.tick(e, s.state());
                }
            }
            if (p != null) {
                p.style(e, s.state());
            }
            s.entity(g, e, area, yaw + turn, tilt, fill, lower, (now % TICK_MS) / (float) TICK_MS);
        } catch (RuntimeException ex) {
            fail(id, "could not be drawn", ex);
            shown = null;
        }
    }

    private boolean inside(double ax, double ay) {
        return ax >= area[0] && ay >= area[1] && ax < area[0] + area[2] && ay < area[1] + area[3];
    }

    @Override
    int click(BookScreen s, double ax, double ay) {
        if (!inside(ax, ay) || shown == null) {
            return PASS;
        }
        s.grab(this);
        return BLOCK;
    }

    @Override
    void drag(BookScreen s, double dx) {
        turn -= (float) dx * DEGREES_PER_PIXEL;
    }

    @Override
    void outline(BookScreen s, GuiGraphicsExtractor g) {
        s.box(g, new float[]{area[0], area[1], area[2], area[3]});
    }
}
