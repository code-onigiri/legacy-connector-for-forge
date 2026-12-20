package dev.modding.legacyconnector.compat.jade;

import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * The server-side half of the 1.12.2 Waila and The One Probe bridges (the data providers). It is a plugin of its own because
 * {@link LegacyConnectorJadePlugin} names client classes: Jade could not load it on a dedicated server ("Attempted to load class ClientLevel for invalid
 * dist DEDICATED_SERVER"), so nothing it registered, the server data providers included, existed there.
 */
@WailaPlugin
public final class LegacyConnectorJadeCommonPlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        LegacyJade1122.registerCommon(registration);
    }
}
