package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import com.cobbletrainers.TrainerScreenNetworking.ScreenSnapshot;
import com.cobbletrainers.TrainerScreenNetworking.TrainerInfo;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import java.util.Locale;

/** Main LeafGreen trainer library. All file changes are validated on the server. */
public final class TrainerAdminScreen extends Screen {
    private static final int W=480, H=420;
    private static final int LIST_Y=83, ROW_H=17, ROWS=6;
    private ScreenSnapshot snapshot;
    private int selected=0,scroll=0;
    private float scale,offsetX,offsetY;

    public TrainerAdminScreen(ScreenSnapshot snapshot) {
        super(Text.literal("Trainer Administration"));
        this.snapshot=snapshot;
    }
    public void update(ScreenSnapshot next) {
        String old=selection()==null?"":selection().id();
        snapshot=next;
        selected=Math.min(selected,Math.max(0,trainers().size()-1));
        for(int i=0;i<trainers().size();i++)
            if(trainers().get(i).id().equals(old)){selected=i;break;}
        scroll=Math.min(scroll,Math.max(0,trainers().size()-ROWS));
        ensureVisible();
    }
    private List<TrainerInfo> trainers() {
        return snapshot.trainers()==null?List.of():snapshot.trainers();
    }
    private TrainerInfo selection() {
        return trainers().isEmpty()?null:trainers().get(Math.min(selected,trainers().size()-1));
    }
    String selectedName(){return selection()==null?"":selection().name();}
    private void ensureVisible(){
        if(selected<scroll)scroll=selected;
        if(selected>=scroll+ROWS)scroll=selected-ROWS+1;
    }
    private void updateScale(){
        scale=Math.max(0.1f,Math.min(0.93f,Math.min((float)(width-16)/W,(float)(height-24)/H)));
        offsetX=(width-W*scale)/2f;
        offsetY=(height-H*scale)/2f;
    }
    private void refresh(){
        if(ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenRequest.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenRequest("refresh"));
    }
    private void openForm(String action){
        if(client==null)return;
        TrainerInfo t=selection();
        if(("duplicate".equals(action)||"rename".equals(action))&&t==null)return;
        client.setScreen(new TrainerActionScreen(this,action,t==null?"":t.id()));
    }
    private void grantNpcItem(String action) {
        if (ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction(action, "", ""));
    }
    private void openEditor(String mode) {
        TrainerInfo t=selection();
        if(t!=null && ClientPlayNetworking.canSend(TrainerScreenNetworking.EditorRequest.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.EditorRequest(mode,t.id()));
    }
    private void exportSelected(){
        TrainerInfo t=selection();
        if(t!=null&&ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction("export",t.id(),""));
    }
    private void reloadSelected() {
        TrainerInfo t=selection();
        if(t!=null&&ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction("reload_trainer",t.id(),""));
    }
    private void registerSelected() {
        TrainerInfo t=selection();
        if(t!=null&&client!=null)
            client.setScreen(new TrainerRegisterScreen(this,t.id()));
    }
    @Override public boolean shouldPause(){return false;}
    private static String speciesName(String raw){
        String name=raw==null?"Unknown":raw;
        if(name.contains(":"))name=name.substring(name.indexOf(':')+1);
        name=name.replace('_',' ');
        if(!name.isEmpty())name=name.substring(0,1).toUpperCase(Locale.ROOT)+name.substring(1);
        return name;
    }
    // Exact 16-row Pokeball geometry from CobbleQuest QuestAdminScreen.
    private void pixelBall(DrawContext c,int x,int y){
        int[] inset={5,3,2,1,1,0,0,0,0,0,0,1,1,2,3,5};
        for(int row=0;row<16;row++){
            int left=inset[row];
            c.fill(x+left,y+row,x+16-left,y+row+1,TrainerUiStyle.INK);
            if(row>0&&row<15){
                int color=row<7?0xffe85e4d:row>8?0xffffffff:TrainerUiStyle.INK;
                c.fill(x+left+1,y+row,x+15-left,y+row+1,color);
            }
        }
        c.fill(x+5,y+5,x+11,y+11,TrainerUiStyle.INK);
        c.fill(x+6,y+6,x+10,y+10,0xffffffff);
    }
    // All coordinates below are in the 480x460 reference space.
    // Four-item row uses identical 5px horizontal and vertical gaps.
    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta){
        updateScale();
        double mx=(mouseX-offsetX)/scale,my=(mouseY-offsetY)/scale;
        c.getMatrices().push();
        c.getMatrices().translate(offsetX,offsetY,0);
        c.getMatrices().scale(scale,scale,1);

        TrainerUiStyle.panel(c,0,0,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(4,4,W-4,33,TrainerUiStyle.LEAF);
        for(int y=5;y<33;y+=6)c.fill(4,y,W-4,y+2,0xff63b365);
        pixelBall(c,11,11);
        c.drawText(textRenderer,Text.literal("TRAINER ADMINISTRATION").formatted(Formatting.BOLD),34,15,0xffffffff,false);
        TrainerUiStyle.button(c,textRenderer,"ESC",W-40,8,32,19,TrainerUiStyle.GOLD,true,mx,my);

        TrainerUiStyle.panel(c,9,39,W-18,33,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,0xffc7eab1);
        TrainerUiStyle.text(c,textRenderer,"TRAINER LIBRARY",18,51,TrainerUiStyle.INK);
        String count=trainers().size()+" TRAINERS";
        TrainerUiStyle.text(c,textRenderer,count,289-textRenderer.getWidth(count),51,TrainerUiStyle.INK);
        TrainerUiStyle.button(c,textRenderer,"DUPLICATE",301,45,77,21,
            selection()==null?TrainerUiStyle.DISABLED:TrainerUiStyle.BLUE,selection()!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"+ CREATE",385,45,77,21,TrainerUiStyle.LIGHT_LEAF,true,mx,my);

        c.fill(9,76,W-9,170,TrainerUiStyle.CREAM);
        for(int row=0;row<ROWS&&row+scroll<trainers().size();row++){
            int i=row+scroll,y=LIST_Y+row*ROW_H;
            TrainerInfo t=trainers().get(i);
            if(i==selected)c.fill(9,y-2,W-9,y+14,TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,i==selected?"▶":" ",12,y,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,t.name(),220),28,y,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,t.species().size()+" Pokemon",298,y,TrainerUiStyle.DARK_LEAF);
            if(t.exported())TrainerUiStyle.text(c,textRenderer,"Exported",401,y,TrainerUiStyle.DARK_LEAF);
        }
        int maxScroll=Math.max(0,trainers().size()-ROWS);
        if(maxScroll>0){
            c.fill(W-13,82,W-10,170,0xffb7c8b3);
            int thumb=Math.max(12,88*ROWS/trainers().size());
            int pos=82+(88-thumb)*scroll/maxScroll;
            c.fill(W-13,pos,W-10,pos+thumb,TrainerUiStyle.DARK_LEAF);
        }
        int end=Math.min(trainers().size(),scroll+ROWS);
        String range=trainers().isEmpty()?"0 / 0":(scroll+1)+"-"+end+" / "+trainers().size();
        TrainerUiStyle.text(c,textRenderer,range,12,175,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"R: Refresh | Exported, may still need to be Registered",101,175,TrainerUiStyle.INK);

        TrainerUiStyle.panel(c,7,188,W-14,225,TrainerUiStyle.INK,TrainerUiStyle.BLUE_BORDER,TrainerUiStyle.BLUE);
        TrainerInfo t=selection();
        if(t==null){
            TrainerUiStyle.text(c,textRenderer,"No trainers in library.",17,200,TrainerUiStyle.INK);
        }else{
            c.drawText(textRenderer,Text.literal(TrainerUiStyle.fit(textRenderer,t.name(),430))
                .formatted(Formatting.BOLD),17,197,0xffffffff,false);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,
                "ID: "+t.id()+" | "+t.format()+" | AI: "+t.ai(),435),17,211,TrainerUiStyle.INK);
            // One unified surface for fixed team or future weighted pool.
            TrainerUiStyle.panel(c,15,225,W-30,91,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
            TrainerUiStyle.text(c,textRenderer,"TRAINER'S POKEMON ("+t.species().size()+")",22,231,TrainerUiStyle.INK);
            for(int i=0;i<Math.min(6,t.species().size());i++){
                int col=i%3,row=i/3,x=22+col*145,y=246+row*35;
                TrainerUiStyle.panel(c,x,y,136,30,0xffadbaaa,0xffe9eee4,0xfff4f0df);
                TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,speciesName(t.species().get(i)),128),x+4,y+4,TrainerUiStyle.INK);
                int level=t.levels()!=null&&i<t.levels().size()?t.levels().get(i):1;
                TrainerUiStyle.text(c,textRenderer,"Lv. "+level,x+4,y+16,TrainerUiStyle.DARK_LEAF);
            }
        }

        // Three equal action rows, every gap 5 logical pixels.
        final int rowH=22;
        TrainerUiStyle.button(c,textRenderer,"TRAINER DETAIL",15,321,146,rowH,
            TrainerUiStyle.BLUE,t!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"EDIT POKEMON",166,321,146,rowH,
            TrainerUiStyle.BLUE,t!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"REWARDS",317,321,148,rowH,
            TrainerUiStyle.DISABLED,false,mx,my);

        TrainerUiStyle.button(c,textRenderer,"ATTACH NPC",15,348,109,rowH,
            TrainerUiStyle.LIGHT_LEAF,t!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"EXPORT TRAINER",129,348,109,rowH,
            TrainerUiStyle.GOLD,t!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"REGISTER TRAINER",243,348,109,rowH,
            TrainerUiStyle.LIGHT_LEAF,t!=null,mx,my);
        TrainerUiStyle.button(c,textRenderer,"RELOAD TRAINER",357,348,108,rowH,
            TrainerUiStyle.BLUE,t!=null,mx,my);

        TrainerUiStyle.button(c,textRenderer,"HUMANOID EGG",15,375,146,rowH,
            TrainerUiStyle.LIGHT_LEAF,true,mx,my);
        TrainerUiStyle.button(c,textRenderer,"EASY NPC WAND",166,375,146,rowH,
            TrainerUiStyle.LIGHT_LEAF,true,mx,my);
        TrainerUiStyle.button(c,textRenderer,"DELETE TRAINER",317,375,148,rowH,
            TrainerUiStyle.DISABLED,false,mx,my);
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,snapshot.message(),440),17,401,TrainerUiStyle.DARK_LEAF);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button){
        if(button!=0)return super.mouseClicked(mouseX,mouseY,button);
        updateScale();
        double x=(mouseX-offsetX)/scale,y=(mouseY-offsetY)/scale;
        if(TrainerUiStyle.hovered(x,y,W-40,8,32,19)){close();return true;}
        if(TrainerUiStyle.hovered(x,y,301,45,77,21)){openForm("duplicate");return true;}
        if(TrainerUiStyle.hovered(x,y,385,45,77,21)){openForm("create");return true;}
        if(TrainerUiStyle.hovered(x,y,15,321,146,22)){openEditor("detail");return true;}
        if(TrainerUiStyle.hovered(x,y,166,321,146,22)){openEditor("pokemon");return true;}
        if(TrainerUiStyle.hovered(x,y,15,348,109,22)){
            TrainerInfo selectedTrainer=selection();
            if(selectedTrainer!=null&&client!=null)
                client.setScreen(new TrainerAttachScreen(this,selectedTrainer.id()));
            return true;
        }
        if(TrainerUiStyle.hovered(x,y,129,348,109,22)){exportSelected();return true;}
        if(TrainerUiStyle.hovered(x,y,243,348,109,22)){registerSelected();return true;}
        if(TrainerUiStyle.hovered(x,y,357,348,108,22)){reloadSelected();return true;}
        if(TrainerUiStyle.hovered(x,y,15,375,146,22)){grantNpcItem("npc_egg");return true;}
        if(TrainerUiStyle.hovered(x,y,166,375,146,22)){grantNpcItem("npc_wand");return true;}
        if(x>=9&&x<W-9&&y>=LIST_Y-2&&y<LIST_Y+ROWS*ROW_H){
            int i=scroll+(int)((y-(LIST_Y-2))/ROW_H);
            if(i>=0&&i<trainers().size())selected=i;
            return true;
        }
        if(x>=101&&y>=169&&y<=187){refresh();return true;}
        return super.mouseClicked(mouseX,mouseY,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double horizontalAmount,double verticalAmount){
        updateScale();
        double x=(mx-offsetX)/scale,y=(my-offsetY)/scale;
        if(x>=9 && x<W-9 && y>=76 && y<187 && !trainers().isEmpty()){
            int max=Math.max(0,trainers().size()-ROWS);
            scroll=Math.max(0,Math.min(max,scroll-(int)Math.signum(verticalAmount)));
            return true;
        }
        return super.mouseScrolled(mx,my,horizontalAmount,verticalAmount);
    }
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers){
        if(keyCode==GLFW.GLFW_KEY_R){refresh();return true;}
        if(keyCode==GLFW.GLFW_KEY_DOWN){selected=Math.max(0,Math.min(trainers().size()-1,selected+1));ensureVisible();return true;}
        if(keyCode==GLFW.GLFW_KEY_UP){selected=Math.max(0,selected-1);ensureVisible();return true;}
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
}
