package legacyconnector.v1_7_10.codechicken.nei.config;

/**
 * An entry of NEI's options screen. There is no such screen here (the recipe viewers have their own settings), so options mods add
 * ({@code API.addOption}) are kept but never drawn. Real class so that mods' subclasses (data dumpers, buttons) are options where NEI's
 * API asks for one; a synthesized stand-in would not know its subclasses and the passing code failed verification.
 */
public abstract class Option {
    public final String name;

    public Option(String name) {
        this.name = name;
    }

    public String fullName() {
        return name;
    }

    public String configName() {
        return name;
    }

    public void draw(int mouseX, int mouseY, float frame) {}

    public int getHeight() {
        return 20;
    }

    public boolean onClick(int mouseX, int mouseY, int button) {
        return false;
    }

    public void update() {}
}
