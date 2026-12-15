package com.cobbletrainers.client;

import com.cobbletrainers.TrainerScreenNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.UUID;

/** Paste the UUID from Easy NPC's built-in Copy UUID button. */
public final class TrainerAttachScreen extends Screen {
    private static final int W=380,H=196;
    private final TrainerAdminScreen parent;
    private final String trainerId;
    private TextFieldWidget uuidField;
    private String savedUuid="",error="";
    public TrainerAttachScreen(TrainerAdminScreen parent,String trainerId){
        super(Text.literal("Attach NPC"));this.parent=parent;this.trainerId=trainerId;
    }
    private int x(){return (width-W)/2;}
    private int y(){return (height-H)/2;}
    @Override protected void init(){
        uuidField=new TextFieldWidget(textRenderer,x()+14,y()+77,W-28,21,Text.literal("Easy NPC UUID"));
        uuidField.setMaxLength(36);uuidField.setText(savedUuid);
        addDrawableChild(uuidField);setInitialFocus(uuidField);
    }
    private void submit(String action){
        if(client==null || !ClientPlayNetworking.canSend(TrainerScreenNetworking.ScreenAction.ID))return;
        String uuid=uuidField.getText().trim();
        try{UUID.fromString(uuid);}catch(Exception ex){error="Enter a valid UUID copied from Easy NPC.";return;}
        ClientPlayNetworking.send(new TrainerScreenNetworking.ScreenAction(action,trainerId,uuid));
        client.setScreen(parent);
    }
    @Override public void render(DrawContext c,int mx,int my,float delta){
        int x=x(),y=y();
        TrainerUiStyle.panel(c,x,y,W,H,TrainerUiStyle.DARK_LEAF,TrainerUiStyle.LIGHT_LEAF,TrainerUiStyle.CREAM);
        c.fill(x+4,y+4,x+W-4,y+34,TrainerUiStyle.LEAF);
        TrainerUiStyle.text(c,textRenderer,"ATTACH NPC: "+TrainerUiStyle.fit(textRenderer,trainerId,200),x+13,y+15,0xffffffff);
        TrainerUiStyle.text(c,textRenderer,"Easy NPC > Configuration > Copy UUID, then paste below.",x+14,y+44,TrainerUiStyle.INK);
        TrainerUiStyle.text(c,textRenderer,"NPC UUID",x+14,y+65,TrainerUiStyle.DARK_LEAF);
        TrainerUiStyle.text(c,textRenderer,"NPC must be loaded for initial attachment.",x+14,y+110,TrainerUiStyle.DARK_LEAF);
        if(!error.isEmpty())TrainerUiStyle.text(c,textRenderer,error,x+14,y+127,0xffaf3434);
        TrainerUiStyle.button(c,textRenderer,"ATTACH",x+14,y+154,106,25,TrainerUiStyle.LIGHT_LEAF,true,mx,my);
        TrainerUiStyle.button(c,textRenderer,"DETACH",x+137,y+154,106,25,TrainerUiStyle.GOLD,true,mx,my);
        TrainerUiStyle.button(c,textRenderer,"BACK",x+260,y+154,106,25,TrainerUiStyle.BLUE,true,mx,my);
        if(uuidField!=null)uuidField.render(c,mx,my,delta);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button==0 && my>=y()+154&&my<y()+179){
            if(mx>=x()+14&&mx<x()+120){submit("attach_npc");return true;}
            if(mx>=x()+137&&mx<x()+243){submit("detach_npc");return true;}
            if(mx>=x()+260&&mx<x()+366){close();return true;}
        }
        return super.mouseClicked(mx,my,button);
    }
    @Override public boolean keyPressed(int code,int sc,int mod){
        if(code==GLFW.GLFW_KEY_ENTER||code==GLFW.GLFW_KEY_KP_ENTER){submit("attach_npc");return true;}
        return super.keyPressed(code,sc,mod);
    }
    @Override public void resize(net.minecraft.client.MinecraftClient client,int w,int h){
        if(uuidField!=null)savedUuid=uuidField.getText();super.resize(client,w,h);
    }
    @Override public void close(){if(client!=null)client.setScreen(parent);}
    @Override public boolean shouldPause(){return false;}
}
