package kr.jurumarble.ui;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import kr.jurumarble.ui.mixin.BlockModelBoundsAccessor;
import kr.jurumarble.ui.mixin.ItemLayerAccessor;
import kr.jurumarble.ui.mixin.ItemLayersAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Display work in the village. Only validated block bounds survive the end of a frame. */
public final class VillageDisplays {
    private VillageDisplays() {}
    private static final IdentityHashMap<Display, Entry> entries = new IdentityHashMap<>();
    private static final ArrayList<Entry> captured = new ArrayList<>();
    private static Object level, models;
    private static Thread owner;
    private static int frame;
    private static boolean main, shadows;
    static int candidates, mounted, prepared, shadowRequests, reused, mainCulled, shadowCulled;

    private static final class Entry {
        DisplayEntityRenderState state;
        Object content;
        int tick, seen;
        float partial;
        AABB bounds;
        Display.RenderState transform;
        Entity anchor;
        double x, y, z;

        boolean matches(Display d) {
            return d.getVehicle() == anchor && d.renderState() == transform && content == contentOf(d)
                && x == d.getX() && y == d.getY() && z == d.getZ();
        }
    }

    private static Object contentOf(Display d) {
        if (d instanceof Display.BlockDisplay b) return b.blockRenderState();
        if (d instanceof Display.ItemDisplay i) return i.itemRenderState();
        if (d instanceof Display.TextDisplay t) return t.textRenderState();
        return null;
    }

    static void begin(Minecraft mc) {
        finish();
        var set = mc.getModelManager().getBlockModelSet();
        if (level != mc.level || models != set) {
            reset();
            level = mc.level;
            models = set;
        }
        owner = Thread.currentThread();
        frame++;
        if ((frame & 127) == 0) entries.values().removeIf(e -> frame - e.seen > 128);
        clearCounts();
    }

    public static void finish() {
        owner = null;
        main = shadows = false;
        for (int i = 0; i < captured.size(); i++) captured.get(i).state = null;
        captured.clear();
    }

    static void reset() {
        finish();
        entries.clear();
        level = models = null;
        clearCounts();
    }

    private static void clearCounts() {
        candidates = mounted = prepared = shadowRequests = 0;
        reused = mainCulled = shadowCulled = 0;
    }

    public static void mainPass(boolean value) { main = value && owner == Thread.currentThread(); }
    public static void shadowPass(boolean value) { shadows = value && owner == Thread.currentThread(); }

    private static boolean atRest(Display d) {
        return d.getX() == d.xOld && d.getY() == d.yOld && d.getZ() == d.zOld
            && !d.isCurrentlyGlowing() && !SanctuaryMotion.controls(d);
    }

    // /가구 uses an empty BlockDisplay as the anchor. Its children have independent
    // world transforms. Never infer their visibility from the anchor's position.
    static boolean stationary(Display d) {
        if (d.isVehicle() || !atRest(d) || d.hasCustomName() || d.displayFireAnimation() || d.isInvisible())
            return false;
        Entity anchor = d.getVehicle();
        return anchor == null || (anchor instanceof Display.BlockDisplay base
            && base.getClass() == Display.BlockDisplay.class && !base.isPassenger()
            && base.level() == d.level() && atRest(base));
    }

    /** Always use the frustum supplied by this pass. A shadow caster can be off screen. */
    public static boolean visible(Entity entity, Frustum frustum) {
        if ((!main && !shadows) || owner != Thread.currentThread() || !(entity instanceof Display.BlockDisplay d)
            || d.affectedByCulling() || d.level() != level) return true;
        Entry e = entries.get(d);
        if (e == null || e.bounds == null || !e.matches(d) || !stationary(d)) return true;
        e.seen = frame;
        if (frustum.isVisible(e.bounds)) return true;
        if (shadows) shadowCulled++; else mainCulled++;
        return false;
    }

    private static boolean simple(Display d, DisplayEntityRenderState s) {
        if (s.renderState == null || s.renderState != d.renderState() || s.interpolationProgress != 1f
            || s.nameTag != null || s.leashStates != null || s.shadowRadius != 0f || s.appearsGlowing()
            || s.passengerOffset != null || !stationary(d)) return false;
        if (d.getClass() == Display.BlockDisplay.class && s instanceof BlockDisplayEntityRenderState b)
            return b.blockModel instanceof BlockModelBoundsAccessor m && m.jurumarble$specialRenderer() == null;
        if (d.getClass() == Display.ItemDisplay.class && s instanceof ItemDisplayEntityRenderState item
            && !item.item.isAnimated() && item.item instanceof ItemLayersAccessor layers) {
            var data = layers.juru$layers();
            int n = layers.juru$activeLayerCount();
            for (int i = 0; i < n; i++) {
                if (!(data[i] instanceof ItemLayerAccessor a) || a.juru$specialRenderer() != null) return false;
            }
            return n > 0;
        }
        return d.getClass() == Display.TextDisplay.class && s instanceof TextDisplayEntityRenderState;
    }

    public static void capture(Entity entity, float partial, EntityRenderState state) {
        if (!main || owner != Thread.currentThread() || !(entity instanceof Display d)
            || !(state instanceof DisplayEntityRenderState s) || d.level() != level) return;
        candidates++;
        if (d.isPassenger()) mounted++;
        if (!simple(d, s)) {
            entries.remove(d);
            return;
        }
        prepared++;
        Entry e = entries.computeIfAbsent(d, unused -> new Entry());
        if (!e.matches(d)) {
            e.anchor = d.getVehicle();
            e.content = contentOf(d);
            e.transform = d.renderState();
            e.x = d.getX(); e.y = d.getY(); e.z = d.getZ();
            e.bounds = d instanceof Display.BlockDisplay block && s instanceof BlockDisplayEntityRenderState b
                ? DisplayBounds.bounds(block, b) : null;
        }
        e.seen = frame;
        e.tick = d.tickCount;
        e.partial = partial;
        if (e.state == null) captured.add(e);
        e.state = s;
    }

    /** Called only after Iris's own visibility, section and distance checks. */
    public static EntityRenderState forShadow(Entity entity, float partial) {
        if (!shadows || owner != Thread.currentThread() || !(entity instanceof Display d) || d.level() != level)
            return null;
        shadowRequests++;
        Entry e = entries.get(d);
        if (e == null || e.state == null || e.seen != frame || e.tick != d.tickCount
            || e.partial != partial || !e.matches(d) || !stationary(d)) return null;
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        if (e.state.cameraXRot != camera.xRot() || e.state.cameraYRot != camera.yRot()
            || e.state.entityYRot != d.getYRot(partial) || e.state.entityXRot != d.getXRot(partial)) return null;
        reused++;
        return e.state;
    }
}
