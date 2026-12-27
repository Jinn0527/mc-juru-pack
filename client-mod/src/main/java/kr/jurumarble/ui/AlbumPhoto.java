package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.io.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class AlbumPhoto {
    static final Identifier SHEET=Identifier.parse("jurumarble_ui:textures/film/album.png");
    static int serial;
    final int sharedId;
    byte[] jpeg;
    private boolean requested;
    private int filled;
    void part(java.nio.ByteBuffer b){
        int n=b.getInt(),offset=b.getInt();
        if(n<1||n>2<<20||offset!=filled||b.remaining()>n-offset)return;
        if(offset==0)jpeg=new byte[n];
        if(jpeg==null||jpeg.length!=n)return;
        filled+=b.remaining();b.get(jpeg,offset,filled-offset);
    }
    boolean fetched(){return jpeg!=null&&filled==jpeg.length;}
    private final Identifier id=Identifier.parse("jurumarble_ui:album/"+(++serial));
    private CompletableFuture<BufferedImage> loading;
    private boolean failed;
    private int width,height;
    AlbumPhoto(int id,byte[] jpeg){sharedId=id;this.jpeg=jpeg;filled=jpeg==null?0:jpeg.length;}
    BufferedImage read()throws IOException{
        var image=ImageIO.read(new ByteArrayInputStream(jpeg));
        if(image==null)throw new IOException();
        return image;
    }
    static BufferedImage scale(BufferedImage src,int x,int y,int w,int h,int outW,int outH){
        var dst=new BufferedImage(outW,outH,BufferedImage.TYPE_INT_RGB);
        var g=dst.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src,0,0,outW,outH,x,y,x+w,y+h,null);g.dispose();
        return dst;
    }
    void release(){
        if(width!=0)Minecraft.getInstance().getTextureManager().release(id);
        width=height=0;
        if(loading!=null)loading.cancel(false);
        loading=null;
    }
    private boolean ready(){
        if(!fetched()){
            if(!requested){requested=true;Album.send(14,sharedId);}
            return false;
        }
        if(width>0)return true;
        if(failed)return false;
        if(loading==null)loading=CompletableFuture.supplyAsync(()->{
            try{
                var im=read();int w=im.getWidth(),h=im.getHeight();
                double f=Math.min(1,512.0/Math.max(w,h));
                return scale(im,0,0,w,h,Math.max(1,(int)(w*f)),Math.max(1,(int)(h*f)));
            }catch(Exception ex){return null;}
        },Album.WORK);
        if(!loading.isDone())return false;
        var image=loading.getNow(null);loading=null;
        if(image==null){failed=true;return false;}
        width=image.getWidth();height=image.getHeight();
        var tex=new DynamicTexture("Album",width,height,false);
        var pixels=tex.getPixels();
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)pixels.setPixel(x,y,image.getRGB(x,y));
        tex.upload();Minecraft.getInstance().getTextureManager().register(id,tex);
        return true;
    }
    static void original(GuiGraphicsExtractor g,int slot,int x,int y,int size){
        int i=slot-1;
        g.blit(RenderPipelines.GUI_TEXTURED,SHEET,x,y,(i%5)*192f,(i/5)*192f,size,size,192,192,960,960);
    }
    record Crop(AlbumPhoto photo,double x,double y,double zoom){
        Crop(AlbumPhoto p){this(p,.5,.5,1);}
        int side(int w,int h){return Math.max(1,(int)(Math.min(w,h)/zoom));}
        int pos(int w,int size,double center){return Math.clamp((int)Math.round(w*center-size*.5),0,w-size);}
        Crop adjust(double dx,double dy,double factor){
            int w=photo.width,h=photo.height;
            if(w==0)return this;
            double z=Math.clamp(zoom*factor,1,4),s=Math.min(w,h)/z;
            return new Crop(photo,Math.clamp(x-dx*s/w,s/2/w,1-s/2/w),Math.clamp(y-dy*s/h,s/2/h,1-s/2/h),z);
        }
        void draw(GuiGraphicsExtractor g,int left,int top,int size){
            if(!photo.ready()){
                g.fill(left,top,left+size,top+size,photo.failed?0xff8a3931:0xff665848);
                return;
            }
            int w=photo.width,h=photo.height,s=side(w,h);
            g.blit(RenderPipelines.GUI_TEXTURED,photo.id,left,top,pos(w,s,x),pos(h,s,y),size,size,s,s,w,h);
        }
        byte[] encode()throws IOException{
            var im=photo.read();int w=im.getWidth(),h=im.getHeight(),s=side(w,h);
            for(int n=Math.min(1024,Math.max(64,s));n>=64;n/=2){
                var data=Album.jpeg(scale(im,pos(w,s,x),pos(h,s,y),s,s,n,n));
                if(data.length<=FinaleShots.MAX_BYTES)return data;
            }
            throw new IOException();
        }
    }
}
