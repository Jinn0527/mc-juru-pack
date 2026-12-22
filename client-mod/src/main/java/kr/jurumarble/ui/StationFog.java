package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class StationFog {
    public static final Identifier FIELD=Identifier.parse("jurumarble_ui:station_density");
    private static DynamicTexture noise;
    private StationFog(){}
    public static Vec3 eye(Vec3 world){
        if(!Whorl.atStation(world))return null;
        Vec3 local=world.subtract(Whorl.station);
        if(local.y>13 && local.z<0)return null;
        warm();
        return local;
    }
    // One bilinear lookup interpolates XY in two consecutive noise planes.
    static void warm(){
        if(noise!=null)return;
        var tex=new DynamicTexture("Station density",256,256,false);
        var rng=new java.util.Random(73648);
        int[] values=rng.ints(65536,0,256).toArray();
        for(int y=0;y<256;y++)for(int x=0;x<256;x++){
            int lo=values[y*256+x],hi=values[((y+17)&255)*256+((x+37)&255)];
            tex.getPixels().setPixel(x,y,0xff000000|(lo<<16)|(hi<<8));
        }
        Minecraft.getInstance().getTextureManager().register(FIELD,tex);tex.upload();noise=tex;
    }
}
