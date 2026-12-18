package com.ponyrpg.data;

import net.minecraft.network.chat.Component;

/** Варианты реплик в диалоге с торговцами/жителями. Открываются по харизме. */
public enum DialogOption {
    GREET("greet", 0, 600, 2),
    RUMORS("rumors", 5, 3600, 4),
    DISCOUNT("discount", 10, 24000, 8),
    FAVOR("favor", 15, 12000, 10),
    SECRET("secret", 20, 72000, 15);

    public final String id;
    public final int minCharisma;
    public final int cooldown;
    public final int xp;

    DialogOption(String id, int minCharisma, int cooldown, int xp) {
        this.id = id;
        this.minCharisma = minCharisma;
        this.cooldown = cooldown;
        this.xp = xp;
    }

    public Component text() { return Component.translatable("dialog.ponyrpg.option." + id); }
}
