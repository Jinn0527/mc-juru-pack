package kr.jurumarble.ui;

import com.mojang.math.Transformation;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.WoolCarpetBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

import static java.lang.Math.*;

/** Main-view visibility for the stacked winter town and board. No distance cutoffs. */
public final class TownVisibility {
    private TownVisibility() {}
    private static boolean enabled=!Boolean.getBoolean("jurumarble.disableTownCulling");
    private static Frustum view;
    private static Vec3 eye;
    private static final BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();
    // Board sight lines overlap heavily at the same floor and wall cells.
    // Keep just the block predicate for this extraction, never the level.
    private static final long[] boardCells=new long[256];
    private static final boolean[] boardSolid=new boolean[boardCells.length];
    private static final Group[] groups=new Group[32];
    private static int count;

    private static final class Group {
        double x,y,z,r;
        boolean hidden;
    }

    public static void begin(Camera camera) {
        end();
        if (!enabled || camera.getCapturedFrustum()!=null || SanctuarySky.filming()) return;
        Vec3 pos=camera.position();
        if (abs(pos.x-2025)>144 || abs(pos.z+424)>144 || abs(pos.y-80)>100) return;
        var mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || mc.player.isSpectator() || camera!=mc.gameRenderer.mainCamera()) return;
        // Long.MIN_VALUE decodes to x=-33554432, outside the playable world.
        if (pos.y>96) Arrays.fill(boardCells,Long.MIN_VALUE);
        eye=pos;
        view=camera.getCullFrustum();
    }

    public static void end() {
        view=null;
        eye=null;
        count=0;
    }

    // Only the known furniture in the village. A display's vanilla bounding box can
    // be a point, and the translation and rotations must be included in its extent.
    public static boolean hidden(Entity entity, Frustum frustum, float partial) {
        if (view==null || view!=frustum || !(entity instanceof Display d)) return false;
        double x=d.getX(), y=d.getY(), z=d.getZ();
        if (abs(x-2025)>36 || abs(z+424)>38 || y<63 || y>79 || d.isVehicle()
                || x!=d.xOld || y!=d.yOld || z!=d.zOld || d.hasCustomName() || d.isCurrentlyGlowing()
                || d.displayFireAnimation() || d.isInvisible() || SanctuaryMotion.controls(d)) return false;
        var state=d.renderState();
        if (state==null || state.billboardConstraints()!=Display.BillboardConstraints.FIXED
                || state.shadowRadius().get(1)!=0 || d.calculateInterpolationProgress(partial)!=1) return false;
        // Small ornaments share a mount but their individual translations span a whole room.
        // Cull only the actual model envelope. Thin blocks never become wall occluders.
        if (d instanceof Display.BlockDisplay block && block.blockRenderState()!=null
                && d.getVehicle() instanceof Display.BlockDisplay) {
            var b=block.blockRenderState().blockState();
            if (b.getBlock() instanceof CandleBlock || b.getBlock() instanceof WoolCarpetBlock
                    || b.is(Blocks.MOSS_CARPET)) {
                if (b.getRenderShape()!=RenderShape.MODEL || d.getYRot(partial)!=0 || d.getXRot(partial)!=0)
                    return false;
                return outsideOrnament(view,x,y,z,state.transformation().get(1));
            }
        }
        double extent=extent(d);
        if (extent==0) return false;
        Transformation tr=state.transformation().get(1);
        var s=tr.scale();
        // A sphere around the anchor encloses any orientation, including negative scales.
        double radius=tr.translation().length()+extent*max(abs(s.x()),max(abs(s.y()),abs(s.z())))+.125;
        if (!(radius<=6)) return false;
        double r=radius<=1.25 ? 1.25 : radius<=2.75 ? 2.75 : radius<=4 ? 4 : 6;
        for (int i=0;i<count;i++) {
            Group g=groups[i];
            if (g.x==x && g.y==y && g.z==z && g.r==r) return g.hidden;
        }
        boolean skip=outside(x,y,z,r,true);
        if (count<groups.length) {
            if (groups[count]==null) groups[count]=new Group();
            Group g=groups[count++];
            g.x=x;g.y=y;g.z=z;g.r=r;g.hidden=skip;
        }
        return skip;
    }

    // Fixed display with zero entity rotation. Both model rotations are applied before
    // translation. A unit block's furthest corner is sqrt(3) from its origin.
    static boolean outsideOrnament(Frustum frustum,double x,double y,double z,Transformation tr) {
        var s=tr.scale();
        double radius=2.0*max(abs(s.x()),max(abs(s.y()),abs(s.z())))+.125;
        var t=tr.translation();
        if (!(radius<=6 && t.lengthSquared()<=144 && abs(tr.leftRotation().lengthSquared()-1)<.001f
                && abs(tr.rightRotation().lengthSquared()-1)<.001f)) return false;
        x+=t.x(); y+=t.y(); z+=t.z();
        return !frustum.isVisible(new AABB(x-radius,y-radius,z-radius,x+radius,y+radius,z+radius));
    }

    private static double extent(Display d) {
        if (d instanceof Display.ItemDisplay item && item.itemRenderState()!=null) {
            var state=item.itemRenderState();
            if (state.itemTransform()!=ItemDisplayContext.NONE) return 0;
            var stack=state.itemStack();
            var id=stack.get(DataComponents.ITEM_MODEL);
            if (id==null) return 0;
            if (id.getNamespace().equals("jurumarble") && stack.is(Items.PAPER))
                return switch(id.getPath()) {
                    case "town_1","town_2","town_3","town_4","town_5","town_6","shop_rug" -> 1.25;
                    default -> 0;
                };
            if (d.getVehicle() instanceof Display.BlockDisplay && id.getNamespace().equals("minecraft")
                    && stack.is(Items.PLAYER_HEAD) && id.getPath().equals("player_head")) return 2;
        }
        if (!(d.getVehicle() instanceof Display.BlockDisplay)) return 0;
        if (d instanceof Display.BlockDisplay block && block.blockRenderState()!=null) {
            var b=block.blockRenderState().blockState();
            return (b.isSolidRender() || (eye.y>96 && b.getBlock() instanceof StainedGlassBlock))
                    && b.getRenderShape()==RenderShape.MODEL ? 2 : 0;
        }
        if (d instanceof Display.TextDisplay label && label.textRenderState()!=null) {
            var state=label.textRenderState();
            if ((state.flags() & Display.TextDisplay.FLAG_SEE_THROUGH)!=0) return 0;
            // The small dial labels use a single line of at most eight characters.
            if (d.getX()!=2020.5 || d.getZ()!=-407.5) return 0;
            if (state.lineWidth()<100) {
                // The original dial uses 31-pixel labels. Even one line per
                // character fits in 2 model units (6 * 10 pixels at 0.025).
                if (eye.y<=96 || state.lineWidth()!=31 || d.getY()!=65.5) return 0;
                String digits=labelText(state.text());
                if (digits.isEmpty() || digits.length()>6) return 0;
                for (int i=0;i<digits.length();i++) {
                    char ch=digits.charAt(i);
                    if (ch!=' ' && (ch<'0' || ch>'9') && (ch<'A' || ch>'Z')) return 0;
                }
                return 2;
            }
            var text=labelText(state.text());
            if (text.length()<=8 && text.indexOf('\n')<0) return 3;
        }
        return 0;
    }

    // A styled literal with no siblings already owns the whole string. Read it
    // on each pass, without flattening the dial labels into fresh strings.
    private static String labelText(Component text) {
        return text.getContents() instanceof PlainTextContents literal && text.getSiblings().isEmpty()
                ? literal.text() : text.getString();
    }

    // The shelf and campfire block meshes are baked into the chunk. Their
    // 26.3 block entity renderers only submit items. Recheck every extraction
    // so putting down an item takes effect as soon as its update arrives.
    private static boolean emptySlots(NonNullList<ItemStack> items) {
        for (int i=0;i<items.size();i++) if (!items.get(i).isEmpty()) return false;
        return true;
    }

    public static boolean hidden(BlockEntity b) {
        if (view==null || !(b instanceof BannerBlockEntity || b instanceof BellBlockEntity
                || b instanceof DecoratedPotBlockEntity || b instanceof CampfireBlockEntity
                || b instanceof ShelfBlockEntity)) return false;
        var p=b.getBlockPos();
        if (abs(p.getX()-2025)>36 || abs(p.getZ()+424)>38 || p.getY()<63 || p.getY()>93) return false;
        if (b instanceof ShelfBlockEntity shelf) return emptySlots(shelf.getItems());
        if (b instanceof CampfireBlockEntity fire && emptySlots(fire.getItems())) return true;
        return outside(p.getX()+.5,p.getY()+.5,p.getZ()+.5,b instanceof BannerBlockEntity ? 2.5 : 1.5,false);
    }

    private static boolean outside(double x,double y,double z,double r,boolean display) {
        if (!view.isVisible(new AABB(x-r,y-r,z-r,x+r,y+r,z+r))) return true;
        double dx=x-eye.x,dy=y-eye.y,dz=z-eye.z;
        if (eye.y>96) {
            // Board tiles can be glass. At corners the nearer wall can pass
            // below the sightline while the perpendicular wall still hides the
            // entire object. Check those actual planes instead of scanning columns.
            if (y+r>=94) return false;
            if (plane(1,95.5,eye.y,dy,eye.x,dx,eye.z,dz,r)) return true;
            // Only displays share the wall test across a whole group. For
            // individual decorations keep the cheaper floor-only test.
            if (!display) return false;
            return boardWall(0,1998.5,2050.5,eye.x,dx,eye.z,dz,dy,r)
                    || boardWall(2,-450.5,-398.5,eye.z,dz,eye.x,dx,dy,r);
        }
        if (!display) return false;
        boolean alongX=abs(dx)>abs(dz);
        double origin=alongX?eye.x:eye.z, delta=alongX?dx:dz;
        int dir=delta>0?1:-1;
        double first=floor(origin)+.5;
        for (int i=1;i<=16;i++) {
            double at=first+dir*i;
            if (abs(at-origin)>=abs(delta)-r) break;
            if (abs(at-origin)>1.5 && plane(alongX?0:2,at,origin,delta,alongX?eye.z:eye.x,alongX?dz:dx,eye.y,dy,r))
                return true;
        }
        return false;
    }

    // The map coordinates select candidates only. Always read the current
    // blocks so openings and edits take effect on the next frame.
    private static boolean boardWall(int axis,double low,double high,double origin,double delta,
                                     double side,double across,double dy,double r) {
        if (origin>=low && origin<=high) return false;
        double wall=origin<low ? low : high;
        if (abs(wall-origin)<1.5) return false;
        return plane(axis,wall,origin,delta,side,across,eye.y,dy,r);
    }

    private static boolean solid(BlockGetter level) {
        var block=level.getBlockState(cursor);
        return block.isSolidRender() && block.getRenderShape()==RenderShape.MODEL;
    }

    private static boolean boardOccluder(BlockGetter level) {
        int slot=(cursor.getX()*73 ^ cursor.getY()*151 ^ cursor.getZ()*271) & (boardCells.length-1);
        long key=cursor.asLong();
        if (boardCells[slot]==key) return boardSolid[slot];
        boolean result=solid(level);
        boardCells[slot]=key;
        boardSolid[slot]=result;
        return result;
    }

    // Intersect all sight lines from the eye to the bounding cube with a single
    // plane. The extrema occur at its near/far corners, not along the centre ray.
    private static boolean plane(int axis,double at,double origin,double delta,
                                 double u,double du,double v,double dv,double r) {
        double distance=abs(delta);
        if (distance<=r || (at-origin)*delta<=0 || abs(at-origin)>=distance-r) return false;
        double t0=abs(at-origin)/(distance+r),t1=abs(at-origin)/(distance-r);
        int a=(int)floor(u+min(t0*(du-r),t1*(du-r))-.02);
        int b=(int)floor(u+max(t0*(du+r),t1*(du+r))+.02);
        int c=(int)floor(v+min(t0*(dv-r),t1*(dv-r))-.02);
        int f=(int)floor(v+max(t0*(dv+r),t1*(dv+r))+.02);
        if ((b-a+1)*(f-c+1)>48) return false;
        var level=Minecraft.getInstance().level;
        boolean board=eye.y>96;
        int k=(int)floor(at);
        for (int i=a;i<=b;i++) for (int j=c;j<=f;j++) {
            cursor.set(axis==0?k:i,axis==1?k:j,axis==2?k:axis==0?i:j);
            if (!(board ? boardOccluder(level) : solid(level))) return false;
        }
        return true;
    }
}
