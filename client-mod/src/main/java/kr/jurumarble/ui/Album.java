package kr.jurumarble.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Only new, explicitly triggered photos enter the shared editor album. */
public final class Album {
    record Wire(byte[] bytes) implements CustomPacketPayload {
        static final Type<Wire> ID=new Type<>(Identifier.parse("juru:album"));
        public Type<Wire> type(){return ID;}
        void write(FriendlyByteBuf b){b.writeBytes(bytes);}
        static Wire read(FriendlyByteBuf b){
            if(b.readableBytes()>30010)throw new IllegalArgumentException();
            byte[] bytes=new byte[b.readableBytes()];b.readBytes(bytes);return new Wire(bytes);
        }
    }
    static final ExecutorService WORK=Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("Photo album").factory());
    static KeyMapping shutter,manage;
    private static boolean authorized,pending,busy;
    private static int sharedEdge=1920;
    private static int session,age,uploadId,uploadAge;
    private static final Deque<byte[]> upload=new ArrayDeque<>();
    private static final Map<Integer,byte[]> recent=new LinkedHashMap<>();
    private static void upload(byte[] bytes){
        if(bytes.length>LiveFilm.MAX){busy=false;note("사진이 너무 커서 내 PC에만 보관했어요");return;}
        int id=ThreadLocalRandom.current().nextInt(1,Integer.MAX_VALUE);
        uploadId=id;uploadAge=0;
        recent.put(id,bytes);
        if(recent.size()>8)recent.remove(recent.keySet().iterator().next());
        for(int a=0;a<bytes.length;a+=29000){
            int n=Math.min(29000,bytes.length-a);
            upload.add(ByteBuffer.allocate(13+n).put((byte)11).putInt(id).putInt(bytes.length)
                .putInt(a).put(bytes,a,n).array());
        }
        note("촬영자 보관함에 공유 중");
    }
    static byte[] recent(int id){return recent.get(id);}
    private static void finish(int id,boolean ok){
        if(uploadId!=id||id==0)return;
        busy=false;uploadId=0;upload.clear();
        if(!ok){recent.remove(id);note("공유 실패 · 내 PC에만 저장됐어요. 보관함 용량을 확인하세요");return;}
        note("촬영자 보관함에 공유했어요");
    }
    static void init(){
        AlbumVideo.setup(Minecraft.getInstance().gameDirectory.toPath());
        var codec=CustomPacketPayload.codec(Wire::write,Wire::read);
        PayloadTypeRegistry.clientboundPlay().register(Wire.ID,codec);
        PayloadTypeRegistry.serverboundPlay().register(Wire.ID,codec);
        ClientPlayNetworking.registerGlobalReceiver(Wire.ID,(w,ctx)->receive(w.bytes()));
        shutter=key("capture");
        manage=key("album");
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{
            cancelTake();LiveCapture.reset();
            authorized=pending=busy=false;session++;sharedEdge=1920;age=uploadId=0;upload.clear();recent.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(mc.player!=null&&age++%(authorized?1200:100)==0&&connected())send(0,0);
            if(uploadId!=0&&++uploadAge>400)finish(uploadId,false);
            for(int i=0;i<3&&!upload.isEmpty();i++)send(upload.removeFirst());
            while(shutter.consumeClick())if(available(mc,shutter))capture();
            while(manage.consumeClick())if(available(mc,manage))albumKey();
        });
    }
    private static KeyMapping key(String name){
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble."+name,InputConstants.UNKNOWN.getValue(),AdminKey.cat));
    }
    private static boolean available(Minecraft mc,KeyMapping mapping){
        if(mc.player==null||mc.gui.screen()!=null||mc.gui.overlay()!=null)return false;
        for(var other:mc.options.keyMappings)if(other!=mapping&&mapping.same(other)){
            note("키가 겹쳐요 · 조작 설정에서 사진첩 키를 바꿔 주세요");return false;
        }
        if(!connected()||!authorized){note("사진첩 권한과 서버 연결을 확인하세요");return false;}
        return true;
    }
    static boolean connected(){return Minecraft.getInstance().getConnection()!=null&&ClientPlayNetworking.canSend(Wire.ID);}
    static void note(String text){Minecraft.getInstance().gui.hud.setOverlayMessage(Component.literal(text),false);}
    static void send(int op,int token){send(ByteBuffer.allocate(5).put((byte)op).putInt(token).array());}
    static void send(byte[] bytes){if(connected())ClientPlayNetworking.send(new Wire(bytes));}
    static Path folder(){
        var mc=Minecraft.getInstance();
        String key=mc.player.getUUID()+"@"+(mc.getCurrentServer()==null?"local":mc.getCurrentServer().ip);
        return mc.gameDirectory.toPath().resolve("juru-album").resolve(UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
    }
    static void open(int first){
        var mc=Minecraft.getInstance();
        if(mc.player!=null&&mc.gui.screen()==null&&connected()&&authorized)
            mc.gui.setScreen(new AlbumScreen(first));
    }
    private static void receive(byte[] bytes){
        if(bytes.length<5)return;
        var b=ByteBuffer.wrap(bytes);int op=b.get()&255,id=b.getInt();
        if(op==0){sharedEdge=id==2560?2560:1920;authorized=true;return;}
        if(op==9){authorized=true;open(0);return;}
        if(op==8){cancelTake();authorized=false;finish(id,false);if(id==0)return;}
        if(op==12||op==18){finish(id,op==12);return;}
        if(op==17)recent.remove(id);
        if((op==13||op==15||op==17)&&Minecraft.getInstance().gui.screen() instanceof AlbumScreen album){
            album.shelfPacket(op,id,b);return;
        }
        if(Minecraft.getInstance().gui.screen() instanceof AlbumScreen screen && screen.token==id)screen.packet(op,b);
    }
    // Only the local chat input can request a shot. No server packet triggers capture.
    public static void command(){
        if(connected()&&authorized)capture();
        else note("사진첩 권한과 서버 연결을 확인하세요");
    }
    private static Object cameraWorld;
    private static volatile int take;
    public static boolean normalFov(){return cameraWorld!=null;}
    private static void cancelTake(){
        if(cameraWorld==null)return;
        cameraWorld=null;
        pending=busy=false;
        take++;
        LiveCapture.reset();
    }
    private static void albumKey(){
        if(normalFov()){cancelTake();note("촬영 취소");}
        else open(0);
    }
    static void capture(){
        if(busy||pending){note("앞 사진을 보관 중이에요");return;}
        if(!MemoryScene.canCapture()){note("영상 또는 단체사진 촬영 중에는 사용할 수 없어요");return;}
        if(cameraWorld==null){
            cameraWorld=Minecraft.getInstance().level;
            note("촬영 준비 · 시야각 70° · 촬영 키로 0.3초 녹화 · 앨범 키로 취소");
            return;
        }
        pending=true;
    }
    static void afterWorld(){
        boolean fire=pending;
        pending=false;
        var mc=Minecraft.getInstance();
        if(!authorized||mc.player==null||cameraWorld!=mc.level||mc.gui.overlay()!=null
                ||mc.gui.screen()!=null&&!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen)){
            cancelTake();return;
        }
        if(!MemoryScene.canCapture()){
            cancelTake();if(fire)note("영상 또는 단체사진 촬영 중에는 사용할 수 없어요");return;
        }
        if(!fire&&!LiveCapture.recording())return;
        var target=mc.gameRenderer.mainRenderTarget();
        var live=LiveCapture.sample(target,mc.level,fire);
        if(!LiveCapture.recording())cameraWorld=null;
        if(!fire)return;
        int token=session,edge=sharedEdge,recording=++take;
        var dir=folder();
        mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
            net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK,1.35f));
        var original=LiveCapture.original(target).orTimeout(8,TimeUnit.SECONDS);
        busy=true;
        original.thenCombine(live==null?CompletableFuture.completedFuture(null):live,(rgb,frames)->rgb).whenCompleteAsync((rgb,problem)->{
            if(recording!=take)return;
            BufferedImage captured=null;
            long stamp=System.currentTimeMillis();
            try{
                if(problem!=null)throw new IOException(problem);
                Files.createDirectories(dir);
                var dest=dir.resolve(stamp+".png");
                try(var out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
                    if(!ImageIO.write(rgb,"png",out))throw new IOException();
                }
                captured=rgb;
            }catch(Exception ignored){}
            var still=captured;
            var future=live==null?CompletableFuture.<BufferedImage[]>completedFuture(null):live;
            future.thenApplyAsync(sheet->{
                if(still==null)return null;
                try{
                    if(sheet!=null){
                        byte[] cover=AlbumImages.encode(still,edge,620000);
                        byte[] bytes=LiveFilm.duration(LiveFilm.encode(cover,sheet,LiveFilm.MAX),LiveFilm.SHORT_LAST);
                        Files.write(dir.resolve(stamp+".live.jpg"),bytes,StandardOpenOption.CREATE_NEW);
                        return bytes;
                    }
                }catch(IOException e){ /* Keep the PNG and use the still-photo path. */ }
                try{return AlbumImages.encode(still,edge,2<<20);}catch(IOException ex){return null;}
            },WORK).whenComplete((saved,error)->mc.execute(()->{
                if(session!=token||recording!=take)return;
                if(saved==null){busy=false;note("사진을 보관하지 못했어요 · 저장 공간 확인");return;}
                if(!authorized||!connected()){busy=false;note("내 PC에만 저장했어요");return;}
                upload(saved);
            }));
        },WORK);
    }
}
