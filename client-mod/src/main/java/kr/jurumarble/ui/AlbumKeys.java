package kr.jurumarble.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Keep proposed bindings separate from the live controls until the user clicks Save. */
final class AlbumKeys {
    private final KeyMapping[] bindings={Album.shutter,Album.manage};
    private final Key[] proposal={current(Album.shutter),current(Album.manage)};
    int listening=-1;
    private static Key current(KeyMapping binding){return InputConstants.getKey(binding.saveString());}
    String name(int i){return proposal[i].equals(InputConstants.UNKNOWN)?"미지정":proposal[i].getDisplayName().getString();}
    String issue(){
        if(!proposal[0].equals(InputConstants.UNKNOWN)&&proposal[0].equals(proposal[1]))return "촬영과 사진첩에 서로 다른 키를 지정하세요";
        for(var key:proposal){
            if(key.equals(InputConstants.UNKNOWN))continue;
            for(var other:Minecraft.getInstance().options.keyMappings){
                if(other!=bindings[0]&&other!=bindings[1]&&other.matches(key))
                    return key.getDisplayName().getString()+" 키 사용 중 · "+Component.translatable(other.getName()).getString();
            }
        }
        return "";
    }
    void preset(int n){
        listening=-1;
        if(n==0){
            Key swap=proposal[0];proposal[0]=proposal[1];proposal[1]=swap;
        }else if(n==1){
            proposal[0]=InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_4);
            proposal[1]=InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_5);
        }else{
            for(int i=0;i<2;i++)proposal[i]=bindings[i].getDefaultKey();
        }
    }
    void input(KeyEvent e){
        if(listening<0)return;
        if(e.key()==InputConstants.KEY_DELETE){proposal[listening]=InputConstants.UNKNOWN;listening=-1;return;}
        Key k=InputConstants.getKey(e);
        if(!k.equals(InputConstants.UNKNOWN)){proposal[listening]=k;listening=-1;}
    }
    void mouse(int button){
        if(listening>=0&&button>=InputConstants.MOUSE_BUTTON_MIDDLE){
            proposal[listening]=InputConstants.Type.MOUSE.getOrCreate(button);
            listening=-1;
        }
    }
    boolean canSave(){
        return listening<0&&issue().isEmpty()&&
            (!bindings[0].matches(proposal[0])||!bindings[1].matches(proposal[1]));
    }
    void save(){
        if(!canSave())return;
        for(int i=0;i<2;i++){
            bindings[i].setDown(false);
            bindings[i].setKey(proposal[i]);
        }
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }
}
