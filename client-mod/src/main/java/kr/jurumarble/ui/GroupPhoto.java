package kr.jurumarble.ui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Local, pre-HUD copy of the shared camera. No player screenshots travel over the network. */
final class GroupPhoto {
    static final int PREVIEW=0x10000000, SHUTTER=0x30000000, MASK=0x0fffffff;
    static final int OPEN_END=126, RETURN=2003, FADE=2172;
    private static final Identifier CAPTION=Identifier.parse("jurumarble_ui:textures/film/reunion.png");
    private TextureTarget target;
    private int take,frames;
    boolean acknowledged,ready;
    boolean active(){return take!=0;}
    boolean exposed(){return frames>=2;}
    int receipt(){return PREVIEW|take;}
    int shutter(){return SHUTTER|take;}
    void reset(int next){
        take=next;
        frames=0;
        acknowledged=ready=false;
        if(target!=null){target.destroyBuffers();target=null;}
    }
    // Refresh only while composing. The start cue freezes the last completed preview,
    // so a click cannot capture the first video frame, the hotbar or the pose menu.
    void preview(){
        var main=Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if(main.width<=0||main.height<=0)return;
        if(target==null||target.width!=main.width||target.height!=main.height){
            if(target!=null)target.destroyBuffers();
            target=new TextureTarget("juru_family_photo",main.width,main.height,GpuFormat.RGBA8_UNORM,null);
        }
        target.copyColorFrom(main);
        frames++;
    }
    private static void corners(GuiGraphicsExtractor g,int x,int y,int size){
        int gap=Math.max(2,size*52/1280),len=Math.max(3,size*66/1280),line=Math.max(1,size/320);
        for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
            int u=x+(a<0?gap:size-gap),v=y+(b<0?gap:size-gap);
            g.fill(u,v,u-a*len,v-b*line,0xd2edf0ff);
            g.fill(u,v,u-a*line,v-b*len,0xd2edf0ff);
        }
    }
    void guides(GuiGraphicsExtractor g){
        int w=g.guiWidth(),h=g.guiHeight(),s=Math.min(w,h),x=(w-s)/2,y=(h-s)/2;
        g.fill(0,0,x,h,0xcd090910);g.fill(x+s,0,w,h,0xcd090910);
        g.fill(0,0,w,y,0xcd090910);g.fill(0,y+s,w,h,0xcd090910);
        corners(g,x,y,s);
        String prompt=ready?"kimkc35 · S0NN3T   좌클릭으로 촬영":"단체사진 준비 중";
        var font=Minecraft.getInstance().font;
        int half=font.width(prompt)/2+5;
        g.fill(w/2-half,y+7,w/2+half,y+22,0xb4151119);
        g.centeredText(font,prompt,w/2,y+10,ready?0xffffdf92:0xffeee9df);
    }
    void draw(GuiGraphicsExtractor g,int frame,int decoded){
        // Keep the real opening on screen even if the film decoder is still catching up.
        if(decoded>=OPEN_END && frame<RETURN)return;
        int w=g.guiWidth(),h=g.guiHeight(),side=Math.min(w,h),inset=side/18;
        int x=(w-side)/2+inset,y=(h-side)/2+inset,size=side-2*inset;
        float s=Math.min(target.width,target.height);
        float u=(1-s/target.width)*.5f,v=(1-s/target.height)*.5f;
        ((GuiBlitInvoker)g).jurumarble$blit(CamScreen.FEED,target.getColorTextureView(),
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),x,y,x+size,y+size,u,1-u,1-v,v,-1);
        int elapsed=frame>=RETURN?frame-RETURN:frame;
        if(elapsed<9){
            double t=(9-elapsed)/9.;
            g.fill(x,y,x+size,y+size,((int)((frame>=RETURN?112:153)*t*t)<<24)|0xfff9eb);
        }
        corners(g,x,y,size);
        if(frame>2045){
            int width=side*1024/1440,height=Math.max(1,width/8);
            int alpha=Math.min(255,(frame-2045)*255/18);
            g.blit(RenderPipelines.GUI_TEXTURED,CAPTION,(w-width)/2,(h-side)/2+side*1218/1440,
                0f,0f,width,height,1024,128,1024,128,(alpha<<24)|0xffffff);
        }
        if(frame>=FADE){
            double a=Math.clamp((frame-FADE)/47.,0,1);
            g.fill(0,0,w,h,(int)(255*a*a*(3-2*a))<<24);
        }
    }
}
