package legacyconnector.v1_7_10.codechicken.nei.config;

/**
 * NEI's data dumper: an options-screen button that writes a table (header, rows) to a file. Kept as NEI had it so mods' dumpers load
 * and register; without NEI's options screen nobody presses the button.
 */
public abstract class DataDumper extends Option {
    public DataDumper(String name) {
        super(name);
    }

    public abstract String[] header();

    public abstract Iterable<String[]> dump(int mode);

    public int modeCount() {
        return 1;
    }

    public String renderName() {
        return name;
    }

    public String getFileExtension() {
        return ".csv";
    }

    public legacyconnector.v1_7_10.net.minecraft.util.IChatComponent dumpMessage(java.io.File file) {
        return new legacyconnector.v1_7_10.net.minecraft.util.ChatComponentTranslation("nei.options.tools.dump.dumped", file.getName());
    }
}
