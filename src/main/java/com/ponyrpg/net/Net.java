package com.ponyrpg.net;

import com.ponyrpg.PonyRpgMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private Net() {}

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PonyRpgMod.MODID, "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static int nextId = 0;

    public static void init() {
        CHANNEL.registerMessage(nextId++, Packets.SyncPlayer.class, Packets.SyncPlayer::encode, Packets.SyncPlayer::decode, Packets.SyncPlayer::handle);
        CHANNEL.registerMessage(nextId++, Packets.SeenPlayersMsg.class, Packets.SeenPlayersMsg::encode, Packets.SeenPlayersMsg::decode, Packets.SeenPlayersMsg::handle);
        CHANNEL.registerMessage(nextId++, Packets.CreateCharacter.class, Packets.CreateCharacter::encode, Packets.CreateCharacter::decode, Packets.CreateCharacter::handle);
        CHANNEL.registerMessage(nextId++, Packets.Action.class, Packets.Action::encode, Packets.Action::decode, Packets.Action::handle);
        CHANNEL.registerMessage(nextId++, Packets.Flight.class, Packets.Flight::encode, Packets.Flight::decode, Packets.Flight::handle);
        CHANNEL.registerMessage(nextId++, Packets.ChangeForm.class, Packets.ChangeForm::encode, Packets.ChangeForm::decode, Packets.ChangeForm::handle);
        CHANNEL.registerMessage(nextId++, Packets.Dialog.class, Packets.Dialog::encode, Packets.Dialog::decode, Packets.Dialog::handle);
        CHANNEL.registerMessage(nextId++, Packets.WitchPotion.class, Packets.WitchPotion::encode, Packets.WitchPotion::decode, Packets.WitchPotion::handle);
        CHANNEL.registerMessage(nextId++, Packets.SoundSense.class, Packets.SoundSense::encode, Packets.SoundSense::decode, Packets.SoundSense::handle);
    }

    public static void sendToServer(Object msg) {
        CHANNEL.sendToServer(msg);
    }

    public static void sendTo(ServerPlayer player, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), msg);
    }

    /** Сам игрок (всегда) + все, кто его видит. */
    public static void sendToTrackingAndSelf(Player player, Object msg) {
        if (player instanceof ServerPlayer sp) sendTo(sp, msg);
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), msg);
    }
}
