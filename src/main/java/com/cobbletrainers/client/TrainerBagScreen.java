package com.cobbletrainers.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** LeafGreen two-column bag picker. Edits the parent editor's unsaved JSON draft. */
public final class TrainerBagScreen extends Screen {
    private static final int W=480,H=356, ROWS=7, LIMIT=16;
    private final TrainerEditorScreen parent;
    private final JsonObject draft;
    private final List<Identifier> catalog=new ArrayList<>();
    private final List<JsonObject> bag=new ArrayList<>();
    private TextFieldWidget search,quantity;
    private String query="",qty="1",status="Choose an item from the left.";
    private int availableScroll=0,bagScroll=0,chosen=-1,bagSelected=-1;
    private float scale,offX,offY;
    public TrainerBagScreen(TrainerEditorScreen parent,JsonObject draft){
        super(Text.literal("Trainer Battle Bag"));this.parent=parent;this.draft=draft;
        if(draft.has("bag")&&draft.get("bag").isJsonArray())
            for(var entry:draft.getAsJsonArray("bag"))if(entry.isJsonObject())bag.add(entry.getAsJsonObject().deepCopy());
    }
    private void rescale(){scale=Math.max(.1f,Math.min(.96f,Math.min((width-20f)/W,(height-20f)/H)));
        offX=(width-W*scale)/2f;offY=(height-H*scale)/2f;}
    private double lx(double x){return (x-offX)/scale;}
    private double ly(double y){return (y-offY)/scale;}
    @Override protected void init(){
        rescale();catalog.clear();
        for(Identifier id:Registries.ITEM.getIds())
            if(id.getNamespace().equals("minecraft")||id.getNamespace().equals("cobblemon"))catalog.add(id);
        catalog.sort(Comparator.comparing(Identifier::toString));
        search=new TextFieldWidget(textRenderer,16,81,448,19,Text.literal("Search battle items"));
        search.setMaxLength(96);search.setText(query);
        search.setChangedListener(v->{query=v;availableScroll=0;chosen=-1;});
        quantity=new TextFieldWidget(textRenderer,110,298,45,19,Text.literal("Quantity"));
        quantity.setMaxLength(2);quantity.setText(qty);
        addDrawableChild(search);addDrawableChild(quantity);setInitialFocus(search);
    }
    private List<Identifier> filtered(){
        String q=query.toLowerCase(Locale.ROOT).trim();List<Identifier> found=new ArrayList<>();
        for(Identifier id:catalog){
            if(q.isEmpty()||id.toString().contains(q)||Registries.ITEM.get(id).getName().getString().toLowerCase(Locale.ROOT).contains(q))found.add(id);
        }
        return found;
    }
    private static String itemId(JsonObject e){try{return e.get("item").getAsString();}catch(Exception ex){return "";}}
    private static int count(JsonObject e){try{return e.get("quantity").getAsInt();}catch(Exception ex){return 1;}}
    private void apply(){
        if(chosen<0){status="Select an available item first.";return;}
        int n;try{n=Integer.parseInt(quantity.getText().trim());}catch(Exception ex){status="Quantity must be 1-64.";return;}
        if(n<1||n>64){status="Quantity must be 1-64.";return;}
        List<Identifier> list=filtered();if(chosen>=list.size())return;
        String id=list.get(chosen).toString();int found=-1;
        for(int i=0;i<bag.size();i++)if(itemId(bag.get(i)).equals(id)){found=i;break;}
        if(found<0&&bag.size()>=LIMIT){status="Maximum "+LIMIT+" item types.";return;}
        JsonObject entry=found<0?new JsonObject():bag.get(found);
        entry.addProperty("item",id);entry.addProperty("quantity",n);
        if(found<0)bag.add(entry);
        bagSelected=found<0?bag.size()-1:found;
        status="Updated "+id+" x"+n+" (unsaved draft).";
    }
    private void adjust(int amount){
        int n;
        try{n=Integer.parseInt(quantity.getText().trim());}catch(Exception ex){n=1;}
        n=Math.max(1,Math.min(64,n+amount));
        quantity.setText(String.valueOf(n));qty=String.valueOf(n);
    }
    private void remove(){if(bagSelected>=0&&bagSelected<bag.size()){
        bag.remove(bagSelected);bagSelected=-1;status="Removed from draft.";
    }}
    private void done(){
        JsonArray newBag=new JsonArray();for(JsonObject e:bag)newBag.add(e.deepCopy());
        if(newBag.size()==0)draft.remove("bag");else draft.add("bag",newBag);
        if(client!=null)client.setScreen(parent);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        rescale();double x=lx(mx),y=ly(my);List<Identifier> list=filtered();
        availableScroll=Math.min(availableScroll,Math.max(0,list.size()-ROWS));
        bagScroll=Math.min(bagScroll,Math.max(0,bag.size()-ROWS));
        c.getMatrices().push();c.getMatrices().translate(offX,offY,0);c.getMatrices().scale(scale,scale,1);
        TrainerUiStyle.panel(c,0,0,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(4,4,W-4,37,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"TRAINER BATTLE BAG",16,16,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Search items by name or ID",16,65,TrainerUiStyle.INK);
        TrainerUiStyle.panel(c,12,108,224,170,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xffffffff);
        TrainerUiStyle.panel(c,244,108,224,170,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xfff4f0df);
        TrainerUiStyle.text(c,textRenderer,"AVAILABLE ITEMS ("+list.size()+")",18,114,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"BAG ITEMS ("+bag.size()+"/"+LIMIT+")",250,114,TrainerUiStyle.INK);
        for(int i=0;i<ROWS&&i+availableScroll<list.size();i++){
            int index=i+availableScroll,ry=129+i*20;Identifier id=list.get(index);
            if(index==chosen)c.fill(17,ry,231,ry+19,TrainerUiStyle.GOLD);
            ItemStack stack=new ItemStack(Registries.ITEM.get(id));c.drawItem(stack,21,ry+1);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,stack.getName().getString(),175),42,ry+1,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,id.toString(),183),42,ry+10,TrainerUiStyle.BLUE_BORDER);
        }
        for(int i=0;i<ROWS&&i+bagScroll<bag.size();i++){
            int index=i+bagScroll,ry=129+i*20;JsonObject e=bag.get(index);
            if(index==bagSelected)c.fill(249,ry,463,ry+19,TrainerUiStyle.GOLD);
            Identifier id=Identifier.tryParse(itemId(e));
            if(id!=null&&Registries.ITEM.containsId(id))c.drawItem(new ItemStack(Registries.ITEM.get(id)),252,ry+1);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,itemId(e),151),273,ry+5,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,"x"+count(e),435,ry+5,TrainerUiStyle.DARK_LEAF);
        }
        TrainerUiStyle.text(c,textRenderer,"QUANTITY  [-]   [+]",17,286,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.text(c,textRenderer,"QTY",17,304,TrainerUiStyle.INK);
        TrainerUiStyle.button(c,textRenderer,"-",77,297,27,22,TrainerUiStyle.GOLD,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"+",161,297,27,22,TrainerUiStyle.LIGHT_LEAF,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"ADD / UPDATE",196,297,104,22,TrainerUiStyle.LIGHT_LEAF,true,x,y);
        TrainerUiStyle.button(c,textRenderer,"REMOVE",306,297,75,22,TrainerUiStyle.GOLD,bagSelected>=0,x,y);
        TrainerUiStyle.button(c,textRenderer,"DONE",387,297,77,22,TrainerUiStyle.BLUE,true,x,y);
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,status,448),16,331,TrainerUiStyle.DARK_LEAF);
        search.render(c,(int)x,(int)y,delta);quantity.render(c,(int)x,(int)y,delta);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        rescale();double x=lx(mx),y=ly(my);
        if(button==0){
            if(TrainerUiStyle.hovered(x,y,77,297,27,22)){adjust(-1);return true;}
            if(TrainerUiStyle.hovered(x,y,161,297,27,22)){adjust(1);return true;}
            if(TrainerUiStyle.hovered(x,y,196,297,104,22)){apply();return true;}
            if(TrainerUiStyle.hovered(x,y,306,297,75,22)){remove();return true;}
            if(TrainerUiStyle.hovered(x,y,387,297,77,22)){done();return true;}
            if(TrainerUiStyle.hovered(x,y,17,129,214,140)){
                int i=availableScroll+(int)((y-129)/20);if(i<filtered().size())chosen=i;return true;
            }
            if(TrainerUiStyle.hovered(x,y,249,129,214,140)){
                int i=bagScroll+(int)((y-129)/20);if(i<bag.size()){
                    bagSelected=i;qty=String.valueOf(count(bag.get(i)));quantity.setText(qty);
                }return true;
            }
        }
        if(search.mouseClicked(x,y,button)){setFocused(search);return true;}
        if(quantity.mouseClicked(x,y,button)){setFocused(quantity);return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        rescale();if(lx(mx)<240)availableScroll=Math.max(0,Math.min(Math.max(0,filtered().size()-ROWS),availableScroll-(int)Math.signum(v)*2));
        else bagScroll=Math.max(0,Math.min(Math.max(0,bag.size()-ROWS),bagScroll-(int)Math.signum(v)));
        return true;
    }
    @Override public void close(){done();}
    @Override public boolean shouldPause(){return false;}
}
