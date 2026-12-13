package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;

/** LeafGreen trainer + fixed-team editor. Keeps unknown TBCS JSON fields intact. */
public final class TrainerEditorScreen extends Screen {
    private static final int W=480,H=402;
    private final TrainerAdminScreen parent;
    private Screen returnScreen;
    private final String id,hash,mode;
    private final JsonObject draft;
    private final List<Entry> entries=new ArrayList<>();
    private int tab, pokemonIndex=0;
    private float scale,offX,offY;
    private String error="";
    private record Entry(String key, TextFieldWidget widget) { }

    TrainerEditorScreen(TrainerAdminScreen parent,String mode,String id,String json,String hash) {
        super(Text.literal("CobbleTrainers Editor"));
        this.parent=parent;this.mode=mode;this.id=id;this.hash=hash;
        this.draft=JsonParser.parseString(json).getAsJsonObject().deepCopy();
        this.tab="pokemon".equals(mode)?2:0;
        this.returnScreen=parent;
    }
    TrainerEditorScreen(TrainerAdminScreen parent,String mode,String id,String json,String hash,int index,Screen back){
        this(parent,mode,id,json,hash);
        this.pokemonIndex=Math.max(0,Math.min(team().size()-1,index));
        this.returnScreen=back;
    }
    private void rescale(){
        scale=Math.max(.1f,Math.min(.96f,Math.min((width-20f)/W,(height-20f)/H)));
        offX=(width-W*scale)/2;offY=(height-H*scale)/2;
    }
    private JsonObject ai(){
        if(!draft.has("ai")||!draft.get("ai").isJsonObject())draft.add("ai",new JsonObject());
        return draft.getAsJsonObject("ai");
    }
    private JsonObject aiData(){
        JsonObject ai=ai();if(!ai.has("data")||!ai.get("data").isJsonObject())ai.add("data",new JsonObject());
        return ai.getAsJsonObject("data");
    }
    private JsonArray team(){
        if(!draft.has("team")||!draft.get("team").isJsonArray())draft.add("team",new JsonArray());
        return draft.getAsJsonArray("team");
    }
    private JsonObject mon(){return team().get(pokemonIndex).getAsJsonObject();}
    private JsonObject stats(String kind){
        JsonObject m=mon();if(!m.has(kind)||!m.get(kind).isJsonObject())m.add(kind,new JsonObject());
        return m.getAsJsonObject(kind);
    }
    private static String str(JsonObject j,String key){
        try {return j.has(key)&&j.get(key).isJsonPrimitive()?j.get(key).getAsString():"";}
        catch(Exception ignored){return "";}
    }
    private static String joined(JsonObject j,String key){
        if(!j.has(key)||!j.get(key).isJsonArray())return "";
        List<String> values=new ArrayList<>();
        for(JsonElement v:j.getAsJsonArray(key))if(v.isJsonPrimitive())values.add(v.getAsString());
        return String.join(", ",values);
    }
    private static void optional(JsonObject j,String key,String value){
        if(value.isBlank())j.remove(key);else j.addProperty(key,value.trim());
    }
    private void field(String key,String value,int col,int row){
        int x=18+col*227,y=93+row*39;
        int fw=212;
        if(tab==1 && col==0)fw=165;
        if(tab==2 && (key.equals("Nature") || key.equals("Gender") || key.equals("Held item")))fw=162;
        TextFieldWidget f=new TextFieldWidget(textRenderer,x,y+13,fw,19,Text.literal(key));
        f.setMaxLength(220);f.setText(value==null?"":value);
        addDrawableChild(f);entries.add(new Entry(key,f));
    }
    @Override protected void init(){
        entries.clear();rescale();
        if(tab==0){
            field("Trainer name",str(draft,"name"),0,0);
            field("Battle format",str(draft,"battleFormat"),1,0);
            field("AI type",str(ai(),"type"),0,1);
            field("AI maxSelectMargin",str(aiData(),"maxSelectMargin"),1,1);
            field("AI moveBias",str(aiData(),"moveBias"),0,2);
            field("AI statMoveBias",str(aiData(),"statMoveBias"),1,2);
            field("AI switchBias",str(aiData(),"switchBias"),0,3);
            field("AI itemBias",str(aiData(),"itemBias"),1,3);
        }else if(tab==1){
            JsonArray bag=draft.has("bag")&&draft.get("bag").isJsonArray()?draft.getAsJsonArray("bag"):new JsonArray();
            for(int i=0;i<5;i++){
                JsonObject e=i<bag.size()&&bag.get(i).isJsonObject()?bag.get(i).getAsJsonObject():new JsonObject();
                field("Item "+(i+1),str(e,"item"),0,i);
                field("Quantity "+(i+1),str(e,"quantity"),1,i);
            }
        }else if(tab==2){
            JsonObject m=mon();
            field("Species",str(m,"species"),0,0);
            field("Level",str(m,"level"),1,0);
            field("Nature",str(m,"nature"),0,1);
            field("Ability",str(m,"ability"),1,1);
            field("Held item",str(m,"heldItem"),0,2);
            field("Gender",str(m,"gender"),1,2);
            field("Aspects (comma-separated)",joined(m,"aspects"),0,3);
            field("Moves (comma-separated, max 4)",joined(m,"moveset"),1,3);
            field("Nickname",str(m,"nickname"),0,4);
            field("Shiny (true / false)",str(m,"shiny"),1,4);
        }else{
            String[] keys={"hp","atk","def","spa","spd","spe"};
            for(int i=0;i<6;i++){
                field("IV "+keys[i],str(stats("ivs"),keys[i]),0,i);
                field("EV "+keys[i],str(stats("evs"),keys[i]),1,i);
            }
        }
        if(!entries.isEmpty())setInitialFocus(entries.get(0).widget());
    }
    private String value(String key){
        for(Entry e:entries)if(e.key().equals(key))return e.widget().getText().trim();
        return "";
    }
    private int bounded(String key,int lo,int hi,boolean allowBlank){
        String v=value(key);
        if(allowBlank&&v.isBlank())return -1;
        try{int n=Integer.parseInt(v);if(n>=lo&&n<=hi)return n;}catch(Exception ignored){}
        throw new IllegalArgumentException(key+" must be "+lo+"-"+hi);
    }
    private void capture(){
        if(tab==0){
            if(value("Trainer name").isBlank())throw new IllegalArgumentException("Trainer name is required");
            draft.addProperty("name",value("Trainer name"));
            optional(draft,"battleFormat",value("Battle format"));
            optional(ai(),"type",value("AI type"));
            for(String[] field:new String[][]{{"AI maxSelectMargin","maxSelectMargin"},
                {"AI moveBias","moveBias"},{"AI statMoveBias","statMoveBias"},
                {"AI switchBias","switchBias"},{"AI itemBias","itemBias"}}){
                String input=value(field[0]);
                if(input.isBlank()){aiData().remove(field[1]);continue;}
                double n=Double.parseDouble(input);
                if(!Double.isFinite(n)||n<0||n>1)
                    throw new IllegalArgumentException(field[0]+" must be 0-1");
                aiData().addProperty(field[1],n);
            }
        }else if(tab==1){
            JsonArray old=draft.has("bag")&&draft.get("bag").isJsonArray()?draft.getAsJsonArray("bag"):new JsonArray();
            JsonArray newBag=new JsonArray();
            for(int i=0;i<5;i++){
                String item=value("Item "+(i+1));
                if(item.isBlank())continue;
                int qty=bounded("Quantity "+(i+1),1,64,false);
                JsonObject entry=i<old.size()&&old.get(i).isJsonObject()?old.get(i).getAsJsonObject().deepCopy():new JsonObject();
                entry.addProperty("item",item);entry.addProperty("quantity",qty);newBag.add(entry);
            }
            for(int i=5;i<old.size();i++)newBag.add(old.get(i).deepCopy());
            if(newBag.size()==0)draft.remove("bag");else draft.add("bag",newBag);
        }else if(tab==2){
            JsonObject m=mon();
            if(value("Species").isBlank())throw new IllegalArgumentException("Species is required");
            m.addProperty("species",value("Species"));
            m.addProperty("level",bounded("Level",1,100,false));
            optional(m,"nature",value("Nature"));optional(m,"ability",value("Ability"));
            optional(m,"heldItem",value("Held item"));optional(m,"gender",value("Gender").toUpperCase(java.util.Locale.ROOT));
            optional(m,"nickname",value("Nickname"));
            String shiny=value("Shiny (true / false)");
            if(shiny.isBlank())m.remove("shiny");
            else if(shiny.equalsIgnoreCase("true")||shiny.equalsIgnoreCase("false"))
                m.addProperty("shiny",Boolean.parseBoolean(shiny));
            else throw new IllegalArgumentException("Shiny must be true or false");
            for(String key:new String[]{"aspects","moveset"}){
                String source=value(key.equals("aspects")?"Aspects (comma-separated)":"Moves (comma-separated, max 4)");
                JsonArray a=new JsonArray();
                for(String piece:source.split(","))if(!piece.trim().isEmpty())a.add(piece.trim());
                if(key.equals("moveset")&&a.size()>4)throw new IllegalArgumentException("Maximum four moves");
                if(a.size()==0)m.remove(key);else m.add(key,a);
            }
        }else{
            String[] keys={"hp","atk","def","spa","spd","spe"};
            int total=0;
            for(String key:keys){
                int iv=bounded("IV "+key,0,31,true),ev=bounded("EV "+key,0,252,true);
                if(iv<0)stats("ivs").remove(key);else stats("ivs").addProperty(key,iv);
                if(ev<0)stats("evs").remove(key);else {stats("evs").addProperty(key,ev);total+=ev;}
            }
            if(total>508)throw new IllegalArgumentException("EV total cannot exceed 508");
        }
    }
    private void openSpeciesSelector(){
        try {
            capture();
            if(client!=null)client.setScreen(new TrainerSpeciesSelector(this,str(mon(),"species"),chosen -> {
                mon().addProperty("species",chosen);
                error="";
                clearChildren();
                init();
            }));
        }catch(Exception ex){error=ex.getMessage();}
    }
    private void changeTab(int next){
        try{capture();tab=next;error="";clearChildren();init();}
        catch(Exception ex){error=ex.getMessage();}
    }
    private void changePokemon(int diff){
        try{capture();pokemonIndex=Math.max(0,Math.min(team().size()-1,pokemonIndex+diff));error="";clearChildren();init();}
        catch(Exception ex){error=ex.getMessage();}
    }
    private void addPokemon(){
        try{capture();if(team().size()>=6){error="Maximum six fixed-team Pokemon";return;}
            JsonObject m=new JsonObject();m.addProperty("species","cobblemon:pikachu");m.addProperty("level",5);
            team().add(m);pokemonIndex=team().size()-1;error="";clearChildren();init();
        }catch(Exception ex){error=ex.getMessage();}
    }
    private void removePokemon(){
        try{capture();if(team().size()<=1){error="A trainer needs at least one Pokemon";return;}
            team().remove(pokemonIndex);pokemonIndex=Math.min(pokemonIndex,team().size()-1);
            error="";clearChildren();init();
        }catch(Exception ex){error=ex.getMessage();}
    }
    private void save(){
        try{
            capture();
            String json=draft.toString();
            if(json.length()>24000){error="Trainer JSON is too large for editor";return;}
            if(!ClientPlayNetworking.canSend(TrainerScreenNetworking.EditorSave.ID)){error="Server does not support editor saves";return;}
            ClientPlayNetworking.send(new TrainerScreenNetworking.EditorSave(id,json,hash));
            if(client!=null)client.setScreen(parent);
        }catch(Exception ex){error=ex.getMessage();}
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void close(){if(client!=null)client.setScreen(returnScreen);}
    @Override public void resize(MinecraftClient client,int w,int h){
        try{capture();}catch(Exception ignored){}
        super.resize(client,w,h);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        rescale();double x=(mx-offX)/scale,y=(my-offY)/scale;
        c.getMatrices().push();c.getMatrices().translate(offX,offY,0);c.getMatrices().scale(scale,scale,1);
        TrainerUiStyle.panel(c,0,0,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(4,4,W-4,36,TrainerUiStyle.LEAF);
        c.drawText(textRenderer,Text.literal("TRAINER EDITOR: "+id).formatted(Formatting.BOLD),16,15,0xffffffff,false);
        TrainerUiStyle.button(c,textRenderer,"ESC",440,8,32,21,TrainerUiStyle.GOLD,true,x,y);
        String[] labels="pokemon".equals(mode)?new String[]{"POKEMON DETAILS","IVs / EVs"}:new String[]{"TRAINER DETAIL","BATTLE BAG"};
        int base="pokemon".equals(mode)?2:0;
        for(int i=0;i<2;i++)TrainerUiStyle.button(c,textRenderer,labels[i],12+i*230,46,224,24,
            base+i==tab?TrainerUiStyle.LIGHT_LEAF:TrainerUiStyle.BLUE,true,x,y);
        for(Entry entry:entries){
            TextFieldWidget f=entry.widget();
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,entry.key(),214),f.getX(),f.getY()-11,TrainerUiStyle.INK);
        }
        if(tab==2||tab==3){
            TrainerUiStyle.button(c,textRenderer,"<",15,330,26,20,TrainerUiStyle.BLUE,pokemonIndex>0,x,y);
            TrainerUiStyle.text(c,textRenderer,"Pokemon "+(pokemonIndex+1)+" / "+team().size(),52,336,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,">",143,330,26,20,TrainerUiStyle.BLUE,pokemonIndex<team().size()-1,x,y);
            TrainerUiStyle.button(c,textRenderer,"+ ADD",180,330,86,20,TrainerUiStyle.LIGHT_LEAF,team().size()<6,x,y);
            TrainerUiStyle.button(c,textRenderer,"REMOVE",273,330,86,20,TrainerUiStyle.GOLD,team().size()>1,x,y);
        }
        if(tab==2)TrainerUiStyle.button(c,textRenderer,"SELECT POKEMON",365,330,99,20,
            TrainerUiStyle.BLUE,true,x,y);
        if(tab==2){
            TrainerUiStyle.button(c,textRenderer,"CHOOSE",185,145,45,19,TrainerUiStyle.BLUE,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"CHOOSE",410,184,45,19,TrainerUiStyle.BLUE,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"SEARCH",185,184,45,19,TrainerUiStyle.BLUE,true,x,y);
        }
        if(tab==1){
            TrainerUiStyle.text(c,textRenderer,"Use SEARCH to browse items; not every item is battle-usable.",16,330,TrainerUiStyle.DARK_LEAF);
            for(int i=0;i<5;i++)TrainerUiStyle.button(c,textRenderer,"SEARCH",185,106+i*39,45,19,
                TrainerUiStyle.BLUE,true,x,y);
        }
        if(tab==0)TrainerUiStyle.text(c,textRenderer,"Existing AI settings not shown here are preserved.",16,330,TrainerUiStyle.DARK_LEAF);
        if(!error.isBlank())TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,error,448),16,357,0xffaf3434);
        TrainerUiStyle.button(c,textRenderer,"SAVE",16,374,214,21,TrainerUiStyle.LIGHT_LEAF,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",250,374,214,21,TrainerUiStyle.GOLD,true,x,y);
        // Render controls manually, avoiding Minecraft's default blur background.
        for(Entry entry:entries)entry.widget().render(c,(int)x,(int)y,delta);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0){
            rescale();double x=(mx-offX)/scale,y=(my-offY)/scale;
            if(TrainerUiStyle.hovered(x,y,440,8,32,21)){close();return true;}
            for(int i=0;i<2;i++)if(TrainerUiStyle.hovered(x,y,12+i*230,46,224,24)){
                changeTab(("pokemon".equals(mode)?2:0)+i);return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,185,145,45,19)){
                if(client!=null)client.setScreen(new TrainerChoiceSelector(this,"Nature",TrainerChoiceSelector.NATURES,
                    chosen->{for(Entry entry:entries)if(entry.key().equals("Nature"))entry.widget().setText(chosen);}));
                return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,185,184,45,19)){
                if(client!=null)client.setScreen(new TrainerItemSelector(this,
                    chosen->{for(Entry entry:entries)if(entry.key().equals("Held item"))entry.widget().setText(chosen);}));
                return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,410,184,45,19)){
                if(client!=null)client.setScreen(new TrainerChoiceSelector(this,"Gender",java.util.List.of("MALE","FEMALE","GENDERLESS"),
                    chosen->{for(Entry entry:entries)if(entry.key().equals("Gender"))entry.widget().setText(chosen);}));
                return true;
            }
            if(tab==1)for(int i=0;i<5;i++)if(TrainerUiStyle.hovered(x,y,185,106+i*39,45,19)){
                final int slot=i;
                if(client!=null)client.setScreen(new TrainerItemSelector(this,chosen->{
                    for(Entry entry:entries)if(entry.key().equals("Item "+(slot+1)))entry.widget().setText(chosen);
                }));
                return true;
            }
            if(tab>=2 && TrainerUiStyle.hovered(x,y,15,330,26,20)){changePokemon(-1);return true;}
            if(tab>=2 && TrainerUiStyle.hovered(x,y,143,330,26,20)){changePokemon(1);return true;}
            if(tab>=2 && TrainerUiStyle.hovered(x,y,180,330,86,20)){addPokemon();return true;}
            if(tab>=2 && TrainerUiStyle.hovered(x,y,273,330,86,20)){removePokemon();return true;}
            if(tab==2 && TrainerUiStyle.hovered(x,y,365,330,99,20)){openSpeciesSelector();return true;}
            if(TrainerUiStyle.hovered(x,y,16,374,214,21)){save();return true;}
            if(TrainerUiStyle.hovered(x,y,250,374,214,21)){close();return true;}
        }
        rescale();double x=(mx-offX)/scale,y=(my-offY)/scale;
        // Widgets use local editor coordinates because rendering is matrix-scaled.
        for(Entry entry:entries)if(entry.widget().mouseClicked(x,y,button)){setFocused(entry.widget());return true;}
        return false;
    }
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){
        if(keyCode==GLFW.GLFW_KEY_ESCAPE){close();return true;}
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
    @Override public boolean charTyped(char chr,int modifiers){return super.charTyped(chr,modifiers);}
}
