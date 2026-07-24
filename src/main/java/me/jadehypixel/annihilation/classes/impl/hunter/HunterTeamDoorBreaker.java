package me.jadehypixel.annihilation.classes.impl.hunter;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/** Integration seam for the match-owned Team Door system, which is outside class ownership. */
@FunctionalInterface
interface HunterTeamDoorBreaker {
    boolean tryBreakEnemyDoor(Player hunter, Block obstruction);

    static HunterTeamDoorBreaker unavailable() {
        return (hunter, obstruction) -> false;
    }
}
