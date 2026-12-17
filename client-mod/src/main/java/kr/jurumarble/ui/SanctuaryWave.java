package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

/** Follow SceneDebug.floorRadius in world space, without sampling the screen. */
final class SanctuaryWave {
    private static final Identifier TILE=Identifier.withDefaultNamespace("textures/block/sandstone_top.png");
    private static double crest(double x){return exp(-x*x);}

    static void draw(LevelRenderContext ctx,double age){
        if(age<0 || age>=90)return;
        var cam=ctx.levelState().cameraRenderState.pos;
        double radius=46*pow(age/68.,.78);
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucent(TILE),(pose,out)->{
            int range=min(45,(int)ceil(radius+1));
            for(int z=-range;z<range;z++)for(int x=-range;x<range;x++){
                double r=hypot(x+.5,z+.5),d=radius-r;
                if(d<0 || d>12 || r>45)continue;
                double first=crest((d-1.85)/1.42),second=crest((d-7.0)/1.45);
                double k=first+.41*second;
                if(k<.02)continue;
                float height=(float)(1.20*first+.46*second);
                int alpha=(int)(232*sqrt(k)*min(1.,d/.8)*min(1.,(90-age)/6.));
                int tint=(alpha<<24)|0xff0000|((int)(164+80*k)<<8)|(int)(62+112*k);
                float px=(float)(x-cam.x),pz=(float)(18+z-cam.z),base=(float)(170.045-cam.y);
                tile(pose,out,px,base,pz,height,tint);
            }
        });
    }
    private static void tile(PoseStack.Pose pose,VertexConsumer v,float x,float y,float z,float h,int color){
        for(int side=0;side<5;side++)for(int j=0;j<4;j++){
            int u=j==1 || j==2?1:0,w=j>>1;
            float dx=switch(side){case 1->0;case 2->1;default->u;};
            float dz=switch(side){case 1,2->u;case 3->0;case 4->1;default->1-w;};
            float dy=side==0?h:h*w;
            v.addVertex(pose,x+.014f+.972f*dx,y+dy,z+.014f+.972f*dz)
                .setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(pose,0,1,0);
        }
    }
}
