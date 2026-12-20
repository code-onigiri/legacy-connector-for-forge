package dev.modding.legacyconnector.loader;

import net.minecraftforge.fml.loading.progress.ProgressMeter;
import net.minecraftforge.fml.loading.progress.StartupNotificationManager;

/**
 * A progress bar in Forge 1.20.1's early loading window ("Translating legacy mods 3/12") while legacy jars are translated.
 * Only jars that are not cached count; with a warm cache there is no bar. Any failure to show it is ignored.
 */
final class TranslationProgress implements AutoCloseable {
    private ProgressMeter bar;
    private final int total;
    private int done;

    TranslationProgress(int total) {
        this.total = total;
        if (total <= 0) return;
        try {
            bar = StartupNotificationManager.addProgressBar("Translating legacy mods", total);
            bar.label(label("Preparing"));
        } catch (RuntimeException | LinkageError e) {
            bar = null;
        }
    }

    void starting(String fileName) {
        set(label(fileName));
    }

    void finished() {
        done++;
        if (bar == null) return;
        try {
            bar.increment();
        } catch (RuntimeException | LinkageError e) {
            bar = null;
        }
    }

    void step(String what) {
        set(label(what));
    }

    private String label(String what) {
        return "Translating legacy mods (" + Math.min(done + 1, total) + "/" + total + "): " + what;
    }

    private void set(String text) {
        if (bar == null) return;
        try {
            bar.label(text);
        } catch (RuntimeException | LinkageError e) {
            bar = null;
        }
    }

    @Override
    public void close() {
        if (bar == null) return;
        try {
            bar.complete();
            StartupNotificationManager.popBar(bar);
        } catch (RuntimeException | LinkageError ignored) {
            // cosmetic
        }
        bar = null;
    }
}
