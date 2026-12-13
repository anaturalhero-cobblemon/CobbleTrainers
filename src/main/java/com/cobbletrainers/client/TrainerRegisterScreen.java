package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Explicit confirmation before triggering Minecraft's full resource reload. */
public final class TrainerRegisterScreen extends Screen {
    private final TrainerAdminScreen parent;
    private final String trainerId;

    public TrainerRegisterScreen(TrainerAdminScreen parent, String trainerId) {
        super(Text.literal("Register Trainer"));
        this.parent = parent;
        this.trainerId = trainerId;
    }

    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int x=width/2-160, y=height/2-64;
        TrainerUiStyle.panel(c,x,y,320,128,TrainerUiStyle.DARK_LEAF,
            TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+316,y+28,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"REGISTER TRAINER",x+13,y+11,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Trainer: "+TrainerUiStyle.fit(textRenderer,trainerId,245),
            x+14,y+37,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"WARNING: Reloads Minecraft server resources,",x+14,y+53,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"including datapacks and trainer definitions.",x+14,y+65,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"Players stay connected; temporary lag is possible.",x+14,y+77,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.button(c,textRenderer,"REGISTER + RELOAD",x+13,y+98,141,22,
            TrainerUiStyle.GOLD,true,mouseX,mouseY);
        TrainerUiStyle.button(c,textRenderer,"CANCEL",x+166,y+98,141,22,
            TrainerUiStyle.BLUE,true,mouseX,mouseY);
        // Deliberately no super.render(): default screen background would blur the modal.
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        int x=width/2-160,y=height/2-64;
        if(button==0&&TrainerUiStyle.hovered(mx,my,x+13,y+98,141,22)) {
            if(client!=null&&ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID)) {
                ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction(
                    "register_trainer",trainerId,""));
            }
            close();
            return true;
        }
        if(button==0&&TrainerUiStyle.hovered(mx,my,x+166,y+98,141,22)) {
            close();return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override public boolean keyPressed(int keyCode,int scanCode,int modifiers) {
        if(keyCode==GLFW.GLFW_KEY_ENTER||keyCode==GLFW.GLFW_KEY_KP_ENTER) return true;
        return super.keyPressed(keyCode,scanCode,modifiers);
    }
    @Override public void close() { if(client!=null) client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
