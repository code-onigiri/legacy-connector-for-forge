package dev.modding.legacyconnector.loader;

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import cpw.mods.modlauncher.api.ITransformerVotingContext;
import cpw.mods.modlauncher.api.IncompatibleEnvironmentException;
import cpw.mods.modlauncher.api.TransformerVoteResult;
import dev.modding.legacyconnector.loader.transform.NativeCrossCalls;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.ClassNode;

/**
 * ModLauncher 10 transformation service on Forge 1.20.1: asked for its transformers after all {@code IModLocator}
 * and {@code IDependencyLocator} instances have finished discovering and translating legacy mods.
 * Rewrites native 1.20.1 mods that directly call classes of hosted legacy jars, as {@link NativeCrossCalls#prepare} listed them.
 */
public final class NativeCrossCallsCoreMod implements ITransformationService {
    @Override
    public String name() {
        return "legacyconnector_crosscalls";
    }

    @Override
    public void initialize(IEnvironment environment) {
        LegacyModLocator.earlyAutoSortMods();
    }

    @Override
    public void onLoad(IEnvironment env, Set<String> otherServices) throws IncompatibleEnvironmentException {
    }

    @Override
    @SuppressWarnings("rawtypes")
    public List<ITransformer> transformers() {
        Set<String> targets = NativeCrossCalls.targets();
        return targets.isEmpty() ? List.of() : List.of(new Rewrite(targets));
    }

    private record Rewrite(Set<String> names) implements ITransformer<ClassNode> {
        @Override
        public ClassNode transform(ClassNode input, ITransformerVotingContext context) {
            NativeCrossCalls.rewrite(input);
            return input;
        }

        @Override
        public TransformerVoteResult castVote(ITransformerVotingContext context) {
            return TransformerVoteResult.YES;
        }

        @Override
        public Set<Target> targets() {
            return names.stream().map(Target::targetClass).collect(Collectors.toSet());
        }

        @Override
        public String[] labels() {
            return new String[] {"legacyconnector", "native_cross_calls"};
        }
    }
}
