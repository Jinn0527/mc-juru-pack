package kr.jurumarble.ui;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
public final class LunaDesk {
 static final double[][] views={{166,68.03,49,112,24},{103,68.03,57,90,24},{72.5,68.03,23,0,26},{29,68.03,50,-90,21}};
 static final String[] names={"항해실 앞 복도","관리실 앞 복도","의무실 앞 복도","원자로 · 보안실 복도"};
 public static boolean live(){var mc=Minecraft.getInstance();return CamScreen.active()&&mc.player!=null&&!mc.player.isSpectator();}
 static boolean down=false;
 public static void tick(Minecraft mc){
  var p=mc.player;
  if(p==null||mc.level==null)return;
  boolean pressed=InputConstants.isKeyDown(86)||mc.options.keyUse.isDown();
  boolean trigger=pressed&&!down;down=pressed;
  if(mc.gui.screen()!=null||p.getZ()<43||p.getZ()>51||Math.abs(p.getX()-49.14)>4.4||Math.abs(p.getY()-64)>1.75)return;
  if(trigger&&(InputConstants.isKeyDown(86)||p.getLookAngle().z<-.52))openLocal();
  else if(p.tickCount%20==0)mc.gui.hud.setOverlayMessage(Component.literal("§b보안실 §f· V 또는 모니터를 향해 우클릭  §7|  CCTV 4채널"),false);
 }
 public static void openLocal(){
  var mc=Minecraft.getInstance();
  if(mc.player==null||!kr.jurumarble.luna.Hull.active(mc.level)||mc.player.distanceToSqr(49.14,64,45.5)>38)return;
  JsonObject j=new JsonObject();j.addProperty("id","luna_local");j.addProperty("op","cams");JsonArray cams=new JsonArray();
  String[] fields={"x","y","z","yaw","pitch"};
  for(int i=0;i<4;i++){
   var c=new JsonObject();c.addProperty("n",names[i]);
   for(int f=0;f<5;f++)c.addProperty(fields[f],views[i][f]);cams.add(c);
  }
  j.add("cams",cams);CamScreen.open(j);
 }
}
