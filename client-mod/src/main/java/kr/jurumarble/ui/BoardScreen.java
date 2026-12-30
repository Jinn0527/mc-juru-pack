package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import kr.jurumarble.ui.BoardSnapshot.Pawn;
import kr.jurumarble.ui.ChatGlass.Tint;
import kr.jurumarble.ui.BoardSnapshot.Tile;
import kr.jurumarble.ui.mafia.Cine;
import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;

/** 미니 보드판 우클릭 상세 보기. 화면을 열어도 월드와 게임은 계속 진행된다. */
final class BoardScreen extends Screen {
	private static final int WOOD = 0xff593322, INK = 0xff452617, SUB = 0xff795038;
	private static final int CREAM = 0xfffff6df, PAPER = 0xfffffdf4, LINE = 0xffd8b98b;
	private static final int GOLD = 0xffffcc69, ORANGE = 0xffef893b, MINT = 0xffd9efe2, TEAL = 0xff156252;
	private static final int[] COLORS = {0xffe83a3a,0xff3a7af0,0xff3ac85a,0xfff5d03a,0xffa052e8,0xff30d0d8,0xfff5922a,0xffff7ac0,0xffefefef};
	private static final int ROWS = 8;
	private static final Identifier DICE = Identifier.parse("jurumarble:dice");

	private final String session;
	private final Map<String, ItemStack> icons = new HashMap<>();
	private BoardSnapshot data;
	private boolean serverClosed;
	private int page, cursor = -1;
	private GuiGraphicsExtractor g;
	private float scale, left, top;
	private int mx, my;
	private boolean liquid;
	private static final int WHITE=0xfffaf9ff, SOFT=0xffd2d2e8, PEACH=0xffffd396, AQUA=0xff98f5e1, HAIRLINE=0x36edeaff;

	private BoardScreen(String session, BoardSnapshot data) {
		super(label("주루마블 보드판"));
		this.session = session;
		this.data = data;
		page = Math.max(0, data.viewer()) / ROWS;
	}

	private static boolean cinematic() {
		return SanctuarySky.filming() || SanctuarySky.approaching() || Cine.sanctuaryScene() || MafiaHud.on();
	}

	static void receive(JsonObject o) {
		Minecraft mc = Minecraft.getInstance();
		String session = o.get("session").getAsString();
		String action = o.get("action").getAsString();
		if ("open".equals(action)) {
			if (mc.player == null || mc.gui.screen() != null || cinematic()) {
				notifyClose(session);
				return;
			}
			try {
				mc.gui.setScreen(new BoardScreen(session, BoardSnapshot.read(o)));
			} catch (RuntimeException badPacket) {
				notifyClose(session);
				throw badPacket;
			}
			return;
		}
		// 지연된 패킷이 이미 닫은 보드판이나 다른 창을 다시 열지 않도록 한다.
		if (!(mc.gui.screen() instanceof BoardScreen s) || !s.session.equals(session)) return;
		if ("close".equals(action)) {
			s.serverClosed = true;
			s.onClose();
		} else if ("update".equals(action)) {
			s.data = BoardSnapshot.read(o);
			s.page = Math.min(s.page, s.lastPage());
		}
	}

	private static void notifyClose(String session) {
		JsonObject o = new JsonObject();
		o.addProperty("op","board_close");
		o.addProperty("session",session);
		JuruUi.send(o);
	}

	@Override public boolean isPauseScreen() { return false; }
	@Override public void tick() {
		if (minecraft.player == null || cinematic()) onClose();
	}
	@Override public void removed() {
		if (!serverClosed && minecraft.getConnection() != null) notifyClose(session);
		super.removed();
	}

	private int diceSlot() {
		if (!data.myTurn() || minecraft.player == null) return -1;
		var inv = minecraft.player.getInventory();
		for (int i = 0; i < Inventory.getSelectionSize(); i++) {
			ItemStack item = inv.getItem(i);
			if (item.is(Items.NETHER_STAR) && DICE.equals(item.get(DataComponents.ITEM_MODEL))) return i;
		}
		return -1;
	}

	private void select(int slot) {
		if (slot >= 0 && minecraft.player != null) minecraft.player.getInventory().setSelectedSlot(slot);
		onClose();
	}

	private int lastPage() { return Math.max(0, data.players().size() - 1) / ROWS; }
	private void turnPage(int delta) { page = Math.clamp(page + delta, 0, lastPage()); }

	@Override public boolean keyPressed(KeyEvent key) {
		if (key.isEscape() || minecraft.options.keyUse.matches(key)) { onClose(); return true; }
		if (key.isSelection()) { select(diceSlot()); return true; }
		for (int i = 0; i < minecraft.options.keyHotbarSlots.length; i++) {
			if (minecraft.options.keyHotbarSlots[i].matches(key)) { select(i); return true; }
		}
		if (key.key() == InputConstants.KEY_LEFT || key.key() == InputConstants.KEY_RIGHT) {
			Pawn me = data.player(data.viewer());
			if (cursor < 0) cursor = me == null ? 0 : Math.max(0, me.tile());
			cursor = Math.floorMod(cursor + (key.key() == InputConstants.KEY_LEFT ? -1 : 1), BoardSnapshot.COUNT);
			return true;
		}
		if (key.key() == InputConstants.KEY_UP) turnPage(-1);
		if (key.key() == InputConstants.KEY_DOWN) turnPage(1);
		return true;
	}

	@Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
		if (dy != 0 && scale > 0) {
			pointer(x,y);
			if (TurnGuide.scrollRoster(lastPage() > 0, mx, my)) {
				turnPage(dy > 0 ? -1 : 1);
				return true;
			}
		}
		if (dy != 0 && minecraft.player != null)
			select(ScrollWheelHandler.getNextScrollWheelSelection(dy,
				minecraft.player.getInventory().getSelectedSlot(), Inventory.getSelectionSize()));
		return true;
	}

	@Override public void mouseMoved(double x, double y) { cursor = -1; }

	@Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (e.button() == InputConstants.MOUSE_BUTTON_RIGHT || minecraft.options.keyUse.matchesMouse(e)) {
			onClose();
			return true;
		}
		if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
		pointer(e.x(),e.y());
		if (over(578,18,40,26)) onClose();
		else if (over(138,227,136,26)) select(diceSlot());
		else if (lastPage() > 0 && over(550,63,56,21)) turnPage(mx < 578 ? -1 : 1);
		return true;
	}

	private void pointer(double x, double y) {
		mx = (int)((x-left)/scale);
		my = (int)((y-top)/scale);
	}
	private boolean over(int x,int y,int w,int h) {
		return mx>=x && mx<x+w && my>=y && my<y+h;
	}

	@Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float pt) {
		g.fill(0, 0, width, height, GlassHud.liquid() ? 0x550c0b1c : 0x99322219);
	}

	@Override public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float pt) {
		super.extractRenderState(g,x,y,pt);
		this.g = g;
		liquid = GlassHud.liquid();
		scale = Math.min(width / 640f, height / 360f);
		left = (width - 640*scale)/2;
		top = (height - 360*scale)/2;
		pointer(x,y);
		g.pose().pushMatrix();
		g.pose().translate(left,top);
		g.pose().scale(scale,scale);
		frame();
		int inspect = cursor;
		for (int i = 0; i < BoardSnapshot.COUNT; i++) {
			int tx = 23 + BoardSnapshot.column(i)*46;
			int ty = 57 + BoardSnapshot.row(i)*33;
			if (cursor < 0 && over(tx,ty,45,32)) inspect=i;
		}
		int hovered = hoveredPlayer();
		if (cursor >= 0) hovered = -1;
		if (hovered >= 0) inspect = data.player(hovered).tile();
		for (int i = 0; i < BoardSnapshot.COUNT; i++) tile(i, inspect == i);
		centerPanel(inspect, hovered);
		roster(hovered);
		g.pose().popMatrix();
	}

	private void frame() {
		if (liquid) {
			ChatGlass.Pane.BOARD.draw(g,12,11,616,334,255);
			rect(26,49,588,1,HAIRLINE);
			item("jurumarble:dice",25,18,25);
			text("주루마블",55,24,WHITE,1.5f);
			text("보드판",138,27,PEACH,1);
			if (!data.players().isEmpty()) {
				text("목표  "+data.targetLaps()+"바퀴",310,27,WHITE,1);
				text("참가자  "+data.players().size()+"명",406,27,WHITE,1);
			}
			ChatGlass.lens(g,578,18,40,26,over(578,18,40,26)?Tint.HOVER:Tint.MIST);
			center("닫기",598,27,WHITE,1);
			text("칸에 마우스를 올리면 설명이 보여요",28,328,SOFT,1);
			text("우클릭 또는 Esc로 접기",477,328,SOFT,1);
			return;
		}
		chip(12,16,616,334,0x88301b0d);
		panel(12,11,616,334,0xff995530,0xff3f2116);
		panel(15,14,610,327,0xff784129,0xffe9af61);
		rect(19,48,602,2,0xff512919);
		rect(19,50,602,1,0xffc78143);
		item("jurumarble:dice",24,17,27);
		text("주루마블",56,24,CREAM,1.5f);
		text("보드판",138,27,GOLD,1);
		if (!data.players().isEmpty()) {
			fit("목표  " + data.targetLaps() + "바퀴",332,26,128,CREAM,1);
			text("참가자  " + data.players().size() + "명",406,26,CREAM,1);
		}
		chip(578,18,40,26,over(578,18,40,26)?GOLD:0xfff3cf9a);
		center("닫기",598,27,WOOD,1);
		panel(21,55,371,267,0xffbf7f49,0xff4b281a);
		text("칸에 마우스를 올리면 설명이 보여요",26,328,CREAM,1);
		text("우클릭 또는 Esc로 접기",482,328,CREAM,1);
	}

	private void tile(int i, boolean inspect) {
		int x = 23 + BoardSnapshot.column(i)*46, y = 57 + BoardSnapshot.row(i)*33;
		Pawn turn = data.player(data.current()), me = data.player(data.viewer());
		boolean current = turn != null && turn.tile() == i;
		boolean mine = me != null && me.tile() == i;
		Tile tile = data.tiles().get(i);
		if (liquid) {
			Tint color = switch (tile) {
				case WATER, TELEPORT -> Tint.BLUE;
				case SHELTER, START -> Tint.MINT;
				case GOLDEN_KEY -> Tint.HONEY;
				case TARGET, SUL -> Tint.ROSE;
				case ODD_EVEN, UP_DOWN, RANDOM -> Tint.LILAC;
				default -> Tint.TILE;
			};
			ChatGlass.lens(g,x+1,y+1,43,30,inspect?Tint.HOVER:current?Tint.TURN:mine?Tint.NEXT:color);
		} else {
			int fill = switch (tile) {
				case WATER, TELEPORT -> 0xffe2f2f7;
				case SHELTER, START -> 0xffe7f3d5;
				case GOLDEN_KEY -> 0xffffe5a4;
				case TARGET, SUL -> 0xffffe1d8;
				default -> PAPER;
			};
			panel(x,y,45,32,current ? 0xffffdf8c : mine ? MINT : fill,
					inspect ? INK : current ? 0xffd55b19 : mine ? TEAL : 0xff96623e);
			if (inspect || current || mine) g.outline(x+2,y+2,41,28,inspect ? WOOD : current ? ORANGE : TEAL);
		}

		int count = 0;
		for (Pawn p : data.players()) if (p.tile()==i) count++;
		text(i==0?"출발":""+i,x+4,y+4,liquid?WHITE:INK,.72f);
		if (count <= 1) {
			// 두 글자인 출발 표시와 과녁·주사위의 위쪽 모서리가 닿지 않게 여백을 둔다.
			int size = count == 1 && (i == 0 || i >= 10) ? 17 : 21;
			item(tile.model,x+(count==0 ? 14:10),y+(size==17 ? 11:8),size);
		}
		else item(tile.model,x+31,y+1,11);
		int k = 0;
		for (int n=0;n<data.players().size();n++) {
			if (data.player(n).tile()!=i) continue;
			if (count == 1) face(n,x+28,y+15,14);
			else if (count == 9) face(n,x+3+k%3*9,y+2+k/3*9,9);
			else if (k < 8) {
				int cols = Math.min(count,4);
				int size = count <= 4 ? 10 : 9;
				face(n,x+(45-cols*size)/2+(k%cols)*size,y+(count<=4?15:11)+(k/cols)*size,size);
			}
			k++;
		}
		if (count>9) text("+"+(count-8),x+16,y+3,liquid?WHITE:WOOD,.85f);
	}

	private void face(int n,int x,int y,int size) {
		Pawn p = data.player(n);
		var conn = minecraft.getConnection();
		var info = conn == null ? null : conn.getPlayerInfo(p.id());
		if (liquid) {
			var skin=info!=null ? info.getSkin() : DefaultPlayerSkin.get(p.id());
			ChatGlass.head(g,skin.body().texturePath(),x,y,size,255);
			return;
		}
		rect(x,y,size,size,n==data.current()?0xff9f430e:WOOD);
		rect(x+1,y+1,size-2,size-2,COLORS[n%COLORS.length]);
		int pad = size>=14 ? 3 : 1;
		PlayerFaceExtractor.extractRenderState(g,info!=null?info.getSkin():DefaultPlayerSkin.get(p.id()),
				x+pad,y+pad,size-pad*2);
	}

	private void centerPanel(int inspect,int hovered) {
		if (liquid) ChatGlass.lens(g,70,91,273,195,Tint.WELL);
		else {
			panel(69,90,275,197,CREAM,WOOD);
			g.fillGradient(73,94,340,282,0xffffefd0,0xfffffbf3);
		}
		for (int i=0;i<6;i++) {
			int x=206+(i%2==0?1:-1)*(54+i*7), y=141+(i*23)%62;
			int c=liquid ? (i%3==0?PEACH:0x99eadbff) : i%3==0 ? 0xffcc7e32 : 0xffeeb865;
			rect(x-3,y,7,1,c);rect(x,y-3,1,7,c);rect(x-1,y-1,3,3,c);
		}
		Pawn current = data.player(data.current());
		String title = current == null ? "게임 대기 중" :
				data.current()==data.viewer()?"내 차례":current.name()+" 님 차례";
		fit(title,206,104,242,liquid?WHITE:WOOD,1.5f);
		String model = "jurumarble:dice";
		String info = status();
		String detail = "";
		if (inspect >= 0) {
			Tile tile = data.tiles().get(inspect);
			model = tile.model;
			info = data.position(inspect);
			detail = tile.description;
			if (hovered >= 0) {
				Pawn p = data.player(hovered);
				info = p.name() + "  /  " + info;
				detail = p.lap()+"바퀴   "+p.cups()+"잔"+(p.skip()>0?"   쉼터 "+p.skip()+"턴":"");
			}
		} else if (current != null) {
			detail = "현재  " + data.position(current.tile());
			Pawn next = data.player(data.next());
			if (next != null && data.next()!=data.current())
				detail += "    /    다음 예정  " + (data.next()==data.viewer()?"나":next.name());
		} else detail = "칸을 가리켜 어떤 일이 일어나는지 살펴보세요";

		int bob = (int)Math.round(1.5*Math.sin(System.nanoTime()/4.5e8));
		if (liquid) GlassHud.surface(g,176,192,60,6,0x6907091a);
		else chip(176,192,60,6,0xffedd5ae);
		g.pose().pushMatrix();
		g.pose().translate(206,160+bob);
		if (inspect < 0) g.pose().rotate("ROLLING".equals(data.state())?(float)((System.nanoTime()%1000000000L)/1e9*2*Math.PI):-.13f);
		item(model,-35,-35,70);
		g.pose().popMatrix();
		fit(info,206,205,247,liquid?WHITE:INK,1);
		boolean dice = diceSlot() >= 0;
		boolean over = over(138,227,136,26);
		if (liquid) ChatGlass.lens(g,138,227,136,26,over?Tint.HOVER:dice?Tint.BUTTON:Tint.TILE);
		else panel(138,227,136,26,over?GOLD:dice?0xffffad57:0xffffebc6,0xffa35a27);
		center(dice?"주사위 들기   Enter":"보드판 접기",206,236,liquid && (!dice || over)?WHITE:INK,1);
		fit(detail,206,266,253,liquid?SOFT:SUB,1);
	}

	private String status() {
		return switch (data.state()) {
			case "ROLLING" -> "주사위를 굴리고 있어요";
			case "MOVING" -> "말이 이동하고 있어요";
			case "EVENT" -> "칸 이벤트 진행 중";
			case "TURN_WAIT" -> {
				if (!GlassHud.turnHelp) yield "주사위 대기 중";
				if (data.myTurn()) {
					if (diceSlot() < 0) yield "주사위를 핫바에 넣어 주세요";
					var use = minecraft.options.keyUse;
					if (use.isUnbound()) yield "설정에서 아이템 사용 키를 지정해 주세요";
					String key = use.isDefault() ? "우클릭" : use.getTranslatedKeyMessage().getString();
					yield "주사위를 들고 " + key + " 꾹 눌렀다 떼기";
				}
				if (data.next()==data.viewer() && data.viewer()>=0) yield "다음은 내 차례예요";
				yield "주사위를 기다리는 중이에요";
			}
			default -> "게임이 시작되면 말이 표시돼요";
		};
	}

	private int hoveredPlayer() {
		if (!over(406,101,207,184)) return -1;
		int i = page*ROWS + (my-101)/23;
		return i < data.players().size() ? i : -1;
	}

	private void roster(int hovered) {
		if (liquid) ChatGlass.lens(g,399,55,220,267,Tint.WELL);
		else panel(399,55,220,267,CREAM,0xff4b281a);
		text("진행 순서",412,67,liquid?WHITE:WOOD,1.25f);
		if (lastPage()>0) {
			fit("휠로 넘기기",520,69,59,liquid?SOFT:SUB,.85f);
			center("<",561,69,liquid?SOFT:SUB,1);
			center((page+1)+"/"+(lastPage()+1),578,69,liquid?WHITE:WOOD,1);
			center(">",595,69,liquid?SOFT:SUB,1);
		} else if (!data.players().isEmpty()) {
			if (liquid) ChatGlass.lens(g,546,63,60,16,Tint.MIST);
			else chip(546,63,60,16,0xfff4d9ac);
			center("총 "+data.players().size()+"명",576,67,liquid?WHITE:WOOD,1);
		}
		rect(409,84,200,1,liquid?HAIRLINE:LINE);
		text("참가자",414,89,liquid?SOFT:SUB,liquid?.85f:1);
		center("위치",540,89,liquid?SOFT:SUB,liquid?.85f:1);
		center("바퀴",569,89,liquid?SOFT:SUB,liquid?.85f:1);
		center("기록",598,89,liquid?SOFT:SUB,liquid?.85f:1);
		int start = page*ROWS;
		if (data.players().isEmpty()) {
			item("jurumarble:golden_key",488,146,40);
			center("아직 참가자가 없어요",509,200,liquid?SOFT:SUB,1);
		}
		for (int i=start; i<Math.min(start+ROWS,data.players().size()); i++) {
			int y = 101 + (i-start)*23;
			Pawn p = data.player(i);
			boolean active = i==data.current(), me = i==data.viewer();
			boolean next = !active && i==data.next();
			if (liquid) {
				if (active || me || i==hovered)
					ChatGlass.lens(g,405,y,208,22,i==hovered?Tint.HOVER:active?Tint.TURN:Tint.NEXT);
			} else if (active || me || i==hovered) panel(405,y,208,22,active?0xffffe3a0:me?MINT:PAPER,active?0xffca762b:me?TEAL:LINE);
			else if ((i-start)%2==0) chip(405,y,208,22,0xffffedd0);
			face(i,410,y+3,16);
			String tag=!p.online()?"접속 끊김":active?"지금":p.skip()>0?"쉼터":next?"다음":"";
			Component name=liquid && !me ? GlassText.label(p.name(),null) : label(me?"나":p.name());
			int nameSpace=liquid && tag.isEmpty() ? 92 : 62;
			if (GlassText.width(font,name)>nameSpace) {
				int available=nameSpace-GlassText.width(font,label("…"));
				String shortName=font.substrByWidth(name,available).getString()+"…";
				name=liquid ? GlassText.label(shortName,null) : label(shortName);
			}
			if (liquid && !me) g.text(font,name,430,y+7,0xff000000|ChatRows.pastel(p.name()),false);
			else drawLabel(name,430,y+7,liquid?WHITE:me?TEAL:INK,1);
			if (!tag.isEmpty()) {
				if (liquid) ChatGlass.lens(g,494,y+4,30,14,active?Tint.BUTTON:next?Tint.NEXT:Tint.TILE);
				else chip(494,y+4,30,14,active?WOOD:next?TEAL:0xffe8d6bd);
				fit(tag,509,y+7,28,liquid?(active?INK:next?AQUA:WHITE):active||next?CREAM:WOOD,1);
			}
			fit(p.tile()==0?"출발":p.tile()<0?"-":p.tile()+"번",540,y+7,27,liquid?WHITE:INK,1);
			fit(""+p.lap(),569,y+7,24,liquid?SOFT:SUB,1);
			fit(p.cups()+"잔",598,y+7,28,liquid?PEACH:0xff873f1b,1);
		}
		rect(409,288,200,1,liquid?HAIRLINE:LINE);
		Pawn me = data.player(data.viewer());
		if (me==null) center(data.players().isEmpty()?"게임 대기 중":"관전 중",509,301,liquid?SOFT:SUB,1);
		else {
			text("나   "+data.position(me.tile()),411,300,liquid?AQUA:TEAL,1);
			fit(me.lap()+" / "+data.targetLaps()+"바퀴",570,300,76,liquid?WHITE:WOOD,1);
		}
	}

	private void rect(int x,int y,int w,int h,int color) { g.fill(x,y,x+w,y+h,color); }
	private void chip(int x,int y,int w,int h,int color) {
		rect(x+3,y,w-6,h,color);
		rect(x+1,y+1,w-2,h-2,color);
		rect(x,y+3,w,h-6,color);
	}
	private void panel(int x,int y,int w,int h,int fill,int edge) {
		chip(x,y,w,h,edge);
		chip(x+1,y+1,w-2,h-2,fill);
	}
	private void item(String model,int x,int y,int size) {
		var stack = icons.computeIfAbsent(model,m->{
			var item = new ItemStack(Items.PAPER);
			item.set(DataComponents.ITEM_MODEL,Identifier.parse(m));
			return item;
		});
		g.pose().pushMatrix();
		g.pose().translate(x,y);
		g.pose().scale(size/16f,size/16f);
		g.fakeItem(stack,0,0);
		g.pose().popMatrix();
	}
	private static Component label(String text) {
		return GlassText.label(text,"jurumarble:galmuri");
	}
	private void fit(String s,int x,int y,int w,int color,float size) {
		Component label=label(s);
		int width=GlassText.width(font,label);
		if (width*size>w) size=w/(float)width;
		drawLabel(label,x-Math.round(width*size/2),y,color,size);
	}
	private void center(String s,int x,int y,int color,float size) {
		fit(s,x,y,Integer.MAX_VALUE,color,size);
	}
	private void text(String s,int x,int y,int color,float size) {
		drawLabel(label(s),x,y,color,size);
	}
	private void drawLabel(Component label,int x,int y,int color,float size) {
		g.pose().pushMatrix();
		// 기존 8px 행의 중심에 갈무리11의 12px 글자 상자를 맞춘다.
		g.pose().translate(x,y - 2*size);
		g.pose().scale(size,size);
		g.text(font,label,0,0,color,false);
		g.pose().popMatrix();
	}
}
