package com.cobbletrainers.client;

import com.cobbletrainers.TrainerSpeciesCatalog.Species;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** LeafGreen adaptation of CobbleverseQuests' searchable, type-filtered Pokémon selector. */
public final class TrainerSpeciesSelector extends Screen {
    private static final int W=460,H=350,ROWS=8,ROW_H=25;
    private static final String[] TYPES={"All Types","normal","fire","water","electric","grass","ice","fighting","poison","ground","flying","psychic","bug","rock","ghost","dragon","dark","steel","fairy"};
    private final Screen parent;
    private final Consumer<String> onSelected;
    private TextFieldWidget search;
    private String savedSearch="",selectedId="",message="";
    private int typeIndex=0,scroll=0;
    private boolean typeMenuOpen=false;
    private int typeScroll=0;
    private float scale,offX,offY;
    public TrainerSpeciesSelector(Screen parent,String current,Consumer<String> callback){
        super(Text.literal("Select Pokemon"));this.parent=parent;this.onSelected=callback;this.selectedId=current==null?"":current;
    }
    private void position(){scale=Math.max(.1f,Math.min(.96f,Math.min((width-20f)/W,(height-20f)/H)));offX=(width-W*scale)/2;offY=(height-H*scale)/2;}
    private double localX(double x){return (x-offX)/scale;}
    private double localY(double y){return (y-offY)/scale;}
    @Override protected void init(){
        position();
        search=new TextFieldWidget(textRenderer,20,75,272,19,Text.literal("Search Pokemon"));
        search.setMaxLength(96);search.setText(savedSearch);search.setChangedListener(v->{savedSearch=v;scroll=0;});
        addDrawableChild(search);setInitialFocus(search);
        if(!TrainerSpeciesClient.ready())TrainerSpeciesClient.request(false);
    }
    private List<Species> filtered(){
        String q=savedSearch.toLowerCase(Locale.ROOT).trim();String type=TYPES[typeIndex];
        List<Species> found=new ArrayList<>();
        for(Species e:TrainerSpeciesClient.entries()){
            if(!q.isEmpty()&&!e.name().toLowerCase(Locale.ROOT).contains(q)&&!e.id().toLowerCase(Locale.ROOT).contains(q))continue;
            if(typeIndex!=0&&!type.equalsIgnoreCase(e.primaryType())&&!type.equalsIgnoreCase(e.secondaryType()))continue;
            found.add(e);
        }
        return found;
    }
    private void choose(int index){List<Species> list=filtered();if(index>=0&&index<list.size())selectedId=list.get(index).id();}
    private void confirm(){
        if(!TrainerSpeciesClient.ready()){message="Species catalog not ready";return;}
        boolean exists=TrainerSpeciesClient.entries().stream().anyMatch(e->e.id().equals(selectedId));
        if(!exists){message="Select a Pokémon from the list";return;}
        onSelected.accept(selectedId);
        if(client!=null)client.setScreen(parent);
    }
    private boolean inside(double x,double y,int bx,int by,int bw,int bh){return TrainerUiStyle.hovered(x,y,bx,by,bw,bh);}
    @Override public void render(DrawContext c,int mx,int my,float delta){
        position();double lx=localX(mx),ly=localY(my);
        List<Species> list=filtered();scroll=Math.max(0,Math.min(scroll,Math.max(0,list.size()-ROWS)));
        c.getMatrices().push();c.getMatrices().translate(offX,offY,0);c.getMatrices().scale(scale,scale,1);
        TrainerUiStyle.panel(c,0,0,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(4,4,W-4,38,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"SELECT POKEMON",16,17,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Search by name or ID",20,60,TrainerUiStyle.INK);
        TrainerUiStyle.button(c,textRenderer,"TYPE: "+TYPES[typeIndex].toUpperCase(Locale.ROOT)+" ▼",302,75,140,19,TrainerUiStyle.BLUE,true,lx,ly);
        TrainerUiStyle.panel(c,16,105,280,201,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xffffffff);
        TrainerUiStyle.panel(c,302,105,142,201,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,0xfff4f0df);
        TrainerUiStyle.text(c,textRenderer,"AVAILABLE ("+list.size()+")",23,110,TrainerUiStyle.INK);
        for(int i=0;i<ROWS&&i+scroll<list.size();i++){
            Species species=list.get(i+scroll);int y=124+i*22;
            if(species.id().equals(selectedId))c.fill(21,y-1,291,y+18,TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,species.name(),195),29,y+3,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,species.primaryType(),218,y+3,TrainerUiStyle.DARK_LEAF);
        }
        TrainerUiStyle.text(c,textRenderer,"SELECTED",310,116,TrainerUiStyle.INK);
        Species chosen=TrainerSpeciesClient.entries().stream().filter(e->e.id().equals(selectedId)).findFirst().orElse(null);
        if(chosen!=null){
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,chosen.name(),126),310,135,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,chosen.id(),126),310,150,TrainerUiStyle.DARK_LEAF);
        }
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,TrainerSpeciesClient.status(),420),19,312,TrainerUiStyle.DARK_LEAF);
        if(!message.isEmpty())TrainerUiStyle.text(c,textRenderer,message,202,312,0xffba3434);
        TrainerUiStyle.button(c,textRenderer,"REFRESH",16,325,87,20,TrainerUiStyle.BLUE,true,lx,ly);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",254,325,88,20,TrainerUiStyle.GOLD,true,lx,ly);
        TrainerUiStyle.button(c,textRenderer,"CONFIRM",350,325,94,20,TrainerUiStyle.LIGHT_LEAF,true,lx,ly);
        search.render(c,(int)lx,(int)ly,delta);
        if(typeMenuOpen){
            TrainerUiStyle.panel(c,301,97,143,205,TrainerUiStyle.DARK_LEAF,0xffd8edf3,0xffffffff);
            for(int i=0;i<9 && typeScroll+i<TYPES.length;i++){
                int index=i+typeScroll,ry=101+i*21;
                if(index==typeIndex)c.fill(306,ry,439,ry+20,TrainerUiStyle.GOLD);
                TrainerUiStyle.text(c,textRenderer,TYPES[index],311,ry+5,TrainerUiStyle.INK);
            }
            TrainerUiStyle.text(c,textRenderer,"Scroll for more",308,288,TrainerUiStyle.DARK_LEAF);
        }
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        position();double x=localX(mx),y=localY(my);
        if(button==0){
            if(typeMenuOpen){
                if(inside(x,y,306,101,133,189)){
                    int index=typeScroll+(int)((y-101)/21);
                    if(index>=0&&index<TYPES.length){typeIndex=index;scroll=0;}
                }
                typeMenuOpen=false;return true;
            }
            if(inside(x,y,302,75,140,19)){typeMenuOpen=true;return true;}
            if(inside(x,y,21,124,270,176)){choose(scroll+(int)((y-124)/22));return true;}
            if(inside(x,y,16,325,87,20)){TrainerSpeciesClient.request(true);return true;}
            if(inside(x,y,254,325,88,20)){close();return true;}
            if(inside(x,y,350,325,94,20)){confirm();return true;}
        }
        if(search.mouseClicked(x,y,button)){setFocused(search);return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical){
        if(typeMenuOpen){typeScroll=Math.max(0,Math.min(TYPES.length-9,typeScroll-(int)Math.signum(vertical)*2));return true;}
        scroll=Math.max(0,Math.min(Math.max(0,filtered().size()-ROWS),scroll-(int)Math.signum(vertical)*3));return true;
    }
    @Override public boolean keyPressed(int key,int sc,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){close();return true;}
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER){confirm();return true;}
        if(key==GLFW.GLFW_KEY_DOWN){scroll=Math.min(Math.max(0,filtered().size()-ROWS),scroll+1);return true;}
        if(key==GLFW.GLFW_KEY_UP){scroll=Math.max(0,scroll-1);return true;}
        if(search.keyPressed(key,sc,mods))return true;
        return super.keyPressed(key,sc,mods);
    }
    @Override public boolean charTyped(char chr,int mods){return search.charTyped(chr,mods)||super.charTyped(chr,mods);}
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
