package kr.jurumarble.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import kr.jurumarble.ui.mixin.GuiBlitInvoker;
import kr.jurumarble.ui.mixin.PipelinesAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/** One layout per pause screen. Vanilla widgets keep their actions, tooltips and narration. */
public final class MenuGlass {
    public interface Owner { MenuGlass juru$layout(); }
    private static final RenderPipeline PIPE = PipelinesAccessor.jurumarble$register(
        RenderPipeline.builder(PipelinesAccessor.jurumarble$guiTextured())
            .withLocation(Identifier.parse("jurumarble_ui:pipeline/pause"))
            .withFragmentShader(Identifier.parse("jurumarble_ui:core/pause")).build());
    private static final Identifier MASK = Identifier.parse("jurumarble_ui:textures/gui/sprites/hud/frost.png");
    private static final FontDescription FONT = new FontDescription.Resource(Identifier.parse("jurumarble:galmuri"));
    private static final Component[] ACTIONS = {
        Component.translatable("menu.returnToGame"), Component.translatable("menu.options"),
        Component.translatable("options.worldOptions.button"), Component.translatable("gui.advancements"),
        Component.translatable("gui.stats")
    };
    private static final int RESUME=0, LEAVE=5;
    private final int x,y,w,h,rail,start;
    private final boolean galmuri;
    private final IdentityHashMap<AbstractButton,Integer> roles = new IdentityHashMap<>();
    private final Component[] labels = new Component[6];
    private final Component title, name;
    private static final Component ESC = Component.literal("Esc");

    public static MenuGlass create(PauseScreen screen) {
        var mc=Minecraft.getInstance();
        if(!GlassHud.liquid() || !screen.showsPauseMenu() || mc.player==null
                || screen.width<310 || screen.height<230)return null;
        var actions=new AbstractButton[6];
        var tools=new ArrayList<AbstractButton>();
        StringWidget title=null;
        for(var child:screen.children()){
            if(child instanceof StringWidget t && t.getMessage().equals(screen.getTitle()))title=t;
            if(!(child instanceof AbstractButton b) || !b.visible)continue;
            if(b instanceof SpriteIconButton){ tools.add(b); continue; }
            // A server may add arbitrary dialog buttons. Leave its layout intact.
            if(!(b instanceof Button.Plain))return null;
            int role=-1;
            for(int i=0;i<ACTIONS.length;i++)if(b.getMessage().equals(ACTIONS[i]))role=i;
            if(b.getMessage().equals(CommonComponents.disconnectButtonLabel(mc.isLocalServer())))role=LEAVE;
            if(role<0 || actions[role]!=null)return null;
            actions[role]=b;
        }
        for(var a:actions)if(a==null)return null;
        if(title==null || tools.size()>4)return null;
        title.visible=false;
        return new MenuGlass(screen,actions,tools);
    }

    private MenuGlass(PauseScreen screen,AbstractButton[] buttons,ArrayList<AbstractButton> tools) {
        var mc=Minecraft.getInstance();
        galmuri=mc.getResourceManager().getResource(Identifier.parse("jurumarble:font/galmuri.json")).isPresent();
        title=styled(screen.getTitle());
        name=Component.literal(mc.player.getGameProfile().name());
        w=Math.min(440,screen.width-12);
        h=Math.min(248,screen.height-12);
        x=(screen.width-w)/2;
        y=(screen.height-h)/2;
        rail=Math.clamp(w-275,96,158);
        // Reserve a usable action grid even at Minecraft’s minimum GUI size.
        start=x+rail+10;
        int span=x+w-start-(w<370?10:18);
        int unit=(span-8)/2, row=(h-128)/3, top=y+48;
        for(int i=0;i<buttons.length;i++){
            AbstractButton b=buttons[i];
            roles.put(b,i);
            String label=b.getMessage().getString();
            if(label.endsWith("..."))label=label.substring(0,label.length()-3);
            labels[i]=styled(Component.literal(label));
            b.setTabOrderGroup(i==LEAVE?10:i);
            if(i==RESUME)b.setRectangle(span,row+4,start,top);
            else if(i!=LEAVE){
                int col=(i-1)%2;
                b.setRectangle(unit,row,start+col*(unit+8),top+row+12+(i-1)/2*(row+8));
            }
        }
        int bottom=y+h-43, gap=span<208?3:4;
        int side=Math.clamp((span-94)/4-gap,20,26);
        for(int i=0;i<tools.size();i++){
            var tool=tools.get(i);
            tool.setRectangle(side,side,start+i*(side+gap),bottom+(28-side)/2);
            tool.setTabOrderGroup(5+i);
        }
        int leave=Math.min(unit,span-tools.size()*(side+gap)-3);
        buttons[LEAVE].setRectangle(leave,28,start+span-leave,bottom);
    }

    private Component styled(Component c) {
        return galmuri?c.copy().withStyle(style->style.withFont(FONT)):c;
    }

    public static MenuGlass current() {
        return Minecraft.getInstance().gui.screen() instanceof Owner o?o.juru$layout():null;
    }

    public void background(GuiGraphicsExtractor g,int mx,int my) {
        ChatGlass.Pane.PAUSE.draw(g,x,y,w,h,255);
        paint(g,0,x+9,y+9,rail-9,h-18,0);
        int center=x+(rail+9)/2;
        var player=Minecraft.getInstance().player;
        if(player!=null){
            int scale=Math.min(rail/2,(h-74)/2);
            int anchor=y+h-58;
            // Bound the gaze to avoid abrupt turns at the edges of the screen.
            InventoryScreen.extractEntityInInventoryFollowsMouse(g,x+10,anchor-2*scale-14,
                x+rail,anchor+12,scale,0.035f,center+Math.clamp((mx-center)*0.22f,-32f,32f),
                anchor-scale+Math.clamp((my-anchor+scale)*0.12f,-12f,12f),player);
        }
        text(g,name,center,y+h-33,rail-24,1.25f,0xfff9f8ff,true,false);
        paint(g,1,start,y+17,22,22,0);
        text(g,title,start+29,y+28,w-rail-58,galmuri?1.5f:1.8f,0xfff9f8ff,false,galmuri);
    }

    public boolean action(AbstractButton b,GuiGraphicsExtractor g) {
        Integer id=roles.get(b);
        if(id==null)return false;
        int bx=b.getX(),by=b.getY(),bw=b.getWidth(),bh=b.getHeight(),cy=by+bh/2;
        int state=!b.active?3:b.isFocused()?2:b.isHovered()?1:0;
        paint(g,id==RESUME?2:id==LEAVE?4:3,bx,by,bw,bh,state);
        int color=!b.active?0xffbabac7:id==RESUME?0xff352539:id==LEAVE?0xffffc3c5:0xfffaf9ff;
        boolean small=bw<105;
        int icon=id==RESUME?20:id==LEAVE?16:18;
        int pad=small?6:12;
        paint(g,10+id,bx+pad,cy-icon/2,icon,icon,state);
        int labelX=bx+pad+icon+(small?4:8);
        int available=bx+bw-labelX-pad;
        if(id==RESUME){
            paint(g,5,bx+bw-40,cy-10,30,20,0);
            text(g,ESC,bx+bw-25,cy,24,1,0xff473244,true,false);
            available-=38;
        }
        text(g,labels[id],labelX,cy,available,id==RESUME?1.25f:1f,color,false,galmuri);
        return true;
    }

    public boolean tool(AbstractButton b,GuiGraphicsExtractor g){
        if(!(b instanceof SpriteIconButton))return false;
        paint(g,3,b.getX(),b.getY(),b.getWidth(),b.getHeight(),!b.active?3:b.isFocused()?2:b.isHovered()?1:0);
        return true;
    }

    private static void text(GuiGraphicsExtractor g,Component label,int x,int cy,int max,float scale,int color,boolean center,boolean custom){
        var font=Minecraft.getInstance().font;
        int width=font.width(label);
        scale=Math.min(scale,max/(float)Math.max(1,width));
        g.pose().pushMatrix();
        g.pose().translate(Math.round(x-(center?scale*width/2:0)),Math.round(cy-scale*(custom?6f:4f)));
        g.pose().scale(scale,scale);
        g.text(font,label,0,0,color,false);
        g.pose().popMatrix();
    }

    // Pass shape, interaction state and height to the fragment shader in the RGB bytes.
    private static void paint(GuiGraphicsExtractor g,int kind,int x,int y,int w,int h,int state){
        var mask=Minecraft.getInstance().getTextureManager().getTexture(MASK).getTextureView();
        ((GuiBlitInvoker)g).jurumarble$blit(PIPE,mask,RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            x,y,x+w,y+h,0,1,0,1,0xff000000|(kind<<16)|(state<<8)|h);
    }
}
