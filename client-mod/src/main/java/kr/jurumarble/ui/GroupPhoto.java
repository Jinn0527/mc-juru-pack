package kr.jurumarble.ui;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Local, pre-HUD copy of the shared camera. No player screenshots travel over the network. */
final class GroupPhoto {
    static final int PREVIEW=0x10000000, SHUTTER=0x30000000, MASK=0x0fffffff;
    static final int OPEN_END=126, RETURN=2003, FADE=2172;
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
    static void corners(GuiGraphicsExtractor g,int x,int y,int size){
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
    // Never expose the placeholder at either end, including during a slow opening decode.
    GpuTextureView frame(int frame,int decoded){
        return decoded<OPEN_END || frame>=RETURN ? target.getColorTextureView() : null;
    }
}
