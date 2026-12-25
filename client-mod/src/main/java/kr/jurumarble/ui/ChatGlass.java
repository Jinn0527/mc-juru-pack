package kr.jurumarble.ui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** The only scene-dependent material in the HUD. Copy the visible chat rectangle on the GPU. */
public final class ChatGlass {
    private static final RenderPipeline PIPE = PipelinesAccessor.jurumarble$register(
        RenderPipeline.builder(PipelinesAccessor.jurumarble$guiTextured())
            .withLocation(Identifier.parse("jurumarble_ui:pipeline/chat"))
            .withFragmentShader(Identifier.parse("jurumarble_ui:core/chat")).build());
    private static final Identifier MASK = Identifier.parse("jurumarble_ui:textures/gui/sprites/hud/frost.png");
    private static TextureTarget crop;
    private static int left, bottom;
    private static long nextSample;
    private static boolean request;
    private static Object world;
    private ChatGlass() {}

    static void release() {
        if (crop != null) crop.destroyBuffers();
        crop = null;
        world = null;
        request = false;
        nextSample = 0;
    }

    public static void afterWorld() {
        if (!request || crop == null) return;
        request = false;
        var main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (left+crop.width > main.width || bottom+crop.height > main.height) return;
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            main.getColorTexture(), crop.getColorTexture(), 0, 0, 0, left, bottom, crop.width, crop.height);
        nextSample = System.nanoTime()+33_333_333L;
    }

    static void beginFrame() {
        if (crop != null && (GlassHud.mode != 1 || world != Minecraft.getInstance().level)) release();
    }

    // Coordinates are in GUI units before any nested text scaling.
    public static void background(GuiGraphicsExtractor g,int x,int y,int w,int h,int alpha) {
        if (GlassHud.mode != 1) {
            GlassHud.surface(g,x,y,w,h,((alpha*213/255)<<24)|0x201f37);
            return;
        }
        var mc=Minecraft.getInstance();
        var main=mc.gameRenderer.mainRenderTarget();
        int scale=(int)mc.getWindow().getGuiScale();
        int pw=w*scale, ph=h*scale;
        int sx=x*scale, sy=main.height-(y+h)*scale;
        if (pw<1 || ph<1 || sx<0 || pw>main.width || ph>main.height || mc.level==null) {
            shape(g, x,y,w,h,5,alpha,null);
            return;
        }
        sx=Math.clamp(sx,0,main.width-pw);
        sy=Math.clamp(sy,0,main.height-ph);
        if (crop==null || crop.width!=pw || crop.height!=ph) {
            release();
            crop=new TextureTarget("Juru Chat",pw,ph,GpuFormat.RGBA8_UNORM,null);
            world=mc.level;
        }
        request = sx!=left || sy!=bottom || System.nanoTime()>=nextSample;
        left=sx;
        bottom=sy;
        shape(g,x,y,w,h,0,alpha,crop.getColorTextureView());
    }

    public static void inset(GuiGraphicsExtractor g,int x,int y,int w,int h,int alpha) {
        if (GlassHud.mode==2) GlassHud.surface(g,x,y,w,h,((alpha/8)<<24)|0xffffff);
        else shape(g,x,y,w,h,1,alpha,null);
    }
    public static void key(GuiGraphicsExtractor g,int x,int y,int w,int alpha) {
        shape(g,x,y,w,14,2,alpha,null);
    }
    public static void icon(GuiGraphicsExtractor g,int x,int y,int alpha) {
        shape(g,x,y,11,11,4,alpha,null);
    }
    public static void head(GuiGraphicsExtractor g,Identifier texture,int x,int y,int size,int alpha) {
        var view=Minecraft.getInstance().getTextureManager().getTexture(texture).getTextureView();
        shape(g,x,y,size,size,3,alpha,view);
    }
    private static void shape(GuiGraphicsExtractor g,int x,int y,int w,int h,int kind,int alpha,GpuTextureView view) {
        if (view==null) view=Minecraft.getInstance().getTextureManager().getTexture(MASK).getTextureView();
        int style=(alpha<<24)|(kind<<16);
        ((GuiBlitInvoker)g).jurumarble$blit(PIPE,view,
            RenderSystem.getSamplerCache().getClampToEdge(kind==3 ? FilterMode.NEAREST : FilterMode.LINEAR),
            x,y,x+w,y+h,-1,1,-1,1,style);
    }
}
