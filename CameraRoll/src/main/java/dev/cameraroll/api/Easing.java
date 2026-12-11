package dev.cameraroll.api;

public enum Easing {
    LINEAR {
        @Override public double apply(double progress) { return progress; }
    },
    EASE_IN_OUT_CUBIC {
        @Override public double apply(double progress) {
            return progress < 0.5
                ? 4.0 * progress * progress * progress
                : 1.0 - Math.pow(-2.0 * progress + 2.0, 3.0) / 2.0;
        }
    };

    public abstract double apply(double progress);
}
