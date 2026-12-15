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
    private final String id,mode;
    private String hash, lastSavedJson, pendingJson="";
    private boolean saving=false, confirmBack=false;
    private String saveMessage="";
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
        this.lastSavedJson=this.draft.toString();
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
        int x=18+col*227;
        int y=tab==3 ? 111+row*39 : tab==4 ? 104+row*35 : 93+row*39;
        int fw=212;
        
        if(tab==2 && (key.equals("Nature") || key.equals("Gender") || key.equals("Held item") || key.equals("Ability")))fw=162;
        if(tab==3)fw=162;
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
            field("Requires victory of (trainer ID)",str(draft,"requiresVictoryOf"),0,4);
        }else if(tab==1){
            // The Bag tab opens a dedicated CobbleQuest-style search and inventory editor.
            // Existing bag data remains in the shared JSON draft.
        }else if(tab==2){
            JsonObject m=mon();
            field("Species",str(m,"species"),0,0);
            field("Level",str(m,"level"),1,0);
            field("Nature",str(m,"nature"),0,1);
            field("Ability",str(m,"ability"),1,1);
            field("Held item",str(m,"heldItem"),0,2);
            field("Gender",str(m,"gender"),1,2);
            field("Aspects (comma-separated)",joined(m,"aspects"),0,3);

            field("Nickname",str(m,"nickname"),0,4);
            field("Shiny (true / false)",str(m,"shiny"),0,5);
        }else if(tab==3){
            JsonArray moves=mon().has("moveset")&&mon().get("moveset").isJsonArray()
                ?mon().getAsJsonArray("moveset"):new JsonArray();
            for(int i=0;i<4;i++){
                String move=i<moves.size()&&moves.get(i).isJsonPrimitive()?moves.get(i).getAsString():"";
                field("Move "+(i+1),move,i%2,i/2);
            }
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
            String prerequisite=value("Requires victory of (trainer ID)");
            if(!prerequisite.isBlank()&&!prerequisite.matches("[a-z0-9_-]{1,64}"))
                throw new IllegalArgumentException("Prerequisite must be a trainer ID (a-z, 0-9, _ or -)");
            if(prerequisite.equals(id))throw new IllegalArgumentException("Trainer cannot require itself");
            optional(draft,"requiresVictoryOf",prerequisite);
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
            // Battle Bag is edited in the dedicated picker. No widgets to capture here.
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
            for(String key:new String[]{"aspects"}){
                String source=value("Aspects (comma-separated)");
                JsonArray a=new JsonArray();
                for(String piece:source.split(","))if(!piece.trim().isEmpty())a.add(piece.trim());

                if(a.size()==0)m.remove(key);else m.add(key,a);
            }
        }else if(tab==3){
            JsonArray moves=new JsonArray();
            for(int i=0;i<4;i++){
                String move=value("Move "+(i+1));
                if(!move.isBlank())moves.add(move.trim().toLowerCase(java.util.Locale.ROOT).replace(' ','-'));
            }
            if(moves.size()==0)mon().remove("moveset"); else mon().add("moveset",moves);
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
    private void chooseOption(String key,String kind){
        try {
            capture();
            java.util.List<String> values=TrainerOptionCatalog.options(kind);
            String initial=kind.equals("ability")?str(mon(),"ability"):value(key);
            if(!initial.isBlank()&&!values.contains(initial)){
                values=new java.util.ArrayList<>(values); values.add(initial);
            }
            if(client!=null)client.setScreen(new TrainerTextSelector(this,kind,values,chosen->{
                if(kind.equals("ability"))mon().addProperty("ability",chosen);
                else if(kind.equals("move")){
                    // Find the targeted slot by key, not the active tab after reopening.
                    int slot=Integer.parseInt(key.substring(5))-1;
                    JsonArray old=mon().has("moveset")&&mon().get("moveset").isJsonArray()?mon().getAsJsonArray("moveset"):new JsonArray();
                    java.util.List<String> entries=new java.util.ArrayList<>();
                    for(int i=0;i<4;i++)entries.add(i<old.size()&&old.get(i).isJsonPrimitive()?old.get(i).getAsString():"");
                    entries.set(slot,chosen);
                    JsonArray next=new JsonArray();for(String v:entries)if(!v.isBlank())next.add(v);
                    mon().add("moveset",next);
                }
                clearChildren();init();error="";
            }));
        }catch(Exception ex){error=ex.getMessage();}
    }
    private void openBag(){
        try { capture();
            if(client!=null)client.setScreen(new TrainerBagScreen(this,draft));
        }catch(Exception ex){error=ex.getMessage();}
    }
    void refreshDraftControls(){clearChildren();init();}
    void onSaveResult(boolean success,String newHash,String message){
        saving=false;
        if(success){
            hash=newHash;
            lastSavedJson=pendingJson;
            saveMessage=draft.toString().equals(lastSavedJson)?"Saved successfully. "+message:
                "Saved prior changes. Newer edits still need saving.";
            error="";
            if(returnScreen instanceof TrainerTeamOverviewScreen overview)
                overview.acceptSaved(draft.toString(),newHash);
        }else { error=message;saveMessage=""; }
    }
    private boolean hasUnsaved(){
        try {capture();}catch(Exception ignored){return true;}
        return !draft.toString().equals(lastSavedJson);
    }
    private void leave(){if(client!=null)client.setScreen(returnScreen);}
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
    /** Navigation header uses the draft values after capturing the current inputs. */
    private String currentPokemonLabel(){
        String species=str(mon(),"species");
        if(species.contains(":"))species=species.substring(species.indexOf(':')+1);
        species=species.replace('_',' ');
        if(!species.isBlank())species=Character.toUpperCase(species.charAt(0))+species.substring(1);
        return species+"  Lv. "+str(mon(),"level")+"   |   Pokemon "+(pokemonIndex+1)+" / "+team().size();
    }
    private void save(){
        try{
            capture();
            String json=draft.toString();
            if(json.length()>24000){error="Trainer JSON is too large for editor";return;}
            if(!ClientPlayNetworking.canSend(TrainerScreenNetworking.EditorSave.ID)){error="Server does not support editor saves";return;}
            if(saving)return;
            saving=true;pendingJson=json;saveMessage="Saving...";error="";
            ClientPlayNetworking.send(new TrainerScreenNetworking.EditorSave(id,json,hash));
        }catch(Exception ex){error=ex.getMessage();}
    }
    @Override public boolean shouldPause(){return false;}
    @Override public void close(){if(saving)return; if(hasUnsaved()){confirmBack=true;return;}leave();}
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
        String[] labels="pokemon".equals(mode)?new String[]{"POKEMON DETAILS","MOVESET","IVs / EVs"}:new String[]{"TRAINER DETAIL","BATTLE BAG"};
        int base="pokemon".equals(mode)?2:0;
        for(int i=0;i<labels.length;i++){
            int bx="pokemon".equals(mode)?12+i*154:12+i*230;
            int bw="pokemon".equals(mode)?148:224;
            TrainerUiStyle.button(c,textRenderer,labels[i],bx,46,bw,24,
                base+i==tab?TrainerUiStyle.LIGHT_LEAF:TrainerUiStyle.BLUE,true,x,y);
        }
        for(Entry entry:entries){
            TextFieldWidget f=entry.widget();
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,entry.key(),214),f.getX(),f.getY()-11,TrainerUiStyle.INK);
        }
        if(tab==2){
            TrainerUiStyle.button(c,textRenderer,"<",15,330,26,20,TrainerUiStyle.BLUE,pokemonIndex>0,x,y);
            TrainerUiStyle.text(c,textRenderer,"Pokemon "+(pokemonIndex+1)+" / "+team().size(),52,336,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,">",143,330,26,20,TrainerUiStyle.BLUE,pokemonIndex<team().size()-1,x,y);
        }
        if(tab==3 || tab==4){
            TrainerUiStyle.panel(c,48,77,384,25,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xfff4f0df);
            String label=TrainerUiStyle.fit(textRenderer,currentPokemonLabel(),356);
            TrainerUiStyle.text(c,textRenderer,label,240-textRenderer.getWidth(label)/2,85,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,"<",15,78,26,23,TrainerUiStyle.BLUE,pokemonIndex>0,x,y);
            TrainerUiStyle.button(c,textRenderer,">",439,78,26,23,TrainerUiStyle.BLUE,pokemonIndex<team().size()-1,x,y);
        }
        if(tab==2)TrainerUiStyle.button(c,textRenderer,"SELECT POKEMON",358,330,106,20,
            TrainerUiStyle.BLUE,true,x,y);
        if(tab==2){
            TrainerUiStyle.button(c,textRenderer,"CHOOSE",185,145,45,19,TrainerUiStyle.BLUE,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"SEARCH",410,145,45,19,TrainerUiStyle.BLUE,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"CHOOSE",410,184,45,19,TrainerUiStyle.BLUE,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"SEARCH",185,184,45,19,TrainerUiStyle.BLUE,true,x,y);
        }

        if(tab==3)for(int i=0;i<4;i++){
            int bx=185+(i%2)*227,by=124+(i/2)*39;
            TrainerUiStyle.button(c,textRenderer,"SEARCH",bx,by,45,19,TrainerUiStyle.BLUE,true,x,y);
        }
        if(tab==4){
            int ev=0; boolean invalid=false;
            for(String k:new String[]{"hp","atk","def","spa","spd","spe"}){
                try {String v=value("EV "+k); if(!v.isBlank())ev+=Integer.parseInt(v);}
                catch(Exception ex){invalid=true;}
            }
            TrainerUiStyle.text(c,textRenderer,"EVs used: "+ev+" / 508 | Remaining: "+Math.max(0,508-ev),18,324,
                invalid||ev>508?0xffba3434:TrainerUiStyle.DARK_LEAF);
            c.fill(18,342,462,347,0xffb0b0a7);
            c.fill(18,342,18+(int)(444*Math.max(0,Math.min(508,ev))/508.0),347,
                ev>508?0xffba3434:TrainerUiStyle.LIGHT_LEAF);
        }
        if(tab==0){
            TrainerUiStyle.panel(c,16,291,448,57,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xfff4f0df);
            TrainerUiStyle.text(c,textRenderer,"TRAINER BATTLE BAG",24,295,TrainerUiStyle.INK);
            JsonArray bag=draft.has("bag") && draft.get("bag").isJsonArray()?draft.getAsJsonArray("bag"):new JsonArray();
            if(bag.size()==0)TrainerUiStyle.text(c,textRenderer,"No battle items configured.",24,313,TrainerUiStyle.DARK_LEAF);
            for(int i=0;i<Math.min(2,bag.size());i++){
                JsonObject e=bag.get(i).isJsonObject()?bag.get(i).getAsJsonObject():new JsonObject();
                String item=str(e,"item"),qty=str(e,"quantity");
                int bx=24+(i%2)*218,by=313;
                TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,item,166),bx,by,TrainerUiStyle.INK);
                TrainerUiStyle.text(c,textRenderer,"x"+qty,bx+171,by,TrainerUiStyle.DARK_LEAF);
            }
            if(bag.size()>2)TrainerUiStyle.text(c,textRenderer,"+"+(bag.size()-2)+" more items",24,332,TrainerUiStyle.DARK_LEAF);
        }
        if(tab==2){
            TrainerUiStyle.panel(c,245,213,219,111,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xfff4f0df);
            TrainerUiStyle.text(c,textRenderer,"MOVESET / STATS",253,220,TrainerUiStyle.INK);
            JsonObject pokemon=mon();
            JsonArray moves=pokemon.has("moveset")&&pokemon.get("moveset").isJsonArray()?pokemon.getAsJsonArray("moveset"):new JsonArray();
            for(int i=0;i<Math.min(4,moves.size());i++){
                String move=moves.get(i).isJsonPrimitive()?moves.get(i).getAsString():"";
                TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,(i+1)+". "+move,197),253,234+i*12,TrainerUiStyle.INK);
            }
            int ev=0;
            if(pokemon.has("evs")&&pokemon.get("evs").isJsonObject())
                for(var val:pokemon.getAsJsonObject("evs").entrySet())
                    try{ev+=val.getValue().getAsInt();}catch(Exception ignored){}
            TrainerUiStyle.text(c,textRenderer,"EVs: "+ev+" / 508 | IVs: see stats",253,297,TrainerUiStyle.DARK_LEAF);
        }
        if(!error.isBlank())TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,error,448),16,357,0xffaf3434);
        else if(!saveMessage.isBlank())TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,saveMessage,448),16,357,TrainerUiStyle.DARK_LEAF);

        TrainerUiStyle.button(c,textRenderer,"SAVE",16,374,214,21,TrainerUiStyle.LIGHT_LEAF,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"BACK",250,374,214,21,TrainerUiStyle.GOLD,true,x,y);
        // Render controls manually, avoiding Minecraft's default blur background.
        for(Entry entry:entries)entry.widget().render(c,(int)x,(int)y,delta);
        if(confirmBack){
            c.fill(0,0,W,H,0x99000000);
            TrainerUiStyle.panel(c,75,142,330,114,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
            TrainerUiStyle.text(c,textRenderer,"UNSAVED CHANGES",96,164,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,"Discard edits and go back?",96,183,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,"DISCARD",94,217,125,23,TrainerUiStyle.GOLD,true,x,y);
            TrainerUiStyle.button(c,textRenderer,"KEEP EDITING",244,217,143,23,TrainerUiStyle.LIGHT_LEAF,true,x,y);
        }
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0){
            rescale();double x=(mx-offX)/scale,y=(my-offY)/scale;
            if(confirmBack){
                if(TrainerUiStyle.hovered(x,y,94,217,125,23)){confirmBack=false;leave();return true;}
                if(TrainerUiStyle.hovered(x,y,244,217,143,23)){confirmBack=false;return true;}
                return true;
            }
            if(TrainerUiStyle.hovered(x,y,440,8,32,21)){close();return true;}
            int numTabs="pokemon".equals(mode)?3:2;
            for(int i=0;i<numTabs;i++){
                int bx="pokemon".equals(mode)?12+i*154:12+i*230;
                int bw="pokemon".equals(mode)?148:224;
                if(TrainerUiStyle.hovered(x,y,bx,46,bw,24)){
                    if(!"pokemon".equals(mode) && i==1)openBag();
                    else changeTab(("pokemon".equals(mode)?2:0)+i);
                    return true;
                }
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,185,145,45,19)){
                try{capture();if(client!=null)client.setScreen(new TrainerChoiceSelector(this,"Nature",TrainerChoiceSelector.NATURES,
                    chosen->{mon().addProperty("nature",chosen);clearChildren();init();}));}
                catch(Exception ex){error=ex.getMessage();}
                return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,410,145,45,19)){
                chooseOption("Ability","ability");return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,185,184,45,19)){
                try{capture();if(client!=null)client.setScreen(new TrainerItemSelector(this,
                    chosen->{mon().addProperty("heldItem",chosen);clearChildren();init();}));}
                catch(Exception ex){error=ex.getMessage();}
                return true;
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,410,184,45,19)){
                try{capture();if(client!=null)client.setScreen(new TrainerChoiceSelector(this,"Gender",java.util.List.of("MALE","FEMALE","GENDERLESS"),
                    chosen->{mon().addProperty("gender",chosen);clearChildren();init();}));}
                catch(Exception ex){error=ex.getMessage();}
                return true;
            }
            if(tab==3)for(int i=0;i<4;i++){
                int bx=185+(i%2)*227,by=124+(i/2)*39;
                if(TrainerUiStyle.hovered(x,y,bx,by,45,19)){
                    chooseOption("Move "+(i+1),"move");return true;
                }
            }
            if(tab==2 && TrainerUiStyle.hovered(x,y,15,330,26,20) && pokemonIndex>0){changePokemon(-1);return true;}
            if(tab==2 && TrainerUiStyle.hovered(x,y,143,330,26,20) && pokemonIndex<team().size()-1){changePokemon(1);return true;}
            if((tab==3 || tab==4) && TrainerUiStyle.hovered(x,y,15,78,26,23) && pokemonIndex>0){changePokemon(-1);return true;}
            if((tab==3 || tab==4) && TrainerUiStyle.hovered(x,y,439,78,26,23) && pokemonIndex<team().size()-1){changePokemon(1);return true;}
            if(tab==2 && TrainerUiStyle.hovered(x,y,358,330,106,20)){openSpeciesSelector();return true;}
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
