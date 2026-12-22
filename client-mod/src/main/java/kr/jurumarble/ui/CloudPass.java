package kr.jurumarble.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

/** Wind carries a continuous bank across the dimension handoff. */
public final class CloudPass {
    public static final Identifier ID=Identifier.parse("jurumarble_ui:cloud_pass");
    private static final int W=384,H=320;
    private static long start;
    private static DynamicTexture image;
    static void begin(){warm();start=System.nanoTime();}
    public static void stop(){start=0;}
    public static boolean active(){return start!=0 && Whorl.elapsed(start)<24;}
    private static double sample(int x,int y){
        int k=x*378551+y*859433;
        k=(k^(k>>>13))*134775813;
        return ((k^(k>>>16))&65535)/65535.;
    }
    static double noise(int x,int y,int size){
        int i=x/size,j=y/size;
        double a=Whorl.ease((x%size)/(double)size),b=Whorl.ease((y%size)/(double)size);
        return (1-b)*((1-a)*sample(i,j)+a*sample(i+1,j))+b*((1-a)*sample(i,j+1)+a*sample(i+1,j+1));
    }
    static void warm(){
        if(image!=null)return;
        image=new DynamicTexture("Clock tower clouds",W,H,false);
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            double n=.54*noise(x,y,48)+.29*noise(x,y,22)+.13*noise(x,y,9)+.04*noise(x,y,4);
            double edge=hypot((x-192)*.83,y-160)+50*(n-.5);
            int a=(int)(255*Whorl.ease((144-edge)/66)*Whorl.ease((159-abs(y-160))/18.)*Whorl.ease((191-abs(x-192))/22.));
            double light=Whorl.ease((n-.19)*1.72);
            int rgb=Whorl.col(161+94*light,158+84*light,195+43*light);
            image.getPixels().setPixel(x,y,a<<24|rgb&0xffffff);
        }
        Minecraft.getInstance().getTextureManager().register(ID,image); image.upload();
    }
    public static void draw(GuiGraphicsExtractor g,double reveal){
        double age=Whorl.elapsed(start);
        int w=g.guiWidth(),h=g.guiHeight();
        // Keep the same filtering as the cinematic when the GUI magnifies the cloud bank.
        var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        var view=Minecraft.getInstance().getTextureManager().getTexture(ID).getTextureView();
        // Successive billows expand from the vanishing point and stream past the lens.
        for(int i=0;i<4;i++){
            double phase=age*.62+i*.25;
            double f=phase-floor(phase);
            double r=.78/(1.23-f);
            int width=(int)(w*r*1.85),height=(int)(w*r*1.52);
            int x=(w-width)/2+(int)(width*.074*sin(i*4.75+floor(phase)));
            int y=(h-height)/2+(int)(height*.044*cos(i*3.41+floor(phase)));
            double fog=Whorl.ease((age-i*.10)/1.22)*Whorl.ease(f*5)*Whorl.ease((1-f)*6);
            int tint=(int)(255*fog)<<24|0xffffff;
            ((GuiBlitInvoker)g).jurumarble$blit(RenderPipelines.GUI_TEXTURED,view,sampler,x,y,x+width,y+height,0,1,0,1,tint);
        }
    }
}
