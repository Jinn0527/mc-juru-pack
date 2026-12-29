import kr.jurumarble.ui.TownVisibility;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Standalone test with the Minecraft 26.3 client classpath and the trial UI JAR. */
public final class CheckTownSlots {
    private static void check(BlockEntity block, NonNullList<ItemStack> items) {
        if (!TownVisibility.hidden(block)) throw new AssertionError("empty renderer");
        for (int i = 0; i < items.size(); i++) {
            items.set(i, new ItemStack(Items.APPLE));
            if (TownVisibility.hidden(block)) throw new AssertionError("occupied slot " + i);
            items.set(i, ItemStack.EMPTY);
            if (!TownVisibility.hidden(block)) throw new AssertionError("removed from slot " + i);
        }
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // No data-pack reload runs in this process. The test only needs one nonempty stack.
        Items.APPLE.builtInRegistryHolder().bindComponents(net.minecraft.core.component.DataComponentMap.EMPTY);
        var origin = new BlockPos(2025, 68, -415);
        var shelf = new ShelfBlockEntity(origin, Blocks.OAK_SHELF.defaultBlockState());
        var fire = new CampfireBlockEntity(origin, Blocks.CAMPFIRE.defaultBlockState());
        var eye = new Vec3(2025.5, 68.5, -412);
        var view = new Frustum(new Matrix4f(), new Matrix4f().perspective(1.2f, 1.78f, .05f, 500f));
        view.prepare(eye.x, eye.y, eye.z);
        for (String name : new String[]{"eye", "view"}) {
            var field = TownVisibility.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(null, name.equals("eye") ? eye : view);
        }
        try {
            check(shelf, shelf.getItems());
            check(fire, fire.getItems());
            if (TownVisibility.hidden(new ShelfBlockEntity(BlockPos.ZERO, Blocks.OAK_SHELF.defaultBlockState())))
                throw new AssertionError("outside town");
        } finally {
            TownVisibility.end();
        }
        if (TownVisibility.hidden(shelf) || TownVisibility.hidden(fire)) throw new AssertionError("inactive view");
        System.out.println("Shelf and campfire renderer checks passed");
    }
}
