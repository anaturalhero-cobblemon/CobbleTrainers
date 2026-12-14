package com.cobbletrainers.client;
import com.cobbletrainers.TrainerScreenNetworking;
import com.cobbletrainers.TrainerScreenNetworking.ScreenSnapshot;
import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class TrainerClient implements ClientModInitializer {
    private static final Gson GSON = new Gson();
    @Override public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(TrainerScreenNetworking.SpeciesBatch.ID,
            (packet, context) -> context.client().execute(() -> TrainerSpeciesClient.receive(packet.json())));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
            (handler, client) -> TrainerSpeciesClient.reset());

        ClientPlayNetworking.registerGlobalReceiver(TrainerScreenNetworking.EditorSaveResult.ID,
            (packet,context)->context.client().execute(()->{
                if(context.client().currentScreen instanceof TrainerEditorScreen editor)
                    editor.onSaveResult(packet.success(),packet.hash(),packet.message());
                else if(context.client().currentScreen instanceof TrainerTeamOverviewScreen overview)
                    overview.onSaveResult(packet.success(),packet.hash(),packet.message());
            }));
        ClientPlayNetworking.registerGlobalReceiver(TrainerScreenNetworking.EditorData.ID,
            (packet, context) -> context.client().execute(() -> {
                if(context.client().currentScreen instanceof TrainerAdminScreen parent)
                    context.client().setScreen("pokemon".equals(packet.mode())
                        ? new TrainerTeamOverviewScreen(parent,packet.id(),packet.json(),packet.hash())
                        : new TrainerEditorScreen(parent,packet.mode(),packet.id(),packet.json(),packet.hash()));
            }));
        ClientPlayNetworking.registerGlobalReceiver(TrainerScreenNetworking.ScreenData.ID,(packet,context)->{
            ScreenSnapshot snapshot;
            try { snapshot=GSON.fromJson(packet.json(),ScreenSnapshot.class); }
            catch(RuntimeException e){return;}
            if(snapshot==null||snapshot.trainers()==null)return;
            context.client().execute(()->{
                if(context.client().currentScreen instanceof TrainerAdminScreen screen)screen.update(snapshot);
                else if(snapshot.open())context.client().setScreen(new TrainerAdminScreen(snapshot));
            });
        });
    }
}
