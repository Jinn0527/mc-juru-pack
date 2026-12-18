package kr.jurumarble.ui;

import net.minecraft.resources.Identifier;
import static java.lang.Math.*;

final class GardenDial {
    // The final date and all three hands lock together at midnight.
    static double progress(double t){
        double u=clamp((t-8)/248,0.,1.);
        double burst=.5+.5*Math.tanh(8.4*(u-.5))/Math.tanh(4.2);
        return .94*burst+.06*u*u*(3-2*u);
    }
    static void date(net.minecraft.client.gui.GuiGraphicsExtractor g,double t){
        if(t>=308)return;
        var font=net.minecraft.client.Minecraft.getInstance().font;
        int day=(int)floor(progress(t)*365);
        var date=java.time.LocalDate.of(2027,1,1).minusDays(day);
        String text=date.getYear()+"년 "+date.getMonthValue()+"월 "+date.getDayOfMonth()+"일";
        var face=new net.minecraft.network.chat.FontDescription.Resource(Identifier.parse("jurumarble:sanctuary"));
        var label=net.minecraft.network.chat.Component.literal(text).withStyle(s->s.withFont(face));
        int w=font.width(label);
        float scale=min(g.guiHeight()/225f,g.guiWidth()*.72f/(w+24));
        int alpha=(int)(255*clamp((308-t)/16,0.,1.));
        g.pose().pushMatrix();
        g.pose().translate(g.guiWidth()*.5f,g.guiHeight()*.88f);
        g.pose().scale(scale,scale);
        g.fill(-w/2-10,-5,w/2+10,15,(alpha*3/4)<<24|0x100c19);
        g.fill(-w/2-10,15,w/2+10,16,alpha<<24|0xdcb766);
        g.text(font,label,-w/2,0,alpha<<24|(day==365?0xffd471:0xfff1cc),true);
        g.pose().popMatrix();
    }
}
