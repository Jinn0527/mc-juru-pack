package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

final class SeedCard {
    private static final Identifier ART=Identifier.parse("jurumarble_ui:textures/seed_card.png");
    private record Found(int count,int total) implements CustomPacketPayload {
        static final Type<Found> ID=new Type<>(Identifier.parse("juru:seed_found"));
        public Type<Found> type(){return ID;}
        static Found read(FriendlyByteBuf b){return new Found(b.readInt(),b.readInt());}
        void write(FriendlyByteBuf b){b.writeInt(count).writeInt(total);}
    }
    private static Found progress;
    private static long started;
    static void init(){
        PayloadTypeRegistry.clientboundPlay().register(Found.ID,CustomPacketPayload.codec(Found::write,Found::read));
        ClientPlayNetworking.registerGlobalReceiver(Found.ID,(p,c)->{
            if(p.count<1||p.count>p.total||p.total>256)return;
            progress=p;
            started=System.nanoTime();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->c.execute(()->progress=null));
        HudElementRegistry.addLast(Found.ID.id(),(g,dt)->draw(g));
    }
    private static void label(GuiGraphicsExtractor g,String s,int y,float size,int color){
        var font=Minecraft.getInstance().font;
        g.pose().pushMatrix();
        g.pose().translate(0,y);
        g.pose().scale(size,size);
        g.text(font,s,-font.width(s)/2,0,color,true);
        g.pose().popMatrix();
    }
    private static void draw(GuiGraphicsExtractor g){
        if(progress==null)return;
        float t=(System.nanoTime()-started)/1e9f;
        if(t>=3.6f){progress=null;return;}
        float k=Math.clamp(Math.min(t/.26f,(3.6f-t)/.38f),0f,1f);
        k=k*k*(3-2*k);
        int alpha=(int)(255*k)<<24;
        if(k<.03f)return;
        float scale=Math.min(.52f,g.guiHeight()*.39f/440);
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth()+100*scale-k*(212*scale+12),g.guiHeight()*.45f);
        g.pose().scale(scale,scale);
        // Keep the supplied illustration and frame, replacing the printed sample counters.
        int tint=alpha|0xffffff;
        g.blit(RenderPipelines.GUI_TEXTURED,ART,-88,-180,52f,60f,176,316,176,316,284,488,tint);
        for(int x:new int[]{-88,66})
            g.blit(RenderPipelines.GUI_TEXTURED,ART,x,136,140f+x,376f,22,63,22,63,284,488,tint);
        g.blit(RenderPipelines.GUI_TEXTURED,ART,-88,199,52f,439f,176,21,176,21,284,488,tint);
        g.blit(RenderPipelines.GUI_TEXTURED,ART,-66,136,74f,369f,132,32,132,7,284,488,tint);
        g.fill(-66,168,66,199,alpha|0x07132a);
        int n=progress.count,total=progress.total;
        label(g,n==total?"모코코 수집 완료":"모코코 발견!",-217,2.7f,alpha|0xffebac);
        label(g,(100*n/total)+"%",140,2.8f,tint);
        label(g,"("+n+"/"+total+")",175,2.1f,alpha|0xc9edff);
        g.pose().popMatrix();
    }
}
