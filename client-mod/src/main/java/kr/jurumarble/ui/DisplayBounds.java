package kr.jurumarble.ui;

import java.util.List;
import kr.jurumarble.ui.mixin.BlockModelBoundsAccessor;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** 추출이 끝난 정적 블록의 월드 경계. 확정할 수 없으면 null로 기본 렌더링을 유지한다. */
public final class DisplayBounds {
    private static final Direction[] FACES = Direction.values();

    private DisplayBounds() {}

    public static AABB bounds(Display.BlockDisplay entity, BlockDisplayEntityRenderState state) {
        if (entity == null || state == null || entity.getClass() != Display.BlockDisplay.class
                || state.getClass() != BlockDisplayEntityRenderState.class
                || entity.affectedByCulling() || entity.blockRenderState() == null
                || state.renderState == null || entity.renderState() != state.renderState
                || state.interpolationProgress != 1f || state.entityYRot != entity.getYRot()
                || state.entityXRot != entity.getXRot() || state.passengerOffset != null
                || entity.isPassenger() || entity.isVehicle() || entity.hasCustomName()
                || state.nameTag != null || state.scoreText != null || state.leashStates != null
                || state.displayFireAnimation || state.appearsGlowing() || state.isInvisible
                || state.shadowRadius != 0f || !state.shadowPieces.isEmpty()
                || !(state.blockModel instanceof BlockModelBoundsAccessor model)) return null;

        double x = state.x, y = state.y, z = state.z;
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || x != entity.getX() || y != entity.getY() || z != entity.getZ()
                || x != entity.xOld || y != entity.yOld || z != entity.zOld) return null;

        try {
            if (model.jurumarble$specialRenderer() != null || state.renderState.shadowRadius().get(1f) != 0f)
                return null;
            Matrix4fc display = state.renderState.transformation().get(1f).getMatrix();
            double r = radius(model.jurumarble$modelParts(), model.jurumarble$transformation(), display);
            if (!Double.isFinite(r)) return null;
            // 엔티티 회전과 빌보드 회전은 원점까지의 거리를 보존한다. 기본 컬링과 같은 여백을 둔다.
            r += 0.5;
            return new AABB(x - r, y - r, z - r, x + r, y + r, z + r);
        } catch (RuntimeException unsupportedModel) {
            // 외부 모델이 쿼드 조회 또는 변환을 지원하지 않으면 추가 컬링에서 제외한다.
            return null;
        }
    }

    /** 모델 변환 다음에 디스플레이 변환을 적용한다. 방향이 없는 쿼드도 반드시 측정한다. */
    public static double radius(List<BlockStateModelPart> parts, Matrix4fc model, Matrix4fc display) {
        if (parts == null || parts.isEmpty() || !supported(display) || (model != null && !supported(model)))
            return Double.NaN;
        double maxSquared = 0;
        Vector3f p = new Vector3f();
        for (BlockStateModelPart part : parts) {
            if (part == null) return Double.NaN;
            for (int face = 0; face <= FACES.length; face++) {
                List<BakedQuad> quads = part.getQuads(face == FACES.length ? null : FACES[face]);
                if (quads == null) return Double.NaN;
                for (BakedQuad quad : quads) {
                    if (quad == null) return Double.NaN;
                    for (int i = 0; i < BakedQuad.VERTEX_COUNT; i++) {
                        Vector3fc v = quad.position(i);
                        if (v == null || !v.isFinite() || Math.abs(v.x()) > 32f
                                || Math.abs(v.y()) > 32f || Math.abs(v.z()) > 32f) return Double.NaN;
                        p.set(v);
                        if (model != null) model.transformPosition(p);
                        display.transformPosition(p);
                        maxSquared = Math.max(maxSquared, p.lengthSquared());
                    }
                }
            }
        }
        return maxSquared > 0 && Double.isFinite(maxSquared) ? Math.sqrt(maxSquared) : Double.NaN;
    }

    private static boolean supported(Matrix4fc m) {
        // 원근 변환이나 극단적인 배율에서의 부동소수점 상쇄는 이 경계로 처리하지 않는다.
        if (m == null || !m.isFinite() || m.m03() != 0 || m.m13() != 0 || m.m23() != 0 || m.m33() != 1)
            return false;
        for (int column = 0; column < 4; column++)
            for (int row = 0; row < 3; row++)
                if (Math.abs(m.get(column, row)) > 32f) return false;
        return true;
    }
}
