package com.ohxi.pvp.bot;

import net.citizensnpcs.api.npc.NPC;
import org.bukkit.Location;

import java.util.UUID;

public final class Bot {
    private final int id;
    private final NPC npc;
    private final String ownerName;
    private final BotLoadout loadout;
    private final Location spawnLocation;
    private UUID entityUuid;
    private long nextAttackAt;

    public Bot(int id, NPC npc, String ownerName, BotLoadout loadout, Location spawnLocation) {
        this.id = id;
        this.npc = npc;
        this.ownerName = ownerName;
        this.loadout = loadout;
        this.spawnLocation = spawnLocation.clone();
    }

    public int getId() { return id; }
    public NPC getNpc() { return npc; }
    public String getOwnerName() { return ownerName; }
    public BotLoadout getLoadout() { return loadout; }
    public Location getSpawnLocation() { return spawnLocation.clone(); }
    public UUID getEntityUuid() { return entityUuid; }
    public void setEntityUuid(UUID entityUuid) { this.entityUuid = entityUuid; }
    public long getNextAttackAt() { return nextAttackAt; }
    public void setNextAttackAt(long nextAttackAt) { this.nextAttackAt = nextAttackAt; }
}
