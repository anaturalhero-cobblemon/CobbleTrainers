package com.cobbletrainers.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Searchable one-value selector for a Pokémon ability or move. */
public final class TrainerTextSelector extends Screen {
    private static final int W=360,H=314,ROWS=9;
    private final Screen parent;private final String kind;
    private final List<String> values;
    private final Consumer<String> callback;
    private TextFieldWidget search;private String query="";
    private int scroll=0,selected=-1;
    private String message="";
    public TrainerTextSelector(Screen parent,String kind,List<String> values,Consumer<String> callback){
        super(Text.literal("Select "+kind));this.parent=parent;this.kind=kind;
        this.values=new ArrayList<>(values);this.values.sort(String.CASE_INSENSITIVE_ORDER);this.callback=callback;
    }
    private int left(){return (width-W)/2;}
    private int top(){return (height-H)/2;}
    @Override protected void init(){
        search=new TextFieldWidget(textRenderer,left()+16,top()+71,W-32,20,Text.literal("Search "+kind));
        search.setMaxLength(80);search.setText(query);search.setChangedListener(v->{query=v;scroll=0;selected=-1;});
        addDrawableChild(search);setInitialFocus(search);
    }
    private List<String> filtered(){
        String q=query.toLowerCase(Locale.ROOT).replace(" ","").replace("-","");
        List<String> result=new ArrayList<>();for(String s:values)if(s.replace("_","").contains(q))result.add(s);
        return result;
    }
    private void select(){List<String> list=filtered();if(selected<0||selected>=list.size()){
        message="Select an entry.";return;}
        callback.accept(list.get(selected));close();
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int x=left(),y=top();List<String> list=filtered();
        scroll=Math.min(scroll,Math.max(0,list.size()-ROWS));
        TrainerUiStyle.panel(c,x,y,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+W-4,y+39,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"SELECT "+kind.toUpperCase(Locale.ROOT),x+15,y+17,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Search by name",x+16,y+58,TrainerUiStyle.INK);
        TrainerUiStyle.panel(c,x+12,y+99,W-24,173,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
        for(int i=0;i<ROWS&&i+scroll<list.size();i++){
            int yy=y+108+i*17;
            if(i+scroll==selected)c.fill(x+18,yy-1,x+W-18,yy+15,TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,list.get(i+scroll),x+25,yy+3,TrainerUiStyle.INK);
        }
        TrainerUiStyle.text(c,textRenderer,message.isBlank()?list.size()+" options | Mouse wheel to scroll":message,x+15,y+277,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",x+14,y+289,151,20,TrainerUiStyle.GOLD,true,mx,my);
        TrainerUiStyle.button(c,textRenderer,"SELECT",x+195,y+289,151,20,TrainerUiStyle.LIGHT_LEAF,true,mx,my);
        search.render(c,mx,my,delta);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        int x=left(),y=top();if(button==0){
            if(TrainerUiStyle.hovered(mx,my,x+14,y+289,151,20)){close();return true;}
            if(TrainerUiStyle.hovered(mx,my,x+195,y+289,151,20)){select();return true;}
            if(TrainerUiStyle.hovered(mx,my,x+18,y+108,W-36,153)){
                int i=scroll+(int)((my-y-108)/17);if(i<filtered().size())selected=i;return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        scroll=Math.max(0,Math.min(Math.max(0,filtered().size()-ROWS),scroll-(int)Math.signum(v)*2));return true;
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
