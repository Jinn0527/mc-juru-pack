package kr.jurumarble.ui;

import kr.jurumarble.ui.mafia.Cine;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Presentation only. Does not write the player's rotation, camera mode, controls or spectator target. */
public final class VictoryView {
    private static UUID winner;
    private static long start;
    private static Vec3 origin;
    private static double heading;
    private static boolean attached;
    public record Pose(double x,double y,double z,float yaw,float pitch) {}
    private VictoryView() {}
    static void start(MomentLog.Entry e) {
        clear();
        if (e.kind()==MomentLog.Kind.CHAMPION && GlassHud.victoryCamera && !GlassHud.reduceMotion) {
            winner=e.id();
            start=e.at();
        }
    }
    static void clear() { attached=false; winner=null; origin=null; }
    public static boolean active() { return attached && MomentHud.now()-start<4700; }
    public static Pose sample() {
        attached=false;
        if (winner==null) return null;
        long age=MomentHud.now()-start;
        Minecraft mc=Minecraft.getInstance();
        if (age>=4700 || mc.level==null || mc.player==null || mc.getCameraEntity()!=mc.player
                || !GlassHud.victoryCamera || GlassHud.reduceMotion || Cine.filming()
                || SanctuarySky.scriptedCamera() || !MemoryScene.canCapture()) {
            clear(); return null;
        }
        if (age<120) return null;
        var actor=mc.level.getPlayerByUUID(winner);
        if (actor==null || !actor.isAlive() || actor.isInvisibleTo(mc.player) || actor.distanceToSqr(mc.player)>100) {
            if (origin!=null || age>650) clear();
            return null;
        }
        if (origin==null) {
            origin=actor.position();
            // The server faces the winner toward the spectators. Keep the shot independent of later mouse movement.
            heading=actor==mc.player ? Math.toRadians(actor.getYRot())
                    : Math.atan2(actor.getX()-mc.player.getX(),mc.player.getZ()-actor.getZ());
        }
        if (actor.distanceToSqr(origin)>4) { clear(); return null; }
        double u=Math.clamp((age-120)/4400.0,0,1);
        double t=u*u*(3-2*u);
        double yaw=heading+Math.toRadians(-12+19*t);
        double distance=4.3-1.05*t;
        Vec3 target=origin.add(0,1.05,0);
        Vec3 offset=new Vec3(-Math.sin(yaw)*distance, .86-.67*t, Math.cos(yaw)*distance);
        Vec3 eye=target.add(offset);
        // Only use a view which has line of sight to the subject. Leave a margin for the near plane.
        var hit=mc.level.clip(new ClipContext(target,eye,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,actor));
        if (hit.getType()!=HitResult.Type.MISS) {
            double safe=target.distanceTo(hit.getLocation())-.35;
            if (safe<2.1) { clear(); return null; }
            eye=target.add(offset.normalize().scale(safe));
        }
        attached=true;
        return new Pose(eye.x,eye.y,eye.z,(float)(Math.toDegrees(yaw)+180),
                (float)Math.toDegrees(Math.atan2(offset.y,distance)));
    }
}
