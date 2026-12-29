package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import java.util.UUID;

public class MomentLogCheck {
    static JsonObject cue(String kind,String title) {
        JsonObject o = new JsonObject();
        o.addProperty("kind",kind);
        o.addProperty("actor","S0NN3T");
        o.addProperty("title",title);
        o.addProperty("detail","첫 줄\n다음 줄");
        o.addProperty("id",new UUID(0,12).toString());
        return o;
    }
    public static void main(String[] args) {
        var log=new MomentLog();
        if (log.receive(cue("unknown","a"),0)!=null || log.receive(cue("roll","7"),0)!=null
                || log.receive(cue("land",""),0)!=null || log.receive(cue("roll","1;"),0)!=null)
            throw new AssertionError("invalid event");
        for(int i=1;i<=6;i++) {
            var e=log.receive(cue("roll",""+i),i);
            if(e.face()!=i || e.detail().contains("\n"))throw new AssertionError("incorrect roll");
        }
        var won=log.receive(cue("champion","S0NN3T"),100);
        log.receive(cue("land","쉼터"),101);
        if(log.current!=won || log.snapshot().getFirst().kind()!=MomentLog.Kind.LAND)
            throw new AssertionError("interrupted winner");
        for(int i=0;i<16;i++) log.receive(cue("vote","종목 "+i),5500+i);
        var previous=log.snapshot();
        if(previous.size()!=12 || !previous.getLast().title().equals("종목 4")
                || !log.current.title().equals("종목 15")) throw new AssertionError("limit");
        log.clear();
        if (!log.snapshot().isEmpty() || log.current!=null || previous.size()!=12) throw new AssertionError("session");
        for(var k:MomentLog.Kind.values()) {
            for(int ms=-2;ms<=k.ms+2;ms++){
                int a=MomentLog.opacity(ms,k.ms,false);
                if(a<0 || a>255 || ((ms<=0 || ms>=k.ms)!=(a==0))) throw new AssertionError("fade");
                if(MomentLog.opacity(ms,k.ms,true)!=(ms<0||ms>=k.ms?0:255)) throw new AssertionError("reduced motion");
            }
        }
        System.out.println("MomentLogCheck OK");
    }
}
