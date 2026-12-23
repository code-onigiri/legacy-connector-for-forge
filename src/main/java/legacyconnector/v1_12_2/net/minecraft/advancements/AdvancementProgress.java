package legacyconnector.v1_12_2.net.minecraft.advancements;

/** A player's progress on one advancement: a view over the modern progress. */
public class AdvancementProgress implements Comparable<AdvancementProgress> {
    private final net.minecraft.advancements.AdvancementProgress progress;

    public AdvancementProgress() {
        this(new net.minecraft.advancements.AdvancementProgress());
    }

    public AdvancementProgress(net.minecraft.advancements.AdvancementProgress progress) {
        this.progress = progress;
    }

    public net.minecraft.advancements.AdvancementProgress mcc$modern() {
        return progress;
    }

    /** 1.12's field {@code criteria}: the progress of each criterion by name (a view; the modern progress keeps them). */
    public static java.util.Map<String, CriterionProgress> mcc$get$criteria(AdvancementProgress p) {
        java.util.Map<String, CriterionProgress> out = new java.util.LinkedHashMap<>();
        ((dev.modding.legacyconnector.mixin.AdvancementProgressAccess) (Object) p.progress).legacyconnector$criteria()
                .forEach((name, c) -> out.put(name, new CriterionProgress(c)));
        return out;
    }

    /** 1.12's field {@code requirements}: groups of criterion names, one of each group needed. */
    public static String[][] mcc$get$requirements(AdvancementProgress p) {
        String[][] requirements = ((dev.modding.legacyconnector.mixin.AdvancementProgressAccess) (Object) p.progress).legacyconnector$requirements();
        return requirements == null ? new String[0][] : requirements;
    }

    public boolean isDone() {
        return progress.isDone();
    }

    public boolean hasProgress() {
        return progress.hasProgress();
    }

    public boolean grantCriterion(String criterionIn) {
        return progress.grantProgress(criterionIn);
    }

    public boolean revokeCriterion(String criterionIn) {
        return progress.revokeProgress(criterionIn);
    }

    public float getPercent() {
        return progress.getPercent();
    }

    public String getProgressText() {
        var text = progress.getProgressText();
        return text;
    }

    /** 1.12.2's spelling. */
    public Iterable<String> getRemaningCriteria() {
        return progress.getRemainingCriteria();
    }

    public Iterable<String> getCompletedCriteria() {
        return progress.getCompletedCriteria();
    }

    public CriterionProgress getCriterionProgress(String criterionIn) {
        var c = progress.getCriterion(criterionIn);
        return c == null ? null : new CriterionProgress(c);
    }

    /** When the first criterion was met, or null while none is. */
    public java.util.Date getFirstProgressDate() {
        var first = progress.getFirstProgressDate();
        return first;
    }

    @Override
    public int compareTo(AdvancementProgress other) {
        return progress.compareTo(other.progress);
    }

    @Override
    public String toString() {
        return progress.toString();
    }
}
