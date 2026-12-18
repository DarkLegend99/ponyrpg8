package com.ponyrpg.client;

import com.ponyrpg.data.PlayerRpgData;
import com.ponyrpg.data.RpgCapability;
import net.minecraft.world.entity.player.Player;

/** Тонкая обёртка, чтобы клиентский код не тянул лишние импорты. */
public final class RpgCapabilityHelper {
    private RpgCapabilityHelper() {}

    public static PlayerRpgData get(Player p) {
        return RpgCapability.get(p);
    }
}
