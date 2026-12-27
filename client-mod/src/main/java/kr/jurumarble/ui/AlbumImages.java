package kr.jurumarble.ui;

import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageOutputStream;

final class AlbumImages {
    private AlbumImages(){}
    static BufferedImage resize(BufferedImage src,int w,int h){
        if(src.getWidth()==w&&src.getHeight()==h&&src.getType()==BufferedImage.TYPE_INT_RGB)return src;
        int a=Math.max(w,src.getWidth()/2),b=Math.max(h,src.getHeight()/2);
        var dst=new BufferedImage(a,b,BufferedImage.TYPE_INT_RGB);
        var g=dst.createGraphics();
        try{
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(src,0,0,a,b,null);
        }finally{g.dispose();}
        return a==w&&b==h?dst:resize(dst,w,h);
    }
    static byte[] encode(BufferedImage src,int edge,int limit)throws IOException{
        int w=src.getWidth(),h=src.getHeight();
        double scale=Math.min(1.,(double)edge/Math.max(w,h));
        while(true){
            int a=Math.max(64,(int)Math.round(w*scale)),b=Math.max(64,(int)Math.round(h*scale));
            var rgb=resize(src,a,b);
            for(float quality:new float[]{.97f,.94f,.90f,.85f}){
                var bytes=jpeg(rgb,quality);
                if(bytes.length<=limit)return bytes;
            }
            if(a==64&&b==64)throw new IOException("JPEG size limit");
            scale*=.9;
        }
    }
    // Preserve fine colored edges and text by keeping full chroma resolution.
    static byte[] jpeg(BufferedImage rgb,float quality)throws IOException{
        var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
        var data=new ByteArrayOutputStream();
        try(var out=new MemoryCacheImageOutputStream(data)){
            writer.setOutput(out);
            var params=writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(quality);
            var meta=writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(rgb),params);
            String format=meta.getNativeMetadataFormatName();
            var tree=(javax.imageio.metadata.IIOMetadataNode)meta.getAsTree(format);
            var components=tree.getElementsByTagName("componentSpec");
            for(int i=0;i<components.getLength();i++){
                var c=(javax.imageio.metadata.IIOMetadataNode)components.item(i);
                c.setAttribute("HsamplingFactor","1");
                c.setAttribute("VsamplingFactor","1");
            }
            meta.setFromTree(format,tree);
            writer.write(null,new IIOImage(rgb,null,meta),params);
        }finally{writer.dispose();}
        return data.toByteArray();
    }
}
