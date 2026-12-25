package kr.jurumarble.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Adapt the cosmetic window once on receipt. Drawing, focus, scrolling and mouse
 * hit testing all consume the same widget tree and the server's original action IDs. */
final class ShopLayout {
    static final int WIDTH=430, HEIGHT=254, COLUMNS=4;
    private static final int CELL=57, ROW=86;
    private ShopLayout() {}

    static JsonObject arrange(JsonObject input) {
        if(input.get("w").getAsInt()!=384 || input.get("h").getAsInt()!=240)return input;
        var window=input.deepCopy();
        var tabs=new ArrayList<JsonObject>();
        var controls=new LinkedHashMap<String,JsonObject>();
        var texts=new ArrayList<JsonObject>();
        var effects=new ArrayList<JsonObject>();
        JsonObject list=null,player=null,mug=null;
        for(var value:window.getAsJsonArray("els")){
            var e=value.getAsJsonObject();
            String id=prop(e,"id");
            switch(prop(e,"t")){
                case "btn" -> {
                    if(id.startsWith("tab:"))tabs.add(e);
                    else controls.put(id,e);
                }
                case "player" -> player=e;
                case "scroll" -> list=e;
                case "item" -> {
                    if(prop(e,"model").equals("jurumarble:beer_mug"))mug=e;
                    else effects.add(e);
                }
                case "text" -> {
                    if(prop(e,"s").equals("♥"))effects.add(e);
                    else texts.add(e);
                }
                case "spr" -> { }
                default -> { return input; }
            }
        }
        if(controls.containsKey("keep_equipped") && controls.containsKey("confirm_unequip")){
            place(controls.get("keep_equipped"),82,151,106,27);
            place(controls.get("confirm_unequip"),196,151,106,27);
            return window;
        }
        if(player==null)return input;
        if(player.has("edit"))return editor(window,player,controls,texts);
        if(list==null || tabs.size()!=6 || texts.size()!=5 || mug==null ||
                !controls.keySet().containsAll(List.of("equip","unequip_all","rot:l","rot:o","rot:r")))return input;
        window.addProperty("w",WIDTH);
        window.addProperty("h",HEIGHT);
        var els=new JsonArray();
        window.add("els",els);
        // Right column: category strip and two full rows. Keep reset last in Tab order.
        els.add(label(texts.get(0),187,15,1.05f,"l",110));
        els.add(item(mug,285,13,16));
        els.add(label(texts.get(1),303,17,.70f,"l",48));
        for(int i=0;i<tabs.size();i++){
            var tab=tabs.get(i);
            tab.addProperty("ls",.76f);
            els.add(place(tab,163+42*i,43,42,24));
        }
        var cells=list.getAsJsonArray("els");
        for(int i=0;i<cells.size();i++)card(cells.get(i).getAsJsonObject(),i);
        place(list,162,78,246,166);
        list.addProperty("ch",Math.max(166,((cells.size()+COLUMNS-1)/COLUMNS)*ROW-6));
        list.addProperty("bw",4);
        list.addProperty("bgap",4);
        list.addProperty("step",ROW/2);
        els.add(list);

        // Keep the feet on the light pool. Tall auras and wings need extra clearance.
        String fx=prop(player,"fx");
        boolean overhead=prop(list,"id").equals("list_FX") || !fx.isEmpty();
        int scale=fx.startsWith("cos_wing_")?30:overhead?34:40;
        float ratio=scale/40f;
        for(var e:effects){
            int x=Math.round(80+(e.get("x").getAsInt()-324)*ratio);
            int y=Math.round(134+(e.get("y").getAsInt()-119)*ratio);
            if(e.has("size")){
                int size=Math.round(e.get("size").getAsInt()*ratio);
                item(e,Math.clamp(x,10,150-size),Math.min(y,171-size),size);
            }else move(e,x,y);
            els.add(e);
        }
        player.addProperty("scale",scale);
        player.addProperty("yoff",.90f-(134-96f)/scale);
        els.add(place(player,11,45,138,102));
        els.add(label(texts.get(3),80,18,.95f,"c",124));
        els.add(label(texts.get(4),80,33,.63f,"c",124));
        int i=0;
        for(String id:new String[]{"rot:l","rot:o","rot:r"})
            els.add(place(controls.remove(id),41+28*i++,148,22,19));
        var equip=controls.remove("equip");
        var adjust=controls.remove("custom");
        equip.addProperty("ls",.85f);
        els.add(place(equip,20,adjust==null?199:174,120,28));
        if(adjust!=null)els.add(place(adjust,20,208,120,25));
        els.add(place(controls.remove("unequip_all"),353,10,63,22));
        return controls.isEmpty()?window:input;
    }

    private static void card(JsonObject cell,int index){
        place(cell,index%COLUMNS*63,index/COLUMNS*ROW,CELL,80);
        JsonObject model=null,name=null,threshold=null;
        boolean worn=false,locked=false;
        for(var child:cell.getAsJsonArray("els")){
            var e=child.getAsJsonObject();
            switch(prop(e,"t")){
                case "item" -> {if(model==null)model=e;}
                case "text" -> {if(name==null)name=e;else threshold=e;}
                case "spr" -> {
                    worn|=prop(e,"id").endsWith("/check");
                    locked|=prop(e,"id").endsWith("/lock");
                }
            }
        }
        if(model==null || name==null || threshold==null)return;
        var content=new JsonArray();
        content.add(item(model,8,3,41));
        content.add(label(name,29,46,.66f,"c",51));
        String limit=prop(threshold,"s");
        if(worn){
            threshold.addProperty("s","착용 중");
            threshold.addProperty("c","#FFA5FFDC");
            content.add(symbol("check",4,4,12));
        }else if(locked){
            content.add(symbol("lock",42,5,11));
            threshold.addProperty("s",limit+"부터");
        }else if(limit.endsWith("잔")){
            threshold.addProperty("s",limit.equals("0잔")?"기본":limit+"부터");
            threshold.addProperty("c","#FFC6CFDF");
        }
        content.add(label(threshold,29,62,.55f,"c",50));
        cell.add("els",content);
        // The name and availability are both on the card; avoid covering adjacent items.
        cell.remove("tip");
    }

    private static JsonObject editor(JsonObject window,JsonObject player,
                                     LinkedHashMap<String,JsonObject> controls,ArrayList<JsonObject> texts){
        if(texts.size()!=5 || controls.keySet().stream().anyMatch(k->!k.startsWith("edit:") &&
            !List.of("rot:l","rot:o","rot:r","tw_reset","tw_cancel","tw_done").contains(k)))return window;
        var els=new JsonArray();
        els.add(label(texts.get(0),37,10,1f,"l",92));
        els.add(label(texts.get(1),370,12,.67f,"r",238));
        int i=0;
        for(var entry:controls.entrySet()){
            var e=entry.getValue();
            switch(entry.getKey()){
                case "rot:l" -> place(e,284,76,24,22);
                case "rot:o" -> place(e,315,76,24,22);
                case "rot:r" -> place(e,346,76,24,22);
                case "tw_reset" -> place(e,284,136,86,25);
                case "tw_cancel" -> place(e,284,168,86,25);
                case "tw_done" -> place(e,284,200,86,27);
                default -> {
                    place(e,12,34+40*i++,62,36);
                    for(var ce:e.getAsJsonArray("els")){
                        var child=ce.getAsJsonObject();
                        if(child.has("model"))item(child,20,2,22);
                        else if(child.has("s"))label(child,31,24,.55f,"c",56);
                    }
                }
            }
            els.add(e);
        }
        els.add(place(player,82,34,194,193));
        els.add(label(texts.get(2),327,42,.8f,"c",86));
        els.add(label(texts.get(3),327,56,.6f,"c",86));
        els.add(label(texts.get(4),327,109,.6f,"c",86));
        window.add("els",els);
        return window;
    }

    private static String prop(JsonObject e,String key){return e.has(key)?e.get(key).getAsString():"";}
    private static void move(JsonObject e,int x,int y){
        e.addProperty("x",x);e.addProperty("y",y);
    }
    private static JsonObject place(JsonObject e,int x,int y,int w,int h){
        move(e,x,y);e.addProperty("w",w);e.addProperty("h",h);
        return e;
    }
    private static JsonObject item(JsonObject e,int x,int y,int size){
        move(e,x,y);e.addProperty("size",size);
        return e;
    }
    private static JsonObject label(JsonObject e,int x,int y,float scale,String align,int maxWidth){
        move(e,x,y);e.addProperty("a",align);e.addProperty("sc",scale);e.addProperty("maxWidth",maxWidth);
        return e;
    }
    private static JsonObject symbol(String kind,int x,int y,int size){
        var e=new JsonObject();
        e.addProperty("t","spr");e.addProperty("id","jurumarble:ui2/shop_"+kind);
        return place(e,x,y,size,size);
    }
}
