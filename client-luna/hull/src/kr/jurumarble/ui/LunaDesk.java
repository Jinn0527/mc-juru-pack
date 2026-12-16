package kr.jurumarble.ui;
import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
public final class LunaDesk {
 static final double[][] views={{71.25,68.03,23.8,54,25},{26,68.03,52.8,-90,23},{99.7,68.03,53.8,-13,24},{150,68.03,56.7,-154,25}};
 static final String[] names={"의무실 앞 복도","보안실 앞 복도","관리실 앞 복도","항해실 앞 복도"};
 public static boolean live(){var mc=Minecraft.getInstance();return CamScreen.active()&&mc.player!=null&&!mc.player.isSpectator();}
 static boolean down=false;
 public static void tick(Minecraft mc){
  var p=mc.player;
  if(p==null||mc.level==null)return;
  boolean pressed=InputConstants.isKeyDown(InputConstants.KEY_V)||mc.options.keyUse.isDown();
  boolean trigger=pressed&&!down;down=pressed;
  if(mc.gui.screen()!=null||p.isSpectator()||p.distanceToSqr(49.14,64,45.5)>=38||Math.abs(p.getY()-64)>1.75)return;
  if(trigger&&(InputConstants.isKeyDown(InputConstants.KEY_V)||p.getLookAngle().z<-.52))openLocal();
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
