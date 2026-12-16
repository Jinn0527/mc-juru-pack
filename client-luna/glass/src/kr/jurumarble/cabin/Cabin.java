package kr.jurumarble.cabin;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;

public final class Cabin {
 private static final Identifier[] SKINS=java.util.Arrays.stream(new String[]{"liner","diffuser","track","seal","shutter6","shutter7","shutter8","reveal","spot","brace","hub","collar","ceiling"})
    .map(n->Identifier.fromNamespaceAndPath("luna_glass","block/"+n)).toArray(Identifier[]::new);
 private static final int[] GATES=new int[192*112];
 static final int[][] LAYOUT=new int[][]{{76,22,-8},{124,22,-8},{97,51,6},{62,32,7},{42,49,-8},{42,22,-8},{29,39,7},{29,67,7},{42,75,-8},{59,84,6},{80,87,-8},{107,77,-8},{97,65,6}};
 static {
  // x,z in the local model. Signed span indicates the direction of travel.
  for(int[] gate:LAYOUT){
   int width=Math.abs(gate[2]);
   for(int i=0;i<width;i++){
    int x=gate[0]+(gate[2]>0?i:0),z=gate[1]+(gate[2]<0?i:0);
    GATES[x*112+z]=gate[2]*16+(gate[2]>0?i:-i);
   }
  }
 }
 public static boolean atGate(int x,int z){
  return x>=0&&x<192&&z>=0&&z<112&&GATES[x*112+z]!=0;
 }
 public static boolean shutter(BlockState state,int x,int y,int z){
  if(y<64||y>68||x<0||x>=192||z<0||z>=112)return false;
  int k=GATES[x*112+z];
  if(k==0)return false;
  int i=Math.abs(k)%16,width=Math.abs(k)/16,edge=Math.min(i,width-1-i);
  if(y==68 && edge==0)return state.is(Blocks.REDSTONE_LAMP);
  if(y==68 && edge==1)return state.is(Blocks.CONCRETE.red());
  if(y==66)return state.is(i%2==0?Blocks.CONCRETE.yellow():Blocks.CONCRETE.black());
  return state.is(Blocks.POLISHED_BLACKSTONE);
 }
 // Mirror the visible fixtures around the skylight, leaving world lighting intact.
 private static final byte[] PANELS=loadPanels();
 private static byte[] loadPanels(){
  try(var in=Cabin.class.getResourceAsStream("/luna-glass/ceiling.bin")){
   byte[] bytes=in.readAllBytes();
   if(bytes.length!=192*112*3)throw new java.io.IOException("invalid ceiling map");
   return bytes;
  }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
 }
 public static int lighting(int x,int z){return PANELS[3*(x*112+z)+2]&255;}
 private static int distance(int cell,int center){
  return cell<center?center-1-cell:cell-center;
 }
 // Keep each outer rail on one axis through every bay. Row zero of the
 // liner (dz % 6 == 1) is a transverse beam with its own bolt spacing.
 private static int fixtureColumn(int dx,int dz){
  return dx>=19 && dx<=22 && dz%6!=1 ? dx+1 : dx;
 }
 public static int ceiling(BlockState state,int x,int y,int z){
  if(x<0||z<0||x>=192||z>=112)return -1;
  if(y==69||(y==72&&x>=81&&x<107&&z>=66&&z<105)||(y==74&&x>=22&&x<42&&((z>=17&&z<39)||(z>=68&&z<90)))||(y>=75&&x>=5&&x<24&&z>=36&&z<70)){
   if(state.is(Blocks.POLISHED_ANDESITE)||state.is(Blocks.POLISHED_DEEPSLATE)||
      state.getLightEmission()==15||state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock)return 12;
  }
  if(y!=71||x<77||x>123||z<4||z>50)return -1;
  int dx=distance(x,99),dz=distance(z,28);
  if(dx<6&&dz<6&&dx+dz<=7){
   if(dx==5&&dz==0)return 8;
   if(dx==0||dz==0)return dx+dz==0?10:9;
   return -1;
  }
  if(!(state.is(Blocks.POLISHED_ANDESITE)||state.is(Blocks.POLISHED_DEEPSLATE)
      ||state.is(Blocks.SEA_LANTERN)||state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock))return -1;
  if(dx<7&&dz<7)return 11;
  int col=fixtureColumn(dx,dz);
  if(col%6==3&&dz%6>=3&&col<=21&&dz<=17&&col+dz-dz%6<=27)return 1;
  return 0;
 }
 public static boolean paint(MutableQuadViewImpl q,BlockState state,int x,int y,int z){
  if(x<0||z<0||x>=192||z>=112)return false;
  Direction face=q.getCullFace();
  if(face==null)return false;
  int k=GATES[x*112+z];
  int tile=-1;
  boolean alongX=k>0;
  if(k!=0 && y==63 && face==Direction.UP && state.is(Blocks.IRON_BLOCK))tile=2;
  if(y>=69 && face.getAxis()!=Direction.Axis.Y && (state.is(Blocks.POLISHED_ANDESITE)
     ||state.is(Blocks.POLISHED_DEEPSLATE)))tile=7;
  boolean crossX=x==98||x==99,crossZ=z==27||z==28;
  if(y>=69 && face==Direction.DOWN){
   if(state.is(Blocks.POLISHED_ANDESITE)||state.is(Blocks.POLISHED_DEEPSLATE))tile=0;
   if(state.is(Blocks.SEA_LANTERN)||state.is(Blocks.OCHRE_FROGLIGHT))tile=x%6==2 && z%6>=2 && z%6<=4?1:8;
   if(y==71 && tile==0 && x>=92 && x<=105 && z>=21 && z<=34)tile=11;
   if(y==71 && (x==93||x==104) && crossZ && tile!=0)tile=8;
   if(y==71 && x>=93 && x<=104 && z>=22 && z<=33 && tile==11 && (crossX||crossZ))
    tile=crossX&&crossZ?10:9;
  }
  // Recess the bright side faces bordering the observation window.
  if(y==71 && x>=92 && x<=105 && z>=21 && z<=34 && face.getAxis()!=Direction.Axis.Y && state.is(Blocks.SEA_LANTERN))tile=7;
  int roof=face==Direction.DOWN?ceiling(state,x,y,z):-1;
  if(roof>=0)tile=roof;
  if(tile<0)return false;
  var tex=Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS).getSprite(SKINS[tile]);
  int offset=3*(x*112+z);
  int id=tile==12?((PANELS[offset]&255)<<8)|(PANELS[offset+1]&255):0;
  for(int j=0;j<4;j++){
   float a=q.sodium$getX(j),b=q.sodium$getY(j),c=q.sodium$getZ(j);
   float u=a,v=c;
   if(tile==0){u=(x%6+a)/6;v=(z%6+c)/6;}
   if(roof==0||roof==1){
    float du=x<99?1-a:a,dv=z<28?1-c:c;
    int dx=distance(x,99),dz=distance(z,28);
    u=roof==1?du:((fixtureColumn(dx,dz)+5)%6+du)/6;
    v=roof==1?dv:((dz+5)%6+dv)/6;
   }
   if(tile==2){u=alongX?a:c;v=alongX?c:a;}
   if(tile==3){u=alongX?c:a;v=1-b;}
   if(tile==7){u=face.getAxis()==Direction.Axis.X?c:a;v=1-b;}
   if(tile==9){u=crossX?(z%2+c)/2:(x%2+a)/2;v=crossX?(x-98+a)/2:(z-27+c)/2;}
   if(tile==11){u=(x-92+a)/14;v=(z-21+c)/14;}
   if(tile==10){u=(x-98+a)/2;v=(z-27+c)/2;}
   if(tile==12){
    // The outer 8 pixels repeat the adjacent surface through mip level 4.
    u=(id%64+.25f+a*.5f)/64;
    v=(id/64+.25f+c*.5f)/64;
   }
   q.setUV(j,tex.getU(Math.clamp(u,.0005f,.9995f)),tex.getV(Math.clamp(v,.0005f,.9995f)));
  }
  q.cachedSprite(tex);
  return true;
 }
}
