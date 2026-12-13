package com.cobbletrainers.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import java.util.List;
import java.util.function.Consumer;

/** Reusable, strictly enumerated selection window for nature and gender. */
public final class TrainerChoiceSelector extends Screen {
    public static final List<String> NATURES=List.of(
        "hardy","lonely","brave","adamant","naughty",
        "bold","docile","relaxed","impish","lax",
        "timid","hasty","serious","jolly","naive",
        "modest","mild","quiet","bashful","rash",
        "calm","gentle","sassy","careful","quirky");
    private final Screen parent;
    private final String titleLabel;
    private final List<String> options;
    private final Consumer<String> chosen;
    private int scroll=0;
    public TrainerChoiceSelector(Screen parent,String titleLabel,List<String> options,Consumer<String> chosen){
        super(Text.literal("Choose "+titleLabel));
        this.parent=parent;this.titleLabel=titleLabel;this.options=options;this.chosen=chosen;
    }
    private int left(){return width/2-145;}
    private int top(){return height/2-135;}
    @Override public boolean shouldPause(){return false;}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int x=left(),y=top();
        TrainerUiStyle.panel(c,x,y,290,270,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+286,y+31,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"SELECT "+titleLabel.toUpperCase(java.util.Locale.ROOT),x+12,y+13,0xffffffff);
        for(int i=0;i<9&&scroll+i<options.size();i++){
            int ry=y+40+i*22;
            boolean hover=TrainerUiStyle.hovered(mx,my,x+12,ry,266,20);
            if(hover)c.fill(x+12,ry,x+278,ry+20,TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,options.get(scroll+i),x+18,ry+6,TrainerUiStyle.INK);
        }
        TrainerUiStyle.text(c,textRenderer,"Mouse wheel to scroll",x+12,y+244,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",x+206,y+239,72,23,TrainerUiStyle.GOLD,true,mx,my);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        int x=left(),y=top();
        if(button==0){
            if(TrainerUiStyle.hovered(mx,my,x+206,y+239,72,23)){close();return true;}
            for(int i=0;i<9&&scroll+i<options.size();i++)if(TrainerUiStyle.hovered(mx,my,x+12,y+40+i*22,266,20)){
                chosen.accept(options.get(scroll+i));close();return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double h,double v){
        scroll=Math.max(0,Math.min(Math.max(0,options.size()-9),scroll-(int)Math.signum(v)));
        return true;
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
}
