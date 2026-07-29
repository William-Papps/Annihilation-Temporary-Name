package me.jadehypixel.annihilation.lobby.hostedui;

import me.jadehypixel.annihilation.team.TeamId;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Explicit lifecycle-managed state for one open Hosted inventory. */
public final class HostedGuiSession {
    private final UUID viewerId;
    private final HostedGuiType guiType;
    private final HostedGuiScope scope;
    private final InventoryHolder inventoryHolder;
    private Inventory inventory;
    private final RefreshHandler refreshHandler;
    private final Instant openedAt;
    private int page;
    private TeamId selectedTeam;
    private String filter;
    private long renderedRevision;
    private Instant lastRefreshAt;

    public HostedGuiSession(
            UUID viewerId,
            HostedGuiType guiType,
            HostedGuiScope scope,
            Inventory inventory,
            int page,
            TeamId selectedTeam,
            String filter,
            long renderedRevision,
            Instant openedAt,
            RefreshHandler refreshHandler
    ) {
        this.viewerId = Objects.requireNonNull(viewerId, "viewerId");
        this.guiType = Objects.requireNonNull(guiType, "guiType");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.inventory = Objects.requireNonNull(inventory, "inventory");
        this.inventoryHolder = inventory.getHolder();
        if (page < 0) {
            throw new IllegalArgumentException("page cannot be negative");
        }
        this.page = page;
        this.selectedTeam = selectedTeam;
        this.filter = Objects.requireNonNullElse(filter, "");
        if (renderedRevision < 0L) {
            throw new IllegalArgumentException(
                    "renderedRevision cannot be negative");
        }
        this.renderedRevision = renderedRevision;
        this.openedAt = Objects.requireNonNull(openedAt, "openedAt");
        lastRefreshAt = openedAt;
        this.refreshHandler = Objects.requireNonNull(
                refreshHandler, "refreshHandler");
    }

    public UUID viewerId() {
        return viewerId;
    }

    public HostedGuiType guiType() {
        return guiType;
    }

    public HostedGuiScope scope() {
        return scope;
    }

    public Inventory inventory() {
        return inventory;
    }

    /**
     * Matches Paper inventory wrappers by their stable menu holder.
     * Holder-less test or legacy inventories fall back to object identity.
     */
    public boolean matches(Inventory candidate) {
        if (candidate == null) {
            return false;
        }
        return inventory == candidate
                || inventoryHolder != null
                && candidate.getHolder() == inventoryHolder;
    }

    public void bindInventory(Inventory inventory) {
        Inventory checked = Objects.requireNonNull(
                inventory, "inventory");
        if (!matches(checked)) {
            throw new IllegalArgumentException(
                    "Inventory does not belong to this Hosted GUI session");
        }
        this.inventory = checked;
    }

    public int page() {
        return page;
    }

    public void page(int page) {
        if (page < 0) {
            throw new IllegalArgumentException("page cannot be negative");
        }
        this.page = page;
    }

    public Optional<TeamId> selectedTeam() {
        return Optional.ofNullable(selectedTeam);
    }

    public void selectedTeam(TeamId team) {
        selectedTeam = team;
    }

    public String filter() {
        return filter;
    }

    public void filter(String filter) {
        this.filter = Objects.requireNonNullElse(filter, "");
    }

    public long renderedRevision() {
        return renderedRevision;
    }

    public Instant openedAt() {
        return openedAt;
    }

    public Instant lastRefreshAt() {
        return lastRefreshAt;
    }

    public void refresh(
            HostedGuiRefresh refresh,
            Instant refreshedAt
    ) {
        HostedGuiRefresh checked = Objects.requireNonNull(
                refresh, "refresh");
        refreshHandler.refresh(this, checked);
        renderedRevision = Math.max(
                renderedRevision, checked.revision());
        lastRefreshAt = Objects.requireNonNull(
                refreshedAt, "refreshedAt");
    }

    @FunctionalInterface
    public interface RefreshHandler {
        void refresh(
                HostedGuiSession session,
                HostedGuiRefresh refresh);
    }
}
