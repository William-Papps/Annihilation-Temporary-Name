package me.jadehypixel.annihilation.classes.impl.riftwalker;

import me.jadehypixel.annihilation.classes.ClassEnvironment;
import me.jadehypixel.annihilation.classes.OfficialClassIds;
import me.jadehypixel.annihilation.classes.cooldown.CooldownKey;
import me.jadehypixel.annihilation.classes.cooldown.CooldownScope;
import me.jadehypixel.annihilation.classes.item.ClassItemId;
import me.jadehypixel.annihilation.classes.scheduler.ScheduledTask;
import me.jadehypixel.annihilation.team.TeamId;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

final class RiftWalkerAbility implements Listener {
    private static final String COOLDOWN_ID = "rift";
    private static final int MENU_SIZE = 54;
    private static final int PAGE_CAPACITY = 45;
    private static final int PREVIOUS_SLOT = 45;
    private static final int INFO_SLOT = 49;
    private static final int NEXT_SLOT = 53;

    private final ClassEnvironment environment;
    private final RiftWalkerSettings settings;
    private final ClassItemId riftItemId;
    private final RiftDestinationResolver destinations;
    private final Map<UUID, RiftSession> sessions = new HashMap<>();

    RiftWalkerAbility(
            ClassEnvironment environment,
            RiftWalkerSettings settings,
            ClassItemId riftItemId,
            RiftLandingResolver landingResolver
    ) {
        this.environment = Objects.requireNonNull(environment, "environment");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.riftItemId = Objects.requireNonNull(riftItemId, "riftItemId");
        this.destinations = new RiftDestinationResolver(
                environment, settings, Objects.requireNonNull(landingResolver, "landingResolver"));
    }

    void onUnequip(UUID playerId) {
        cancel(playerId, null);
        Player player = environment.plugin().getServer().getPlayer(playerId);
        if (player != null && ownsOpenRiftMenu(player, playerId)) {
            player.closeInventory();
        }
    }

    void onRoundEnd() {
        for (UUID playerId : new ArrayList<>(sessions.keySet())) {
            cancel(playerId, null);
        }
        for (Player player : environment.plugin().getServer().getOnlinePlayers()) {
            if (ownsOpenRiftMenu(player, null)) {
                player.closeInventory();
            }
        }
        environment.cooldowns().clear(OfficialClassIds.RIFT_WALKER);
    }

    boolean startRift(Player caster, RiftDestination destination) {
        UUID casterId = caster.getUniqueId();
        if (!environment.activeClassGuard().isActive(caster, OfficialClassIds.RIFT_WALKER)
                || sessions.containsKey(casterId)) {
            return false;
        }
        CooldownKey cooldown = cooldownKey(casterId);
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    caster, "Open Rift", environment.cooldowns().remaining(cooldown));
            return false;
        }
        RiftDestinationResult resolved = destinations.resolve(caster, destination);
        if (!resolved.successful()) {
            caster.sendActionBar(Component.text(
                    resolved.failure().message(), NamedTextColor.RED));
            return false;
        }

        caster.closeInventory();
        RiftSession session = new RiftSession(
                destination,
                caster.getLocation().clone(),
                settings.channelTicks());
        sessions.put(casterId, session);
        session.task = environment.scheduler().runRepeating(
                1L, 1L, () -> tick(casterId));
        announceCountdown(caster, resolved.target().orElse(null), secondsRemaining(session));
        spawnRiftParticles(session.origin);
        return true;
    }

    boolean hasSession(UUID playerId) {
        return sessions.containsKey(playerId);
    }

    int sessionCount() {
        return sessions.size();
    }

    Duration cooldownRemaining(UUID playerId) {
        return environment.cooldowns().remaining(cooldownKey(playerId));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRiftItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !environment.activeClassGuard().isActive(
                event.getPlayer(), OfficialClassIds.RIFT_WALKER)
                || !environment.itemTagger().is(event.getItem(), riftItemId)) {
            return;
        }
        Action action = event.getAction();
        if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            event.setCancelled(true);
            cancel(event.getPlayer().getUniqueId(), "Rift canceled.");
            return;
        }
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (sessions.containsKey(player.getUniqueId())) {
            player.sendActionBar(Component.text(
                    "A rift is already opening.", NamedTextColor.YELLOW));
            return;
        }
        CooldownKey cooldown = cooldownKey(player.getUniqueId());
        if (!environment.cooldowns().isReady(cooldown)) {
            environment.cooldownDisplay().show(
                    player, "Open Rift", environment.cooldowns().remaining(cooldown));
            return;
        }
        openMenu(player, 0);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof RiftWalkerMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)
                || !holder.ownerId().equals(player.getUniqueId())) {
            return;
        }
        int rawSlot = event.getRawSlot();
        if (rawSlot < 0 || rawSlot >= MENU_SIZE) {
            return;
        }
        if (rawSlot == PREVIOUS_SLOT && holder.page() > 0) {
            openMenu(player, holder.page() - 1);
            return;
        }
        if (rawSlot == NEXT_SLOT && holder.page() + 1 < holder.pageCount()) {
            openMenu(player, holder.page() + 1);
            return;
        }
        RiftDestination destination = holder.destinations().get(rawSlot);
        if (destination != null) {
            startRift(player, destination);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof RiftWalkerMenuHolder) {
            event.setCancelled(true);
        }
    }

    private void tick(UUID casterId) {
        RiftSession session = sessions.get(casterId);
        if (session == null) {
            return;
        }
        Player caster = environment.plugin().getServer().getPlayer(casterId);
        if (caster == null || !caster.isOnline() || !caster.isValid() || caster.isDead()
                || !environment.activeClassGuard().isActive(
                caster, OfficialClassIds.RIFT_WALKER)) {
            cancel(casterId, null);
            return;
        }
        if (!RiftWalkerRules.isInsideRift(
                session.origin, caster.getLocation(), settings.riftRadius())) {
            cancel(casterId, "You left the rift area.");
            return;
        }
        RiftDestinationResult resolved = destinations.resolve(caster, session.destination);
        if (!resolved.successful()) {
            cancel(casterId, resolved.failure().message());
            return;
        }

        session.remainingTicks--;
        if (session.remainingTicks <= 0) {
            complete(caster, session, resolved.location());
            return;
        }
        int elapsedTicks = settings.channelTicks() - session.remainingTicks;
        if (elapsedTicks % settings.particlePeriodTicks() == 0) {
            spawnRiftParticles(session.origin);
        }
        if (session.remainingTicks % 20 == 0) {
            announceCountdown(
                    caster, resolved.target().orElse(null), secondsRemaining(session));
        }
    }

    private void complete(Player caster, RiftSession session, Location destination) {
        sessions.remove(caster.getUniqueId(), session);
        if (session.task != null) {
            session.task.cancel();
        }
        List<Player> travelers = travelers(caster, session.origin);
        if (!caster.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
            caster.sendActionBar(Component.text(
                    "The rift destination rejected the teleport.", NamedTextColor.RED));
            return;
        }
        int transported = 1;
        applyArrival(caster);
        for (Player traveler : travelers) {
            if (traveler.teleport(destination, PlayerTeleportEvent.TeleportCause.PLUGIN)) {
                applyArrival(traveler);
                transported++;
            }
        }
        environment.cooldowns().start(
                cooldownKey(caster.getUniqueId()),
                RiftWalkerRules.cooldown(settings.cooldownPerTraveler(), transported));
        caster.sendActionBar(Component.text(
                "Rift complete: " + transported + " traveler"
                        + (transported == 1 ? "" : "s") + ".",
                NamedTextColor.GREEN));
    }

    private List<Player> travelers(Player caster, Location origin) {
        return environment.plugin().getServer().getOnlinePlayers().stream()
                .map(Player.class::cast)
                .filter(candidate -> !candidate.equals(caster))
                .filter(Player::isOnline)
                .filter(Player::isValid)
                .filter(candidate -> !candidate.isDead())
                .filter(Player::isSneaking)
                .filter(candidate -> environment.teams().areAllies(
                        caster.getUniqueId(), candidate.getUniqueId()))
                .filter(candidate -> RiftWalkerRules.isInsideRift(
                        origin, candidate.getLocation(), settings.riftRadius()))
                .sorted(Comparator
                        .comparingDouble((Player candidate) ->
                                origin.distanceSquared(candidate.getLocation()))
                        .thenComparing(Player::getName, String.CASE_INSENSITIVE_ORDER))
                .limit(Math.max(0, settings.maximumTravelers() - 1L))
                .toList();
    }

    private void applyArrival(Player traveler) {
        traveler.setFallDistance(0.0F);
        traveler.addPotionEffect(new PotionEffect(
                PotionEffectType.WEAKNESS,
                settings.weaknessTicks(),
                settings.weaknessAmplifier(),
                false,
                true,
                true));
    }

    private void cancel(UUID casterId, String message) {
        RiftSession session = sessions.remove(casterId);
        if (session == null) {
            return;
        }
        if (session.task != null) {
            session.task.cancel();
        }
        if (message != null) {
            Player caster = environment.plugin().getServer().getPlayer(casterId);
            if (caster != null) {
                caster.sendActionBar(Component.text(message, NamedTextColor.RED));
            }
        }
    }

    private void openMenu(Player player, int requestedPage) {
        List<RiftDestination> all = destinations.available(player);
        if (all.isEmpty()) {
            player.sendActionBar(Component.text(
                    "No rift destinations are available.", NamedTextColor.RED));
            return;
        }
        int pageCount = Math.max(1, (all.size() + PAGE_CAPACITY - 1) / PAGE_CAPACITY);
        int page = Math.max(0, Math.min(requestedPage, pageCount - 1));
        int from = page * PAGE_CAPACITY;
        int to = Math.min(from + PAGE_CAPACITY, all.size());
        Map<Integer, RiftDestination> slots = new LinkedHashMap<>();
        for (int index = from; index < to; index++) {
            slots.put(index - from, all.get(index));
        }
        RiftWalkerMenuHolder holder = new RiftWalkerMenuHolder(
                player.getUniqueId(), page, pageCount, slots);
        Inventory inventory = environment.menus().openChest(
                player,
                holder,
                MENU_SIZE,
                Component.text("Open Rift", NamedTextColor.DARK_GREEN));
        slots.forEach((slot, destination) -> inventory.setItem(
                slot, menuItem(player, destination)));
        if (page > 0) {
            inventory.setItem(PREVIOUS_SLOT, simpleItem(
                    Material.ARROW, "Previous Page", NamedTextColor.YELLOW, List.of()));
        }
        inventory.setItem(INFO_SLOT, simpleItem(
                Material.BLAZE_ROD,
                "Rift Destinations",
                NamedTextColor.GREEN,
                List.of("Page " + (page + 1) + " of " + pageCount)));
        if (page + 1 < pageCount) {
            inventory.setItem(NEXT_SLOT, simpleItem(
                    Material.ARROW, "Next Page", NamedTextColor.YELLOW, List.of()));
        }
    }

    private ItemStack menuItem(Player caster, RiftDestination destination) {
        return switch (destination.type()) {
            case BASE -> simpleItem(
                    Material.RED_BED,
                    "Return to " + teamName(destination.teamId()) + " Base",
                    teamColor(destination.teamId()),
                    List.of("Click to open a 10-second rift."));
            case ENEMY_LAND -> simpleItem(
                    teamWool(destination.teamId()),
                    teamName(destination.teamId()) + " Territory",
                    teamColor(destination.teamId()),
                    List.of("Travel to safe land near this enemy base."));
            case PLAYER -> playerItem(caster, destination.playerId());
        };
    }

    private ItemStack playerItem(Player caster, UUID playerId) {
        Player target = environment.plugin().getServer().getPlayer(playerId);
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        String name = target == null ? "Unavailable teammate" : target.getName();
        if (target != null) {
            meta.setOwningPlayer(target);
        }
        meta.displayName(Component.text(name, NamedTextColor.GREEN)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        if (target != null) {
            lore.add(lore("Distance: " + distance(caster.getLocation(), target.getLocation())));
        }
        lore.add(lore("Click to open a 10-second rift."));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private void announceCountdown(Player caster, Player target, int seconds) {
        if (seconds <= 0) {
            return;
        }
        caster.sendActionBar(Component.text(
                "Rift opens in " + seconds + "s", NamedTextColor.GREEN));
        if (target != null) {
            target.sendMessage(Component.text(
                    caster.getName() + " is opening a rift to you: " + seconds + "s",
                    NamedTextColor.GREEN));
        }
    }

    private void spawnRiftParticles(Location origin) {
        if (origin.getWorld() == null) {
            return;
        }
        int points = 24;
        for (int point = 0; point < points; point++) {
            double angle = Math.PI * 2.0D * point / points;
            Location particle = origin.clone().add(
                    Math.cos(angle) * settings.riftRadius(),
                    0.1D,
                    Math.sin(angle) * settings.riftRadius());
            origin.getWorld().spawnParticle(
                    Particle.HAPPY_VILLAGER, particle, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static ItemStack simpleItem(
            Material material,
            String name,
            NamedTextColor color,
            List<String> loreLines
    ) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, color)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(loreLines.stream().map(RiftWalkerAbility::lore).toList());
        item.setItemMeta(meta);
        return item;
    }

    private static Component lore(String text) {
        return Component.text(text, NamedTextColor.GRAY)
                .decoration(TextDecoration.ITALIC, false);
    }

    private static Material teamWool(TeamId teamId) {
        return switch (teamId) {
            case RED -> Material.RED_WOOL;
            case BLUE -> Material.BLUE_WOOL;
            case YELLOW -> Material.YELLOW_WOOL;
            case GREEN -> Material.GREEN_WOOL;
        };
    }

    private static NamedTextColor teamColor(TeamId teamId) {
        return switch (teamId) {
            case RED -> NamedTextColor.RED;
            case BLUE -> NamedTextColor.BLUE;
            case YELLOW -> NamedTextColor.YELLOW;
            case GREEN -> NamedTextColor.GREEN;
        };
    }

    private static String teamName(TeamId teamId) {
        String lower = teamId.name().toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static String distance(Location first, Location second) {
        if (!Objects.equals(first.getWorld(), second.getWorld())) {
            return "another world";
        }
        return Math.round(Math.sqrt(first.distanceSquared(second))) + "m";
    }

    private static int secondsRemaining(RiftSession session) {
        return Math.max(1, (session.remainingTicks + 19) / 20);
    }

    private static CooldownKey cooldownKey(UUID playerId) {
        return new CooldownKey(
                OfficialClassIds.RIFT_WALKER,
                COOLDOWN_ID,
                CooldownScope.PLAYER,
                playerId.toString());
    }

    private static boolean ownsOpenRiftMenu(Player player, UUID expectedOwner) {
        Inventory top = player.getOpenInventory().getTopInventory();
        if (top == null || !(top.getHolder() instanceof RiftWalkerMenuHolder holder)) {
            return false;
        }
        return expectedOwner == null || holder.ownerId().equals(expectedOwner);
    }

    private static final class RiftSession {
        private final RiftDestination destination;
        private final Location origin;
        private int remainingTicks;
        private ScheduledTask task;

        private RiftSession(
                RiftDestination destination,
                Location origin,
                int remainingTicks
        ) {
            this.destination = Objects.requireNonNull(destination, "destination");
            this.origin = Objects.requireNonNull(origin, "origin").clone();
            this.remainingTicks = remainingTicks;
        }
    }
}
