import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.*;

// Run from the pack root with JDK 25. Use the middle of each actual film cut.
class AlbumSheet {
    public static void main(String[] args) throws Exception {
        var lines=Files.readAllLines(Path.of("../server/docs/photo-finale/finale-cuts.tsv"));
        int[] start=lines.stream().skip(1).mapToInt(s->Integer.parseInt(s.split("\t")[1])).toArray();
        int side=192;
        var sheet=new BufferedImage(side*5,side*5,BufferedImage.TYPE_INT_RGB);
        var canvas=new BufferedImage(1440,1440,BufferedImage.TYPE_INT_RGB);
        var draw=canvas.createGraphics();var dest=sheet.createGraphics();
        dest.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(Path.of("media/finale/film.jf"))))){
            if(in.readInt()!=0x4a463031)throw new IOException();
            int[] tiles=new int[8100];int slot=0;
            for(int n=0;n<2220;n++){
                int count=0;
                for(int i;(i=in.readUnsignedShort())!=65535;)tiles[count++]=i;
                if(count>0){
                    var im=ImageIO.read(new ByteArrayInputStream(in.readNBytes(in.readInt())));
                    for(int k=0;k<count;k++){
                        int x=tiles[k]%90*16,y=tiles[k]/90*16,u=k%90*16,v=k/90*16;
                        draw.drawImage(im,x,y,x+16,y+16,u,v,u+16,v+16,null);
                    }
                }
                if(n==(start[slot]+(slot==24?2220:start[slot+1]))/2){
                    var frame=canvas.getSubimage(80,80,1280,1280);
                    dest.drawImage(frame,slot%5*side,slot/5*side,side,side,null);
                    var folder=Path.of("client-mod/src/main/resources/album");
                    Files.createDirectories(folder);
                    var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
                    try(var output=ImageIO.createImageOutputStream(folder.resolve((slot+1)+".jpg").toFile())){
                        writer.setOutput(output);
                        var params=writer.getDefaultWriteParam();
                        params.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                        params.setCompressionQuality(.97f);
                        writer.write(null,new javax.imageio.IIOImage(frame,null,null),params);
                    }finally{writer.dispose();}
                    if(++slot==25)break;
                }
            }
        }
        var file=Path.of("client-mod/src/main/resources/assets/jurumarble_ui/textures/film/album.png");
        Files.createDirectories(file.getParent());
        ImageIO.write(sheet,"png",file.toFile());
    }
}
