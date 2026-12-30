package kr.jurumarble.ui;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
/** Run with the client runtime classpath and the game directory containing DreamDisplays FFmpeg. */
public final class AlbumVideoTest {
 public static void main(String[] args)throws Exception{
  if(args.length!=1)throw new IllegalArgumentException("game directory required");
  AlbumVideo.setup(Path.of(args[0]));
  if(!AlbumVideo.available())throw new AssertionError();
  var src=new BufferedImage[31];
  for(int i=0;i<=30;i++){
   src[i]=new BufferedImage(512,512,BufferedImage.TYPE_INT_RGB);
   var g=src[i].createGraphics();g.setColor(java.awt.Color.BLUE);g.fillRect(0,0,512,512);
   g.setColor(java.awt.Color.ORANGE);g.fillRect(i*12+20,100,96,96);g.dispose();
  }
  byte[] original=LiveFilm.encode(AlbumImages.jpeg(src[0],.94f),src,LiveFilm.MAX);
  if(AlbumVideo.read(LiveFilm.read(original))!=null)throw new AssertionError("legacy stream");
  var shared=new AlbumPhoto(1,original);
  if(shared.initial(3).span().last()!=30)throw new AssertionError("legacy duration");
  var shortFrames=src.clone();
  java.util.Arrays.fill(shortFrames,19,31,src[18]);
  var shortBytes=LiveFilm.duration(LiveFilm.encode(AlbumImages.jpeg(src[0],.94f),shortFrames,LiveFilm.MAX),18);
  var brief=new AlbumPhoto(2,shortBytes);
  if(!brief.initial(3).span().equals(new AlbumMotion.Span(0,18,18))
      ||LiveFilm.read(shortBytes).key(30)!=18)throw new AssertionError("short duration");
  if(AlbumMotion.initial(3,6).span().rife())throw new AssertionError("default");
  for(int[] test:new int[][]{{0,4,63},{0,30,30},{0,30,6},{10,11,63},{2,9,12},{0,30,203}}){
   int slot=test[2]==203?24:3;
   var edit=AlbumMotion.initial(slot,6).trim(new AlbumMotion.Span(test[0],test[1],test[2]));
   var crop=new AlbumPhoto.Crop(shared).animated(edit);
   if(test[1]==4){
    // Verify before H.264 compression: no blend should invent a single pixel.
    var raw=new java.io.ByteArrayOutputStream();
    AlbumFlow.write(raw,LiveFilm.read(original),crop,edit.span(),63,96);
    byte[] pixels=raw.toByteArray();
    var distinct=new HashSet<Integer>();
    for(int i=0;i<63;i++)distinct.add(java.nio.ByteBuffer.wrap(pixels,i*96*96*4,96*96*4).hashCode());
    if(distinct.size()!=5)throw new AssertionError("unexpected interpolation "+distinct.size());
    if(AlbumFlow.available()){
     var enabled=edit.trim(edit.span().toggle());
     if(!enabled.span().range(0,3,50).rife())throw new AssertionError("toggle lost");
     var bytes=crop.animated(enabled).forSlot(slot,true);
     var movie=LiveFilm.read(bytes);
     var ai=AlbumVideo.read(movie);
     if(ai==null||!ai.rife()||!AlbumMotion.read(bytes).span().rife())throw new AssertionError("RIFE not saved");
     if(AlbumVideo.matches(ai,edit.span(),63))throw new AssertionError("cache reused");
     var reopened=new AlbumPhoto.Crop(new AlbumPhoto(0,bytes));
     if(!Arrays.equals(reopened.forSlot(slot,true),bytes))throw new AssertionError("RIFE reopen");
     var disabled=reopened.animated(edit).forSlot(slot,true);
     if(AlbumVideo.read(LiveFilm.read(disabled)).rife())throw new AssertionError("RIFE not disabled");
     System.out.println("RIFE on, reopen and disable OK");
    }
   }
   long start=System.nanoTime();
   byte[] result=crop.forSlot(slot,true);
   var film=LiveFilm.read(result);
   var clip=AlbumVideo.read(film);
   if(clip==null||result.length>4194304||!AlbumMotion.read(result).span().equals(edit.span()))throw new AssertionError("missing clip "+test[2]);
   byte[] bad=result.clone();
   java.nio.ByteBuffer.wrap(bad).putInt(film.start()-18,Integer.MAX_VALUE);
   if(AlbumVideo.read(LiveFilm.read(bad))!=null)throw new AssertionError("invalid payload");
   System.out.println(clip+" bytes="+result.length+" ms="+(System.nanoTime()-start)/1000000);
   int seen=0,unique=0;int hash=0;
   try(var player=new AlbumVideo.Player(film,clip)){
    while(seen<clip.frames()&&!player.failed&&System.nanoTime()-start<30_000_000_000L){
     var fr=player.poll(seen);
     if(fr==null){Thread.sleep(2);continue;}
     int next=Arrays.hashCode(fr.pixels());
     if(hash!=next)unique++;
     hash=next;player.release(fr);seen++;
    }
    System.out.println("decoded="+seen+" distinct="+unique+" failed="+player.failed);
    if(seen!=clip.frames()||player.failed||clip.rife())throw new AssertionError("frame count");
   }
   var reopen=new AlbumPhoto.Crop(new AlbumPhoto(0,result));
   if(!Arrays.equals(reopen.forSlot(slot,true),result))throw new AssertionError("reopen");
  }
 }
}
