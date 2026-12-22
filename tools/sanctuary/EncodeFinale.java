import java.awt.image.*;
import java.io.*;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** Encode 1440-square BGR24 frames from stdin. Each JPEG contains only changed 16px tiles.
 * Keep the last transmitted reference, so small slow changes accumulate instead of disappearing. */
public class EncodeFinale {
    static final int SIDE=1440, TILE=16, COLS=SIDE/TILE, STRIDE=SIDE*3;
    static boolean changed(byte[] a,byte[] b,int offset){
        int diff=0;
        for(int y=0;y<TILE;y++,offset+=STRIDE){
            for(int j=offset;j<offset+TILE*3;j+=3) {
                int d=Math.abs((a[j+1]&255)-(b[j+1]&255));
                diff+=d;
                if(d>32 || diff>480)return true;
            }
        }
        return false;
    }
    public static void main(String[] args)throws IOException {
        byte[] frame=new byte[SIDE*STRIDE],ref=frame.clone();
        var atlas=new BufferedImage(SIDE,SIDE,BufferedImage.TYPE_3BYTE_BGR);
        byte[] data=((DataBufferByte)atlas.getRaster().getDataBuffer()).getData();
        var jpeg=ImageIO.getImageWritersByFormatName("jpeg").next();
        var params=jpeg.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(.91f);
        try(var in=new DataInputStream(System.in);
            var out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))){
            out.writeInt(0x4a463031); // JF01
            for(int n=0;n<2220;n++){
                in.readFully(frame);
                int count=0;
                for(int tile=0;tile<COLS*COLS;tile++){
                    int src=(tile/COLS*STRIDE+tile%COLS*3)*TILE;
                    if(n!=0 && !changed(frame,ref,src))continue;
                    int dst=(count/COLS*STRIDE+count%COLS*3)*TILE;
                    for(int y=0;y<TILE;y++,src+=STRIDE,dst+=STRIDE){
                        System.arraycopy(frame,src,ref,src,TILE*3);
                        System.arraycopy(frame,src,data,dst,TILE*3);
                    }
                    out.writeShort(tile);
                    count++;
                }
                out.writeShort(65535);
                if(count!=0){
                    var bytes=new ByteArrayOutputStream();
                    try(var os=new MemoryCacheImageOutputStream(bytes)){
                        jpeg.setOutput(os);
                        var patch=atlas.getSubimage(0,0,SIDE,TILE*Math.ceilDiv(count,COLS));
                        jpeg.write(null,new IIOImage(patch,null,null),params);
                    }
                    out.writeInt(bytes.size());
                    bytes.writeTo(out);
                }
                if(n%120==0)System.err.println(n+" "+out.size());
            }
            if(in.read()!=-1)throw new IOException("Extra frames");
        }finally{jpeg.dispose();}
    }
}
