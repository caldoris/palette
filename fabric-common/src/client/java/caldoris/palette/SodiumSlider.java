package caldoris.palette;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

final class SodiumSlider extends AbstractSliderButton {
    private final String label;
    private final int min;
    private final int max;
    private final int step;
    private final IntFunction<String> format;
    private final IntConsumer onChange;

    SodiumSlider(int width, String label, int min, int max, int step, int initial, IntFunction<String> format, IntConsumer onChange) {
        super(0, 0, width, 20, Component.empty(), toSlider(initial, min, max));
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.format = format;
        this.onChange = onChange;
        updateMessage();
    }

    private static double toSlider(int v, int min, int max) {
        return max <= min ? 0 : Math.max(0, Math.min(1, (v - min) / (double) (max - min)));
    }

    private int current() {
        int raw = min + (int) Math.round(this.value * (max - min));
        int snapped = min + Math.round((raw - min) / (float) step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(label + ": " + format.apply(current())));
    }

    @Override
    protected void applyValue() {
        onChange.accept(current());
    }
}
