import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

// Run from glass/resources with JDK 25 using java ../../tools/Ceiling.java
// Author in local block coordinates, then pack only unique 16px plates.
class Ceiling {
 static BufferedImage sheet=new BufferedImage(3072,1792,BufferedImage.TYPE_INT_RGB);
 static Graphics2D g=sheet.createGraphics();
 static int[] code=new int[192*112];
 static int ink=0x202c39, steel=0x647788, edge=0xc4d2d8, white=32;
 static int p(double a){return (int)Math.round(a*16);}
 static void box(double x,double z,double w,double h,int c){
  g.setColor(new Color(c));g.fillRect(p(x),p(z),p(x+w)-p(x),p(z+h)-p(z));
 }
 static void line(double x,double z,double X,double Z,int w,int c){
  g.setColor(new Color(c));g.setStroke(new BasicStroke(w,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER));
  g.drawLine(p(x),p(z),p(X),p(Z));
 }
 static void bolt(double x,double z){
  box(x-.1875,z-.1875,.375,.375,ink);box(x-.125,z-.125,.25,.25,edge);box(x-.06,z-.06,.12,.12,steel);
 }
 static void brace(double x,double z,double X,double Z){
  line(x,z,X,Z,16,ink);line(x,z,X,Z,12,steel);line(x,z,X,Z,8,0x8799a6);line(x,z,X,Z,4,0x465463);
  int n=Math.max(1,(int)(Math.hypot(X-x,Z-z)/3));
  for(int i=0;i<n;i++){double t=(i+.5)/n;bolt(x+t*(X-x),z+t*(Z-z));}
 }
 // Composite complete fixtures after all room and crossing masks.
 record Lamp(int x,int z,int w,int h,int color){}
 static final ArrayList<Lamp> lights=new ArrayList<>();
 static void lamp(int x,int z,int w,int h,int color){
  lights.add(new Lamp(x,z,w,h,color));
 }
 static void paintLamp(int x,int z,int w,int h,int color){
  System.out.println(x+" "+z+" "+w+" "+h+" "+color);
  for(int i=x;i<x+w;i++)for(int j=z;j<z+h;j++)
   if(code[i*112+j]!=0)throw new IllegalStateException("Overlapping lamp "+x+","+z);
  for(int i=x;i<x+w;i++)for(int j=z;j<z+h;j++)code[i*112+j]=color;
  // Keep the light volume on whole blocks while centering a slim diffuser
  // across the seam between two rows of ceiling panels.
  double height=w==2&&h==2?1:h;
  // Compensate for full-block brightness on the exposed panel shoulders.
  if(height<h)box(x,z,w,h,0x566374);
  paintDiffuser(x,z+(h-height)*.5,w,height);
 }
 static void paintDiffuser(double x,double z,double w,double h){
  boolean v=h>w;
  box(x-.125,z-.125,w+.25,h+.25,ink);
  box(x,z,w,h,steel);box(x+.0625,z+.0625,w-.125,h-.125,edge);
  box(x+.125,z+.125,w-.25,h-.25,0x3a4e5d);
  box(x+.1875,z+.1875,w-.375,h-.375,0xeaffff);
  box(x+.25,z+.25,w-.5,h-.5,0xffffff);
  if(w+h>2)for(int i=0;i<3;i++){
   double d=.25+.1875*i;
   for(int s:new int[]{-1,1}){
    double offset=s<0?-d:(v?h:w)+d-.125;
    if(v)box(x+w*.5-.3125,z+offset,.625,.125,0x405261);
    else box(x+offset,z+h*.5-.3125,.125,.625,0x405261);
   }
  }
 }
 static void ring(double x,double z,double r,int c){
  for(int k=0;k<4;k++){
   double a=r*.4375;
   brace(x-a,z-r,x+a,z-r);brace(x+a,z-r,x+r,z-a);
   bolt(x-a,z-r);bolt(x+a,z-r);
   line(x-a+.25,z-r,x+a-.25,z-r,3,c);
   g.rotate(Math.PI/2,p(x),p(z));
  }
  g.setTransform(new java.awt.geom.AffineTransform());
 }
 static void duct(int x,int z,int w,int h){
  box(x,z,w,h,ink);box(x+.125,z+.125,w-.25,h-.25,edge);box(x+.25,z+.25,w-.5,h-.5,ink);
  for(double i=.375;i<h-.25;i+=.25)box(x+.375,z+i,w-.75,.125,steel);
  for(double a:new double[]{.1875,w-.1875})for(double b:new double[]{.1875,h-.1875})bolt(x+a,z+b);
 }
 static void area(int x,int z,int X,int Z,int color){
  g.setClip(x*16,z*16,(X-x)*16,(Z-z)*16);box(x,z,X-x,Z-z,color);
  for(int i=x;i<X;i++)Arrays.fill(code,i*112+z,i*112+Z,0);
 }
 static void hall(int x,int z,int X,int Z){
  area(x,z,X,Z,0x9ba9b4);
  boolean v=Z-z>X-x;
  int len=v?Z-z:X-x, width=v?X-x:Z-z;
  double mid=width*.5;
  for(int s:new int[]{-1,1}){
   double a=mid+s*(mid-(width<=6?.625:1.25));
   if(v)brace(x+a,z,x+a,Z);else brace(x,z+a,X,z+a);
  }
  int n=Math.max(1,len/6);
  for(int i=0;i<n;i++){
   // Leave the junction to the through corridor.
   if((x==134&&i==2)||(x==149&&i==2)||(x==29&&i==2)||(x==49&&i==1))continue;
   int b=(len*(2*i+1)/n-3)/2;
   if(x==139&&z==35)b=2;
   // Leave the camera mounting plate clear at the east junction.
   if(x==139&&z==54&&i==1)b+=2;
   if(width%2==1){
    if(v)lamp(x+width/2,z+b,1,3,i%3==1?75:white);else lamp(x+b,z+width/2,3,1,i%3==1?75:white);
   }else for(int a:new int[]{width/2-2,width/2+1}){
    if(v)lamp(x+a,z+b,1,3,i%3==1?75:white);else lamp(x+b,z+a,3,1,i%3==1?75:white);
   }
  }
 }
 static void draw(){
  box(0,0,192,112,0x99a6b0);
  int[][] halls={{41,22,78,30},{62,29,69,34},{123,22,133,30},{139,35,146,45},{134,40,156,48},{149,41,156,61},{155,46,168,54},{139,54,155,61},{139,60,146,73},{106,77,133,85},{121,84,127,90},{97,50,103,67},{102,56,112,64},{29,38,36,69},{23,49,44,57},{41,75,56,83},{49,82,56,95},{50,87,82,95},{59,83,65,88}};
  for(int[] r:halls)hall(r[0],r[1],r[2],r[3]);
  // Reactor collar and radial supports
  area(5,36,24,70,0x778090);
  brace(10.5,36,10.5,70);brace(5,52.125,24,52.125);
  ring(10.5,52.125,4,0xc683ec);ring(10.5,52.125,5.25,0xb884e6);
  for(int z:new int[]{43,60}){lamp(9,z,3,1,77);lamp(15,z,3,1,white);}
  for(int z:new int[]{46,55})lamp(20,z,1,3,77);
  // Mirrored engine gantries
  for(int z:new int[]{28,79}){
   area(22,z-11,42,z+11,0x7d8791);
   for(int x:new int[]{26,34,38}){
    brace(x,z-11,x,z+11);brace(x+1,z-11,x+1,z+11);
    box(x+.125,z-11,.75,22,ink);
    // Keep warning inserts clear of bolts and transverse beams.
    for(int j:new int[]{-9,-7,-2,-1,1,2,7,9})
     box(x+.25,z+j-.1875,.5,.375,0xd39a39);
   }
   for(int s:new int[]{-1,1}){
    brace(22,z+s*4,42,z+s*4);
    lamp(28,z+s*7,5,1,70);lamp(36,z+s*7,1,1,75);
    lamp(24,z+(s<0?-8:5),1,3,white);
   }
   duct(29,z-2,3,4);
  }
  // Security monitor bank
  area(43,40,55,63,0x788891);
  for(int x:new int[]{46,52})brace(x,40,x,63);
  for(int z:new int[]{44,49,56,60})lamp(47,z,4,1,z<53?74:white);
  // Medical bays
  area(56,33,77,57,0xc6d3d9);
  for(int x:new int[]{63,67})brace(x,33,x,57);
  for(int z:new int[]{36,41,46,50}){
   for(int x:new int[]{59,68})lamp(x,z,3,1,white);
   lamp(64,z,2,1,74);
  }
  ring(69.5,53.5,1.625,0x51c6bd);
  // Electrical cable ladder with insulated runs
  area(59,61,79,84,0x858888);
  for(int x:new int[]{63,66,73})brace(x,61,x,84);
  for(int z=61;z<84;z+=2)brace(63,z,66,z);
  for(int i=0;i<3;i++){
   int c=new int[]{0xb44837,0xd39f41,0x426f92}[i];
   double x=63.75+i*.75,z=64+i*.75;
   line(x,84,x,z,9,ink);line(x,z,79,z,9,ink);
   line(x,84,x,z,5,c);line(x,z,79,z,5,c);
  }
  for(int z:new int[]{68,75,80}){lamp(69,z,2,1,70);lamp(61,z-1,1,3,white);}
  // Freight rails
  area(81,66,107,105,0x93918b);
  for(int x:new int[]{88,100}){
   brace(x,66,x,105);brace(x+2,66,x+2,105);
   for(int z=67;z<105;z+=3)line(x+.5,z,x+1.5,z,5,0xc08c39);
  }
  for(int z=71;z<=99;z+=8){
   brace(81,z-2,107,z-2);lamp(92,z,6,1,white);
   // The short north pair clears the drum and the sloping corner.
   for(int x:new int[]{85,104})lamp(x,z==71?70:z,1,z==71?2:3,71);
  }
  // Map table
  area(111,56,132,75,0x919fa3);
  for(int x:new int[]{115,127})brace(x,56,x,75);
  for(int z:new int[]{62,71}){brace(115,z,127,z);lamp(119,z,4,1,73);}
  for(int x:new int[]{116,125})lamp(x,65,1,3,white);
  for(int x:new int[]{114,120,126})lamp(x,58,3,1,white);
  // Comms
  area(109,89,131,105,0x95918a);
  for(int z:new int[]{92,99,103})brace(109,z,131,z);
  for(int x:new int[]{112,118,124}){duct(x,94,4,2);lamp(x,97,4,1,70);lamp(x,101,4,1,white);}
  // Shields
  area(132,72,152,95,0x9b9fa3);
  ring(142,81,5,0xffbb38);ring(142,81,6.25,0xd58d29);
  for(int z:new int[]{77,84})lamp(140,z,4,1,71);
  for(int x:new int[]{138,145})lamp(x,79,1,4,71);
  for(int x:new int[]{133,150})lamp(x,79,1,4,white);
  lamp(140,90,4,1,white);
  // Oxygen
  area(120,39,135,54,0xa4b1a7);
  for(int z:new int[]{44,50})brace(120,z,135,z);
  duct(126,45,4,4);lamp(124,45,1,4,72);lamp(131,45,1,4,72);
  // Offset the two caps to clear the tank and the filter baskets.
  lamp(126,42,3,1,white);lamp(128,52,3,1,white);
  // Navigation
  area(167,40,183,60,0x929eaf);
  int consoleX=177;
  for(int s:new int[]{-1,1}){
   brace(167,50+s*6,176,50+s*6);brace(176,50+s*6,183,50+s*2);
   lamp(169,s<0?45:54,6,1,white);lamp(consoleX-2,s<0?47:52,4,1,76);
  }
  duct(169,49,3,2);
  for(double z:new double[]{48.625,51.375})line(172,z,180,z,4,steel);
  lamp(consoleX-1,49,2,2,white);
  // Central round console
  area(132,14,152,36,0x938a8c);
  brace(132,24.5,152,24.5);
  brace(142.5,14,142.5,19.25);brace(142.5,29.75,142.5,36);
  ring(142.5,24.5,5.25,0xd54c40);
  for(int z:new int[]{21,27})lamp(140,z,5,1,69);
  for(int x:new int[]{135,149})lamp(x,23,1,3,white);
  lamp(140,32,5,1,white);
  // Cap rails at the transitions to decks with different ceiling heights.
  g.setClip(null);
  brace(81.625,87,81.625,95);
  brace(106.125,77,106.125,85);
  brace(131.75,77,131.75,85);
 }
 public static void main(String[] args)throws Exception{
  draw();
  g.setClip(null);
  for(Lamp l:lights)paintLamp(l.x,l.z,l.w,l.h,l.color);
  g.dispose();
  // Noise belongs to the original surface, including the halo used for mipmaps.
  var rng=new Random(37); int[] grain=rng.ints(256,-2,3).toArray();
  for(int i=0;i<sheet.getWidth();i++)for(int j=0;j<sheet.getHeight();j++){
   int rgb=sheet.getRGB(i,j), lum=rgb>>16&255;
   if(lum>60&&lum<230)sheet.setRGB(i,j,rgb+0x010101*(grain[i%16+16*(j%16)]+(j%16%7==0?3:0)));
  }
  BufferedImage atlas=new BufferedImage(2048,2048,BufferedImage.TYPE_INT_RGB);
  var ids=new HashMap<String,Integer>();
  try(var out=new DataOutputStream(new FileOutputStream("luna-glass/ceiling.bin"))){
   for(int x=0;x<192;x++)for(int z=0;z<112;z++){
    int[] a=new int[1024];
    for(int j=0;j<32;j++)for(int i=0;i<32;i++)
     a[j*32+i]=sheet.getRGB(Math.clamp(16*x+i-8,0,3071),Math.clamp(16*z+j-8,0,1791));
    int id=ids.computeIfAbsent(Arrays.toString(a),k->ids.size());
    if(id>=4096)throw new IOException("atlas overflow");
    atlas.setRGB(id%64*32,id/64*32,32,32,a,0,32);
    out.writeShort(id);out.writeByte(code[x*112+z]);
   }
  }
  System.err.println(ids.size()+" unique ceiling tiles");
  ImageIO.write(atlas,"png",new File("assets/luna_glass/textures/block/ceiling.png"));
 }
}
