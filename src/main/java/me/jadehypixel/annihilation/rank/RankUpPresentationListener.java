package me.jadehypixel.annihilation.rank;

import me.jadehypixel.annihilation.presentation.MessageContext;
import me.jadehypixel.annihilation.presentation.MessageService;
import me.jadehypixel.annihilation.rank.event.PlayerRankUpEvent;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

public final class RankUpPresentationListener implements Listener {
    private final Supplier<RankProgressionSettings> settings;
    private final Supplier<MessageService> messages;
    private final Function<java.util.UUID, String> names;

    public RankUpPresentationListener(
            Supplier<RankProgressionSettings> settings,
            Supplier<MessageService> messages,
            Function<java.util.UUID, String> names
    ) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.names = Objects.requireNonNull(names, "names");
    }

    @EventHandler
    public void onRankUp(PlayerRankUpEvent event) {
        RankProgressionSettings current = settings.get();
        MessageContext context = MessageContext.builder()
                .text("player", names.apply(event.playerId()))
                .text("old_rank", event.previousRank().displayName())
                .text("new_rank", event.newRank().displayName())
                .build();
        Player player = Bukkit.getPlayer(event.playerId());
        if (player != null) {
            messages.get().send(player, "rank.rank-up-private", context);
            Optional.ofNullable(Registry.SOUNDS.get(
                            net.kyori.adventure.key.Key.key(current.rankUpSound())))
                    .ifPresent(sound -> player.playSound(
                            player.getLocation(), sound,
                            current.rankUpSoundVolume(), current.rankUpSoundPitch()));
            if (current.rankUpTitle()) {
                player.showTitle(net.kyori.adventure.title.Title.title(
                        messages.get().component("rank.rank-up-title"),
                        messages.get().component("rank.rank-up-subtitle", context)));
            }
        }
        if (shouldAnnounce(current, event.newRank())) {
            Bukkit.broadcast(messages.get().component(
                    event.newRank() == RankDefinition.ANNIHILATOR
                            ? "rank.annihilator-global"
                            : "rank.main-rank-global",
                    context));
        }
    }

    private static boolean shouldAnnounce(
            RankProgressionSettings settings, RankDefinition rank) {
        if (rank == RankDefinition.ANNIHILATOR) {
            return settings.announceAnnihilator();
        }
        if (!rank.isMainRankPromotion()) {
            return false;
        }
        return switch (rank.family()) {
            case "Master" -> settings.announceMasterMainRanks();
            case "Grandmaster" -> settings.announceGrandmasterMainRanks();
            case "Ascendant" -> settings.announceAscendantMainRanks();
            default -> false;
        };
    }
}
