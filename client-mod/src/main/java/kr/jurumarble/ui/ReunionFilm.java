package kr.jurumarble.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** One textured pass, driven by the existing audio clock. No extra render target or readback. */
final class ReunionFilm {
    private ReunionFilm(){}
    private static final RenderPipeline PIPE=PipelinesAccessor.jurumarble$register(
        RenderPipeline.builder(PipelinesAccessor.jurumarble$guiTextured())
            .withLocation(Identifier.parse("jurumarble_ui:pipeline/reunion"))
            .withFragmentShader(Identifier.parse("jurumarble_ui:core/reunion")).build());
    private static final Identifier PROMISE=Identifier.parse("jurumarble_ui:textures/film/promise.png");
    private static final int MEMORY=0, FILM=1, CAMERA=2, CUSTOM=3;

    static void init(){} // Register with the other GUI pipelines before shader preload.

    static void memory(GuiGraphicsExtractor g,GpuTextureView texture,double t){
        draw(g,texture,t,MEMORY);
    }
    static void finale(GuiGraphicsExtractor g,GpuTextureView texture,double t){
        draw(g,texture,t,FILM);
    }
    static void alternate(GuiGraphicsExtractor g,GpuTextureView texture,double t,int frame){
        draw(g,texture,t,CUSTOM+frame-FinaleShots.START[FinaleShots.cut(frame)-1]);
    }
    static void editor(GuiGraphicsExtractor g,GpuTextureView view,int frame,boolean still){
        int data=((still?253:254)<<24)|((CUSTOM+frame)<<16);
        ((GuiBlitInvoker)g).jurumarble$blit(PIPE,view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),18,37,278,297,0,1,0,1,data);
    }
    static void portrait(GuiGraphicsExtractor g,GpuTextureView texture,double t){
        draw(g,texture,t,CAMERA);
        double frame=t*FinaleStream.FPS;
        if(frame<=2045)return;
        double appear=Whorl.ease((frame-2045)/25);
        double fade=Whorl.ease((frame-GroupPhoto.FADE)/(FinaleStream.FRAMES-1-GroupPhoto.FADE));
        int alpha=(int)(255*appear*(1-fade));
        if(alpha<1)return;
        int w=g.guiWidth(),h=g.guiHeight();
        float side=Math.min(w,h);
        var view=Minecraft.getInstance().getTextureManager().getTexture(PROMISE).getTextureView();
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        // Position inside the photo. Matrix units keep the slow lift smooth at every GUI scale.
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(w*.5f,h*.5f+side*(float)(.306+.009*(1-appear)));
        pose.scale(side*.71f/1792f);
        ((GuiBlitInvoker)g).jurumarble$blit(RenderPipelines.GUI_TEXTURED,view,sampler,
            -896,-96,896,96,0,1,0,1,(alpha<<24)|0xffffff);
        pose.popMatrix();
    }
    private static void draw(GuiGraphicsExtractor g,GpuTextureView view,double t,int source){
        int w=g.guiWidth(),h=g.guiHeight();
        float side=Math.min(source==MEMORY?w*(9f/16):w,h);
        float x=w/(2*side),y=h/(2*side);
        // Centered, isotropic screen UVs. Red selects the source, green/blue carry milliseconds.
        int data=0xff000000|(source<<16)|Math.clamp((int)(1000*t),0,65535);
        ((GuiBlitInvoker)g).jurumarble$blit(PIPE,view,
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            0,0,w,h,-x,x,-y,y,data);
    }
}
