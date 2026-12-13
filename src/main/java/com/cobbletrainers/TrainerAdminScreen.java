package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import com.cobbletrainers.TrainerScreenNetworking.ScreenSnapshot;
import com.cobbletrainers.TrainerScreenNetworking.TrainerInfo;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class TrainerAdminScreen extends Screen {
    private static final int W = 420, H = 390;
    private static final int LIST_Y = 83, ROW_H = 17, ROWS = 7;
    private ScreenSnapshot snapshot;
    private int selected = 0, scroll = 0;
    private float scale, offsetX, offsetY;

    public TrainerAdminScreen(ScreenSnapshot snapshot) {
        super(Text.literal("Trainer Administration"));
        this.snapshot = snapshot;
    }

    public void update(ScreenSnapshot next) {
        String oldId = selection() == null ? "" : selection().id();
        this.snapshot = next;
        List<TrainerInfo> list = trainers();
        selected = Math.min(selected, Math.max(0, list.size()-1));
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(oldId)) { selected = i; break; }
        }
        scroll = Math.min(scroll, Math.max(0, list.size()-ROWS));
    }

    private List<TrainerInfo> trainers() {
        return snapshot.trainers() == null ? List.of() : snapshot.trainers();
    }
    private TrainerInfo selection() {
        List<TrainerInfo> list = trainers();
        return list.isEmpty() ? null : list.get(Math.min(selected, list.size()-1));
    }
    private void updateScale() {
        scale = Math.min((float) width / W, (float) height / H);
        scale = Math.max(0.1f, scale);
        offsetX = (width-W*scale)/2f;
        offsetY = (height-H*scale)/2f;
    }
    private void refresh() {
        ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenRequest("refresh"));
    }
    @Override public boolean shouldPause() { return false; }
    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        updateScale();
        c.getMatrices().push();
        c.getMatrices().translate(offsetX, offsetY, 0);
        c.getMatrices().scale(scale, scale, 1);
        TrainerUiStyle.panel(c, 0, 0, W, H, TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF, TrainerUiStyle.CREAM);
        c.fill(4, 4, 416, 33, TrainerUiStyle.LEAF);
        for (int y=5; y<33; y+=6) c.fill(4,y,416,y+2,0xff63b365);
        TrainerUiStyle.text(c, textRenderer, "◉  TRAINER ADMINISTRATION", 12, 15, 0xffffffff);
        TrainerUiStyle.button(c, textRenderer, "ESC", 380, 8, 32, 19,
            TrainerUiStyle.GOLD, true);

        TrainerUiStyle.panel(c, 9, 39, 402, 31, TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF, 0xffc7eab1);
        TrainerUiStyle.text(c, textRenderer, "TRAINER LIBRARY", 18, 50, TrainerUiStyle.INK);
        String count = trainers().size() + " TRAINERS";
        TrainerUiStyle.text(c, textRenderer, count, 232-textRenderer.getWidth(count), 50,
            TrainerUiStyle.INK);
        TrainerUiStyle.button(c,textRenderer,"DUPLICATE",245,43,78,23,
            TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.button(c,textRenderer,"+ CREATE",328,43,83,23,
            TrainerUiStyle.DISABLED,false);

        c.fill(9, 76, 411, 218, TrainerUiStyle.CREAM);
        List<TrainerInfo> entries = trainers();
        for (int row=0; row<ROWS && row+scroll<entries.size(); row++) {
            int i = row+scroll;
            int y = LIST_Y+row*ROW_H;
            TrainerInfo t = entries.get(i);
            if (i == selected) c.fill(9, y-2, 411, y+14, TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,i==selected?"▶":" ",12,y,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,t.name(),210),28,y,TrainerUiStyle.INK);
            String countText = t.species().size()+" Pokemon";
            TrainerUiStyle.text(c,textRenderer,countText,276,y,TrainerUiStyle.DARK_LEAF);
        }
        int end = Math.min(entries.size(),scroll+ROWS);
        String range = entries.isEmpty()?"0 / 0":(scroll+1)+"-"+end+" / "+entries.size();
        TrainerUiStyle.text(c,textRenderer,range,12,223,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"R: Refresh",343,223,TrainerUiStyle.INK);

        TrainerUiStyle.panel(c,7,237,406,146,TrainerUiStyle.INK,
            TrainerUiStyle.BLUE_BORDER,TrainerUiStyle.BLUE);
        TrainerInfo selectedTrainer = selection();
        if (selectedTrainer == null) {
            TrainerUiStyle.text(c,textRenderer,"No trainers in library.",18,252,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,"Import a JSON to config/cobbletrainers/trainers/",18,265,TrainerUiStyle.INK);
        } else {
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,selectedTrainer.name(),370),17,247,0xffffffff);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,
                "ID: "+selectedTrainer.id()+" | "+selectedTrainer.format(),375),17,260,TrainerUiStyle.INK);
            TrainerUiStyle.panel(c,15,273,390,51,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
            TrainerUiStyle.text(c,textRenderer,"TEAM ("+selectedTrainer.species().size()+")",22,279,TrainerUiStyle.INK);
            StringBuilder line = new StringBuilder();
            for (String name : selectedTrainer.species()) {
                if (!line.isEmpty()) line.append("  /  ");
                line.append(name.contains(":")?name.substring(name.indexOf(':')+1):name);
            }
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,line.toString(),370),22,298,TrainerUiStyle.INK);
        }
        String[] labels = {"EDIT TRAINER","EDIT TEAM","REWARDS","IMPORT / EXPORT"};
        for(int i=0;i<4;i++) TrainerUiStyle.button(c,textRenderer,labels[i],15+i*99,328,93,19,
            TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.button(c,textRenderer,"DELETE",307,351,98,19,TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,snapshot.message(),275),17,365,
            TrainerUiStyle.DARK_LEAF);
        c.getMatrices().pop();
    }
    @Override public boolean mouseClicked(double mouseX,double mouseY,int button) {
        if (button != 0) return super.mouseClicked(mouseX,mouseY,button);
        updateScale();
        double x=(mouseX-offsetX)/scale, y=(mouseY-offsetY)/scale;
        if (x>=380&&x<412&&y>=8&&y<27) { close(); return true; }
        if (x>=9&&x<411&&y>=LIST_Y-2&&y<LIST_Y+ROWS*ROW_H) {
            int i = scroll+(int)((y-(LIST_Y-2))/ROW_H);
            if (i >= 0&&i<trainers().size()) selected=i;
            return true;
        }
        if (x>=335&&y>=217&&y<=237) { refresh();return true; }
        return super.mouseClicked(mouseX,mouseY,button);
    }
    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) { refresh(); return true; }
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            selected=Math.min(trainers().size()-1,selected+1);
            selected=Math.max(0,selected);
            if (selected>=scroll+ROWS) scroll=selected-ROWS+1;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            selected=Math.max(0,selected-1);
            if (selected<scroll) scroll=selected;
            return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
}
