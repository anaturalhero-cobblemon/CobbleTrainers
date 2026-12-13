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

/** LeafGreen trainer admin layout. All mutations are validated on the server. */
public final class TrainerAdminScreen extends Screen {
    private static final int W = 420, H = 500;
    private static final int LIST_Y = 83, ROW_H = 17, ROWS = 7;
    private static final int LEFT = 15, RIGHT = 216, BUTTON_W = 189, BUTTON_H = 20;
    private ScreenSnapshot snapshot;
    private int selected = 0, scroll = 0;
    private float scale, offsetX, offsetY;

    public TrainerAdminScreen(ScreenSnapshot snapshot) {
        super(Text.literal("Trainer Administration"));
        this.snapshot = snapshot;
    }

    public void update(ScreenSnapshot next) {
        String oldId = selection() == null ? "" : selection().id();
        snapshot = next;
        List<TrainerInfo> list = trainers();
        selected = Math.min(selected, Math.max(0, list.size()-1));
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id().equals(oldId)) { selected = i; break; }
        }
        scroll = Math.min(scroll, Math.max(0, list.size()-ROWS));
        ensureVisible();
    }

    private void ensureVisible() {
        if (selected < scroll) scroll = selected;
        if (selected >= scroll + ROWS) scroll = selected - ROWS + 1;
    }

    private List<TrainerInfo> trainers() {
        return snapshot.trainers() == null ? List.of() : snapshot.trainers();
    }
    private TrainerInfo selection() {
        List<TrainerInfo> list = trainers();
        return list.isEmpty() ? null : list.get(Math.min(selected, list.size()-1));
    }
    String selectedName() { return selection() == null ? "" : selection().name(); }

    private void openForm(String action) {
        if (client == null) return;
        TrainerInfo t = selection();
        if ((action.equals("duplicate") || action.equals("rename")) && t == null) return;
        client.setScreen(new TrainerActionScreen(this, action, t == null ? "" : t.id()));
    }

    private void exportSelected() {
        TrainerInfo t = selection();
        if (t != null && ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction("export", t.id(), ""));
    }

    private void updateScale() {
        scale = Math.min((float) width / W, (float) height / H);
        scale = Math.max(0.1f, scale);
        offsetX = (width-W*scale)/2f;
        offsetY = (height-H*scale)/2f;
    }

    private void refresh() {
        if (ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenRequest.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenRequest("refresh"));
    }

    @Override public boolean shouldPause() { return false; }

    private static String displaySpecies(String id) {
        String name = id == null ? "Unknown" : id;
        int colon = name.indexOf(':');
        if (colon >= 0) name = name.substring(colon + 1);
        name = name.replace('_', ' ');
        if (!name.isEmpty()) name = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        return name;
    }

    private void pixelBall(DrawContext c, int x, int y) {
        int dark = TrainerUiStyle.INK;
        int red = 0xffe85e4d;
        c.fill(x+5,y,x+13,y+2,dark);
        c.fill(x+2,y+2,x+16,y+4,dark);
        c.fill(x,y+5,x+18,y+13,dark);
        c.fill(x+2,y+14,x+16,y+16,dark);
        c.fill(x+5,y+16,x+13,y+18,dark);
        c.fill(x+4,y+3,x+14,y+8,red);
        c.fill(x+2,y+8,x+16,y+10,dark);
        c.fill(x+4,y+11,x+14,y+15,0xffffffff);
        c.fill(x+7,y+7,x+11,y+12,dark);
        c.fill(x+8,y+8,x+10,y+11,0xffffffff);
    }

    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        updateScale();
        c.getMatrices().push();
        c.getMatrices().translate(offsetX, offsetY, 0);
        c.getMatrices().scale(scale, scale, 1);
        TrainerUiStyle.panel(c, 0, 0, W, H, TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF, TrainerUiStyle.CREAM);
        c.fill(4, 4, 416, 33, TrainerUiStyle.LEAF);
        for (int y=5; y<33; y+=6) c.fill(4,y,416,y+2,0xff63b365);
        pixelBall(c, 9, 10);
        c.drawText(textRenderer, Text.literal("TRAINER ADMINISTRATION").formatted(Formatting.BOLD),
            34, 15, 0xffffffff, false);
        TrainerUiStyle.button(c, textRenderer, "ESC", 380, 8, 32, 19,
            TrainerUiStyle.GOLD, true);

        TrainerUiStyle.panel(c, 9, 39, 402, 31, TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF, 0xffc7eab1);
        TrainerUiStyle.text(c, textRenderer, "TRAINER LIBRARY", 18, 50, TrainerUiStyle.INK);
        String count = trainers().size() + " TRAINERS";
        TrainerUiStyle.text(c, textRenderer, count, 232-textRenderer.getWidth(count), 50,
            TrainerUiStyle.INK);
        TrainerUiStyle.button(c,textRenderer,"DUPLICATE",245,43,78,23,
            selection()==null?TrainerUiStyle.DISABLED:TrainerUiStyle.BLUE,selection()!=null);
        TrainerUiStyle.button(c,textRenderer,"+ CREATE",328,43,83,23,
            TrainerUiStyle.LIGHT_LEAF,true);

        c.fill(9, 76, 411, 218, TrainerUiStyle.CREAM);
        List<TrainerInfo> entries = trainers();
        for (int row=0; row<ROWS && row+scroll<entries.size(); row++) {
            int i = row+scroll, y = LIST_Y+row*ROW_H;
            TrainerInfo t = entries.get(i);
            if (i == selected) c.fill(9, y-2, 411, y+14, TrainerUiStyle.GOLD);
            TrainerUiStyle.text(c,textRenderer,i==selected?"▶":" ",12,y,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,t.name(),210),28,y,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,t.species().size()+" Pokemon",276,y,TrainerUiStyle.DARK_LEAF);
        }
        int end = Math.min(entries.size(),scroll+ROWS);
        String range = entries.isEmpty()?"0 / 0":(scroll+1)+"-"+end+" / "+entries.size();
        TrainerUiStyle.text(c,textRenderer,range,12,223,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"R: Refresh",343,223,TrainerUiStyle.INK);

        TrainerUiStyle.panel(c,7,237,406,256,TrainerUiStyle.INK,
            TrainerUiStyle.BLUE_BORDER,TrainerUiStyle.BLUE);
        TrainerInfo selectedTrainer = selection();
        if (selectedTrainer == null) {
            TrainerUiStyle.text(c,textRenderer,"No trainers in library.",18,252,TrainerUiStyle.INK);
            TrainerUiStyle.text(c,textRenderer,"Import a JSON to config/cobbletrainers/trainers/",18,265,TrainerUiStyle.INK);
        } else {
            c.drawText(textRenderer, Text.literal(TrainerUiStyle.fit(textRenderer,selectedTrainer.name(),370))
                .formatted(Formatting.BOLD), 17, 247, 0xffffffff, false);
            TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,
                "ID: "+selectedTrainer.id()+" | "+selectedTrainer.format()+" | AI: "+selectedTrainer.ai(),375),
                17,260,TrainerUiStyle.INK);
            // The same team panel will eventually display fixed teams OR weighted pool entries.
            // No separate Pool panel: this is the single unified preview surface.
            TrainerUiStyle.panel(c,15,274,390,93,TrainerUiStyle.BLUE_BORDER,0xffd8edf3,TrainerUiStyle.CREAM);
            TrainerUiStyle.text(c,textRenderer,"POKEMON TEAM ("+selectedTrainer.species().size()+")",22,281,TrainerUiStyle.INK);
            int shown = Math.min(6, selectedTrainer.species().size());
            for (int i=0;i<shown;i++) {
                int col = i % 3, row = i / 3;
                int x = 22 + col*127, y = 293 + row*31;
                TrainerUiStyle.panel(c,x,y,120,27,0xffadbaaa,0xffe9eee4,0xfff4f0df);
                String species = displaySpecies(selectedTrainer.species().get(i));
                TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,species,112),x+4,y+4,TrainerUiStyle.INK);
                int level = selectedTrainer.levels()!=null && i<selectedTrainer.levels().size()
                    ? selectedTrainer.levels().get(i) : 1;
                TrainerUiStyle.text(c,textRenderer,"Lv. "+level,x+4,y+15,TrainerUiStyle.DARK_LEAF);
            }
        }

        TrainerUiStyle.button(c,textRenderer,"EDIT TRAINER",LEFT,375,BUTTON_W,23,
            selectedTrainer==null?TrainerUiStyle.DISABLED:TrainerUiStyle.BLUE,selectedTrainer!=null);
        TrainerUiStyle.button(c,textRenderer,"EDIT TEAM",RIGHT,375,BUTTON_W,23,
            TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.button(c,textRenderer,"REWARDS",LEFT,404,BUTTON_W,23,
            TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.button(c,textRenderer,"IMPORT / EXPORT",RIGHT,404,BUTTON_W,23,
            selectedTrainer==null?TrainerUiStyle.DISABLED:TrainerUiStyle.BLUE,selectedTrainer!=null);
        TrainerUiStyle.button(c,textRenderer,"DELETE TRAINER",LEFT,434,390,23,
            TrainerUiStyle.DISABLED,false);
        TrainerUiStyle.text(c,textRenderer,TrainerUiStyle.fit(textRenderer,snapshot.message(),375),17,475,
            TrainerUiStyle.DARK_LEAF);
        c.getMatrices().pop();
    }

    @Override public boolean mouseClicked(double mouseX,double mouseY,int button) {
        if (button != 0) return super.mouseClicked(mouseX,mouseY,button);
        updateScale();
        double x=(mouseX-offsetX)/scale, y=(mouseY-offsetY)/scale;
        if (x>=380&&x<412&&y>=8&&y<27) { close(); return true; }
        if (x>=245&&x<323&&y>=43&&y<66) { openForm("duplicate"); return true; }
        if (x>=328&&x<411&&y>=43&&y<66) { openForm("create"); return true; }
        if (x>=LEFT&&x<LEFT+BUTTON_W&&y>=375&&y<398) { openForm("rename"); return true; }
        if (x>=RIGHT&&x<RIGHT+BUTTON_W&&y>=404&&y<427) { openForm("transfer"); return true; }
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
            ensureVisible();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            selected=Math.max(0,selected-1);
            ensureVisible();
            return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
}
