package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;

/** 엔딩 2~24번 컷을 서버가 보낸 사진으로 덮는다. 없거나 못 읽은 컷은 아래의 영상이 그대로 보인다. */
final class FinaleShots {
    static final int FIRST=2, LAST=24, MAX_SIDE=1440, MAX_BYTES=4<<20;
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
    private record Image(ByteBuffer pixels,int side,int grid){
        void free(){STBImage.stbi_image_free(pixels);}
    }

    private final Identifier id;
    FinaleShots(){this("jurumarble:finale_shot");}
    FinaleShots(String name){id=Identifier.parse(name);}
    private final byte[][] jpegs=new byte[LAST+1][];
    private final int[] filled=new int[LAST+1];
    private final CompletableFuture<?>[] decoding=new CompletableFuture<?>[LAST+1];
    private DynamicTexture texture;
    private int shown;
    private DynamicTexture previous;
    private Identifier currentId,previousId;
    private AlbumMotion motion;
    private void forgetPrevious(){
        if(previous!=null)Minecraft.getInstance().getTextureManager().release(previousId);
        previous=null;
    }
    boolean blending(int frame){
        return texture!=null&&motion!=null&&motion.effects().type()!=0&&frame-START[shown-1]<motion.effects().duration(START[shown]-START[shown-1]);
    }
    void draw(net.minecraft.client.gui.GuiGraphicsExtractor g,GpuTextureView film,GpuTextureView portrait,double t,int frame){
        if(blending(frame)){
            if(previous!=null)ReunionFilm.alternate(g,previous.getTextureView(),t,START[shown-1]-1);
            else if(shown==2&&portrait!=null)ReunionFilm.portrait(g,portrait,t);
            else ReunionFilm.finale(g,film,Math.min(t,(START[shown-1]-1)/60.));
        }
        ReunionFilm.alternate(g,texture.getTextureView(),t,frame);
    }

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
        forgetPrevious();release();
        shown=0;
    }
    private void release(){
        if(texture!=null)Minecraft.getInstance().getTextureManager().release(currentId);
        texture=null;
    }
    // Keep a short decode window for the current and upcoming cuts, not 31 full textures.
    private final Playback[] films=new Playback[LAST+1];
    private static final class Playback {
        final LiveFilm movie;
        final AlbumMotion motion;
        final int count;
        final java.util.TreeMap<Integer,CompletableFuture<Image>> jobs=new java.util.TreeMap<>();
        int visible=-1;
        AlbumVideo.Player video;
        Playback(int slot,LiveFilm movie,AlbumMotion motion){
            this.movie=movie;this.motion=motion==null?AlbumMotion.initial(slot,6):motion;
            count=START[slot]-START[slot-1];
            var clip=AlbumVideo.read(movie);
            if(AlbumVideo.available()&&AlbumVideo.matches(clip,this.motion.span(),this.motion.span().duration(count)))
                video=new AlbumVideo.Player(movie,clip);
            else at(0);
        }
        void discard(int before){
            while(!jobs.isEmpty()&&jobs.firstKey()<before)
                jobs.pollFirstEntry().getValue().thenAccept(img->{if(img!=null)img.free();});
        }
        int at(int frame){
            int key=movie.key(Math.clamp(Math.round(motion.span().sample(frame,count)),0,LiveFilm.LAST));
            discard(key);
            int last=Math.min(LiveFilm.LAST,motion.span().last());
            for(int i=key;i<=last&&jobs.size()<5;i++){
                if(movie.key(i)!=i)continue;
                jobs.computeIfAbsent(i,k->CompletableFuture.supplyAsync(()->{
                    var img=decode(movie.data,movie.offsets[k],movie.length(k),0);
                    return img!=null?img:decode(movie.data,0,movie.data.length,0);
                }));
            }
            return key;
        }
    }
    private void drop(int slot){
        if(films[slot]!=null){
            if(films[slot].video!=null)films[slot].video.close();
            films[slot].discard(Integer.MAX_VALUE);films[slot]=null;
        }
        var job=decoding[slot];
        decoding[slot]=null;
        if(job!=null)job.thenAccept(v->{if(v!=null)((Image)v).free();});
    }
    private void prepare(int slot){
        if(!has(slot)||decoding[slot]!=null||films[slot]!=null)return;
        var jpeg=jpegs[slot];
        var movie=LiveFilm.read(jpeg);
        if(movie!=null){
            var edit=AlbumMotion.read(jpeg);
            if(edit==null||edit.span().frames()!=-1){
                films[slot]=new Playback(slot,movie,edit);return;
            }
        }
        decoding[slot]=CompletableFuture.supplyAsync(()->decode(jpeg));
    }
    private static Image decode(byte[] jpeg){
        var sheet=LivePhoto.sheet(jpeg);
        var motion=AlbumMotion.read(jpeg);
        if(sheet!=null&&(motion==null||motion.span().frames()!=-1)){
            var live=decode(jpeg,sheet.offset(),sheet.length(),sheet.grid());
            if(live!=null)return live;
        }
        return decode(jpeg,0,jpeg.length,0);
    }
    private static Image decode(byte[] jpeg,int offset,int len,int grid){
        var in=MemoryUtil.memAlloc(len);
        try{
            in.put(jpeg,offset,len).flip();
            int[] w={0},h={0},n={0};
            if(!STBImage.stbi_info_from_memory(in,w,h,n) || w[0]!=h[0] || w[0]<64 || (grid!=0?w[0]>2560||w[0]%grid!=0:w[0]>MAX_SIDE))return null;
            var pixels=STBImage.stbi_load_from_memory(in,w,h,n,4);
            return pixels==null?null:new Image(pixels,w[0],grid);
        }finally{MemoryUtil.memFree(in);}
    }
    // The longest shot spans 203 frames, each taking three texels.
    static final int ROWS=10;
    static void path(ByteBuffer data,int side,int cut,AlbumMotion m,int grid){
        int n=START[cut]-START[cut-1];
        for(int i=0;i<n;i++){
            double t=i/(double)(n-1);
            var v=m.at(t);
            int offset=side*side*4+12*i;
            int k=0;
            for(double value:new double[]{v.x(),v.y(),v.size()}){
                int q=(int)Math.round(value*65535);
                data.put(offset+k,(byte)(q>>>8));
                data.put(offset+k+4,(byte)q);k++;
            }
            int angle=(int)Math.round(m.angle(t)*90)+32768;
            data.put(offset+3,(byte)Math.round(255*m.opacity(t)));
            double tick=m.span().sample(i,n);
            int tile=grid==6?128+Math.clamp(m.span().rife()?Math.round(tick*4):4*Math.round(tick),0,120):grid==8?64+(int)Math.round(tick):grid==4?(m.span().frames()<0?7:(int)Math.round(tick/4)):255;
            data.put(offset+7,(byte)tile);
            data.put(offset+8,(byte)(angle>>>8));data.put(offset+9,(byte)angle);
            data.put(offset+10,(byte)m.effects().type());
            data.put(offset+11,(byte)Math.round(255*Math.min(1,i/(double)m.effects().duration(n))));
        }
    }
    GpuTextureView frame(int frame){
        int cut=cut(frame);
        if(cut!=shown){
            if(shown>0 && shown<=LAST)drop(shown);
            forgetPrevious();
            motion=has(cut)?AlbumMotion.read(jpegs[cut]):null;
            if(texture!=null&&cut==shown+1&&motion!=null&&motion.effects().type()!=0){
                previous=texture;previousId=currentId;texture=null;
            }else release();
            shown=cut;
        }
        prepare(cut);
        prepare(cut+1);
        if(!has(cut))return null;
        var playback=films[cut];
        if(playback!=null&&playback.video!=null){
            var player=playback.video;
            if(player.failed){
                player.close();playback.video=null;release();
            }else{
                var next=player.poll(frame-START[cut-1]);
                if(next!=null){
                    try{
                        int side=player.clip.side();
                        if(texture==null){
                            texture=new DynamicTexture("Album AVC",side,side+ROWS,false);
                            currentId=Identifier.parse(id.toString()+"/"+cut);
                            Minecraft.getInstance().getTextureManager().register(currentId,texture);
                            motion=playback.motion;
                            path(texture.getPixels().getPixelBytes(),side,cut,motion,0);
                        }
                        texture.getPixels().getPixelBytes().put(0,next.pixels());
                        texture.upload();
                    }finally{player.release(next);}
                }
                return texture==null?null:texture.getTextureView();
            }
        }
        int key=playback==null?-1:playback.at(frame-START[cut-1]);
        var job=playback==null?decoding[cut]:playback.jobs.get(key);
        if(texture==null){
            if(job==null||!job.isDone() || job.isCompletedExceptionally() || !(job.join() instanceof Image img))return null;
            texture=new DynamicTexture("finale shot",img.side,img.side+ROWS,false);
            currentId=Identifier.parse(id.toString()+"/"+cut);
            Minecraft.getInstance().getTextureManager().register(currentId,texture);
            texture.getPixels().getPixelBytes().put(0,img.pixels,0,img.side*img.side*4);
            motion=AlbumMotion.read(jpegs[cut]);
            if(playback!=null){playback.visible=key;motion=playback.motion;}
            if(motion==null)motion=AlbumMotion.initial(cut);
            path(texture.getPixels().getPixelBytes(),img.side,cut,motion,img.grid);
            texture.upload();
        }else if(playback!=null&&key!=playback.visible&&job!=null&&job.isDone()&&!job.isCompletedExceptionally()
                &&job.join() instanceof Image next&&next.side==texture.getPixels().getWidth()){
            texture.getPixels().getPixelBytes().put(0,next.pixels,0,next.side*next.side*4);
            texture.upload();
            playback.visible=key;
        }
        return texture.getTextureView();
    }
}
