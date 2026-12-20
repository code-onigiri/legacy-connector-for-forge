package legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes;

import java.util.UUID;
import net.minecraft.resources.ResourceLocation;

public class AttributeModifier {
    private final double amount;
    private final int operation;
    private final String name;
    private final UUID id;
    private boolean isSaved = true;

    public AttributeModifier(String name, double amount, int operation) {
        this(UUID.randomUUID(), name, amount, operation);
    }

    public AttributeModifier(UUID id, String name, double amount, int operation) {
        this.id = id != null ? id : UUID.randomUUID();
        this.name = name;
        this.amount = amount;
        this.operation = operation;
        if (operation < 0 || operation > 2) throw new IllegalArgumentException("Invalid operation " + operation);
    }

    public UUID getID() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getOperation() {
        return operation;
    }

    public double getAmount() {
        return amount;
    }

    public boolean isSaved() {
        return isSaved;
    }

    public AttributeModifier setSaved(boolean saved) {
        this.isSaved = saved;
        return this;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AttributeModifier m && id.equals(m.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "AttributeModifier{amount=" + amount + ", operation=" + operation + ", name='" + name + "', id=" + id + "}";
    }

    // ------------------------------------------------------------------ modern conversion

    public static ResourceLocation mcc$id(UUID id) {
        return new ResourceLocation("legacyconnector", "legacy/" + id);
    }

    public net.minecraft.world.entity.ai.attributes.AttributeModifier mcc$modern() {
        var op = switch (operation) {
            case 1 -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE;
            case 2 -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL;
            default -> net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION;
        };
        return new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, name != null ? name : "", amount, op);
    }

    public static AttributeModifier mcc$wrap(net.minecraft.world.entity.ai.attributes.AttributeModifier m) {
        return new AttributeModifier(m.getId(), m.getName(), m.getAmount(), m.getOperation().toValue());
    }
}
