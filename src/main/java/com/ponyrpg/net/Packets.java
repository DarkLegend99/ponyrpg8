package com.ponyrpg.net;

import com.ponyrpg.client.ClientHooks;
import com.ponyrpg.server.ServerLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/** Все сетевые пакеты мода. */
public final class Packets {
    private Packets() {}

    private static void serverWork(Supplier<NetworkEvent.Context> ctx, java.util.function.Consumer<ServerPlayer> action) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer p = c.getSender();
            if (p != null) action.accept(p);
        });
        c.setPacketHandled(true);
    }

    // ===================== S2C: данные игрока =====================
    public static final class SyncPlayer {
        public final UUID id;
        public final CompoundTag tag;

        public SyncPlayer(UUID id, CompoundTag tag) {
            this.id = id;
            this.tag = tag;
        }

        public static void encode(SyncPlayer m, FriendlyByteBuf b) {
            b.writeUUID(m.id);
            b.writeNbt(m.tag);
        }

        public static SyncPlayer decode(FriendlyByteBuf b) {
            UUID id = b.readUUID();
            CompoundTag tag = b.readNbt();
            return new SyncPlayer(id, tag == null ? new CompoundTag() : tag);
        }

        public static void handle(SyncPlayer m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.handleSync(m.id, m.tag)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ===================== S2C: список игроков мира =====================
    public static final class SeenPlayersMsg {
        public final Map<UUID, String> players;

        public SeenPlayersMsg(Map<UUID, String> players) {
            this.players = players;
        }

        public static void encode(SeenPlayersMsg m, FriendlyByteBuf b) {
            b.writeVarInt(m.players.size());
            for (Map.Entry<UUID, String> e : m.players.entrySet()) {
                b.writeUUID(e.getKey());
                b.writeUtf(e.getValue(), 64);
            }
        }

        public static SeenPlayersMsg decode(FriendlyByteBuf b) {
            int n = b.readVarInt();
            Map<UUID, String> map = new LinkedHashMap<>();
            for (int i = 0; i < n; i++) map.put(b.readUUID(), b.readUtf(64));
            return new SeenPlayersMsg(map);
        }

        public static void handle(SeenPlayersMsg m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.handleSeenPlayers(m.players)));
            ctx.get().setPacketHandled(true);
        }
    }

    // ===================== C2S: создание персонажа =====================
    public static final class CreateCharacter {
        public final int race, gender, coat, mane, accent, eyes, maneStyle, tailStyle, eyeStyle, mark, accessory;

        public CreateCharacter(int race, int gender, int coat, int mane, int accent, int eyes,
                               int maneStyle, int tailStyle, int eyeStyle, int mark, int accessory) {
            this.race = race;
            this.gender = gender;
            this.coat = coat;
            this.mane = mane;
            this.accent = accent;
            this.eyes = eyes;
            this.maneStyle = maneStyle;
            this.tailStyle = tailStyle;
            this.eyeStyle = eyeStyle;
            this.mark = mark;
            this.accessory = accessory;
        }

        public static void encode(CreateCharacter m, FriendlyByteBuf b) {
            b.writeVarInt(m.race);
            b.writeVarInt(m.gender);
            b.writeInt(m.coat);
            b.writeInt(m.mane);
            b.writeInt(m.accent);
            b.writeInt(m.eyes);
            b.writeVarInt(m.maneStyle);
            b.writeVarInt(m.tailStyle);
            b.writeVarInt(m.eyeStyle);
            b.writeVarInt(m.mark);
            b.writeVarInt(m.accessory);
        }

        public static CreateCharacter decode(FriendlyByteBuf b) {
            return new CreateCharacter(b.readVarInt(), b.readVarInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt(),
                    b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
        }

        public static void handle(CreateCharacter m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.createCharacter(p, m));
        }
    }

    // ===================== C2S: действия =====================
    public static final class Action {
        public static final int CAST = 0, CYCLE_SPELL = 1, KIRIN_RAGE = 2;
        public final int action;

        public Action(int action) {
            this.action = action;
        }

        public static void encode(Action m, FriendlyByteBuf b) { b.writeVarInt(m.action); }

        public static Action decode(FriendlyByteBuf b) { return new Action(b.readVarInt()); }

        public static void handle(Action m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.handleAction(p, m.action));
        }
    }

    // ===================== C2S: состояние полёта =====================
    public static final class Flight {
        public final boolean active;

        public Flight(boolean active) {
            this.active = active;
        }

        public static void encode(Flight m, FriendlyByteBuf b) { b.writeBoolean(m.active); }

        public static Flight decode(FriendlyByteBuf b) { return new Flight(b.readBoolean()); }

        public static void handle(Flight m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.setFlying(p, m.active));
        }
    }

    // ===================== C2S: смена облика =====================
    public static final class ChangeForm {
        public final String form;

        public ChangeForm(String form) {
            this.form = form;
        }

        public static void encode(ChangeForm m, FriendlyByteBuf b) { b.writeUtf(m.form, 128); }

        public static ChangeForm decode(FriendlyByteBuf b) { return new ChangeForm(b.readUtf(128)); }

        public static void handle(ChangeForm m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.changeForm(p, m.form));
        }
    }

    // ===================== C2S: выбор в диалоге =====================
    public static final class Dialog {
        public final int entityId, option;

        public Dialog(int entityId, int option) {
            this.entityId = entityId;
            this.option = option;
        }

        public static void encode(Dialog m, FriendlyByteBuf b) {
            b.writeVarInt(m.entityId);
            b.writeVarInt(m.option);
        }

        public static Dialog decode(FriendlyByteBuf b) { return new Dialog(b.readVarInt(), b.readVarInt()); }

        public static void handle(Dialog m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.dialog(p, m.entityId, m.option));
        }
    }

    // ===================== C2S: выбор зелья ведьмы =====================
    public static final class WitchPotion {
        public final int index;

        public WitchPotion(int index) {
            this.index = index;
        }

        public static void encode(WitchPotion m, FriendlyByteBuf b) { b.writeVarInt(m.index); }

        public static WitchPotion decode(FriendlyByteBuf b) { return new WitchPotion(b.readVarInt()); }

        public static void handle(WitchPotion m, Supplier<NetworkEvent.Context> ctx) {
            serverWork(ctx, p -> ServerLogic.setWitchPotion(p, m.index));
        }
    }

    // ===================== S2C: кто «шумит» рядом (облик хранителя) =====================
    public static final class SoundSense {
        public final int[] ids;

        public SoundSense(int[] ids) {
            this.ids = ids;
        }

        public static void encode(SoundSense m, FriendlyByteBuf b) { b.writeVarIntArray(m.ids); }

        public static SoundSense decode(FriendlyByteBuf b) { return new SoundSense(b.readVarIntArray()); }

        public static void handle(SoundSense m, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.handleSoundSense(m.ids)));
            ctx.get().setPacketHandled(true);
        }
    }
}
