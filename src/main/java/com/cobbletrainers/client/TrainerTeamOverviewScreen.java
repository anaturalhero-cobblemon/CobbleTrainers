package com.cobbletrainers.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.Locale;

/** The Edit Pokémon entry point: choose a team member before editing details. */
public final class TrainerTeamOverviewScreen extends Screen {
    private static final int W=480,H=350;
    private final TrainerAdminScreen parent;
    private final String id;
    private String json,hash;
    private JsonObject draft;
    private int selected=0;
    private float scale,offX,offY;
    public TrainerTeamOverviewScreen(TrainerAdminScreen parent,String id,String json,String hash){
        super(Text.literal("Trainer's Pokémon"));
        this.parent=parent;this.id=id;this.json=json;this.hash=hash;
        this.draft=JsonParser.parseString(json).getAsJsonObject();
    }
    void acceptSaved(String newJson,String newHash){
        this.json=newJson;this.hash=newHash;this.draft=JsonParser.parseString(newJson).getAsJsonObject();
        selected=Math.min(selected,Math.max(0,team().size()-1));
    }
    private JsonArray team(){return draft.getAsJsonArray("team");}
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
        if(client!=null&&team().size()>0)
            client.setScreen(new TrainerEditorScreen(parent,"pokemon",id,json,hash,selected,this));
    }
    private void add(){
        if(team().size()>=6||client==null)return;
        JsonObject next=draft.deepCopy();
        JsonObject mon=new JsonObject();
        mon.addProperty("species","cobblemon:pikachu");
        mon.addProperty("level",5);
        next.getAsJsonArray("team").add(mon);
        client.setScreen(new TrainerEditorScreen(parent,"pokemon",id,next.toString(),hash,
            next.getAsJsonArray("team").size()-1,this));
    }
    private void removeAt(int index){
        if(team().size()<=1||client==null)return;
        JsonObject next=draft.deepCopy();
        next.getAsJsonArray("team").remove(index);
        int nextIndex=Math.min(index,next.getAsJsonArray("team").size()-1);
        // Deletion remains a draft until the admin explicitly saves it in Details.
        client.setScreen(new TrainerEditorScreen(parent,"pokemon",id,next.toString(),hash,nextIndex,this));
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
            TrainerUiStyle.button(c,textRenderer,"X",px+114,py+6,18,18,TrainerUiStyle.GOLD,team().size()>1,x,y);
            TrainerUiStyle.button(c,textRenderer,"POKEMON DETAILS",px+7,py+49,125,22,TrainerUiStyle.BLUE,true,x,y);
        }
        
        TrainerUiStyle.button(c,textRenderer,"BACK",17,315,214,24,TrainerUiStyle.GOLD,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"+ ADD POKEMON",250,315,213,24,TrainerUiStyle.LIGHT_LEAF,team().size()<6,x,y);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return super.mouseClicked(mx,my,button);
        scale();double x=(mx-offX)/scale,y=(my-offY)/scale;
        if(TrainerUiStyle.hovered(x,y,439,9,33,20)||TrainerUiStyle.hovered(x,y,17,315,214,24)){close();return true;}
        if(TrainerUiStyle.hovered(x,y,250,315,213,24)&&team().size()<6){add();return true;}
        for(int i=0;i<team().size()&&i<6;i++){
            int px=20+(i%3)*150,py=76+(i/3)*91;
            if(TrainerUiStyle.hovered(x,y,px,py,139,81)){
                if(TrainerUiStyle.hovered(x,y,px+114,py+6,18,18)){
                    if(team().size()>1)removeAt(i);
                    return true;
                }
                selected=i;
                if(TrainerUiStyle.hovered(x,y,px+7,py+49,125,22))openSelected();
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
