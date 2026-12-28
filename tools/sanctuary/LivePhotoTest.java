package kr.jurumarble.ui;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Run with the built UI jar on the classpath. No game or player files needed. */
public final class LivePhotoTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}

    public static void main(String[] args)throws Exception{
        var source=new BufferedImage(384,256,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<256;y++)for(int x=0;x<384;x++)
            source.setRGB(x,y,(4*(y/64)+x/96)*0x101010);
        var small=LivePhoto.resize(source,48,32,4);
        byte[] still=AlbumImages.jpeg(source.getSubimage(288,64,96,64),.95f);
        byte[] tiles=LivePhoto.encode(small,100000,4);
        byte[] raw=LivePhoto.join(still,tiles,4);
        var clip=AlbumMotion.initial(2).trim(new AlbumMotion.Span(3,12,63));
        var edited=AlbumMotion.attach(raw,clip);
        var sheet=LivePhoto.sheet(edited);
        check(sheet.offset()==still.length&&sheet.length()==tiles.length);
        check(AlbumMotion.read(edited).span().equals(clip.span()));
        check(Arrays.equals(AlbumMotion.attach(edited,null),raw));
        check(LivePhoto.sheet(still)==null);
        check(ImageIO.read(new ByteArrayInputStream(edited)).getWidth()==96);
        var grid=ImageIO.read(new ByteArrayInputStream(edited,sheet.offset(),sheet.length()));
        for(int i=0;i<16;i++){
            int gray=grid.getRGB(48*(i%4)+24,32*(i/4)+16)&255;
            check(Math.abs(gray-i*16)<=2);
        }
        for(int n:new int[]{-1,0,1,raw.length,Integer.MAX_VALUE}){
            var bad=raw.clone();
            ByteBuffer.wrap(bad).putInt(bad.length-10,n);
            check(LivePhoto.sheet(bad)==null);
        }
        for(int i=0;i<raw.length;i++)check(LivePhoto.sheet(Arrays.copyOf(raw,i))==null);
        var fast=LivePhoto.resize(source,40,24,8);
        byte[] samples=LivePhoto.encode(fast,100000,8);
        var burst=LivePhoto.join(still,samples,8);
        check(LivePhoto.sheet(burst).grid()==8&&sheet.grid()==4);
        var slow=new AlbumMotion.Span(27,33,60);
        var timed=AlbumMotion.attach(burst,clip.trim(slow));
        check(AlbumMotion.read(timed).span().equals(slow));
        check(Arrays.equals(AlbumMotion.attach(timed,null),burst));
        check(slow.sample(0,63)==27&&slow.sample(59,63)==33);
        check(AlbumMotion.Span.ALL.sample(0,63)==0&&AlbumMotion.Span.ALL.sample(59,63)==60);
        // V4 stored start and end in units of 1/15 second.
        ByteBuffer.wrap(edited).putInt(raw.length,0x4a4d3034);
        check(AlbumMotion.read(edited).span().equals(new AlbumMotion.Span(12,48,63)));
        var burstFrames=new BufferedImage[31];
        Arrays.fill(burstFrames,source);
        burstFrames[30]=AlbumImages.resize(small,384,256);
        var half=LiveFilm.encode(still,burstFrames,8<<20);
        var film=LiveFilm.read(half);
        check(film!=null&&film.key(29)==0&&film.key(30)==30);
        check(film.image(0).getWidth()==384&&film.image(30).getHeight()==256);
        check(AlbumMotion.initial(2,6).span().duration(63)==30);
        var zoom=clip.trim(new AlbumMotion.Span(18,24,60));
        var tagged=AlbumMotion.attach(half,zoom);
        check(AlbumMotion.read(tagged).span().equals(zoom.span()));
        check(LiveFilm.read(tagged).key(29)==0);
        check(LiveFilm.read(Arrays.copyOf(half,half.length-1))==null);
        for(int badOffset:new int[]{-1,0,half.length,Integer.MAX_VALUE}){
            var broken=half.clone();
            ByteBuffer.wrap(broken).putInt(still.length+16,badOffset);
            check(LiveFilm.read(broken)==null);
        }
        System.out.println("LivePhotoTest passed");
    }
}
