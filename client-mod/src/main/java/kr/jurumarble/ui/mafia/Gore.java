package kr.jurumarble.ui.mafia;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * 칼에 찔린 몸과 피의 물리 (마크 코드에 기대지 않음, 그리기는 CorpseFx).
 * 같은 씨앗·같은 블록이면 모든 컴퓨터에서 똑같은 결과가 나오게, 시간은 1/120초씩 고정해서 계산한다.
 * 몸: 상자마다 꼭짓점 8개 + 거리 유지 + 관절 (PBD). 피: 방울이 날아가 블록 면에 부딪히면 그 면의 그림판(32×32)에 묻고, 벽이면 흘러내린다.
 */
final class Gore {
	static final double DT = 1 / 120.0, PX = 0.9375 / 16;   // 스킨 한 칸 = 이만큼 블록
	static final int RES = 32;                               // 블록 한 면 = 32×32 점
	static final int MAX_FACES = 480;

	/** 블록 충돌 모양: 그 칸에 걸치는 상자들 {x0,y0,z0,x1,y1,z1} (월드 좌표) */
	interface Solid { double[][] at(int x, int y, int z); }

	enum Part { HEAD, BODY, ARM_R, ARM_L, LEG_R, LEG_L }

	// ───────────── 몸 ─────────────

	static final class Piece {
		final Part part;
		final double[] lo, hi;             // 몸 기준 상자 (스킨 칸 단위, x = 왼쪽, y = 위, z = 앞)
		final int u, v, ou, ov, w, h, d;   // 스킨 그림 자리 (ou, ov = 겉옷)
		final double full0;                // 자르기 전 상자의 아래쪽 y
		final double[] p = new double[24], o = new double[24], vel = new double[24];
		final double inv;
		boolean cutTop, cutBottom, loose;
		private final double[] rest = new double[28];

		Piece(Part part, double x0, double y0, double z0, double x1, double y1, double z1, double full0, int u, int v, int ou, int ov, int w, int h, int d, double mass) {
			this.part = part;
			lo = new double[]{x0, y0, z0};
			hi = new double[]{x1, y1, z1};
			this.full0 = full0;
			this.u = u; this.v = v; this.ou = ou; this.ov = ov; this.w = w; this.h = h; this.d = d;
			inv = 1 / mass;
			int k = 0;
			for (int i = 0; i < 8; i++) for (int j = i + 1; j < 8; j++) {
				double s = 0;
				for (int a = 0; a < 3; a++) { double q = corner(i, a) - corner(j, a); s += q * q; }
				rest[k++] = Math.sqrt(s) * PX;
			}
		}

		double corner(int i, int axis) { return (i >> axis & 1) == 0 ? lo[axis] : hi[axis]; }

		/** 몸 기준 점이 꼭짓점 8개에서 차지하는 몫 */
		double[] weights(double x, double y, double z) {
			double[] t = {(x - lo[0]) / (hi[0] - lo[0]), (y - lo[1]) / (hi[1] - lo[1]), (z - lo[2]) / (hi[2] - lo[2])}, r = new double[8];
			for (int i = 0; i < 8; i++) {
				r[i] = 1;
				for (int a = 0; a < 3; a++) r[i] *= (i >> a & 1) == 0 ? 1 - t[a] : t[a];
			}
			return r;
		}

		double[] at(double[] wt) {
			double[] r = new double[3];
			for (int i = 0; i < 8; i++) for (int a = 0; a < 3; a++) r[a] += p[i * 3 + a] * wt[i];
			return r;
		}

		double[] center() {
			double[] r = new double[3];
			for (int i = 0; i < 24; i++) r[i % 3] += p[i] / 8;
			return r;
		}

		/** 몸 기준 축(0 x, 1 y, 2 z)이 지금 향하는 쪽 */
		double[] axis(int a) {
			double[] r = new double[3];
			for (int i = 0; i < 8; i++) for (int k = 0; k < 3; k++) r[k] += (i >> a & 1) == 0 ? -p[i * 3 + k] : p[i * 3 + k];
			double n = Math.sqrt(r[0] * r[0] + r[1] * r[1] + r[2] * r[2]);
			if (n > 1e-9) for (int k = 0; k < 3; k++) r[k] /= n;
			return r;
		}

		private void shape() {
			int k = 0;
			for (int i = 0; i < 8; i++) for (int j = i + 1; j < 8; j++) {
				int a = i * 3, b = j * 3;
				double x = p[a] - p[b], y = p[a + 1] - p[b + 1], z = p[a + 2] - p[b + 2], n = Math.sqrt(x * x + y * y + z * z), r = rest[k++];
				if (n < 1e-9) continue;
				double s = (n - r) / n * 0.5;
				p[a] -= x * s; p[a + 1] -= y * s; p[a + 2] -= z * s;
				p[b] += x * s; p[b + 1] += y * s; p[b + 2] += z * s;
			}
		}
	}

	/** 관절: min 이 0 이면 두 점을 붙이고, 아니면 이 거리보다 가까워지지 않게 (몸이 접혀 겹치지 않게) */
	private record Joint(Piece a, double[] wa, Piece b, double[] wb, double min, double max) {
		void solve() {
			double[] x = a.at(wa), y = b.at(wb);
			double dx = x[0] - y[0], dy = x[1] - y[1], dz = x[2] - y[2], n = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double want = max == 0 ? 0 : n < min ? min : n > max ? max : n;
			if (n < 1e-9 || Math.abs(n - want) < 1e-9) return;
			double sa = 0, sb = 0;
			for (int i = 0; i < 8; i++) { sa += wa[i] * wa[i]; sb += wb[i] * wb[i]; }
			double k = (n - want) / n / (sa * a.inv + sb * b.inv);
			for (int i = 0; i < 8; i++) {
				double ka = k * wa[i] * a.inv, kb = k * wb[i] * b.inv;
				a.p[i * 3] -= dx * ka; a.p[i * 3 + 1] -= dy * ka; a.p[i * 3 + 2] -= dz * ka;
				b.p[i * 3] += dx * kb; b.p[i * 3 + 1] += dy * kb; b.p[i * 3 + 2] += dz * kb;
			}
		}
	}

	// ───────────── 피 ─────────────

	static final class Drop {
		double x, y, z, vx, vy, vz;
		final double r;
		final int gen;
		Drop(double x, double y, double z, double vx, double vy, double vz, double r, int gen) {
			this.x = x; this.y = y; this.z = z; this.vx = vx; this.vy = vy; this.vz = vz; this.r = r; this.gen = gen;
		}
	}

	/** 블록 면 하나의 그림판. axis 방향으로 plane 에 있고 sign 쪽을 봄. a, b = 나머지 두 축의 칸 번호 */
	static final class Face {
		final int axis, sign, a, b, slot;
		final double plane;
		final byte[] wet = new byte[RES * RES];
		final boolean[] ok = new boolean[RES * RES];
		boolean hidden;
		Face(int axis, int sign, double plane, int a, int b, int slot) { this.axis = axis; this.sign = sign; this.plane = plane; this.a = a; this.b = b; this.slot = slot; }
	}

	private record Key(int axis, int sign, int plane, int a, int b) {}

	/** 벽을 타고 흘러내리는 줄기 */
	private static final class Run {
		final int axis, sign;
		final double plane;
		double side, y, left, speed, width, painted;
		Run(int axis, int sign, double plane, double side, double y, double left, double speed, double width) {
			this.axis = axis; this.sign = sign; this.plane = plane; this.side = side; this.y = painted = y; this.left = left; this.speed = speed; this.width = width;
		}
	}

	private record Node(double cost, long id, int x, int z, double y) implements Comparable<Node> {
		@Override public int compareTo(Node n) { int c = Double.compare(cost, n.cost); return c != 0 ? c : Long.compare(id, n.id); }
	}

	private static final int[] NX = {1, -1, 0, 0, 1, 1, -1, -1}, NZ = {0, 0, 1, -1, 1, -1, 1, -1};

	/** 바닥에 천천히 퍼지는 웅덩이: 가까운 점부터 (잡음으로 울퉁불퉁하게) 넓혀 감. 벽은 못 넘고 낮은 곳으로는 흘러내림 */
	private final class Pool {
		final double start, size, speed;
		final PriorityQueue<Node> next = new PriorityQueue<>();
		final Map<Long, Double> seen = new HashMap<>();
		int painted;

		Pool(double x, double y, double z, double start, double size, double speed) {
			this.start = start; this.size = size; this.speed = speed;
			double f = floorBelow(x, y, z, 6);
			if (!Double.isNaN(f)) add((int) Math.floor(x * RES), (int) Math.floor(z * RES), f, 0);
		}

		void add(int x, int z, double y, double cost) {
			long id = ((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | (long) Math.round(y * 16) & 0xFFF;
			Double old = seen.get(id);
			if (old != null && old <= cost) return;
			seen.put(id, cost);
			next.add(new Node(cost, id, x, z, y));
		}

		void step(double t) {
			if (t < start) return;
			double r = size * (1 - Math.exp(-(t - start) / speed));
			while (!next.isEmpty() && next.peek().cost <= r && painted < 9000) {
				Node n = next.poll();
				if (seen.get(n.id) < n.cost) continue;
				double wx = (n.x + 0.5) / RES, wz = (n.z + 0.5) / RES;
				dot(1, 1, n.y, wx, wz, 215 + (int) (40 * noise(n.x * 0.11, n.z * 0.11, 7)));
				painted++;
				for (int k = 0; k < 8; k++) {
					int dx = NX[k], dz = NZ[k];
					int x = n.x + dx, z = n.z + dz;
					double px = (x + 0.5) / RES, pz = (z + 0.5) / RES, y = n.y;
					double up = 0;
					double[] wall = box(px, y + 0.02, pz, false);
					if (wall != null) {   // 벽은 못 넘음. 반 칸 턱(도랑)은 다 차면 넘침
						if (wall[4] - y > 0.51 || inside(px, wall[4] + 0.02, pz)) continue;
						y = wall[4];
						up = 0.25;
					}
					double more = (dx != 0 && dz != 0 ? 1.4142 : 1) / RES * (0.3 + 1.6 * noise(x * 0.09, z * 0.09, 3) + 0.45 * noise(x * 0.35, z * 0.35, 5));
					if (!inside(px, y - 0.02, pz)) {
						y = floorBelow(px, y - 0.02, pz, 3);
						if (Double.isNaN(y)) continue;
						more += 0.05;
					}
					add(x, z, y, n.cost + more + up);
				}
			}
		}
	}

	private record Spurt(Piece piece, double[] at, double[] from, double until, double power, double phase) {}

	// ───────────── 상태 ─────────────

	final List<Piece> pieces = new ArrayList<>();
	final List<Drop> drops = new ArrayList<>();
	final List<Face> faces = new ArrayList<>();
	/** 몸통을 찌른 자국 (몸 기준 좌표), 아니면 null */
	double[] wound;
	double t;
	int changed;                     // 그림판이 바뀔 때마다 +1
	boolean still;                   // 몸이 다 멈춤
	/** 이번 계산에서 난 소리: {x, y, z, 종류(0 찰박 1 쿵), 세기} */
	final List<double[]> sounds = new ArrayList<>();

	private final Solid world;
	private final Random rnd;
	private final List<Joint> joints = new ArrayList<>();
	private final Map<Key, Face> map = new HashMap<>();
	private final List<Run> runs = new ArrayList<>();
	private final List<Pool> pools = new ArrayList<>();
	private final List<Spurt> spurts = new ArrayList<>();
	private final double[] dir;
	private final double poolSize;
	private final Piece main;        // 피가 가장 많이 나오는 조각
	private final double[] mainAt;
	private double calm;
	private boolean pooled;

	/**
	 * @param yaw 몸이 보는 쪽(도), cut 자르는 높이(팔다리, 몸 기준 칸), hit 찔린 점(몸 기준 칸), dir 칼이 나아간 방향(길이 1)
	 */
	Gore(Solid world, long seed, double x, double y, double z, double yaw, Part part, double[] hit, double[] dir, boolean slim) {
		this.world = world;
		this.rnd = new Random(seed);
		this.dir = dir;
		double aw = slim ? 3 : 4;
		Piece head = new Piece(Part.HEAD, -4, 24, -4, 4, 32, 4, 24, 0, 0, 32, 0, 8, 8, 8, 3), body = new Piece(Part.BODY, -4, 12, -2, 4, 24, 2, 12, 16, 16, 16, 32, 8, 12, 4, 7);
		pieces.add(body);
		pieces.add(head);
		Piece stab = body;
		double[] wt = null, out = null;
		poolSize = switch (part) { case HEAD -> 1.25; case BODY -> 1.4; case LEG_R, LEG_L -> 1.1; default -> 0.85; };
		joint(head, body, 0, 24, 0);
		limit(head, 0, 32, 0, body, 0, 15, 0, 13, 99);
		for (Part l : new Part[]{Part.ARM_R, Part.ARM_L, Part.LEG_R, Part.LEG_L}) {
			boolean arm = l == Part.ARM_R || l == Part.ARM_L, right = l == Part.ARM_R || l == Part.LEG_R;
			double x0 = arm ? right ? -4 - aw : 4 : right ? -4 : 0, x1 = arm ? right ? -4 : 4 + aw : right ? 0 : 4, y0 = arm ? 12 : 0, y1 = y0 + 12;
			int u = arm ? right ? 40 : 32 : right ? 0 : 16, v = arm ? right ? 16 : 48 : right ? 16 : 48, ou = arm ? right ? 40 : 48 : 0, ov = arm ? right ? 32 : 48 : right ? 32 : 48, w = arm ? (int) aw : 4;
			Piece top;
			if (l == part) {
				double c = Math.max(y0 + 3, Math.min(y1 - 3, hit[1]));
				top = new Piece(l, x0, c, -2, x1, y1, 2, y0, u, v, ou, ov, w, 12, 4, 1.2);
				Piece low = new Piece(l, x0, y0, -2, x1, c, 2, y0, u, v, ou, ov, w, 12, 4, 1.4);
				top.cutBottom = low.cutTop = low.loose = true;
				pieces.add(low);
				stab = top;
				wt = top.weights((x0 + x1) / 2, c, 0);
				out = new double[]{0, -1, 0};
			} else top = new Piece(l, x0, y0, -2, x1, y1, 2, y0, u, v, ou, ov, w, 12, 4, arm ? 2 : 2.6);
			pieces.add(top);
			double jx = arm ? right ? -4 : 4 : right ? -2 : 2, jy = arm ? 22 : 12;
			joint(top, body, jx, jy, 0);
			double far = top.lo[1], cx = (x0 + x1) / 2;
			if (arm) limit(top, cx, far, 0, body, 0, 18, 0, l == part ? 3.5 : 5.5, 99);
			else limit(top, cx, far, 0, body, 0, 24, 0, l == part ? 12 : 17, 99);
		}
		if (part == Part.HEAD) {   // 머리는 관절을 아예 떼고 시작
			joints.removeIf(j -> j.a == head);
			head.cutBottom = head.loose = true;
			body.cutTop = true;
			wt = body.weights(0, 24, 0);
			out = new double[]{0, 1, 0};
		} else if (part == Part.BODY) {
			wound = hit;
			wt = body.weights(hit[0], hit[1], hit[2]);
		}
		if (part != Part.LEG_R && part != Part.LEG_L) {   // 두 다리가 찢어지지 않게
			Piece a = null, b = null;
			for (Piece q : pieces) { if (q.part == Part.LEG_R) a = q; if (q.part == Part.LEG_L) b = q; }
			limit(a, -2, 0, 0, b, 2, 0, 0, 3, 15);
		}
		main = stab;
		mainAt = wt;

		// 서 있는 자세로 놓고 칼 방향으로 밂
		double c = StrictMath.cos(StrictMath.toRadians(yaw)), s = StrictMath.sin(StrictMath.toRadians(yaw));
		double lean = (rnd.nextDouble() - 0.5) * 0.8;
		for (Piece q : pieces) for (int i = 0; i < 8; i++) {
			double lx = q.corner(i, 0) * PX, ly = q.corner(i, 1) * PX, lz = q.corner(i, 2) * PX;
			int k = i * 3;
			q.p[k] = x + lx * c - lz * s;
			q.p[k + 1] = y + ly + 0.002;
			q.p[k + 2] = z + lx * s + lz * c;
			double up = ly / 1.875, push = part == Part.LEG_R || part == Part.LEG_L ? 2.3 - up * 1.4 : 0.5 + up * 2.0;   // 다리를 맞으면 밑이 채이고, 위를 맞으면 위가 밀림
			q.vel[k] = dir[0] * push - dir[2] * lean * up;
			q.vel[k + 1] = 0;
			q.vel[k + 2] = dir[2] * push + dir[0] * lean * up;
			if (!q.loose) continue;
			double kick = part == Part.HEAD ? 2.4 : 2.8, spin = (q.corner(i, 1) - q.lo[1]) / (q.hi[1] - q.lo[1]) - 0.5;
			q.vel[k] = dir[0] * kick * (1 + spin * 1.5) + (part == Part.ARM_R ? -c : part == Part.ARM_L ? c : 0) * 0.9;
			q.vel[k + 1] = (part == Part.HEAD ? 2.6 : 1.5) + (q.corner(i, 0) - (q.lo[0] + q.hi[0]) / 2) * 0.12;
			q.vel[k + 2] = dir[2] * kick * (1 + spin * 1.5) + (part == Part.ARM_R ? -s : part == Part.ARM_L ? s : 0) * 0.9;
		}

		// 찌르는 순간: 칼이 나아간 쪽으로 크게, 뒤쪽으로 조금
		double[] at = stab.at(wt);
		burst(at, dir, 190, 0.36, 4, 12, 0.22);
		burst(at, new double[]{-dir[0], -dir[1], -dir[2]}, 34, 0.7, 1.2, 3.6, 0.1);
		for (Piece q : pieces) {
			if (q == stab && part != Part.BODY) spurts.add(new Spurt(q, wt, out, 5.5, 3.7, 0));
			else if (q.loose) {
				boolean top = q.cutTop;
				spurts.add(new Spurt(q, q.weights((q.lo[0] + q.hi[0]) / 2, top ? q.hi[1] : q.lo[1], 0), new double[]{0, top ? 1 : -1, 0}, 2.2, 1.5, 0.3));
			}
		}
		if (part == Part.BODY) spurts.add(new Spurt(body, wt, null, 4.0, 2.3, 0.1));
	}

	private void joint(Piece a, Piece b, double x, double y, double z) { joints.add(new Joint(a, a.weights(x, y, z), b, b.weights(x, y, z), 0, 0)); }

	private void limit(Piece a, double ax, double ay, double az, Piece b, double bx, double by, double bz, double min, double max) {
		joints.add(new Joint(a, a.weights(ax, ay, az), b, b.weights(bx, by, bz), min * PX, max * PX));
	}

	/** 방향 d 를 가운데로 하는 원뿔 안으로 방울 n 개 */
	private void burst(double[] at, double[] d, int n, double cone, double v0, double v1, double up) {
		for (int i = 0; i < n; i++) {
			double gx = rnd.nextGaussian() * cone, gy = rnd.nextGaussian() * cone * 0.8 + up, gz = rnd.nextGaussian() * cone;
			double x = d[0] + gx, y = d[1] + gy, z = d[2] + gz, l = Math.sqrt(x * x + y * y + z * z), q = rnd.nextDouble();
			double r = 0.007 + 0.03 * q * q * q, v = (v0 + (v1 - v0) * rnd.nextDouble()) * (1 - 0.35 * q * q);
			drops.add(new Drop(at[0] + gx * 0.05, at[1] + gy * 0.05, at[2] + gz * 0.05, x / l * v, y / l * v, z / l * v, r, 0));
		}
	}

	// ───────────── 계산 ─────────────

	void step() {
		t += DT;
		if (!still) bodies();
		spurt();
		for (int i = 0; i < drops.size(); i++) if (!fly(drops.get(i))) {   // 새로 튄 방울은 뒤에 붙음
			Drop last = drops.removeLast();
			if (i < drops.size()) { drops.set(i, last); i--; }
		}
		for (int i = runs.size() - 1; i >= 0; i--) if (!flow(runs.get(i))) runs.remove(i);
		if (!pooled && t > 0.9 && (still || t > 1.6)) {
			pooled = true;
			double[] at = main.at(mainAt);
			pools.add(new Pool(at[0], at[1] + 0.1, at[2], t, poolSize, 7));
			for (Piece q : pieces) if (q.loose) {
				double[] a = q.at(q.weights((q.lo[0] + q.hi[0]) / 2, q.cutTop ? q.hi[1] : q.lo[1], 0));
				pools.add(new Pool(a[0], a[1] + 0.1, a[2], t, 0.42, 4));
			}
		}
		for (Pool p : pools) p.step(t);
	}

	/** 더 계산할 게 없음 */
	boolean over() { return still && drops.isEmpty() && runs.isEmpty() && t > 40; }

	private void bodies() {
		for (Piece q : pieces) for (int i = 0; i < 8; i++) {
			int k = i * 3;
			q.vel[k + 1] -= 9.81 * DT;
			for (int a = 0; a < 3; a++) {
				q.vel[k + a] *= 0.9985;
				q.o[k + a] = q.p[k + a];
				q.p[k + a] += q.vel[k + a] * DT;
			}
		}
		for (int n = 0; n < 5; n++) {
			for (Joint j : joints) j.solve();
			for (Piece q : pieces) q.shape();
		}
		double fast = 0;
		for (Piece q : pieces) for (int i = 0; i < 8; i++) {
			int k = i * 3;
			Hit hit = push(q.p, q.o, k, true);
			if (crossed(q.o, q.p, k)) for (int a = 0; a < 3; a++) q.p[k + a] = q.o[k + a];   // 벽은 절대 못 뚫음
			for (int a = 0; a < 3; a++) q.vel[k + a] = (q.p[k + a] - q.o[k + a]) / DT;
			if (hit != null) {
				double into = hit.depth / DT;
				for (int a = 0; a < 3; a++) if (a == hit.axis) q.vel[k + a] = Math.min(1.6, into * (q.part == Part.HEAD ? 0.28 : 0.12)) * hit.sign; else q.vel[k + a] *= q.part == Part.HEAD && q.loose ? 0.975 : 0.9;
				if (into > 1.6 && t < 5) sounds.add(new double[]{q.p[k], q.p[k + 1], q.p[k + 2], 1, Math.min(1, into / 5)});
				if (t < 4 && (q.cutTop && (i >> 1 & 1) == 1 || q.cutBottom && (i >> 1 & 1) == 0) && rnd.nextInt(5) == 0)   // 잘린 면이 닿은 자리에 핏자국
					splat(hit.axis, hit.sign, hit.plane, q.p[k], q.p[k + 1], q.p[k + 2], 0.02 + rnd.nextDouble() * 0.03, 1.5, hit.axis == 1 ? this.dir[0] : 0, hit.axis == 1 ? this.dir[2] : 1, 190);
			}
			double v = Math.abs(q.vel[k]) + Math.abs(q.vel[k + 1]) + Math.abs(q.vel[k + 2]);
			fast = Math.max(fast, v);
		}
		calm = fast < 0.22 ? calm + DT : 0;
		if (calm > 0.35 || t > 9) still = true;
	}

	private void spurt() {
		for (Spurt s : spurts) {
			if (t > s.until) continue;
			double k = 1 - t / s.until, beat = (t + s.phase) % 0.62;
			if (beat < 0.16 && rnd.nextInt(3) == 0) {   // 심장 박동처럼 뿜음
				double[] at = s.piece.at(s.at), d = new double[3];
				if (s.from == null) for (int a = 0; a < 3; a++) d[a] = -this.dir[a] * 0.8;
				else { double[] ax = s.piece.axis(1); for (int a = 0; a < 3; a++) d[a] = ax[a] * s.from[1]; }
				double v = s.power * (0.35 + 0.65 * k) * (1 - beat / 0.3);
				for (int n = 0; n < 2; n++) drops.add(new Drop(at[0], at[1], at[2],
						(d[0] + rnd.nextGaussian() * 0.13) * v, (d[1] + rnd.nextGaussian() * 0.13) * v + 0.3, (d[2] + rnd.nextGaussian() * 0.13) * v, 0.01 + 0.022 * rnd.nextDouble(), 1));
			} else if (rnd.nextInt(30) == 0) {          // 뚝뚝
				double[] at = s.piece.at(s.at);
				drops.add(new Drop(at[0], at[1], at[2], rnd.nextGaussian() * 0.12, 0, rnd.nextGaussian() * 0.12, 0.016 + 0.012 * rnd.nextDouble(), 1));
			}
		}
	}

	private boolean fly(Drop d) {
		d.vy -= 9.81 * DT;
		double k = 1 - DT * 0.012 / d.r;
		d.vx *= k; d.vy *= k; d.vz *= k;
		double[] o = {d.x, d.y, d.z}, p = {d.x + d.vx * DT, d.y + d.vy * DT, d.z + d.vz * DT}, v = {d.vx, d.vy, d.vz};
		Hit h = push(p, o, 0, false);
		d.x = p[0]; d.y = p[1]; d.z = p[2];
		if (h == null) return t < 60 && d.y > -100 && d.vy > -60;
		double sp = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]), sin = Math.max(0.2, Math.abs(v[h.axis]) / Math.max(1e-6, sp));
		int ua = h.axis == 0 ? 2 : 0, va = h.axis == 1 ? 2 : 1;
		double r = d.r * (1.3 + Math.min(1.5, sp * 0.16)), tu = v[ua], tv = v[va], tl = Math.sqrt(tu * tu + tv * tv);
		if (tl > 1e-6) { tu /= tl; tv /= tl; } else { tu = 1; tv = 0; }
		splat(h.axis, h.sign, h.plane, p[0], p[1], p[2], r, Math.min(4.5, 1 / sin), tu, tv, 150 + (int) (95 * Math.min(1, d.r / 0.03)));
		if (d.r > 0.017 && sp > 3 && d.gen < 1) {   // 세게 맞으면 옆으로 잔방울
			int n = 2 + rnd.nextInt(4);
			for (int i = 0; i < n; i++) {
				double[] q = new double[3];
				q[h.axis] = h.sign * (0.5 + rnd.nextDouble() * 1.2);
				q[ua] = v[ua] * 0.35 + rnd.nextGaussian() * 1.1;
				q[va] = v[va] * 0.35 + rnd.nextGaussian() * 1.1;
				drops.add(new Drop(p[0], p[1], p[2], q[0], q[1], q[2], 0.006 + rnd.nextDouble() * 0.007, d.gen + 1));
			}
		}
		if (h.axis != 1 && runs.size() < 60 && d.r > 0.015 && rnd.nextDouble() < d.r * 26)   // 벽에 많이 묻으면 줄줄
			runs.add(new Run(h.axis, h.sign, h.plane, p[ua], p[1], 0.12 + d.r * 34 * rnd.nextDouble(), 0.25 + d.r * 14, d.r > 0.026 ? 2 : 1));
		if (sp > 2.5 && d.r > 0.02) sounds.add(new double[]{p[0], p[1], p[2], 0, Math.min(1, d.r * 22)});
		return false;
	}

	private boolean flow(Run r) {
		r.speed = Math.max(0.018, r.speed * (1 - DT * 0.85));
		r.y -= r.speed * DT;
		r.left -= r.speed * DT;
		while (r.painted > r.y) {
			r.painted -= 1.0 / RES;
			if (rnd.nextInt(9) == 0) r.side += (rnd.nextInt(3) - 1) / (double) RES;
			for (int i = 0; i < r.width; i++) {
				double u = r.side + i / (double) RES;
				if (!dot(r.axis, r.sign, r.plane, u, r.painted, 205)) {
					double front = r.plane + r.sign * 0.03, x = r.axis == 0 ? front : u, z = r.axis == 0 ? u : front;   // 벽 끝: 바닥이면 조금 고임
					if (inside(x, r.painted, z)) {
						double f = floorBelow(x, r.painted + 0.1, z, 1);
						if (!Double.isNaN(f)) splat(1, 1, f, x, f, z, 0.04 + 0.03 * rnd.nextDouble(), 1.2, r.axis == 0 ? 0 : 1, r.axis == 0 ? 1 : 0, 220);
					}
					return false;
				}
			}
		}
		if (r.left > 0) return true;
		for (int i = -1; i <= r.width; i++) dot(r.axis, r.sign, r.plane, r.side + i / (double) RES, r.painted, 225);   // 끝에 맺힌 방울
		dot(r.axis, r.sign, r.plane, r.side, r.painted - 1.0 / RES, 225);
		return false;
	}

	// ───────────── 묻히기 ─────────────

	/** 타원 자국 (비스듬히 맞으면 길쭉하게, 나아가던 쪽으로 꼬리) */
	private void splat(int axis, int sign, double plane, double x, double y, double z, double r, double stretch, double tu, double tv, int amount) {
		double u = axis == 0 ? z : x, v = axis == 1 ? z : y, big = r * stretch, st = 1.0 / RES;
		int n = (int) Math.ceil((big + r) / st) + 1;
		long salt = rnd.nextInt(1000);
		dot(axis, sign, plane, u, v, amount);
		for (int i = -n; i <= n; i++) for (int j = -n; j <= n; j++) {
			double du = i * st, dv = j * st, a = du * tu + dv * tv - (big - r) * 0.6, b = -du * tv + dv * tu;
			double w = a > 0 ? r * Math.max(0.15, 1 - a / (big + r * 0.4)) : r;   // 꼬리는 점점 가늘게
			double e = a * a / (big * big) + b * b / (w * w), edge = 0.75 + 0.5 * noise(i * 0.6 + salt, j * 0.6, 11);
			if (e < edge) dot(axis, sign, plane, u + du, v + dv, (int) (amount * (1 - 0.3 * e)));
		}
	}

	/** 점 하나. 그 자리에 면이 없으면 false */
	private boolean dot(int axis, int sign, double plane, double u, double v, int amount) {
		int a = (int) Math.floor(u), b = (int) Math.floor(v);
		Key key = new Key(axis, sign, (int) Math.round(plane * 64), a, b);
		Face f = map.get(key);
		if (f == null) {
			if (faces.size() >= MAX_FACES) return false;
			f = new Face(axis, sign, plane, a, b, faces.size());
			boolean any = false;
			for (int j = 0; j < RES; j++) for (int i = 0; i < RES; i++) {
				double pu = a + (i + 0.5) / RES, pv = b + (j + 0.5) / RES;
				any |= f.ok[j * RES + i] = in(axis, plane - sign * 0.01, pu, pv) && !in(axis, plane + sign * 0.01, pu, pv);
			}
			if (!any) return false;
			map.put(key, f);
			faces.add(f);
		}
		int i = Math.min(RES - 1, (int) ((u - a) * RES)), j = Math.min(RES - 1, (int) ((v - b) * RES)), k = j * RES + i;
		if (!f.ok[k]) return false;
		int old = f.wet[k] & 255, now = Math.min(255, Math.max(old, amount) + Math.min(old, amount) / 6);
		if (now != old) { f.wet[k] = (byte) now; changed++; }
		return true;
	}

	private boolean in(int axis, double p, double u, double v) { return axis == 0 ? inside(p, v, u) : axis == 1 ? inside(u, p, v) : inside(u, v, p); }

	// ───────────── 블록과 부딪힘 ─────────────

	private record Hit(int axis, int sign, double plane, double depth) {}

	boolean inside(double x, double y, double z) { return box(x, y, z, false) != null; }
	private final Map<Long, double[][]> hulls = new HashMap<>();

	/** 몸은 계단 홈 같은 틈에 끼지 않게, 블록 모양을 통째로 감싼 상자로 부딪힘 */
	private double[][] hull(int x, int y, int z) {
		return hulls.computeIfAbsent(((long) x & 0x3FFFFFF) << 38 | ((long) z & 0x3FFFFFF) << 12 | y & 0xFFF, k -> {
			double[][] a = world.at(x, y, z);
			if (a.length < 2) return a;
			double[] r = a[0].clone();
			for (double[] b : a) for (int i = 0; i < 3; i++) { r[i] = Math.min(r[i], b[i]); r[i + 3] = Math.max(r[i + 3], b[i + 3]); }
			return new double[][]{r};
		});
	}

	private double[] box(double x, double y, double z, boolean body) {
		int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
		for (int k = 0; k < 2; k++) for (double[] b : body ? hull(bx, by - k, bz) : world.at(bx, by - k, bz))   // 울타리처럼 위로 튀어나온 것도
			if (x > b[0] && x < b[3] && y > b[1] && y < b[4] && z > b[2] && z < b[5]) return b;
		return null;
	}

	/** 블록 안으로 들어간 점을 들어온 면으로 밀어냄 */
	private Hit push(double[] p, double[] o, int k, boolean body) {
		Hit r = null;
		for (int n = 0; n < 3; n++) {
			double[] b = box(p[k], p[k + 1], p[k + 2], body);
			if (b == null) break;
			int axis = -1, sign = 0;
			double best = 1e9;
			for (int a = 0; a < 3; a++) for (int s = -1; s <= 1; s += 2) {
				double plane = s < 0 ? b[a] : b[a + 3], in = s < 0 ? p[k + a] - plane : plane - p[k + a];
				boolean came = s < 0 ? o[k + a] <= plane + 1e-6 : o[k + a] >= plane - 1e-6;
				double cost = came ? in : in + 1;                 // 들어온 쪽 면을 먼저
				double[] q = {p[k], p[k + 1], p[k + 2]};
				q[a] = plane + s * 0.002;
				if (box(q[0], q[1], q[2], body) != null) cost += 4;     // 옆 블록에 막힌 면은 나중
				if (cost < best) { best = cost; axis = a; sign = s; }
			}
			double plane = sign < 0 ? b[axis] : b[axis + 3];
			r = new Hit(axis, sign, plane, Math.abs(p[k + axis] - plane));
			p[k + axis] = plane + sign * 0.001;
		}
		return r;
	}

	/** 이번 걸음에 블록을 지나갔거나 아직 블록 안인지 (시작이 이미 블록 안이면 나가게 둠) */
	private boolean crossed(double[] o, double[] p, int k) {
		if (box(o[k], o[k + 1], o[k + 2], true) != null) return false;
		double x = p[k] - o[k], y = p[k + 1] - o[k + 1], z = p[k + 2] - o[k + 2];
		int n = (int) Math.ceil(Math.sqrt(x * x + y * y + z * z) / 0.08) + 1;
		for (int i = 1; i <= n; i++) if (box(o[k] + x * i / n, o[k + 1] + y * i / n, o[k + 2] + z * i / n, true) != null) return true;
		return false;
	}

	/** 그 아래 첫 바닥 높이 (max 블록 안에 없으면 NaN) */
	private double floorBelow(double x, double y, double z, double max) {
		for (double q = y; q > y - max; q -= 0.05) {
			double[] b = box(x, q, z, false);
			if (b != null) return b[4];
		}
		return Double.NaN;
	}

	/** 부드러운 잡음 0~1 */
	static double noise(double x, double y, int salt) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		double fx = x - xi, fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		double a = hash(xi, yi, salt), b = hash(xi + 1, yi, salt), c = hash(xi, yi + 1, salt), d = hash(xi + 1, yi + 1, salt);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}

	private static double hash(int x, int y, int s) {
		int h = x * 374761393 + y * 668265263 + s * 1442695040;
		h = (h ^ h >>> 13) * 1274126177;
		return ((h ^ h >>> 16) & 0xFFFF) / 65535.0;
	}
}
