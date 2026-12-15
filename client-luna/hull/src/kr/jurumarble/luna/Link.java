package kr.jurumarble.luna;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import java.util.*;
public final class Link {
 record Signal(boolean on) implements CustomPacketPayload {
  static final Type<Signal> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","luna_cctv_23"));
  public Type<Signal> type(){return ID;}
  void write(FriendlyByteBuf b){b.writeBoolean(on);}
  static Signal read(FriendlyByteBuf b){return new Signal(b.readBoolean());}
 }
 record Site(boolean enabled,int x,int y,int z,boolean lit) implements CustomPacketPayload {
  static final Type<Site> ID=new Type<>(Identifier.fromNamespaceAndPath("juru","luna_site_26"));
  public Type<Site> type(){return ID;}
  void write(FriendlyByteBuf b){b.writeBoolean(enabled).writeInt(x).writeInt(y).writeInt(z).writeBoolean(lit);}
  static Site read(FriendlyByteBuf b){return new Site(b.readBoolean(),b.readInt(),b.readInt(),b.readInt(),b.readBoolean());}
 }
 static volatile long received;
 static volatile boolean dirty;
 static void clear(){remote=false;watching=false;dirty=false;last=false;Hull.offset=net.minecraft.world.phys.Vec3.ZERO;}
 static final Map<UUID,Integer> viewers=new HashMap<>();
 static volatile boolean remote,watching;
 static boolean last;static int ticks;
 static void init(){
  PayloadTypeRegistry.clientboundPlay().register(Signal.ID,CustomPacketPayload.codec(Signal::write,Signal::read));
  PayloadTypeRegistry.serverboundPlay().register(Signal.ID,CustomPacketPayload.codec(Signal::write,Signal::read));
  PayloadTypeRegistry.clientboundPlay().register(Site.ID,CustomPacketPayload.codec(Site::write,Site::read));
  ClientPlayConnectionEvents.DISCONNECT.register((a,b)->clear());
  ClientPlayNetworking.registerGlobalReceiver(Site.ID,(m,c)->{
   if(c.client().getSingleplayerServer()!=null)return;
   if(!m.enabled()){if(remote){clear();c.client().levelRenderer.resetLevelRenderData();}return;}
   var next=new net.minecraft.world.phys.Vec3(m.x()-4,m.y()-59,m.z()-2);
   dirty|=!remote||!next.equals(Hull.offset);
   Hull.offset=next;received=System.nanoTime();watching=m.lit();remote=true;
  });
  ClientPlayNetworking.registerGlobalReceiver(Signal.ID,(m,c)->{
   if(c.client().getSingleplayerServer()!=null)watching=m.on();
  });
  ServerPlayNetworking.registerGlobalReceiver(Signal.ID,(m,c)->{
   var p=c.player();
   if(!Hull.active(p.level()))return;
   if(m.on()&&!p.isSpectator()&&p.isAlive()&&p.distanceToSqr(49.14,64,45.5)<38)viewers.put(p.getUUID(),c.server().getTickCount()+24);
   else viewers.remove(p.getUUID());
  });
  ServerTickEvents.END_SERVER_TICK.register(s->{
   if(!Hull.active(s.overworld())||s.getTickCount()%3!=0)return;
   var players=s.getPlayerList();
   viewers.entrySet().removeIf(e->{var p=players.getPlayer(e.getKey());return e.getValue()<s.getTickCount()||p==null||p.level()!=s.overworld()||p.isSpectator()||!p.isAlive()||p.distanceToSqr(49.14,64,45.5)>38;});
   for(var p:players.getPlayers())if(ServerPlayNetworking.canSend(p,Signal.ID))ServerPlayNetworking.send(p,new Signal(!viewers.isEmpty()));
  });
  net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(s->viewers.clear());
 }
 static void update(){
  boolean now=kr.jurumarble.ui.LunaDesk.live();
  if((last!=now||now&&++ticks%8==0)&&ClientPlayNetworking.canSend(Signal.ID))ClientPlayNetworking.send(new Signal(now));
  last=now;
 }
}
