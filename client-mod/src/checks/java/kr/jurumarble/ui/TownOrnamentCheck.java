package kr.jurumarble.ui;

import com.mojang.math.Transformation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static java.lang.Math.*;

/** Independent eight-corner bounds check. Optionally replay actual fixed display transforms. */
public final class TownOrnamentCheck {
    private static Frustum view(double x, double y, double z, double yaw, double pitch) {
        var perspective = new Matrix4f().perspective((float)toRadians(95),16f/9,.05f,500f);
        var rotation = new Matrix4f().rotateX((float)toRadians(pitch)).rotateY((float)toRadians(yaw+180));
        var f = new Frustum(rotation, perspective);
        f.prepare(x,y+1.62,z);
        return f;
    }

    private static boolean check(Frustum f, double x, double y, double z, Transformation t) {
        boolean skip = TownVisibility.outsideOrnament(f,x,y,z,t);
        if (!skip) return false;
        Vector3f lo = new Vector3f(Float.POSITIVE_INFINITY), hi = new Vector3f(Float.NEGATIVE_INFINITY);
        for (int i=0; i<8; i++) {
            var v = new Vector3f(i&1,(i>>1)&1,i>>2);
            v.rotate(t.rightRotation()).mul(t.scale()).rotate(t.leftRotation()).add(t.translation());
            lo.min(v);
            hi.max(v);
        }
        if (f.isVisible(new AABB(x+lo.x,y+lo.y,z+lo.z,x+hi.x,y+hi.y,z+hi.z))) {
            throw new AssertionError("Visible cube rejected at "+x+","+y+","+z);
        }
        return true;
    }

    private static Vector3f vector(float[] a,int i) { return new Vector3f(a[i],a[i+1],a[i+2]); }
    private static Quaternionf quat(float[] a,int i) { return new Quaternionf(a[i],a[i+1],a[i+2],a[i+3]); }

    public static void main(String[] args) throws Exception {
        var random = new Random(3070);
        int rejected = 0;
        for (int i=0; i<20000; i++) {
            Frustum f = view(2025,68,-413,random.nextInt(360),random.nextInt(161)-80);
            var a = new float[17];
            for (int j=0;j<a.length;j++) a[j] = random.nextFloat()*4-2;
            var t = new Transformation(vector(a,3),quat(a,9).normalize(),vector(a,6),quat(a,13).normalize());
            if (check(f,1995+random.nextDouble()*60,64+random.nextDouble()*15,-443+random.nextDouble()*60,t)) rejected++;
        }
        if (rejected==0 || rejected==20000) throw new AssertionError("Missing visible or hidden test");
        Frustum f = view(0,0,0,0,0);
        if (TownVisibility.outsideOrnament(f,0,0,-40,new Transformation(new Vector3f(14,0,0),null,null,null))
                || TownVisibility.outsideOrnament(f,0,0,-40,new Transformation(null,null,new Vector3f(10),null))
                || TownVisibility.outsideOrnament(f,0,0,-40,new Transformation(null,new Quaternionf(1,2,3,4),null,null)))
            throw new AssertionError("Unexpected transform must stay visible");
        System.out.println("TownOrnamentCheck OK, 20000 trials, skipped "+rejected);
        if (args.length==0) return;
        var rows = Files.readAllLines(Path.of(args[0]));
        double[][] views = {{2025.97,68.94,-412.85,-112,12},{2021.9,64,-406.5,122,10},
                {2031.5,65,-415.7,48,11},{2059.25,101.7,-389.5,133,35}};
        for (double[] q:views) {
            Frustum camera = view(q[0],q[1],q[2],q[3],q[4]);
            int skipped=0;
            for(String row:rows) {
                String[] words=row.split(" ");
                var a=new float[17];
                for (int i=0;i<17;i++) a[i]=Float.parseFloat(words[i]);
                var t = new Transformation(vector(a,3),quat(a,9),vector(a,6),quat(a,13));
                if (check(camera,a[0],a[1],a[2],t)) skipped++;
            }
            System.out.println("x="+q[0]+", skipped "+skipped+"/"+rows.size());
        }
    }
}
