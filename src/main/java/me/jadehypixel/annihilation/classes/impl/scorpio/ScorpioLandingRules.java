package me.jadehypixel.annihilation.classes.impl.scorpio;

import java.util.List;

final class ScorpioLandingRules {
    private static final int REQUIRED_COLUMN_HEIGHT = 3;

    private ScorpioLandingRules() {
    }

    static boolean hasThreeNonSolidBlocks(List<Boolean> solidBlocks) {
        return solidBlocks.size() == REQUIRED_COLUMN_HEIGHT
                && solidBlocks.stream().noneMatch(Boolean::booleanValue);
    }
}
