package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import org.junit.jupiter.api.Test;

class LegacyTicketDataTest {
    @Test
    void migratesExistingTicketsAndKeepsVersionsSeparateAcrossReloads() {
        CompoundTag ticket = new CompoundTag();
        ticket.putString("mod", "quarry");
        ticket.putLongArray("chunks", new long[] {42, -1});
        ListTag original = new ListTag();
        original.add(ticket);
        CompoundTag old = new CompoundTag();
        old.putBoolean("native", true);
        old.put("tickets", original);

        LegacyTicketData data = new LegacyTicketData(old);
        ListTag other = original.copy();
        other.getCompound(0).putLongArray("chunks", new long[] {17});
        data.register("1.12.2", () -> other).register("1.7.10", () -> original);
        assertTrue(data.restore("1.12.2").isEmpty());
        assertEquals(original, data.restore("1.7.10"));
        assertFalse(data.usesVanillaForcing());

        LegacyTicketData reloaded = new LegacyTicketData(data.save(new CompoundTag()));
        assertEquals(original, reloaded.register("1.7.10", ListTag::new).restore("1.7.10"));
        // Releasing one version's tickets must not erase the other, even before its callback runs.
        LegacyTicketData again = new LegacyTicketData(reloaded.save(new CompoundTag()));
        assertEquals(other, again.restore("1.12.2"));
        assertTrue(again.restore("1.7.10").isEmpty());
    }
}
