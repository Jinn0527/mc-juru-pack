package kr.jurumarble.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.concurrent.*;
import kr.jurumarble.ui.AlbumPhoto.Crop;

/** Client-side edit history. Swap and clear never touch a local photo. */
final class AlbumDraft {
    final int token=ThreadLocalRandom.current().nextInt(1,Integer.MAX_VALUE);
    final Set<AlbumPhoto> photos=new HashSet<>();
    final List<Crop> shelf=new ArrayList<>();
    private final Deque<Crop[]> history=new ArrayDeque<>();
    private final Crop[] base=new Crop[25];
    Crop[] slots=base.clone();
    boolean ready,stale,saving;
    volatile String status="기존 사진 확인 중";
    private int reading;
    private ByteArrayOutputStream incoming;
    private CompletableFuture<Deque<byte[]>> outgoing;
    private int ticks;
    private int revision,quiet;
    private boolean collided;
    private volatile boolean fallback;
    Crop add(int id){
        for(var old:shelf)if(old.photo().sharedId==id)return old;
        var photo=new AlbumPhoto(id,Album.recent(id));photos.add(photo);
        var c=new Crop(photo);shelf.add(0,c);return c;
    }
    void changed(){collided=false;quiet=5;status=dirty()?"배치 공유 대기 중":"공유 중";}
    static boolean editable(int i){return i>=2&&i<=24;}
    boolean dirty(){return !Arrays.equals(base,slots);}
    boolean canEdit(){return ready&&!saving&&!stale;}
    int count(){int n=0;for(var c:slots)if(c!=null)n++;return n;}
    void change(int target,Crop value,int source){
        if(!canEdit()||!editable(target))return;
        if(Objects.equals(slots[target],value)&&source==0)return;
        history.push(slots.clone());if(history.size()>50)history.removeLast();
        if(editable(source)&&source!=target)slots[source]=slots[target];
        slots[target]=value;
        changed();
    }
    void undo(){
        if(canEdit()&&!history.isEmpty()){slots=history.pop();changed();}
    }
    void fail(){
        stale=true;saving=false;outgoing=null;
        status="반영 실패 · 앨범을 다시 열어 주세요";
    }
    void receive(int op,ByteBuffer b){
        if(stale)return;
        if(op==19||op==20){
            collided=op==20||dirty()||saving;
            revision=b.getInt();
            ticks=0;ready=saving=false;history.clear();outgoing=null;incoming=null;quiet=0;
            status="공유 배치 불러오는 중";
            int changed=b.getInt();
            for(int i=2;i<=24;i++)if((changed&(1<<i))!=0)base[i]=null;
            slots=base.clone();
            for(var photo:List.copyOf(photos))if(photo.sharedId==0&&
                Arrays.stream(base).noneMatch(c->c!=null&&c.photo()==photo)){
                photo.release();photos.remove(photo);
            }
        }else if(op==2&&!ready){
            int i=b.get()&255,n=b.getInt();
            if(!editable(i)||n<=0||n>FinaleShots.MAX_BYTES||slots[i]!=null)throw new IllegalArgumentException();
            if(incoming==null){reading=i;incoming=new ByteArrayOutputStream(n);}
            if(i!=reading||incoming.size()+b.remaining()>n)throw new IllegalArgumentException();
            incoming.write(b.array(),b.position(),b.remaining());
            if(incoming.size()==n){
                var pic=new AlbumPhoto(0,incoming.toByteArray());photos.add(pic);
                slots[i]=base[i]=new Crop(pic);incoming=null;
            }
        }else if(op==3&&incoming==null&&!ready){
            ready=true;status=collided?"다른 편집자의 배치가 먼저 반영됐어요":"실시간 공유 중";
        }else if(op==6&&saving){
            System.arraycopy(slots,0,base,0,25);
            saving=false;revision=b.getInt();status=fallback?"적용 완료 · 일부 컷은 원본 재생":"엔딩에 적용 완료";
        }else fail();
    }
    void save(){
        if(!canEdit()||!dirty())return;
        saving=true;fallback=false;ticks=0;status="엔딩 컷 준비 중";
        var layout=slots.clone();var original=base.clone();
        outgoing=CompletableFuture.supplyAsync(()->{
            var messages=new ArrayDeque<byte[]>();
            var header=ByteBuffer.allocate(32).put((byte)4).putInt(token).putInt(revision);
            messages.add(header.array());
            for(int i=2;i<=24;i++){
                var c=layout[i];int src=c==null?0:1;
                if(c!=null)for(int k=2;k<=24;k++)if(c.equals(original[k])&&(i==k||!c.photo().live()||FinaleShots.START[k]-FinaleShots.START[k-1]==FinaleShots.START[i]-FinaleShots.START[i-1])){src=k;break;}
                header.put((byte)src);
                if(src!=1)continue;
                try{
                    if(c.photo().grid()==LiveFilm.GRID)status=i+(c.path(i).span().rife()?"번 컷 · RIFE 보간 중":"번 컷 · 영상 만드는 중");
                    byte[] bytes=c.forSlot(i,true);
                    var movie=LiveFilm.read(bytes);
                    if(movie!=null){
                        var span=c.path(i).span();
                        int length=span.duration(FinaleShots.START[i]-FinaleShots.START[i-1]);
                        if(length>1&&span.last()<=30&&movie.key(span.first())!=movie.key(span.last())
                            &&!AlbumVideo.matches(AlbumVideo.read(movie),span,length)){
                            if(span.rife())throw new IOException("RIFE");
                            fallback=true;
                        }
                    }
                    for(int a=0;a<bytes.length;a+=30000){
                        int n=Math.min(30000,bytes.length-a);
                        messages.add(ByteBuffer.allocate(10+n).put((byte)5).putInt(token).put((byte)i)
                            .putInt(bytes.length).put(bytes,a,n).array());
                    }
                }catch(Exception ex){throw new CompletionException(ex);}
            }
            messages.add(ByteBuffer.allocate(5).put((byte)6).putInt(token).array());
            return messages;
        },Album.WORK);
    }
    void tick(){
        if((!ready||saving)&&!stale&&(outgoing==null||outgoing.isDone())&&++ticks>1800){fail();return;}
        if(quiet>0&&--quiet==0)save();
        if(outgoing==null||!outgoing.isDone())return;
        if(outgoing.isCompletedExceptionally()){
            outgoing=null;saving=false;
            status=status.contains("RIFE")?"AI 보간 실패 · 끄거나 다시 시도하세요":"사진을 읽을 수 없어요";return;
        }
        var queue=outgoing.join();status="서버에 적용 중";
        for(int n=0;n<3&&!queue.isEmpty();n++)Album.send(queue.removeFirst());
        if(queue.isEmpty())outgoing=null;
    }
    boolean conflict(){return collided;}
    void close(){
        if(outgoing!=null)outgoing.cancel(false);
        AlbumPhoto.clearDetail();
        for(var p:photos)p.release();
    }
}
