package kr.jurumarble.glass;
import kr.jurumarble.luna.Hull;
import net.caffeinemc.mods.sodium.client.render.model.*;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=BlockRenderer.class,remap=false)
public abstract class Joined extends AbstractBlockRenderContext {
 private static final byte[] luna$zones=luna$load();
 private static byte[] luna$load(){
  try(var in=Hull.class.getResourceAsStream("/luna-glass/zones.bin")){return in.readAllBytes();}
  catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
 }
 @Inject(method="processQuad",at=@At("HEAD"),remap=false)
 private void luna$join(MutableQuadViewImpl q, CallbackInfo ci){
  if(!Hull.active(Minecraft.getInstance().level)||!Hull.inside(pos.getX(),pos.getY(),pos.getZ()))return;
  var shift=Hull.offset;
  int ax=pos.getX()-(int)shift.x,ay=pos.getY()-(int)shift.y,az=pos.getZ()-(int)shift.z;
  if(state.getLightEmission()==15 && ay>=64 && ay<80 && ax>=0 && ax<192 && az>=0 && az<112){
   int code=luna$zones[(ax*112+az)*16+ay-64];
   if(code!=0 && Hull.active(Minecraft.getInstance().level) && ("photon_v1.4.zip".equalsIgnoreCase(net.irisshaders.iris.Iris.getCurrentPackName())||"photon_v1.4_juru.zip".equalsIgnoreCase(net.irisshaders.iris.Iris.getCurrentPackName())) &&
      (state.is(Blocks.SEA_LANTERN)||state.is(Blocks.SHROOMLIGHT)||state.is(Blocks.VERDANT_FROGLIGHT)||state.is(Blocks.PEARLESCENT_FROGLIGHT)||state.is(Blocks.OCHRE_FROGLIGHT)) &&
      (Object)this instanceof net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface iris) {
     iris.overrideBlock(10000+code);
   }
   return;
  }
  if(!(state.is(Blocks.GLASS)||state.getBlock() instanceof StainedGlassBlock)||slice==null||!Hull.active(Minecraft.getInstance().level))return;
  Direction face=q.getCullFace(); if(face==null)return;
  int mask=0;
  for(Direction d:Direction.values()){
   if(d.getAxis()==face.getAxis())continue;
   int x=pos.getX()+d.getStepX(),y=pos.getY()+d.getStepY(),z=pos.getZ()+d.getStepZ();
   if(slice.getBlockState(x,y,z).is(state.getBlock())&&!slice.getBlockState(x+face.getStepX(),y+face.getStepY(),z+face.getStepZ()).is(state.getBlock()))mask|=1<<d.ordinal();
  }
  if(mask==0)return;
  float u0=q.sodium$getTexU(0),v0=q.sodium$getTexV(0),du=q.sodium$getTexU(2)-u0,dv=q.sodium$getTexV(2)-v0;
  int a=luna$axis(q,1),b=luna$axis(q,3);
  boolean alongU=Math.abs(q.sodium$getTexU(1)-u0)>Math.abs(du)*.5f;
  for(int i=0;i<4;i++){
   float u=q.sodium$getTexU(i),v=q.sodium$getTexV(i);
   if(luna$touches(q,i,alongU?a:b,mask))u+=(u0+du*.5f-u)*.715f;
   if(luna$touches(q,i,alongU?b:a,mask))v+=(v0+dv*.5f-v)*.715f;
   q.setUV(i,u,v);
  }
 }
 private static int luna$axis(MutableQuadViewImpl q,int j){
  return Math.abs(q.sodium$getX(j)-q.sodium$getX(0))>.5?0:Math.abs(q.sodium$getY(j)-q.sodium$getY(0))>.5?1:2;
 }
 private static boolean luna$touches(MutableQuadViewImpl q,int i,int axis,int mask){
  Direction d=axis==0?(q.sodium$getX(i)<.5?Direction.WEST:Direction.EAST):axis==1?(q.sodium$getY(i)<.5?Direction.DOWN:Direction.UP):(q.sodium$getZ(i)<.5?Direction.NORTH:Direction.SOUTH);
  return (mask&(1<<d.ordinal()))!=0;
 }
}
