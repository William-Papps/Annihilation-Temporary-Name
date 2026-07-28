package me.jadehypixel.annihilation.boss.item;

import org.bukkit.event.Listener;

import java.util.List;

/** Owns special-item listeners and every task/entity/block cleanup boundary. */
public final class BossItemRuntime implements AutoCloseable {
    private final SpecialItemContext context;
    private final ArmorPassiveService armor;
    private final CustomProjectileService projectiles;
    private final CustomBowService bows;
    private final TemporaryBlockService temporaryBlocks;
    private final EquipmentActiveService equipment;
    private final List<Listener> listeners;

    public BossItemRuntime(SpecialItemContext context) {
        this.context = context;
        armor = new ArmorPassiveService(context);
        projectiles = new CustomProjectileService(context);
        bows = new CustomBowService(context, projectiles);
        temporaryBlocks = new TemporaryBlockService(context);
        equipment = new EquipmentActiveService(context);
        listeners = List.of(
                armor,
                new MeleeProcService(context),
                projectiles,
                bows,
                temporaryBlocks,
                new ActiveItemService(context),
                equipment,
                new ResourceItemService(context),
                new PotionSafetyService(context),
                new PortableAnvilService(context));
    }

    public List<Listener> listeners() {
        return listeners;
    }

    public void clearMatch() {
        context.cooldowns().clearMatch();
        bows.clearMatch();
        projectiles.clearMatch();
        temporaryBlocks.clearMatch();
        equipment.clearMatch();
    }

    @Override
    public void close() {
        clearMatch();
        armor.close();
        projectiles.close();
        temporaryBlocks.close();
        equipment.close();
    }
}
