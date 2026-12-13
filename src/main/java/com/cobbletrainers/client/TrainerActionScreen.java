package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Small LeafGreen form for a single trainer operation. */
public final class TrainerActionScreen extends Screen {
    private final TrainerAdminScreen parent;
    private final String action, trainerId;
    private TextFieldWidget field;
    private String lastValue = "";

    public TrainerActionScreen(TrainerAdminScreen parent, String action, String trainerId) {
        super(Text.literal("Trainer Action"));
        this.parent = parent;
        this.action = action;
        this.trainerId = trainerId;
        if (action.equals("rename")) lastValue = parent.selectedName();
    }

    @Override protected void init() {
        if (action.equals("transfer")) return;
        int x = width / 2 - 142, y = height / 2 - 34;
        field = new TextFieldWidget(textRenderer, x+12, y+37, 260, 20, Text.literal("Value"));
        field.setMaxLength(action.equals("rename") ? 60 : 64);
        field.setText(lastValue);
        addDrawableChild(field);
        setInitialFocus(field);
    }

    private String titleLabel() {
        return switch(action) {
            case "create" -> "CREATE TRAINER";
            case "duplicate" -> "DUPLICATE TRAINER";
            case "rename" -> "EDIT TRAINER NAME";
            case "import" -> "IMPORT TRAINER";
            case "transfer" -> "IMPORT / EXPORT";
            default -> "TRAINER ACTION";
        };
    }

    private void submit() {
        if (field == null || client == null) return;
        String value = field.getText().trim();
        if (value.isEmpty()) return;
        String id = action.equals("create") || action.equals("import") ? value : trainerId;
        String arg = action.equals("create") || action.equals("import") ? "" : value;
        if (ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction(action, id, arg));
        client.setScreen(parent);
    }

    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int x = width / 2 - 142, y = height / 2 - 34;
        TrainerUiStyle.panel(c, x, y, 284, 100, TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF, TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+280,y+28,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,titleLabel(),x+12,y+12,0xffffffff);
        if (action.equals("transfer")) {
            TrainerUiStyle.text(c,textRenderer,"Select a JSON operation:",x+12,y+36,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,"IMPORT",x+12,y+67,120,22,TrainerUiStyle.LIGHT_LEAF,true);
            TrainerUiStyle.button(c,textRenderer,"EXPORT SELECTED",x+152,y+67,120,22,
                trainerId.isBlank()?TrainerUiStyle.DISABLED:TrainerUiStyle.GOLD,!trainerId.isBlank());
        } else {
            TrainerUiStyle.text(c,textRenderer,
                action.equals("rename") ? "Display name:" : "Trainer ID (lowercase):",
                x+12,y+30,TrainerUiStyle.INK);
            TrainerUiStyle.button(c,textRenderer,"CONFIRM",x+12,y+67,120,22,TrainerUiStyle.LIGHT_LEAF,true);
            TrainerUiStyle.button(c,textRenderer,"CANCEL",x+152,y+67,120,22,TrainerUiStyle.GOLD,true);
        }
        super.render(c,mouseX,mouseY,delta);
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        int x = width/2-142, y = height/2-34;
        if (button==0 && my>=y+67 && my<y+89) {
            if (action.equals("transfer")) {
                if (mx>=x+12 && mx<x+132) {
                    if (client!=null) client.setScreen(new TrainerActionScreen(parent,"import",""));
                    return true;
                }
                if (mx>=x+152 && mx<x+272 && !trainerId.isBlank()) {
                    if (ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))
                        ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction("export",trainerId,""));
                    close(); return true;
                }
            } else {
                if(mx>=x+12 && mx<x+132) {submit();return true;}
                if(mx>=x+152 && mx<x+272) {close();return true;}
            }
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers) {
        if (!action.equals("transfer") && (keyCode==GLFW.GLFW_KEY_ENTER || keyCode==GLFW.GLFW_KEY_KP_ENTER)) {
            submit(); return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }

    @Override public void close() { if(client!=null) client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
