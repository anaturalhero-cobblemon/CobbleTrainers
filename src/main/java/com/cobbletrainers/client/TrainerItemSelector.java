package com.cobbletrainers.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Uses synchronized registry entries; TBCS decides which items are usable in battle. */
public final class TrainerItemSelector extends Screen {
    private final Screen parent;
    private final Consumer<String> listener;
    private final List<Identifier> catalog=new ArrayList<>();
    private TextFieldWidget search;
    private String query="";
    private int scroll=0;
    private static final int ROWS=7;
    public TrainerItemSelector(Screen parent,Consumer<String> listener){
        super(Text.literal("Select Item"));this.parent=parent;this.listener=listener;
    }
    private int left(){return width/2-204;}
    private int top(){return height/2-150;}
    @Override protected void init(){
        catalog.clear();
        for(Identifier id:Registries.ITEM.getIds()){
            if(!id.getNamespace().equals("minecraft") && !id.getNamespace().equals("cobblemon"))continue;
            catalog.add(id);
        }
        catalog.sort(Comparator.comparing(Identifier::toString));
        search=new TextFieldWidget(textRenderer,left()+14,top()+66,380,20,Text.literal("Search registered items"));
        search.setMaxLength(90);search.setText(query);
        search.setChangedListener(v->{query=v;scroll=0;});
        addDrawableChild(search);setInitialFocus(search);
    }
    private List<Identifier> filtered(){
        String q=query.toLowerCase(Locale.ROOT).trim();
        List<Identifier> result=new ArrayList<>();
        for(Identifier id:catalog){
            Item item=Registries.ITEM.get(id);
            String display=item.getName().getString();
            if(id.toString().contains(q)||display.toLowerCase(Locale.ROOT).contains(q))result.add(id);
        }
        return result;
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int x=left(),y=top();List<Identifier> list=filtered();
        scroll=Math.max(0,Math.min(scroll,Math.max(0,list.size()-ROWS)));
        TrainerUiStyle.panel(c,x,y,408,300,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+404,y+34,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"SEARCH BATTLE BAG ITEMS",x+14,y+15,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Search any registered Minecraft / Cobblemon item",x+14,y+47,TrainerUiStyle.INK);
        TrainerUiStyle.panel(c,x+12,y+94,384,167,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
        for(int i=0;i<ROWS&&scroll+i<list.size();i++){
            Identifier id=list.get(scroll+i);
            int ry=y+100+i*22;
            if(TrainerUiStyle.hovered(mx,my,x+18,ry,374,21))c.fill(x+18,ry,x+392,ry+21,TrainerUiStyle.GOLD);
            ItemStack stack=new ItemStack(Registries.ITEM.get(id));
            c.drawItem(stack,x+23,ry+2);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,stack.getName().getString(),151),x+44,ry+2,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,id.toString(),325),x+44,ry+12,TrainerUiStyle.BLUE_BORDER);
        }
        TrainerUiStyle.text(c,textRenderer,"Results: "+list.size()+" | Confirm battle usability in TBCS",x+14,y+272,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",x+317,y+267,77,23,TrainerUiStyle.GOLD,true,mx,my);
        if(search!=null)search.render(c,mx,my,delta);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        int x=left(),y=top();
        if(button==0){
            if(TrainerUiStyle.hovered(mx,my,x+317,y+267,77,23)){close();return true;}
            List<Identifier> list=filtered();
            for(int i=0;i<ROWS&&scroll+i<list.size();i++)if(TrainerUiStyle.hovered(mx,my,x+18,y+100+i*22,374,21)){
                listener.accept(list.get(scroll+i).toString());close();return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        scroll=Math.max(0,Math.min(Math.max(0,filtered().size()-ROWS),scroll-(int)Math.signum(v)));
        return true;
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
