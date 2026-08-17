package dev.jaysyrk.duelclub.duel;

import dev.jaysyrk.duelclub.kit.Kit;

import java.util.UUID;

public record DuelRequest(UUID sender, UUID target, Kit kit, long expiresAt) {

    public boolean expired() {
        return System.currentTimeMillis() > expiresAt;
    }
}
