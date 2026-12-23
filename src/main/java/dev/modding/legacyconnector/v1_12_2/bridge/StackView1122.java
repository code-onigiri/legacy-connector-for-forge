package dev.modding.legacyconnector.v1_12_2.bridge;

import net.minecraft.nbt.CompoundTag;

/**
 * For a 1.12.2 item that stands in for an item of another version whose data has another layout ({@code Item.mcc$stackView}): the 1.12.2 damage
 * value and tag keys as a view of that data. The other version's data stays the one that counts. Stacks of the stand-in call this when their tag
 * is read from the modern stack and before it is written back.
 */
public interface StackView1122 {
    /** Puts the 1.12.2 keys into the tag just read from the modern stack. */
    void read(CompoundTag tag);

    /** What 1.12.2 code changed in its keys goes into the other version's data. */
    void write(CompoundTag tag);

    /** The 1.12.2 damage value, or -1 when the tag does not hold it (the stack's own damage is used). */
    int damage(CompoundTag tag);

    /** Sets the damage in the tag. @return false when the tag does not hold it */
    boolean setDamage(CompoundTag tag, int damage);
}
