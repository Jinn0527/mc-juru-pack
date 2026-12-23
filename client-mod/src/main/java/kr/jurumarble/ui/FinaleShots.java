package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

/** 엔딩 2~24번 컷을 서버가 보낸 사진으로 덮는다. 없거나 못 읽은 컷은 아래의 영상이 그대로 보인다. */
final class FinaleShots {
    static final int FIRST=2, LAST=24, MAX_SIDE=1440, MAX_BYTES=1<<20;
    /** 컷별 시작 프레임. docs/photo-finale/finale-cuts.tsv 와 같다. [0]이 1번 컷. */
    static final int[] START={0,126,189,252,314,378,437,502,553,590,628,688,749,810,859,915,
        970,1022,1084,1174,1320,1508,1647,1800,2003};

    /** slot 0 = 모두 비우고 새로 시작. 그 밖에는 slot번 컷 JPEG의 offset 위치 조각. */
    record Part(int slot,int total,int offset,byte[] data) implements CustomPacketPayload {
        static final Type<Part> ID=new Type<>(Identifier.parse("juru:shots"));
        public Type<Part> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeInt(slot);b.writeInt(total);b.writeInt(offset);b.writeBytes(data);}
        static Part read(FriendlyByteBuf b){
            int slot=b.readInt(),total=b.readInt(),offset=b.readInt();
            var data=new byte[b.readableBytes()];
            b.readBytes(data);
            return new Part(slot,total,offset,data);
        }
    }
    private record Image(ByteBuffer pixels,int side){
        void free(){STBImage.stbi_image_free(pixels);}
    }

    private static final Identifier ID=Identifier.parse("jurumarble:finale_shot");
    private final byte[][] jpegs=new byte[LAST+1][];
    private final int[] filled=new int[LAST+1];
    private final CompletableFuture<?>[] decoding=new CompletableFuture<?>[LAST+1];
    private DynamicTexture texture;
    private int shown;

    static int cut(int frame){
        int n=START.length;
        while(n>1 && frame<START[n-1])n--;
        return n;
    }
    boolean has(int slot){
        return slot>=FIRST && slot<=LAST && jpegs[slot]!=null && filled[slot]==jpegs[slot].length;
    }
    void receive(Part p){
        if(p.slot==0){clear();return;}
        if(p.slot<FIRST || p.slot>LAST || p.total<=0 || p.total>MAX_BYTES)return;
        if(p.offset==0){jpegs[p.slot]=new byte[p.total];filled[p.slot]=0;}
        var into=jpegs[p.slot];
        if(into==null || into.length!=p.total || p.offset!=filled[p.slot] || p.data.length>p.total-p.offset)return;
        System.arraycopy(p.data,0,into,p.offset,p.data.length);
        filled[p.slot]+=p.data.length;
    }
    void clear(){
        rewind();
        java.util.Arrays.fill(jpegs,null);
        java.util.Arrays.fill(filled,0);
    }
    /** 받은 사진은 두고 화면에 쓰던 것만 정리한다. */
    void rewind(){
        for(int i=FIRST;i<=LAST;i++)drop(i);
        release();
        shown=0;
    }
    private void release(){
        if(texture!=null)Minecraft.getInstance().getTextureManager().release(ID);
        texture=null;
    }
    private void drop(int slot){
        var job=decoding[slot];
        decoding[slot]=null;
        if(job!=null)job.thenAccept(v->{if(v!=null)((Image)v).free();});
    }
    private void prepare(int slot){
        if(!has(slot) || decoding[slot]!=null)return;
        var jpeg=jpegs[slot];
        decoding[slot]=CompletableFuture.supplyAsync(()->decode(jpeg));
    }
    private static Image decode(byte[] jpeg){
        var in=MemoryUtil.memAlloc(jpeg.length);
        try{
            in.put(jpeg).flip();
            int[] w={0},h={0},n={0};
            if(!STBImage.stbi_info_from_memory(in,w,h,n) || w[0]!=h[0] || w[0]>MAX_SIDE)return null;
            var pixels=STBImage.stbi_load_from_memory(in,w,h,n,4);
            return pixels==null?null:new Image(pixels,w[0]);
        }finally{MemoryUtil.memFree(in);}
    }
    /** 사진이 보이는 비율(0~1). 원래 컷처럼 아주 천천히 다가가거나 물러난다. */
    static float crop(int slot,double t){
        double near=.94,p=slot%2==0?t:1-t;
        return (float)(1-(1-near)*p);
    }
    void draw(GuiGraphicsExtractor g,int frame){
        int cut=cut(frame);
        if(cut!=shown){
            if(shown>0 && shown<=LAST)drop(shown);
            release();
            shown=cut;
        }
        prepare(cut);
        prepare(cut+1);
        if(!has(cut))return;
        if(texture==null){
            var job=decoding[cut];
            if(!job.isDone() || job.isCompletedExceptionally() || !(job.join() instanceof Image img))return;
            texture=new DynamicTexture("finale shot",img.side,img.side,false);
            Minecraft.getInstance().getTextureManager().register(ID,texture);
            texture.getPixels().getPixelBytes().put(0,img.pixels,0,img.side*img.side*4);
            texture.upload();
        }
        int w=g.guiWidth(),h=g.guiHeight(),all=Math.min(w,h),inset=all/18;
        int x=(w-all)/2+inset,y=(h-all)/2+inset,size=all-2*inset;
        double t=(frame-START[cut-1])/(double)(START[cut]-START[cut-1]);
        float seen=crop(cut,t),a=(1-seen)/2,b=1-a;
        ((GuiBlitInvoker)g).jurumarble$blit(CamScreen.FEED,texture.getTextureView(),
            RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),x,y,x+size,y+size,a,b,a,b,-1);
        GroupPhoto.corners(g,x,y,size);
    }
}
