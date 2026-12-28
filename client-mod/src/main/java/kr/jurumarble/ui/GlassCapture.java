package kr.jurumarble.ui;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL45C.*;

/** Share a pair of named framebuffers. Never rebind the game's read/draw targets. */
final class GlassCapture {
    private static int read, draw;
    private static final TextureTarget[] blur = new TextureTarget[5];
    private static long lastBlur;
    private static boolean failed;
    private static double x,y,z;
    private static float yaw,pitch,fov;
    private static Object screen;
    private static int frame;
    private static int lastMove;
    private static long now;
    private int updated;
    private long captured;
    private int left,bottom,width,height;
    private int previousSource;

    static boolean halfSize() {
        var caps = GL.getCapabilities();
        return !failed && (caps.OpenGL45 || caps.GL_ARB_direct_state_access);
    }

    static void beginFrame() { frame++; }

    static void afterWorld(Minecraft mc) {
        now=System.nanoTime();
        if (blur[0]!=null && now-lastBlur>5_000_000_000L) releaseBlur();
        var camera=mc.gameRenderer.mainCamera();
        var p=camera.position();
        if (p.x!=x || p.y!=y || p.z!=z || camera.xRot()!=pitch || camera.yRot()!=yaw
                || camera.getFov()!=fov || screen!=mc.gui.screen()) {
            lastMove=frame;
            x=p.x; y=p.y; z=p.z;
            pitch=camera.xRot(); yaw=camera.yRot(); fov=camera.getFov();
            screen=mc.gui.screen();
        }
    }

    void request(int sx,int sy,int w,int h) {
        if (sx!=left || sy!=bottom || w!=width || h!=height || updated!=frame-1) invalidate();
        left=sx; bottom=sy; width=w; height=h;
        updated=frame;
    }

    void invalidate() { captured=0; }

    // Even a still camera can see water, players and particles moving behind the glass.
    void copy(GlTexture src, GlTexture dst, int w, int h) {
        if (captured!=0 && previousSource==src.glId() && lastMove!=frame && now-captured<32_000_000L) return;
        if (w==width && h==height) {
            glCopyImageSubData(src.glId(),GL_TEXTURE_2D,0,left,bottom,0,
                    dst.glId(),GL_TEXTURE_2D,0,0,0,0,w,h,1);
        } else if (!blit(src,dst,left,bottom,width,height,w,h,captured==0)) return;
        captured=now;
        previousSource=src.glId();
    }

    private static boolean blit(GlTexture src,GlTexture dst,int x,int y,int sw,int sh,int w,int h,boolean check) {
        if (read==0) {
            read=glCreateFramebuffers();
            draw=glCreateFramebuffers();
        }
        glNamedFramebufferTexture(read,GL_COLOR_ATTACHMENT0,src.glId(),0);
        glNamedFramebufferTexture(draw,GL_COLOR_ATTACHMENT0,dst.glId(),0);
        if (check && (glCheckNamedFramebufferStatus(read,GL_READ_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE
                || glCheckNamedFramebufferStatus(draw,GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)) {
            failed=true;
            return false;
        }
        boolean clipped=glIsEnabled(GL_SCISSOR_TEST);
        if (clipped) glDisable(GL_SCISSOR_TEST);
        try {
            glBlitNamedFramebuffer(read,draw,x,y,x+sw,y+sh,0,0,w,h,GL_COLOR_BUFFER_BIT,GL_LINEAR);
        } finally {
            if (clipped) glEnable(GL_SCISSOR_TEST);
        }
        return true;
    }

    // Run at vanilla's GUI blur boundary so the world AND the previously drawn HUD are blurred.
    // The subsequent pause controls, text and character preview remain full resolution.
    static boolean pauseBlur() {
        var mc=Minecraft.getInstance();
        var main=mc.gameRenderer.mainRenderTarget();
        int radius=mc.options.getMenuBackgroundBlurriness();
        if (radius<2 || main.width<64 || main.height<64 || !(main.getColorTexture() instanceof GlTexture)
                || main.getColorTexture().getFormat()!=GpuFormat.RGBA8_UNORM || !halfSize()) return false;
        lastBlur=System.nanoTime();
        int steps=0;
        RenderTarget source=main;
        int span=Math.min(32,radius*2);
        for (int factor=2;;factor*=2) {
            int divisor=Math.min(factor,span);
            int w=main.width/divisor, h=main.height/divisor;
            var next=blur[steps];
            boolean changed=next==null || next.width!=w || next.height!=h;
            if (changed) {
                if (next!=null) next.destroyBuffers();
                next=blur[steps]=new TextureTarget("Juru pause "+steps,w,h,GpuFormat.RGBA8_UNORM,null);
            }
            if (!resize(source,next,changed)) return false;
            source=next;
            steps++;
            if (divisor==span) break;
        }
        while (steps>0) {
            --steps;
            RenderTarget next=steps==0 ? main : blur[steps-1];
            if (!resize(source,next,false)) return false;
            source=next;
        }
        return true;
    }

    private static boolean resize(RenderTarget src,RenderTarget dst,boolean check) {
        return blit((GlTexture)src.getColorTexture(),(GlTexture)dst.getColorTexture(),
                0,0,src.width,src.height,dst.width,dst.height,check);
    }

    private static void releaseBlur() {
        releaseFramebuffers();
        for (int i=0;i<blur.length;i++) if (blur[i]!=null) {
            blur[i].destroyBuffers();
            blur[i]=null;
        }
    }

    // An unbound framebuffer can keep a deleted attachment alive until its next use.
    static void releaseFramebuffers() {
        if (read!=0) glDeleteFramebuffers(read);
        if (draw!=0) glDeleteFramebuffers(draw);
        read=draw=0;
    }

    static void release() {
        releaseBlur();
        screen=null;
    }
}
