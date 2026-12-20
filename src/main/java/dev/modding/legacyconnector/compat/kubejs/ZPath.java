package dev.modding.legacyconnector.compat.kubejs;

/**
 * A dotted name a script reads before it means anything: {@code mods.thermalexpansion.Pulverizer}, an import, {@code scripts.file.x}.
 * {@link Z} resolves it when it is called or read: to a {@code mods.*} add-on class ({@link ClassRef}), to another file's static, or
 * reports it as unresolved.
 */
record ZPath(String path) implements ZenObject {
    @Override
    public String typeName() {
        return path;
    }

    @Override
    public String toString() {
        return path;
    }

    /** A registered add-on class ({@code @ZenClass}): static members are called on the legacy Java class. */
    record ClassRef(String zenName, Class<?> type, String version) implements ZenObject {
        @Override
        public String typeName() {
            return zenName;
        }

        @Override
        public String toString() {
            return zenName;
        }
    }

    /**
     * What an unresolved or unsupported expression gives: reading or calling it gives itself, iterating it gives nothing, it is false
     * and prints as an empty string, so the rest of the script still runs.
     */
    record Unknown(String what) implements ZenObject {
        @Override
        public String typeName() {
            return "unknown";
        }

        @Override
        public Object zget(Z z, String name) {
            return this;
        }

        @Override
        public Object zcall(Z z, String name, java.util.List<Object> args) {
            return this;
        }

        @Override
        public String toString() {
            return "";
        }
    }
}
