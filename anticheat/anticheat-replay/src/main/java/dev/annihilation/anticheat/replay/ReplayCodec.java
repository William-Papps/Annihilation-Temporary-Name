package dev.annihilation.anticheat.replay;

import dev.annihilation.anticheat.api.MotionVector;
import dev.annihilation.anticheat.api.PlayerKey;
import dev.annihilation.anticheat.api.WorldKey;
import dev.annihilation.anticheat.api.WorldPosition;
import dev.annihilation.anticheat.common.state.PlayerInput;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ReplayCodec {
    private static final String VERSION = "AAC1";
    private static final int MAXIMUM_TEXT_LENGTH = 16 * 1024 * 1024;

    public String encode(ReplayTrace trace) {
        Objects.requireNonNull(trace, "trace");
        StringBuilder output = new StringBuilder();
        output.append(VERSION).append('\t').append(trace.player().uuid()).append('\t')
                .append(trace.world().value()).append('\n');
        for (ReplayFrame frame : trace.frames()) {
            output.append("F\t").append(frame.sequence()).append('\t').append(frame.serverTick()).append('\t')
                    .append(frame.priorPosition().x()).append('\t').append(frame.priorPosition().y()).append('\t')
                    .append(frame.priorPosition().z()).append('\t').append(frame.priorPosition().yaw()).append('\t')
                    .append(frame.priorPosition().pitch()).append('\t').append(frame.priorVelocity().x()).append('\t')
                    .append(frame.priorVelocity().y()).append('\t').append(frame.priorVelocity().z()).append('\t')
                    .append(frame.priorOnGround()).append('\t').append(inputBits(frame.input())).append('\t')
                    .append(frame.receivedPosition().x()).append('\t').append(frame.receivedPosition().y()).append('\t')
                    .append(frame.receivedPosition().z()).append('\t').append(frame.receivedPosition().yaw()).append('\t')
                    .append(frame.receivedPosition().pitch()).append('\t').append(frame.uncertainty()).append('\t')
                    .append(frame.transition()).append('\t').append(frame.flatGroundY()).append('\n');
        }
        return output.toString();
    }

    public ReplayTrace decode(String encoded) {
        Objects.requireNonNull(encoded, "encoded");
        if (encoded.length() > MAXIMUM_TEXT_LENGTH) {
            throw new IllegalArgumentException("replay text exceeds 16 MiB");
        }
        String[] lines = encoded.split("\\R", -1);
        if (lines.length == 0) {
            throw new IllegalArgumentException("replay is empty");
        }
        String[] header = lines[0].split("\\t", -1);
        if (header.length != 3 || !VERSION.equals(header[0])) {
            throw new IllegalArgumentException("unsupported replay header");
        }
        PlayerKey player = new PlayerKey(UUID.fromString(header[1]));
        WorldKey world = new WorldKey(header[2]);
        List<ReplayFrame> frames = new ArrayList<>();
        for (int index = 1; index < lines.length; index++) {
            if (lines[index].isEmpty()) {
                continue;
            }
            String[] values = lines[index].split("\\t", -1);
            if (values.length != 21 || !"F".equals(values[0])) {
                throw new IllegalArgumentException("invalid replay frame at line " + (index + 1));
            }
            WorldPosition prior = new WorldPosition(world, number(values[3]), number(values[4]), number(values[5]),
                    decimal(values[6]), decimal(values[7]));
            MotionVector velocity = new MotionVector(number(values[8]), number(values[9]), number(values[10]));
            WorldPosition received = new WorldPosition(world, number(values[13]), number(values[14]),
                    number(values[15]), decimal(values[16]), decimal(values[17]));
            frames.add(new ReplayFrame(longNumber(values[1]), longNumber(values[2]), prior, velocity,
                    Boolean.parseBoolean(values[11]), input(Integer.parseInt(values[12])), received,
                    number(values[18]), Boolean.parseBoolean(values[19]), Integer.parseInt(values[20])));
        }
        return new ReplayTrace(player, world, frames);
    }

    private static int inputBits(PlayerInput input) {
        return (input.forward() ? 1 : 0) | (input.backward() ? 2 : 0) | (input.left() ? 4 : 0)
                | (input.right() ? 8 : 0) | (input.jump() ? 16 : 0) | (input.shift() ? 32 : 0)
                | (input.sprint() ? 64 : 0);
    }

    private static PlayerInput input(int bits) {
        if ((bits & ~127) != 0) {
            throw new IllegalArgumentException("invalid input bit field");
        }
        return new PlayerInput((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0,
                (bits & 8) != 0, (bits & 16) != 0, (bits & 32) != 0, (bits & 64) != 0);
    }

    private static double number(String value) {
        double parsed = Double.parseDouble(value);
        if (!Double.isFinite(parsed)) {
            throw new IllegalArgumentException("replay contains a non-finite number");
        }
        return parsed;
    }

    private static float decimal(String value) {
        float parsed = Float.parseFloat(value);
        if (!Float.isFinite(parsed)) {
            throw new IllegalArgumentException("replay contains a non-finite decimal");
        }
        return parsed;
    }

    private static long longNumber(String value) {
        return Long.parseLong(value);
    }
}
