package legacyconnector.v1_12_2.net.minecraft.advancements;

import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/**
 * A tree of advancements: on Minecraft 1.20.1, wraps {@link net.minecraft.advancements.AdvancementList} directly.
 */
public class AdvancementList {
    private final net.minecraft.advancements.AdvancementList tree;

    public AdvancementList() {
        this(new net.minecraft.advancements.AdvancementList());
    }

    public AdvancementList(net.minecraft.advancements.AdvancementList tree) {
        this.tree = tree;
    }

    public net.minecraft.advancements.AdvancementList mcc$modern() {
        return tree;
    }

    public Iterable<Advancement> getRoots() {
        return new Roots(tree);
    }

    public Iterable<Advancement> getAdvancements() {
        List<Advancement> out = new ArrayList<>();
        for (var adv : tree.getAllAdvancements()) out.add(Advancement.mcc$of(adv));
        return out;
    }

    public Advancement getAdvancement(ResourceLocation id) {
        var adv = id == null ? null : tree.get(id.mcc$modern());
        return adv == null ? null : Advancement.mcc$of(adv);
    }

    public void loadAdvancements(java.util.Map<ResourceLocation, ?> builders) {
    }

    public void clear() {
        tree.clear();
    }

    public void setListener(Listener listener) {
        tree.setListener(listener == null ? null : mcc$listener(listener));
    }

    public static net.minecraft.advancements.AdvancementList.Listener mcc$listener(Listener l) {
        return new net.minecraft.advancements.AdvancementList.Listener() {
            @Override
            public void onAddAdvancementRoot(net.minecraft.advancements.Advancement adv) {
                l.rootAdvancementAdded(Advancement.mcc$of(adv));
            }

            @Override
            public void onRemoveAdvancementRoot(net.minecraft.advancements.Advancement adv) {
                l.rootAdvancementRemoved(Advancement.mcc$of(adv));
            }

            @Override
            public void onAddAdvancementTask(net.minecraft.advancements.Advancement adv) {
                l.nonRootAdvancementAdded(Advancement.mcc$of(adv));
            }

            @Override
            public void onRemoveAdvancementTask(net.minecraft.advancements.Advancement adv) {
                l.nonRootAdvancementRemoved(Advancement.mcc$of(adv));
            }

            @Override
            public void onAdvancementsCleared() {
                l.advancementsCleared();
            }
        };
    }

    private static final class Roots extends AbstractSet<Advancement> {
        private final net.minecraft.advancements.AdvancementList tree;
        private final Set<net.minecraft.advancements.Advancement> roots;

        @SuppressWarnings("unchecked")
        Roots(net.minecraft.advancements.AdvancementList tree) {
            this.tree = tree;
            this.roots = (Set<net.minecraft.advancements.Advancement>) tree.getRoots();
        }

        @Override
        public Iterator<Advancement> iterator() {
            Iterator<net.minecraft.advancements.Advancement> it = roots.iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public Advancement next() {
                    return Advancement.mcc$of(it.next());
                }

                @Override
                public void remove() {
                    it.remove();
                }
            };
        }

        @Override
        public int size() {
            return roots.size();
        }

        @Override
        public boolean add(Advancement advancement) {
            var adv = advancement == null ? null : tree.get(advancement.mcc$modern().getId());
            return adv != null && roots.add(adv);
        }

        @Override
        public void clear() {
            roots.clear();
        }
    }

    public interface Listener {
        void rootAdvancementAdded(Advancement advancement);

        void rootAdvancementRemoved(Advancement advancement);

        void nonRootAdvancementAdded(Advancement advancement);

        void nonRootAdvancementRemoved(Advancement advancement);

        void advancementsCleared();
    }
}
