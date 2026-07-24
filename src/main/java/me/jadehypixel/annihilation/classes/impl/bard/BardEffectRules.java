package me.jadehypixel.annihilation.classes.impl.bard;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.potion.PotionEffect;

import java.util.Objects;

final class BardEffectRules {
    private BardEffectRules() {
    }

    static boolean targets(BardSong song, TeamId ownerTeam, TeamId candidateTeam) {
        Objects.requireNonNull(song, "song");
        Objects.requireNonNull(ownerTeam, "ownerTeam");
        if (candidateTeam == null) {
            return false;
        }
        boolean allies = ownerTeam == candidateTeam;
        return song.audience() == BardSong.Audience.ALLIES ? allies : !allies;
    }

    /**
     * The maintained Anni community reference reports that a loop waits for the prior effect to
     * expire. It also avoids replacing stronger effects from potions or other classes.
     */
    static boolean canApply(PotionEffect currentEffect) {
        return currentEffect == null;
    }
}
