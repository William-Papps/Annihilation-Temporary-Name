package me.jadehypixel.annihilation.classes.impl.engineer;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.Location;

/** Builder/Engineer integration without making either ability inspect the other's private state. */
public interface EngineerChargeDefense {
    boolean highlightsEngineerCharge(Location location, TeamId chargeTeam);

    boolean defusesEngineerCharge(
            Location location,
            TeamId chargeTeam,
            boolean dynamite
    );

    static EngineerChargeDefense unavailable() {
        return new EngineerChargeDefense() {
            @Override
            public boolean highlightsEngineerCharge(Location location, TeamId chargeTeam) {
                return false;
            }

            @Override
            public boolean defusesEngineerCharge(
                    Location location,
                    TeamId chargeTeam,
                    boolean dynamite
            ) {
                return false;
            }
        };
    }
}
