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

/** One independent GPU crop per visible panel. Nested controls share the backplate. */
public final class ChatGlass {
    private static final RenderPipeline PIPE = PipelinesAccessor.jurumarble$register(
        RenderPipeline.builder(PipelinesAccessor.jurumarble$guiTextured())
            .withLocation(Identifier.parse("jurumarble_ui:pipeline/chat"))
            .withFragmentShader(Identifier.parse("jurumarble_ui:core/chat")).build());
    private static final Identifier MASK = Identifier.parse("jurumarble_ui:textures/gui/sprites/hud/frost.png");
    private ChatGlass() {}

    enum Pane {
        CHAT(0), BOARD(6), RANK(7), MINI(7);
        final int kind;
        TextureTarget crop;
        int left, bottom;
        long nextSample, lastUse;
        boolean request;
        Pane(int kind) { this.kind=kind; }

        void release() {
            if (crop!=null) crop.destroyBuffers();
            crop=null;
            request=false;
            nextSample=0;
        }

        void copy(long now) {
            if (!request || crop==null) return;
            request=false;
            var main=Minecraft.getInstance().gameRenderer.mainRenderTarget();
            if (left+crop.width>main.width || bottom+crop.height>main.height) return;
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                main.getColorTexture(),crop.getColorTexture(),0,0,0,left,bottom,crop.width,crop.height);
            nextSample=now+33_333_333L;
        }

        void draw(GuiGraphicsExtractor g,int x,int y,int w,int h,int alpha) {
            var mc=Minecraft.getInstance();
            var main=mc.gameRenderer.mainRenderTarget();
            // HUD scaling and the board's letterbox transform are independent of GUI scale.
            var m=g.pose();
            float scale=(float)mc.getWindow().getGuiScale();
            int pw=Math.round(w*m.m00()*scale), ph=Math.round(h*m.m11()*scale);
            if (pw<1 || ph<1 || pw>main.width || ph>main.height || mc.level==null) {
                shape(g,x,y,w,h,5,alpha,null);
                return;
            }
            int sx=Math.clamp(Math.round((m.m20()+x*m.m00())*scale),0,main.width-pw);
            int sy=Math.clamp(main.height-Math.round((m.m21()+y*m.m11())*scale)-ph,0,main.height-ph);
            if (crop==null || crop.width!=pw || crop.height!=ph) {
                release();
                crop=new TextureTarget("Juru "+name(),pw,ph,GpuFormat.RGBA8_UNORM,null);
            }
            lastUse=System.nanoTime();
            request=sx!=left || sy!=bottom || lastUse>=nextSample;
            left=sx;
            bottom=sy;
            shape(g,x,y,w,h,kind,alpha,crop.getColorTextureView());
        }
    }
    private static final Pane[] PANES=Pane.values();
    private static Object world;

    static void release() {
        for (var pane:PANES) pane.release();
        world=null;
    }

    public static void afterWorld() {
        long now=System.nanoTime();
        for (var pane:PANES) pane.copy(now);
    }

    static void beginFrame() {
        var level=Minecraft.getInstance().level;
        if (world!=level || GlassHud.mode!=1) {
            if (world!=null) release();
            world=GlassHud.mode==1 ? level : null;
        }
        long now=System.nanoTime();
        for (var pane:PANES) if (pane.crop!=null && now-pane.lastUse>5_000_000_000L) pane.release();
    }

    public static void background(GuiGraphicsExtractor g,int x,int y,int w,int h,int alpha) {
        if (GlassHud.mode!=1) GlassHud.surface(g,x,y,w,h,((alpha*213/255)<<24)|0x201f37);
        else Pane.CHAT.draw(g,x,y,w,h,alpha);
    }

    enum Tint { MIST, TILE, BLUE, MINT, HONEY, ROSE, TURN, NEXT, BUTTON, HOVER, LILAC, WELL }
    static void lens(GuiGraphicsExtractor g,int x,int y,int w,int h,Tint tint) {
        shape(g,x,y,w,h,10+tint.ordinal(),255,null);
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
