// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

import com.mojang.authlib.GameProfile;
import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event;
import legacyconnector.v1_7_10.forestry.api.genetics.IAlleleSpecies;
import legacyconnector.v1_7_10.forestry.api.genetics.IBreedingTracker;
import legacyconnector.v1_7_10.forestry.api.genetics.IMutation;
import legacyconnector.v1_7_10.forestry.api.genetics.ISpeciesRoot;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;

public abstract class ForestryEvent extends Event {
    private abstract static class BreedingEvent extends ForestryEvent {
        public final ISpeciesRoot root;
        public final IBreedingTracker tracker;
        public final GameProfile username;

        private BreedingEvent(ISpeciesRoot root, GameProfile username, IBreedingTracker tracker) {
            this.root = root;
            this.username = username;
            this.tracker = tracker;
        }
    }

    public static class SpeciesDiscovered extends BreedingEvent {
        public final IAlleleSpecies species;

        public SpeciesDiscovered(ISpeciesRoot root, GameProfile username, IAlleleSpecies species, IBreedingTracker tracker) {
            super(root, username, tracker);
            this.species = species;
        }
    }

    public static class MutationDiscovered extends BreedingEvent {
        public final IMutation allele;

        public MutationDiscovered(ISpeciesRoot root, GameProfile username, IMutation allele, IBreedingTracker tracker) {
            super(root, username, tracker);
            this.allele = allele;
        }
    }

    public static class SyncedBreedingTracker extends ForestryEvent {
        public final IBreedingTracker tracker;
        public final EntityPlayer player;

        public SyncedBreedingTracker(IBreedingTracker tracker, EntityPlayer player) {
            this.tracker = tracker;
            this.player = player;
        }
    }
}
