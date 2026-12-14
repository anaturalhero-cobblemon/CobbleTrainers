package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.Locale;

/** Team changes remain visible here until the admin explicitly saves the draft. */
public final class TrainerTeamOverviewScreen extends Screen {
    private static final int W=480,H=350;
    private final TrainerAdminScreen parent;
    private final String id;
    private String json, hash, pendingJson="";
    private JsonObject draft;
    private int selected=0;
    private float scale,offX,offY;
    private boolean saving=false, confirmBack=false;
    private String status="";

    public TrainerTeamOverviewScreen(TrainerAdminScreen parent,String id,String json,String hash){
        super(Text.literal("Trainer's Pokémon"));
        this.parent=parent;this.id=id;this.json=json;this.hash=hash;
        this.draft=JsonParser.parseString(json).getAsJsonObject().deepCopy();
    }
    void acceptSaved(String newJson,String newHash){
        this.json=newJson;this.hash=newHash;
        this.draft=JsonParser.parseString(newJson).getAsJsonObject().deepCopy();
        this.status="Saved.";
        selected=Math.min(selected,Math.max(0,team().size()-1));
    }
    void onSaveResult(boolean success,String newHash,String message){
        saving=false;
        if(success){
            hash=newHash;
            json=pendingJson;
            status="Team saved. "+message;
        } else status="Save failed: "+message;
    }
    private JsonArray team(){return draft.getAsJsonArray("team");}
    private boolean dirty(){return !draft.toString().equals(json);}
    private void scale(){
        scale=Math.max(.1f,Math.min(.96f,Math.min((width-24f)/W,(height-24f)/H)));
        offX=(width-W*scale)/2;offY=(height-H*scale)/2;
    }
    private static String value(JsonObject j,String key,String fallback){
        try{return j.has(key)?j.get(key).getAsString():fallback;}catch(Exception e){return fallback;}
    }
    private String species(JsonObject j){
        String raw=value(j,"species","Unknown");
        if(raw.contains(":"))raw=raw.substring(raw.indexOf(':')+1);
        return raw.isEmpty()?"Unknown":raw.substring(0,1).toUpperCase(Locale.ROOT)+raw.substring(1).replace('_',' ');
    }
    private void openSelected(){
        if(client!=null&&!saving&&team().size()>0)
            client.setScreen(new TrainerEditorScreen(parent,"pokemon",id,draft.toString(),hash,selected,this));
    }
    private void add(){
        if(team().size()>=6||saving)return;
        JsonObject mon=new JsonObject();
        mon.addProperty("species","cobblemon:pikachu");
        mon.addProperty("level",5);
        team().add(mon); selected=team().size()-1;
        status="Pokémon added to draft. Open Details, then Save.";
    }
    private void removeAt(int index){
        if(team().size()<=1||saving||index<0||index>=team().size())return;
        String name=species(team().get(index).getAsJsonObject());
        team().remove(index);
        selected=Math.min(selected,team().size()-1);
        status="Removed "+name+" from team draft. Click SAVE TEAM to commit.";
    }
    private void saveTeam(){
        if(saving||!dirty()){
            if(!dirty())status="No unsaved team changes.";
            return;
        }
        pendingJson=draft.toString();
        if(pendingJson.length()>24000){status="Trainer JSON exceeds editor packet limit.";return;}
        if(!ClientPlayNetworking.canSend(TrainerScreenNetworking.EditorSave.ID)){
            status="Server does not support trainer editing.";return;
        }
        saving=true;status="Saving team...";
        ClientPlayNetworking.send(new TrainerScreenNetworking.EditorSave(id,pendingJson,hash));
    }
    private void back(){
        if(saving)return;
        if(dirty()&&!confirmBack){confirmBack=true;status="Unsaved team changes. Click BACK again to discard.";return;}
        if(client!=null)client.setScreen(parent);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        scale();double x=(mx-offX)/scale,y=(my-offY)/scale;
        c.getMatrices().push();c.getMatrices().translate(offX,offY,0);c.getMatrices().scale(scale,scale,1);
        TrainerUiStyle.panel(c,0,0,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(4,4,W-4,36,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"TRAINER'S POKEMON: "+id,16,16,0xffffffff);
        TrainerUiStyle.button(c,textRenderer,"ESC",439,9,33,20,TrainerUiStyle.GOLD,true,x,y);
        TrainerUiStyle.text(c,textRenderer,"FIXED TEAM ("+team().size()+" / 6)",17,52,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.panel(c,12,67,456,208,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
        for(int i=0;i<team().size()&&i<6;i++){
            int px=20+(i%3)*150,py=76+(i/3)*91;
            JsonObject mon=team().get(i).getAsJsonObject();
            TrainerUiStyle.panel(c,px,py,139,81,i==selected?TrainerUiStyle.DARK_LEAF:0xffaeb9aa,
                0xffe7efe0,i==selected?TrainerUiStyle.GOLD:0xfff4f0df);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,species(mon),98),px+7,py+9,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,"Lv. "+value(mon,"level","1"),px+7,py+25,TrainerUiStyle.DARK_LEAF);
            // Red card-level delete button; never call Add or open Details on this hit box.
            TrainerUiStyle.button(c,textRenderer,"X",px+114,py+6,18,18,0xffe8877c,team().size()>1&&!saving,x,y);
            TrainerUiStyle.button(c,textRenderer,"POKEMON DETAILS",px+7,py+49,125,22,TrainerUiStyle.BLUE,!saving,x,y);
        }
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,status,440),17,286,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.button(c,textRenderer,"BACK",17,315,135,24,TrainerUiStyle.GOLD,!saving,x,y);
        TrainerUiStyle.button(c,textRenderer,"+ ADD POKEMON",160,315,148,24,TrainerUiStyle.LIGHT_LEAF,team().size()<6&&!saving,x,y);
        TrainerUiStyle.button(c,textRenderer,"SAVE TEAM",316,315,147,24,TrainerUiStyle.BLUE,dirty()&&!saving,x,y);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return super.mouseClicked(mx,my,button);
        scale();double x=(mx-offX)/scale,y=(my-offY)/scale;
        if(TrainerUiStyle.hovered(x,y,439,9,33,20)||TrainerUiStyle.hovered(x,y,17,315,135,24)){back();return true;}
        if(TrainerUiStyle.hovered(x,y,160,315,148,24)){add();return true;}
        if(TrainerUiStyle.hovered(x,y,316,315,147,24)){saveTeam();return true;}
        for(int i=0;i<team().size()&&i<6;i++){
            int px=20+(i%3)*150,py=76+(i/3)*91;
            if(TrainerUiStyle.hovered(x,y,px+114,py+6,18,18)){
                removeAt(i);return true;
            }
            if(TrainerUiStyle.hovered(x,y,px,py,139,81)){
                selected=i;confirmBack=false;
                if(TrainerUiStyle.hovered(x,y,px+7,py+49,125,22))openSelected();
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void close(){back();}
    @Override public boolean shouldPause(){return false;}
}
