package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** LeafGreen form; draws its own background so Minecraft never blurs it. */
public final class TrainerActionScreen extends Screen {
    private final TrainerAdminScreen parent;
    private final String action, trainerId;
    private TextFieldWidget idField, nameField;
    private String savedId = "", savedName = "";
    private static final int W = 310, H = 156;

    public TrainerActionScreen(TrainerAdminScreen parent, String action, String trainerId) {
        super(Text.literal("Trainer Action"));
        this.parent = parent;
        this.action = action;
        this.trainerId = trainerId;
        if ("rename".equals(action)) savedName = parent.selectedName();
    }

    private int x() { return (width-W)/2; }
    private int y() { return (height-H)/2; }

    @Override protected void init() {
        int x=x(), y=y();
        if (!"rename".equals(action)) {
            idField = new TextFieldWidget(textRenderer,x+14,y+52,W-28,20,Text.literal("Trainer ID"));
            idField.setMaxLength(64);
            idField.setText(savedId);
            addDrawableChild(idField);
            setInitialFocus(idField);
        }
        if ("create".equals(action) || "rename".equals(action)) {
            int fy="create".equals(action)?y+94:y+62;
            nameField=new TextFieldWidget(textRenderer,x+14,fy,W-28,20,Text.literal("Display name"));
            nameField.setMaxLength(60);
            nameField.setText(savedName);
            addDrawableChild(nameField);
            if (idField == null) setInitialFocus(nameField);
        }
    }

    private String heading() {
        return switch(action) {
            case "create" -> "CREATE TRAINER";
            case "duplicate" -> "DUPLICATE TRAINER";
            case "rename" -> "TRAINER DETAIL";
            case "import" -> "IMPORT TRAINER";
            default -> "TRAINER ACTION";
        };
    }

    private void submit() {
        if (client==null) return;
        String typedId=idField==null?"":idField.getText().trim();
        String typedName=nameField==null?"":nameField.getText().trim();
        String id="create".equals(action)||"import".equals(action)?typedId:trainerId;
        String value=switch(action) {
            case "create", "rename" -> typedName;
            case "duplicate" -> typedId;
            default -> "";
        };
        if (id.isBlank() || ("create".equals(action) || "duplicate".equals(action)) && value.isBlank()
                || "rename".equals(action) && value.isBlank()) return;
        if (ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID)) {
            ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction(action,id,value));
            client.setScreen(parent);
        }
    }

    @Override public void render(DrawContext c,int mouseX,int mouseY,float delta) {
        // Do not call super.render: vanilla renders its blur layer after our panel.
        int x=x(),y=y();
        TrainerUiStyle.panel(c,x,y,W,H,TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+W-4,y+30,TrainerUiStyle.LEAF);
        c.drawText(textRenderer,Text.literal(heading()).formatted(net.minecraft.util.Formatting.BOLD),
            x+14,y+13,0xffffffff,false);
        if (idField!=null) {
            TrainerUiStyle.text(c,textRenderer,
                "create".equals(action)?"JSON ID / file name (lowercase):":"New trainer ID (lowercase):",
                x+14,y+40,TrainerUiStyle.INK);
        }
        if (nameField!=null) {
            TrainerUiStyle.text(c,textRenderer,"Trainer display name:",x+14,
                "create".equals(action)?y+82:y+50,TrainerUiStyle.INK);
        }
        int by=y+128;
        TrainerUiStyle.button(c,textRenderer,"CONFIRM",x+14,by,130,21,
            TrainerUiStyle.LIGHT_LEAF,true,mouseX,mouseY);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",x+W-144,by,130,21,
            TrainerUiStyle.GOLD,true,mouseX,mouseY);
        if(idField!=null)idField.render(c,mouseX,mouseY,delta);
        if(nameField!=null)nameField.render(c,mouseX,mouseY,delta);
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button==0 && my>=y()+128 && my<y()+149) {
            if(mx>=x()+14 && mx<x()+144) {submit();return true;}
            if(mx>=x()+W-144 && mx<x()+W-14) {close();return true;}
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers) {
        // Let focused text inputs handle keys first, including editing shortcuts.
        if (keyCode==GLFW.GLFW_KEY_ENTER || keyCode==GLFW.GLFW_KEY_KP_ENTER) {
            submit();return true;
        }
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
    @Override public void resize(net.minecraft.client.MinecraftClient client,int width,int height) {
        if(idField!=null)savedId=idField.getText();
        if(nameField!=null)savedName=nameField.getText();
        super.resize(client,width,height);
    }
    @Override public void close() {if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause() {return false;}
}
