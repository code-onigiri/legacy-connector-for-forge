package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The registration list of one ore id. Mods reach it by reflection and change it (GT New Horizons' core mod takes stacks out); it notes its id
 * in {@code changed} then, so that a lookup looks at these lists only. Checking all of them on every lookup kept ProjectRed's furnace recipes
 * busy for many minutes once GregTech had registered its names.
 */
public final class OreList<E> extends ArrayList<E> {
    private final int id;
    private final transient Set<Integer> changed;
    /** The ids in {@code changed} whose list is different from what a lookup last read. */
    private final transient Set<Integer> unread;

    public OreList(int id, Set<Integer> changed, Set<Integer> unread) {
        this.id = id;
        this.changed = changed;
        this.unread = unread;
    }

    /** The dictionary's own registration: not a change by a mod. */
    public void register(E ore) {
        super.add(ore);
        if (changed != null && changed.contains(id)) unread.add(id);
    }

    private void note() {
        if (changed == null) return; // a call from ArrayList's constructor or a copy read back without its transient fields
        changed.add(id);
        unread.add(id);
    }

    @Override
    public boolean add(E e) {
        note();
        return super.add(e);
    }

    @Override
    public void add(int index, E e) {
        note();
        super.add(index, e);
    }

    @Override
    public boolean addAll(Collection<? extends E> c) {
        note();
        return super.addAll(c);
    }

    @Override
    public boolean addAll(int index, Collection<? extends E> c) {
        note();
        return super.addAll(index, c);
    }

    @Override
    public E set(int index, E e) {
        note();
        return super.set(index, e);
    }

    @Override
    public void replaceAll(java.util.function.UnaryOperator<E> operator) {
        note();
        super.replaceAll(operator);
    }

    @Override
    public E remove(int index) {
        note();
        return super.remove(index);
    }

    @Override
    public boolean remove(Object o) {
        note();
        return super.remove(o);
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        note();
        return super.removeAll(c);
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        note();
        return super.retainAll(c);
    }

    @Override
    public boolean removeIf(Predicate<? super E> filter) {
        note();
        return super.removeIf(filter);
    }

    @Override
    protected void removeRange(int from, int to) {
        note();
        super.removeRange(from, to);
    }

    /** A sublist writes to the elements directly. */
    @Override
    public java.util.List<E> subList(int from, int to) {
        note();
        return super.subList(from, to);
    }

    @Override
    public void clear() {
        note();
        super.clear();
    }
}
