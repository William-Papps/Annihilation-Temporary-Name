package dev.annihilation.anticheat.paper;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.DiggingAction;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerInput;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTeleportConfirm;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerPositionAndLook;
import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.metrics.ProcessingMetrics;
import dev.annihilation.anticheat.common.observation.InputObservation;
import dev.annihilation.anticheat.common.observation.MovementObservation;
import dev.annihilation.anticheat.common.observation.PacketObservation;
import dev.annihilation.anticheat.common.observation.PacketAnomalyObservation;
import dev.annihilation.anticheat.common.observation.ServerTeleportObservation;
import dev.annihilation.anticheat.common.observation.TeleportConfirmObservation;
import dev.annihilation.anticheat.common.observation.VelocityObservation;
import dev.annihilation.anticheat.common.observation.AttackObservation;
import dev.annihilation.anticheat.common.observation.DigObservation;
import dev.annihilation.anticheat.common.observation.HeldItemObservation;
import dev.annihilation.anticheat.common.state.PlayerInput;
import dev.annihilation.anticheat.common.state.PlayerStateEngine;
import dev.annihilation.anticheat.common.uncertainty.TickHealthMonitor;
import java.util.Objects;
import org.bukkit.entity.Player;

final class PacketIngressListener extends PacketListenerAbstract {
    private final PlayerStateEngine engine;
    private final TickHealthMonitor tickHealth;
    private final PlayerConnectionRegistry connections;
    private final ProcessingMetrics metrics;

    PacketIngressListener(PlayerStateEngine engine, TickHealthMonitor tickHealth,
                          PlayerConnectionRegistry connections, ProcessingMetrics metrics) {
        this.engine = Objects.requireNonNull(engine, "engine");
        this.tickHealth = Objects.requireNonNull(tickHealth, "tickHealth");
        this.connections = Objects.requireNonNull(connections, "connections");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        long start = System.nanoTime();
        PlayerKey packetPlayer = event.getPlayer() instanceof Player player
                ? new PlayerKey(player.getUniqueId()) : null;
        try {
            if (!(event.getPlayer() instanceof Player player)) {
                return;
            }
            PlayerConnectionRegistry.ConnectionView view = connections.view(player.getUniqueId()).orElse(null);
            if (view == null) {
                return;
            }
            PlayerKey key = new PlayerKey(player.getUniqueId());
            if (WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
                WrapperPlayClientPlayerFlying wrapper = new WrapperPlayClientPlayerFlying(event);
                com.github.retrooper.packetevents.protocol.world.Location location = wrapper.getLocation();
                ingest(key, (epoch, sequence, nanos, tick) -> new MovementObservation(key, epoch, sequence,
                        nanos, tick, new WorldPosition(view.world(), location.getX(), location.getY(),
                        location.getZ(), location.getYaw(), location.getPitch()), wrapper.hasPositionChanged(),
                        wrapper.hasRotationChanged(), wrapper.isOnGround(), wrapper.isHorizontalCollision(),
                        safePacketType(event.getPacketType().toString())));
            } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_INPUT) {
                WrapperPlayClientPlayerInput wrapper = new WrapperPlayClientPlayerInput(event);
                PlayerInput input = new PlayerInput(wrapper.isForward(), wrapper.isBackward(), wrapper.isLeft(),
                        wrapper.isRight(), wrapper.isJump(), wrapper.isShift(), wrapper.isSprint());
                ingest(key, (epoch, sequence, nanos, tick) ->
                        new InputObservation(key, epoch, sequence, nanos, tick, input));
            } else if (event.getPacketType() == PacketType.Play.Client.TELEPORT_CONFIRM) {
                WrapperPlayClientTeleportConfirm wrapper = new WrapperPlayClientTeleportConfirm(event);
                ingest(key, (epoch, sequence, nanos, tick) -> new TeleportConfirmObservation(key, epoch,
                        sequence, nanos, tick, wrapper.getTeleportId()));
            } else if (event.getPacketType() == PacketType.Play.Client.INTERACT_ENTITY) {
                WrapperPlayClientInteractEntity wrapper = new WrapperPlayClientInteractEntity(event);
                if (wrapper.getAction() == WrapperPlayClientInteractEntity.InteractAction.ATTACK) {
                    ingest(key, (epoch, sequence, nanos, tick) -> new AttackObservation(key, epoch,
                            sequence, nanos, tick, wrapper.getEntityId(), wrapper.isSneaking().orElse(false)));
                }
            } else if (event.getPacketType() == PacketType.Play.Client.PLAYER_DIGGING) {
                WrapperPlayClientPlayerDigging wrapper = new WrapperPlayClientPlayerDigging(event);
                DigObservation.Action action = digAction(wrapper.getAction());
                if (action != null) {
                    var position = wrapper.getBlockPosition();
                    ingest(key, (epoch, sequence, nanos, tick) -> new DigObservation(key, epoch,
                            sequence, nanos, tick, view.world(), position.x, position.y, position.z,
                            action, wrapper.getSequence()));
                }
            } else if (event.getPacketType() == PacketType.Play.Client.HELD_ITEM_CHANGE) {
                WrapperPlayClientHeldItemChange wrapper = new WrapperPlayClientHeldItemChange(event);
                ingest(key, (epoch, sequence, nanos, tick) -> new HeldItemObservation(key, epoch,
                        sequence, nanos, tick, wrapper.getSlot()));
            }
        } catch (IllegalArgumentException ignored) {
            recordAnomaly(packetPlayer, event.getPacketType().toString());
        } catch (IllegalStateException ignored) {
            // A join/quit session boundary is inconclusive, not player evidence.
        } finally {
            metrics.record(System.nanoTime() - start);
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        long start = System.nanoTime();
        try {
            if (!(event.getPlayer() instanceof Player player)) {
                return;
            }
            PlayerConnectionRegistry.ConnectionView view = connections.view(player.getUniqueId()).orElse(null);
            if (view == null) {
                return;
            }
            PlayerKey key = new PlayerKey(player.getUniqueId());
            if (event.getPacketType() == PacketType.Play.Server.PLAYER_POSITION_AND_LOOK) {
                WrapperPlayServerPlayerPositionAndLook wrapper = new WrapperPlayServerPlayerPositionAndLook(event);
                WorldPosition destination = connections.consumeIntendedTeleport(player.getUniqueId())
                        .orElseGet(() -> new WorldPosition(view.world(), wrapper.getX(), wrapper.getY(),
                                wrapper.getZ(), wrapper.getYaw(), wrapper.getPitch()));
                ingest(key, (epoch, sequence, nanos, tick) -> new ServerTeleportObservation(key, epoch,
                        sequence, nanos, tick, wrapper.getTeleportId(), destination));
            } else if (event.getPacketType() == PacketType.Play.Server.ENTITY_VELOCITY) {
                WrapperPlayServerEntityVelocity wrapper = new WrapperPlayServerEntityVelocity(event);
                if (wrapper.getEntityId() != view.entityId()) {
                    return;
                }
                Vector3d vector = wrapper.getVelocity();
                MotionVector velocity = new MotionVector(vector.getX(), vector.getY(), vector.getZ());
                ingest(key, (epoch, sequence, nanos, tick) ->
                        new VelocityObservation(key, epoch, sequence, nanos, tick, velocity));
            }
        } catch (IllegalArgumentException | IllegalStateException ignored) {
            // Invalid/unordered observations are rejected without echoing untrusted packet data.
        } finally {
            metrics.record(System.nanoTime() - start);
        }
    }

    private void ingest(PlayerKey player, ObservationFactory factory) {
        long epoch = engine.epoch(player);
        long sequence = engine.nextSequence(player);
        long nanos = System.nanoTime();
        PacketObservation observation = factory.create(epoch, sequence, nanos, tickHealth.snapshot().tick());
        engine.ingest(observation);
    }

    private void recordAnomaly(PlayerKey player, String packetType) {
        if (player == null) return;
        String sanitized = packetType == null ? "unknown" : packetType.replaceAll("[^A-Za-z0-9_.:-]", "_");
        if (sanitized.isEmpty()) sanitized = "unknown";
        if (sanitized.length() > 96) sanitized = sanitized.substring(0, 96);
        String safeType = sanitized;
        try {
            ingest(player, (epoch, sequence, nanos, tick) -> new PacketAnomalyObservation(player, epoch,
                    sequence, nanos, tick, PacketAnomalyObservation.Kind.NON_FINITE_OR_OUT_OF_RANGE, safeType));
        } catch (IllegalArgumentException | IllegalStateException ignored) {
            // The bounded state pipeline may have closed while recording the sanitized anomaly.
        }
    }

    private static String safePacketType(String packetType) {
        String sanitized = packetType == null ? "unknown" : packetType.replaceAll("[^A-Za-z0-9_.:-]", "_");
        if (sanitized.isEmpty()) return "unknown";
        return sanitized.length() > 96 ? sanitized.substring(0, 96) : sanitized;
    }

    private static DigObservation.Action digAction(DiggingAction action) {
        return switch (action) {
            case START_DIGGING -> DigObservation.Action.START;
            case CANCELLED_DIGGING -> DigObservation.Action.ABORT;
            case FINISHED_DIGGING -> DigObservation.Action.FINISH;
            default -> null;
        };
    }

    @FunctionalInterface
    private interface ObservationFactory {
        PacketObservation create(long epoch, long sequence, long nanos, long tick);
    }
}
