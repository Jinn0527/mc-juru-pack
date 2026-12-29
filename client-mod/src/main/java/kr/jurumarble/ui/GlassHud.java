package kr.jurumarble.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import java.nio.file.*;
import java.io.IOException;
import java.util.Properties;

public final class GlassHud {
    private static final Identifier FROST = Identifier.parse("jurumarble_ui:hud/frost");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("juru-hud.properties");
    static final String[] NAMES = {"기존", "글래스", "경량"};
    static int mode = 1;
    public static boolean shortChat, large, mirror, still;
    public static boolean turnHelp=true, reduceMotion, victoryCamera=true, compact;
    static KeyMapping edit;

    static void init() {
        net.fabricmc.fabric.api.resource.v1.ResourceLoader.get(net.minecraft.server.packs.PackType.CLIENT_RESOURCES)
                .registerReloadListener(Identifier.parse("jurumarble_ui:hud_cache"),
                        (net.minecraft.server.packs.resources.ResourceManagerReloadListener) manager -> clearLayout());
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler,mc) -> mc.execute(GlassHud::clearLayout));
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ChatGlass.release());
        Properties p = new Properties();
        if (Files.exists(FILE)) try (var stream = Files.newInputStream(FILE)) {
            p.load(stream);
            mode(Integer.parseInt(p.getProperty("mode", "1")));
            shortChat = Boolean.parseBoolean(p.getProperty("short"));
            large = Boolean.parseBoolean(p.getProperty("large"));
            mirror = Boolean.parseBoolean(p.getProperty("mirror"));
            still = Boolean.parseBoolean(p.getProperty("still"));
            turnHelp = Boolean.parseBoolean(p.getProperty("turnHelp", "true"));
            reduceMotion = Boolean.parseBoolean(p.getProperty("reduceMotion"));
            victoryCamera = Boolean.parseBoolean(p.getProperty("victoryCamera", "true"));
            compact = Boolean.parseBoolean(p.getProperty("compact"));
        } catch (IOException | IllegalArgumentException ignored) {}
        edit = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.glass", InputConstants.KEY_M, AdminKey.cat));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (edit.consumeClick()) {
                if (mc.player != null && mc.gui.screen() == null && !GlassMeter.running()) mc.gui.setScreen(new GlassMenu());
            }
        });
    }
    private static void clearLayout() {
        GlassText.clear();
        ChatRows.clear();
        SulHud.clearLayout();
    }
    static boolean save() {
        var p = new Properties();
        p.setProperty("mode", "" + mode);
        p.setProperty("short", "" + shortChat);
        p.setProperty("large", "" + large);
        p.setProperty("mirror", "" + mirror);
        p.setProperty("still", "" + still);
        p.setProperty("turnHelp", "" + turnHelp);
        p.setProperty("reduceMotion", "" + reduceMotion);
        p.setProperty("victoryCamera", "" + victoryCamera);
        p.setProperty("compact", "" + compact);
        try (var stream = Files.newOutputStream(FILE)) {
            p.store(stream, "Juru HUD");
            return true;
        } catch (IOException e) { return false; }
    }
    static void mode(int value) {
        boolean wasActive = active();
        mode = Math.clamp(value, 0, 2);
        if (wasActive != active()) {
            var mc = Minecraft.getInstance();
            if (mc != null && mc.level != null) mc.gui.hud.getChat().rescaleChat();
        }
    }
    static boolean liquid() { return mode==1; }
    public static boolean hideOverlays() {
        if (!liquid()) return false;
        var screen = Minecraft.getInstance().gui.screen();
        return screen instanceof BoardScreen || (screen instanceof UiScreen ui && "cosmetic".equals(ui.windowId()));
    }
    public static boolean active() { return mode != 0; }

    // Leave space beside the hotbar at common desktop scales.
    public static int chatWidth(int width) {
        return Math.clamp(width/2-109, 188, 268);
    }

    public static int historyHeight(int width) {
        return chatWidth(width) * 55 / 100;
    }

    // The atlas stretches the middle of a white rounded mask. No world texture,
    // extra render pass or framebuffer allocation is needed for either preset.
    public static void surface(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        if (mode == 2) {
            g.fill(x+1,y,x+w-1,y+h,color);
            return;
        }
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, FROST, x,y,w,h,color);
    }

    private static final Identifier HOTBAR = Identifier.parse("jurumarble_ui:hud/hotbar");
    private static final Identifier SELECTED = Identifier.parse("jurumarble_ui:hud/selected");

    public static void hotbar(GuiGraphicsExtractor g,int x,int y,int w,int h) {
        if (liquid() && w==182 && h==22) {
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,HOTBAR,x-3,y-3,188,25);
            return;
        }
        card(g,x-3,y-3,w+6,h+3);
        for (int i=1;i<9;i++) g.fill(x+20*i,y+3,x+20*i+1,y+18,0x25ffffff);
    }

    public static void selectedSlot(GuiGraphicsExtractor g, int x, int y) {
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,SELECTED,x,y,19,20,0xe62c2e35);
    }

    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int style, int alpha) {
        int color = switch(style) {
            case 1 -> 0x997c674f;
            case 2 -> 0xfff6d7a2;
            case 3 -> 0x26ffffff;
            default -> 0xc92c2e35;
        };
        surface(g,x,y,w,h,(color & 0xffffff) | (((color >>> 24)*alpha/255)<<24));
    }
    public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panel(g,x,y,w,h,0,255);
    }
}
