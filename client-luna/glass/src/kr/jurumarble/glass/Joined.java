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
 private static final net.minecraft.resources.Identifier luna$finish=net.minecraft.resources.Identifier.withDefaultNamespace("block/white_concrete");
 private static final net.minecraft.resources.Identifier luna$wall=net.minecraft.resources.Identifier.withDefaultNamespace("block/gray_concrete");
 private static final int[] luna$deck=luna$deckColors();
 private static int[] luna$deckColors(){
  try(var in=new java.io.DataInputStream(Hull.class.getResourceAsStream("/luna-glass/metal.bin"))){
   int[] colors=new int[192*112];
   for(int i=0;i<colors.length;i++)colors[i]=in.readInt();
   if(in.read()!=-1)throw new java.io.IOException("unexpected deck length");
   return colors;
  }catch(java.io.IOException err){throw new java.io.UncheckedIOException(err);}
 }
 private boolean luna$deckSurface(MutableQuadViewImpl q,int x,int z){
  int tint=luna$deck[x*112+z];
  if(tint==0||q.getCullFace()!=Direction.UP)return false;
  if(!(state.is(Blocks.IRON_BLOCK)||state.is(Blocks.DYED_TERRACOTTA.red())||state.is(Blocks.BIRCH_PLANKS)||
    state.is(Blocks.WARPED_PLANKS)||state.is(Blocks.POLISHED_ANDESITE)||state.is(Blocks.POLISHED_DEEPSLATE)||
    state.is(Blocks.SMOOTH_STONE)||state.is(Blocks.POLISHED_TUFF)||state.is(Blocks.WOOL.lightGray())||
    state.is(Blocks.SMOOTH_SANDSTONE)||state.is(Blocks.POLISHED_BLACKSTONE)||state.is(Blocks.DEEPSLATE_TILES)||
    state.is(Blocks.SMOOTH_QUARTZ)||state.is(Blocks.TUFF_BRICKS)||state.is(Blocks.RED_NETHER_BRICKS)||
    state.is(Blocks.DYED_TERRACOTTA.gray())||state.is(Blocks.MOSSY_STONE_BRICKS)))return false;
  if(state.is(Blocks.DYED_TERRACOTTA.red()))return true;
  var tex=Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(luna$finish);
  for(int i=0;i<4;i++){
   float u=q.sodium$getX(i),v=q.sodium$getZ(i);
   if((x&1)!=0)u=1-u;
   if((z&1)!=0)v=1-v;
   q.setUV(i,tex.getU(.04f+.92f*u),tex.getV(.04f+.92f*v));
   q.setColor(i,tint);
  }
  q.cachedSprite(tex);
  // Use Photon's rough metal response on deck paint only. Exposed edges keep their own finish.
  String pack=net.irisshaders.iris.Iris.getCurrentPackName();
  if(("photon_v1.4.zip".equalsIgnoreCase(pack)||"photon_v1.4_juru.zip".equalsIgnoreCase(pack)) &&
      (Object)this instanceof net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface iris)
    iris.overrideBlock(10027);
  return true;
 }





 @org.spongepowered.asm.mixin.Unique private int luna$roof=-1;
 // Sodium computes vertex light after processQuad starts. Keep old light blocks
 // from printing bright rectangles through the brushed-metal ceiling.
 @Inject(method="bufferQuad",at=@At("HEAD"),remap=false)
 private void luna$roofLight(MutableQuadViewImpl q,float[] brightness,
   net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material material,CallbackInfo ci){
  if(luna$roof<0)return;
  boolean lamp=luna$roof>0;
  for(int i=0;i<4;i++){
   q.setLight(i,lamp?0xf000f0:0x0000c0);
   brightness[i]=lamp?1f:.86f;
  }
 }
 @Inject(method="processQuad",at=@At("HEAD"),cancellable=true,remap=false)
 private void luna$join(MutableQuadViewImpl q, CallbackInfo ci){
  luna$roof=-1;
  if(!Hull.active(Minecraft.getInstance().level)||!Hull.inside(pos.getX(),pos.getY(),pos.getZ()))return;
  var shift=Hull.offset;
  int ax=pos.getX()-(int)shift.x,ay=pos.getY()-(int)shift.y,az=pos.getZ()-(int)shift.z;
  if(kr.jurumarble.cabin.Cabin.shutter(state,ax,ay,az)){ci.cancel();return;}
  if(ay>=69){
   // The top course of a vertical window shares the corridor ceiling's Y.
   // Keep it in the connected-glass pass, including its original shader material.
   boolean window=state.getBlock() instanceof StainedGlassBlock && slice!=null
       && slice.getBlockState(pos.getX(),pos.getY()-1,pos.getZ()).is(state.getBlock());
   int tile=window?-1:kr.jurumarble.cabin.Cabin.ceiling(state,ax,ay,az);
   if(tile>=0){
    // Photon writes one lighting voxel per block. Every face must agree
    // on its material even where an old lamp is covered by the new liner.
    int light=tile==12?kr.jurumarble.cabin.Cabin.lighting(ax,az):
      tile==8?32:tile==1?(Math.abs(2*ax-197)==31?75:32):0;
    String pack=net.irisshaders.iris.Iris.getCurrentPackName();
    if(("photon_v1.4.zip".equalsIgnoreCase(pack)||"photon_v1.4_juru.zip".equalsIgnoreCase(pack)) &&
       (Object)this instanceof net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface iris)
     iris.overrideBlock(light==0?10027:10000+light);
    if(q.getCullFace()==Direction.DOWN && kr.jurumarble.cabin.Cabin.paint(q,state,ax,ay,az)){
     luna$roof=light;
     q.setRenderType(net.minecraft.client.renderer.chunk.ChunkSectionLayer.SOLID);
     q.setEmissive(light>0);
    }else if(ay==69 && q.getCullFace()!=null && q.getCullFace().getAxis()!=Direction.Axis.Y
        && (kr.jurumarble.cabin.Cabin.atGate(ax,az) ||
            (slice!=null && slice.getBlockState(pos.getX(),pos.getY()+1,pos.getZ()).is(Blocks.CONCRETE.gray())
             && !(state.getBlock() instanceof StainedGlassBlock)))){
     // Continue the wall down to the corridor soffit. Keep the same Photon
     // voxel as the underside, but don't illuminate the vertical face.
     var wall=Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(luna$wall);
     boolean alongZ=q.getCullFace().getAxis()==Direction.Axis.X;
     for(int i=0;i<4;i++){
      float u=alongZ?q.sodium$getZ(i):q.sodium$getX(i);
      q.setUV(i,wall.getU(.001f+.998f*u),wall.getV(.999f-.998f*q.sodium$getY(i)));
      q.setColor(i,0xffffffff);
     }
     q.cachedSprite(wall);
     q.setRenderType(net.minecraft.client.renderer.chunk.ChunkSectionLayer.SOLID);
     q.setEmissive(false);
     luna$roof=0;
    }
    return;
   }
  }
  if(state.getLightEmission()!=15 && kr.jurumarble.cabin.Cabin.paint(q,state,ax,ay,az)){
   if(ay<69){
    String pack=net.irisshaders.iris.Iris.getCurrentPackName();
    if(("photon_v1.4.zip".equalsIgnoreCase(pack)||"photon_v1.4_juru.zip".equalsIgnoreCase(pack)) &&
       (Object)this instanceof net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface iris)iris.overrideBlock(10027);
   }
   return;
  }
  if(ay==63&&luna$deckSurface(q,ax,az))return;
  if(state.getLightEmission()==15 && ay>=64 && ay<80 && ax>=0 && ax<192 && az>=0 && az<112){
   int code=luna$zones[(ax*112+az)*16+ay-64];
   if(code!=0 && Hull.active(Minecraft.getInstance().level) && ("photon_v1.4.zip".equalsIgnoreCase(net.irisshaders.iris.Iris.getCurrentPackName())||"photon_v1.4_juru.zip".equalsIgnoreCase(net.irisshaders.iris.Iris.getCurrentPackName())) &&
      (state.is(Blocks.SEA_LANTERN)||state.is(Blocks.SHROOMLIGHT)||state.is(Blocks.VERDANT_FROGLIGHT)||state.is(Blocks.PEARLESCENT_FROGLIGHT)||state.is(Blocks.OCHRE_FROGLIGHT)) &&
      (Object)this instanceof net.irisshaders.iris.vertices.sodium.terrain.VertexEncoderInterface iris) {
     iris.overrideBlock(10000+code);
   }
   if(kr.jurumarble.cabin.Cabin.paint(q,state,ax,ay,az)||!state.is(Blocks.SEA_LANTERN))return;
  }
  boolean glass=state.is(Blocks.GLASS)||state.getBlock() instanceof StainedGlassBlock;
  boolean panel=state.is(Blocks.SEA_LANTERN)||state.is(Blocks.DEEPSLATE_TILES)||state.is(Blocks.POLISHED_ANDESITE)||state.is(Blocks.POLISHED_DEEPSLATE)
      ||state.is(Blocks.POLISHED_TUFF)||state.is(Blocks.SMOOTH_STONE)||state.is(Blocks.IRON_BLOCK)
      ||state.is(Blocks.POLISHED_BLACKSTONE);
  if(slice==null||!(glass||panel))return;
  float inset=glass?.715f:state.is(Blocks.SEA_LANTERN)?.4f:.295f;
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
   if(luna$touches(q,i,alongU?a:b,mask))u+=(u0+du*.5f-u)*inset;
   if(luna$touches(q,i,alongU?b:a,mask))v+=(v0+dv*.5f-v)*inset;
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
