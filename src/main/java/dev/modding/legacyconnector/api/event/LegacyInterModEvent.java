package dev.modding.legacyconnector.api.event;

import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;
import dev.modding.legacyconnector.api.LegacyImc;

/**
 * Phase {@code INTER_MOD} (added in API 0.4): after every legacy mod's init, before the delivery of the legacy inter-mod messages. Post-time
 * counterpart of {@code LegacyAddon.onLegacyInterMod}: {@link #imc()} sends messages to legacy mods and is valid during the event only.
 */
public class LegacyInterModEvent extends Event implements IModBusEvent {
    private final LegacyImc imc;

    public LegacyInterModEvent(LegacyImc imc) {
        this.imc = imc;
    }

    public LegacyImc imc() {
        return imc;
    }
}
